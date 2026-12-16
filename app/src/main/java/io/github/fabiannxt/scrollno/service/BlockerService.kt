package io.github.fabiannxt.scrollno.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import io.github.fabiannxt.scrollno.data.Store
import io.github.fabiannxt.scrollno.logic.Access
import io.github.fabiannxt.scrollno.logic.BlockAction
import io.github.fabiannxt.scrollno.logic.Decision
import io.github.fabiannxt.scrollno.logic.Rules
import io.github.fabiannxt.scrollno.logic.Screen
import io.github.fabiannxt.scrollno.logic.ScreenClassifier
import io.github.fabiannxt.scrollno.logic.ScreenSnapshot
import io.github.fabiannxt.scrollno.logic.Settings
import io.github.fabiannxt.scrollno.logic.ShortVideoPolicy
import io.github.fabiannxt.scrollno.logic.TargetApp
import io.github.fabiannxt.scrollno.logic.Verdict
import io.github.fabiannxt.scrollno.logic.accessFor
import io.github.fabiannxt.scrollno.logic.stripIdPrefix
import io.github.fabiannxt.scrollno.ui.HurdleActivity

/**
 * Der Blocker. Läuft als Bedienungshilfe, damit er sehen kann, welcher Bildschirm
 * in Instagram/YouTube offen ist.
 *
 * Datenschutz:
 *  - Das System meldet nur Ereignisse aus Instagram und YouTube (siehe accessibility_service.xml).
 *  - Ausgewertet werden nur technische Element-Namen, nie Texte.
 *  - Nichts davon wird gespeichert (außer bei bewusst ausgelöster Diagnose: nur Element-Namen).
 *  - Die App hat keine Internet-Berechtigung.
 */
class BlockerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: Store
    private lateinit var power: PowerManager
    private val policy = ShortVideoPolicy()

    private var settings = Settings()
    private var foreground: TargetApp? = null
    private var pendingApp: TargetApp? = null
    private var pendingSeconds = 0L
    private var ticks = 0

    private var lastBlockAt = 0L
    private var lastHurdleAt = 0L
    private var lastToastAt = 0L
    private var snapshotScheduled = false
    private var lastSnapshotAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = Store.get(this)
        power = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (store.firstServiceStart == 0L) store.firstServiceStart = System.currentTimeMillis()
        settings = store.settings
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    /** Einmal pro Sekunde: Welche App ist vorne? Zeit zählen, Limit prüfen. */
    private val tick = object : Runnable {
        override fun run() {
            ticks++
            if (ticks % 5 == 0) settings = store.settings

            val app = if (power.isInteractive) TargetApp.fromPackage(activePackage()) else null
            foreground = app
            if (app != null) {
                if (pendingApp != app) flushUsage()
                pendingApp = app
                pendingSeconds++
                if (pendingSeconds >= 10) flushUsage()
                checkLimit(app)
            } else {
                flushUsage()
            }
            handler.postDelayed(this, 1_000)
        }
    }

    private fun activePackage(): CharSequence? =
        try {
            rootInActiveWindow?.packageName
        } catch (_: RuntimeException) {
            null
        }

    private fun flushUsage() {
        val app = pendingApp ?: return
        if (pendingSeconds > 0) store.addUsage(app, pendingSeconds, System.currentTimeMillis())
        pendingSeconds = 0
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!::store.isInitialized) return
        val app = TargetApp.fromPackage(event.packageName) ?: return
        if (!checkLimit(app)) return
        if (!settings.rulesFor(app).blockShortVideos) return

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && app == TargetApp.INSTAGRAM) {
            val id = try {
                event.source?.viewIdResourceName
            } catch (_: RuntimeException) {
                null
            }
            if (ScreenClassifier.isReelPager(id?.let(::stripIdPrefix))) {
                apply(app, policy.onReelPagerScrolled(SystemClock.elapsedRealtime()))
                return
            }
        }
        scheduleInspection(app)
    }

    /** Bildschirm höchstens alle 250 ms untersuchen (Inhalts-Ereignisse kommen sehr häufig). */
    private fun scheduleInspection(app: TargetApp) {
        if (snapshotScheduled) return
        snapshotScheduled = true
        val wait = (SNAPSHOT_INTERVAL_MS - (SystemClock.elapsedRealtime() - lastSnapshotAt)).coerceAtLeast(0)
        handler.postDelayed({
            snapshotScheduled = false
            lastSnapshotAt = SystemClock.elapsedRealtime()
            inspect(app)
        }, wait)
    }

    private fun inspect(app: TargetApp) {
        val root = try {
            rootInActiveWindow
        } catch (_: RuntimeException) {
            null
        } ?: return
        if (root.packageName?.toString() != app.packageName) return
        val snapshot = snapshotOf(root)
        val screen = ScreenClassifier.classify(app, snapshot)
        if (store.diagnosisArmed) recordDiagnosis(app, snapshot, screen)
        apply(app, policy.onScreen(app, screen, SystemClock.elapsedRealtime()))
    }

    /** Sammelt nur Element-Namen – keine Texte, keine Beschreibungen. */
    private fun snapshotOf(root: AccessibilityNodeInfo): ScreenSnapshot {
        val ids = HashSet<String>()
        val selected = HashSet<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            node.viewIdResourceName?.let {
                val id = stripIdPrefix(it)
                ids += id
                if (node.isSelected) selected += id
            }
            for (i in 0 until node.childCount) {
                val child = try {
                    node.getChild(i)
                } catch (_: RuntimeException) {
                    null
                }
                if (child != null) queue.add(child)
            }
        }
        return ScreenSnapshot(ids, selected)
    }

    private fun apply(app: TargetApp, verdict: Verdict) {
        if (verdict.decision == Decision.ALLOW) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastBlockAt < BLOCK_DEBOUNCE_MS) return // nicht doppelt zurück (sonst fliegt man aus der App)
        lastBlockAt = now

        val done = when (verdict.action) {
            BlockAction.GO_HOME_TAB -> clickById("${app.packageName}:id/${Rules.IG_HOME_TAB}")
            BlockAction.BACK -> false
        }
        if (!done) performGlobalAction(GLOBAL_ACTION_BACK)

        if (now - lastToastAt > 4_000) {
            lastToastAt = now
            Toast.makeText(this, "${app.shortsLabel} sind aus", Toast.LENGTH_SHORT).show()
        }
    }

    private fun clickById(fullId: String): Boolean = try {
        rootInActiveWindow?.findAccessibilityNodeInfosByViewId(fullId)
            ?.firstOrNull { it.isClickable }
            ?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    } catch (_: RuntimeException) {
        false
    }

    /** @return true, wenn die App gerade benutzt werden darf */
    private fun checkLimit(app: TargetApp): Boolean {
        val wall = System.currentTimeMillis()
        val used = store.usedSeconds(app, wall) + if (pendingApp == app) pendingSeconds else 0
        val access = accessFor(app, settings, used, store.grantUntil(app, wall), wall)
        if (access == Access.Allowed) return true
        showHurdle(app)
        return false
    }

    private fun showHurdle(app: TargetApp) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastHurdleAt < 2_000) return
        lastHurdleAt = now
        performGlobalAction(GLOBAL_ACTION_HOME)
        startActivity(
            Intent(this, HurdleActivity::class.java)
                .putExtra(HurdleActivity.EXTRA_APP, app.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    private fun recordDiagnosis(app: TargetApp, s: ScreenSnapshot, screen: Screen) {
        store.diagnosisArmed = false
        store.diagnosisText = buildString {
            appendLine("ScrollNo Diagnose")
            appendLine("App: ${app.label} ${appVersion(this@BlockerService, app.packageName) ?: "?"}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Erkannt als: $screen")
            appendLine("Ausgewählt: ${s.selectedIds.sorted().joinToString()}")
            appendLine("Elemente (${s.viewIds.size}):")
            s.viewIds.sorted().forEach { appendLine(it) }
        }
        handler.post { Toast.makeText(this, "Diagnose erfasst – zurück zu ScrollNo", Toast.LENGTH_LONG).show() }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::store.isInitialized) flushUsage()
        super.onDestroy()
    }

    companion object {
        private const val SNAPSHOT_INTERVAL_MS = 250L
        private const val BLOCK_DEBOUNCE_MS = 900L
        private const val MAX_NODES = 2_500

        fun isEnabled(context: Context): Boolean {
            val me = ComponentName(context, BlockerService::class.java)
            val enabled = AndroidSettings.Secure.getString(
                context.contentResolver,
                AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        fun appVersion(context: Context, pkg: String): String? = try {
            context.packageManager.getPackageInfo(pkg, 0).versionName
        } catch (_: Exception) {
            null
        }
    }
}
