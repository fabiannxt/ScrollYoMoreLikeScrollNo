package io.github.fabiannxt.scrollno.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import io.github.fabiannxt.scrollno.data.Store
import io.github.fabiannxt.scrollno.logic.Access
import io.github.fabiannxt.scrollno.logic.BlockAction
import io.github.fabiannxt.scrollno.logic.BlockGate
import io.github.fabiannxt.scrollno.logic.Box
import io.github.fabiannxt.scrollno.logic.Decision
import io.github.fabiannxt.scrollno.logic.ShortsShelf
import io.github.fabiannxt.scrollno.logic.FollowingFeedStarter
import io.github.fabiannxt.scrollno.logic.StarterStep
import io.github.fabiannxt.scrollno.logic.nthFromLeft
import io.github.fabiannxt.scrollno.logic.GateResult
import io.github.fabiannxt.scrollno.logic.Rules
import io.github.fabiannxt.scrollno.logic.ScreenClassifier
import io.github.fabiannxt.scrollno.logic.ScreenSnapshot
import io.github.fabiannxt.scrollno.logic.Settings
import io.github.fabiannxt.scrollno.logic.ShortVideoPolicy
import io.github.fabiannxt.scrollno.logic.TargetApp
import io.github.fabiannxt.scrollno.logic.Verdict
import io.github.fabiannxt.scrollno.logic.accessFor
import io.github.fabiannxt.scrollno.logic.isFullscreen
import io.github.fabiannxt.scrollno.logic.stripIdPrefix
import io.github.fabiannxt.scrollno.ui.HurdleActivity

/**
 * Der Blocker. Läuft als Bedienungshilfe, damit er sehen kann, welcher Bildschirm
 * in Instagram/YouTube offen ist.
 *
 * Datenschutz:
 *  - Das System meldet nur Ereignisse aus Instagram und YouTube (siehe accessibility_service.xml).
 *  - Ausgewertet werden nur technische Element-Namen und deren Lage, nie Texte.
 *  - Nichts davon wird gespeichert (außer bei bewusst ausgelöster Diagnose: nur Element-Namen).
 *  - Die App hat keine Internet-Berechtigung.
 */
class BlockerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: Store
    private lateinit var power: PowerManager
    private lateinit var windows: WindowManager
    private val policy = ShortVideoPolicy()
    private val gate = BlockGate()
    private val followingStarter = FollowingFeedStarter()

    /** Welche beobachtete App zuletzt vorne war (null = keine) – um „gerade geöffnet“ zu erkennen. */
    private var lastForeground: TargetApp? = null

    private var settings = Settings()
    private var pendingApp: TargetApp? = null
    private var pendingSeconds = 0L
    private var ticks = 0

    private var lastHurdleAt = 0L
    private var lastToastAt = 0L
    private var inspectionScheduled = false
    private var lastInspectionAt = 0L

    /** Sperrflächen (z. B. über dem Reels-Knopf von Instagram) und für welche App sie gelten. */
    private val shields = ArrayList<View>()
    private val shieldRects = ArrayList<Rect>()
    private var shieldApp: TargetApp? = null

    /** Diagnose: mehrere Bildschirme über einige Sekunden sammeln. */
    private var diagnosisStartedAt = 0L
    private val diagnosisShots = LinkedHashMap<Set<String>, String>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = Store.get(this)
        power = getSystemService(Context.POWER_SERVICE) as PowerManager
        windows = getSystemService(Context.WINDOW_SERVICE) as WindowManager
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

            val app = foregroundApp()
            noteForeground(app)
            if (app != shieldApp) removeShields()
            if (app != null) {
                if (pendingApp != app) flushUsage()
                pendingApp = app
                pendingSeconds++
                if (pendingSeconds >= 10) flushUsage()
                checkLimit(app)
            } else {
                flushUsage()
            }
            finishDiagnosisIfDue()
            handler.postDelayed(this, 1_000)
        }
    }

    /** Solange Sperrflächen zu sehen sind, öfter prüfen, ob ihre App noch vorne ist. */
    private val shieldWatch = object : Runnable {
        override fun run() {
            if (shields.isEmpty()) return
            if (foregroundApp() != shieldApp) removeShields() else handler.postDelayed(this, 250)
        }
    }

    /** Merkt sich die vordere App; kommt Instagram gerade nach vorne, „Gefolgt“-Start vorbereiten. */
    private fun noteForeground(app: TargetApp?) {
        if (app == lastForeground) return
        lastForeground = app
        if (app == TargetApp.INSTAGRAM && settings.instagramFollowingFeed) {
            followingStarter.onAppOpened(SystemClock.elapsedRealtime())
        }
    }

    private fun foregroundApp(): TargetApp? =
        if (power.isInteractive) TargetApp.fromPackage(activePackage()) else null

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
        noteForeground(app)
        if (!checkLimit(app)) return

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && app == TargetApp.INSTAGRAM) {
            val id = try {
                event.source?.viewIdResourceName
            } catch (_: RuntimeException) {
                null
            }
            if (ScreenClassifier.isReelPager(id?.let(::stripIdPrefix))) {
                // Ändert nur den Zustand; geblockt wird nach Bestätigung in inspect().
                policy.onReelPagerScrolled(SystemClock.elapsedRealtime())
            }
        }
        // Beim Scrollen müssen Sperrflächen schnell mitwandern.
        // Instagram: Wischen zwischen Startseite/Reels/Nachrichten muss sofort auffallen.
        val fast = event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            (shields.isNotEmpty() || app == TargetApp.INSTAGRAM)
        scheduleInspection(app, if (fast) SHIELD_FOLLOW_MS else INSPECTION_INTERVAL_MS)
    }

    /** Bildschirm höchstens alle 250 ms untersuchen (Inhalts-Ereignisse kommen sehr häufig). */
    private fun scheduleInspection(app: TargetApp, minGap: Long) {
        if (inspectionScheduled) return
        inspectionScheduled = true
        val wait = (minGap - (SystemClock.elapsedRealtime() - lastInspectionAt)).coerceAtLeast(0)
        handler.postDelayed({
            inspectionScheduled = false
            lastInspectionAt = SystemClock.elapsedRealtime()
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

        val blockOn = settings.rulesFor(app).blockShortVideos
        if (blockOn) updateShields(app, root) else removeShields()
        if (store.diagnosisArmed) recordDiagnosis(app, root)

        val snapshot = snapshotOf(root)
        if (app == TargetApp.INSTAGRAM && settings.instagramFollowingFeed) startFollowingFeed(app, snapshot)
        if (!blockOn) return

        val screen = ScreenClassifier.classify(app, snapshot)
        val now = SystemClock.elapsedRealtime()
        val verdict = policy.onScreen(app, screen, now, snapshot.selectedIds)
        val gateResult = if (verdict.decision == Decision.BLOCK && verdict.urgent) {
            gate.onUrgent(now)
        } else {
            gate.onVerdict(verdict.decision == Decision.BLOCK, now)
        }
        when (gateResult) {
            GateResult.NOTHING -> Unit
            GateResult.CHECK_AGAIN -> scheduleInspection(app, CONFIRM_DELAY_MS)
            GateResult.ACT -> act(app, verdict)
        }
    }

    /**
     * Sammelt nur **sichtbare** Element-Namen – keine Texte, keine Beschreibungen.
     * Unsichtbare Bereiche (z. B. von Instagram im Hintergrund behaltene Bildschirme) zählen nicht.
     */
    private fun snapshotOf(root: AccessibilityNodeInfo): ScreenSnapshot {
        val ids = HashSet<String>()
        val selected = HashSet<String>()
        val fullscreen = HashSet<String>()
        val screen = Rect().also { root.getBoundsInScreen(it) }
        val screenArea = screen.width().toLong() * screen.height()
        val r = Rect()
        walkVisible(root) { node ->
            val full = node.viewIdResourceName ?: return@walkVisible
            val id = stripIdPrefix(full)
            ids += id
            if (node.isSelected) selected += id
            node.getBoundsInScreen(r)
            if (isFullscreen(r.width().toLong() * r.height(), screenArea)) fullscreen += id
        }
        return ScreenSnapshot(ids, selected, fullscreen)
    }

    /** Geht durch alle sichtbaren Elemente; unsichtbare Zweige werden übersprungen. */
    private inline fun walkVisible(root: AccessibilityNodeInfo, visit: (AccessibilityNodeInfo) -> Unit) {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val node = queue.removeFirst()
            visited++
            if (!node.isVisibleToUser) continue
            visit(node)
            for (i in 0 until node.childCount) {
                val child = try {
                    node.getChild(i)
                } catch (_: RuntimeException) {
                    null
                }
                if (child != null) queue.add(child)
            }
        }
    }

    /** Instagram: beim Öffnen auf „Gefolgt“ umschalten (Titel tippen → oberster Menü-Eintrag). */
    private fun startFollowingFeed(app: TargetApp, snapshot: ScreenSnapshot) {
        when (followingStarter.onScreen(snapshot.viewIds, SystemClock.elapsedRealtime())) {
            StarterStep.NOTHING -> Unit
            StarterStep.TAP_TITLE -> {
                clickById("${app.packageName}:id/${Rules.IG_FEED_TITLE}")
                scheduleInspection(app, MENU_WAIT_MS)
            }
            StarterStep.TAP_FIRST_MENU_ITEM -> clickTopmost("${app.packageName}:id/${Rules.IG_MENU_ITEM}")
        }
    }

    /** Tippt das oberste sichtbare Element mit diesem Namen an (ohne Text zu lesen). */
    private fun clickTopmost(fullId: String): Boolean = try {
        val r = Rect()
        rootInActiveWindow?.findAccessibilityNodeInfosByViewId(fullId)
            ?.filter { it.isVisibleToUser }
            ?.minByOrNull { n -> n.getBoundsInScreen(r); r.top }
            ?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    } catch (_: RuntimeException) {
        false
    }

    private fun act(app: TargetApp, verdict: Verdict) {
        if (verdict.urgent) showCurtain()
        val done = when (verdict.action) {
            BlockAction.GO_HOME_TAB -> clickById("${app.packageName}:id/${Rules.IG_HOME_TAB}")
            BlockAction.GO_DIRECT_TAB -> clickById("${app.packageName}:id/${Rules.IG_DIRECT_TAB}")
            BlockAction.BACK -> false
        }
        if (!done) performGlobalAction(GLOBAL_ACTION_BACK)
        showToast("${app.shortsLabel} sind aus")
    }

    private fun showToast(text: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastToastAt < 3_000) return
        lastToastAt = now
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    // ------------------------------------------------------------ Vorhang

    private var curtain: View? = null
    private val removeCurtain = Runnable { hideCurtain() }

    /**
     * Dunkler Vorhang über den ganzen Bildschirm für einen Moment, damit man beim Überspringen
     * die Reels nicht sieht. Fängt keine Berührungen ab.
     */
    private fun showCurtain() {
        handler.removeCallbacks(removeCurtain)
        if (curtain == null) {
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.OPAQUE,
            ).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            }
            try {
                val v = View(this).apply { setBackgroundColor(CURTAIN_COLOR) }
                windows.addView(v, params)
                curtain = v
            } catch (_: RuntimeException) {
                curtain = null
            }
        }
        handler.postDelayed(removeCurtain, CURTAIN_MS)
    }

    private fun hideCurtain() {
        val v = curtain ?: return
        curtain = null
        try {
            windows.removeView(v)
        } catch (_: RuntimeException) {
        }
    }

    /** Tippt auf ein Element – oder auf das nächste antippbare Element darüber. */
    private fun clickById(fullId: String): Boolean = try {
        var node = rootInActiveWindow?.findAccessibilityNodeInfosByViewId(fullId)?.firstOrNull { it.isVisibleToUser }
        var depth = 0
        while (node != null && !node.isClickable && depth < 4) {
            node = node.parent
            depth++
        }
        node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    } catch (_: RuntimeException) {
        false
    }

    // ------------------------------------------------------------ Sperrflächen

    /**
     * Legt Flächen über Knöpfe wie den Reels-Knopf, die das Antippen abfangen. So öffnet sich
     * der Bildschirm gar nicht erst. Braucht keine zusätzliche Berechtigung (Bedienungshilfen-Overlay).
     * Welche Elemente abgedeckt werden, steht in [Rules.shieldIds].
     */
    private fun updateShields(app: TargetApp, root: AccessibilityNodeInfo) {
        val ids = Rules.shieldIds[app].orEmpty()
        val rects = ArrayList<Rect>()
        for (id in ids) {
            val nodes = try {
                root.findAccessibilityNodeInfosByViewId("${app.packageName}:id/$id")
            } catch (_: RuntimeException) {
                null
            } ?: continue
            for (n in nodes) {
                if (!n.isVisibleToUser) continue
                val r = Rect().also { n.getBoundsInScreen(it) }
                if (!r.isEmpty && rects.size < MAX_SHIELDS) rects += r
            }
        }
        for ((barId, position) in Rules.shieldByPosition[app].orEmpty()) {
            val bar = try {
                root.findAccessibilityNodeInfosByViewId("${app.packageName}:id/$barId")?.firstOrNull { it.isVisibleToUser }
            } catch (_: RuntimeException) {
                null
            } ?: continue
            val buttons = clickableButtonsIn(bar)
            val bounds = buttons.map { Rect().also { r -> it.getBoundsInScreen(r) } }
            val index = nthFromLeft(bounds.map { it.left }, position) ?: continue
            if (!bounds[index].isEmpty && rects.size < MAX_SHIELDS) rects += bounds[index]
        }
        if (app == TargetApp.YOUTUBE) shortsShelfRects(root).forEach { if (rects.size < MAX_SHIELDS) rects += it }
        if (rects.isEmpty()) {
            removeShields()
            return
        }
        if (shieldApp == app && rects == shieldRects) return
        if (shieldApp != app) removeShields()

        try {
            // vorhandene Flächen weiterverwenden, fehlende hinzufügen, überzählige entfernen
            rects.forEachIndexed { i, r ->
                val params = shieldParams(r)
                if (i < shields.size) {
                    windows.updateViewLayout(shields[i], params)
                } else {
                    val v = View(this).apply {
                        setBackgroundColor(SHIELD_COLOR)
                        contentDescription = "${app.shortsLabel} sind aus"
                        setOnClickListener { showToast("${app.shortsLabel} sind aus") }
                    }
                    windows.addView(v, params)
                    shields += v
                }
            }
            while (shields.size > rects.size) {
                val v = shields.removeAt(shields.lastIndex)
                windows.removeView(v)
            }
            shieldRects.clear()
            shieldRects += rects
            if (shieldApp != app) {
                shieldApp = app
                handler.removeCallbacks(shieldWatch)
                handler.postDelayed(shieldWatch, 250)
            }
        } catch (_: RuntimeException) {
            removeShields()
        }
    }

    /**
     * YouTube: Shorts-Reihen auf der Startseite. Die einzige Stelle, an der ScrollNo Text ansieht –
     * nur der Vergleich „lautet die Überschrift genau ‚Shorts‘?“ (Absprache 16.12.2026).
     * Der Shorts-Knopf unten (gleiches Wort) wird über die Lage in `pivot_bar` ausgeschlossen.
     */
    private fun shortsShelfRects(root: AccessibilityNodeInfo): List<Rect> = try {
        val screen = Rect().also { root.getBoundsInScreen(it) }
        val bar = root.findAccessibilityNodeInfosByViewId("${TargetApp.YOUTUBE.packageName}:id/pivot_bar")
            ?.firstOrNull { it.isVisibleToUser }
            ?.let { n -> Rect().also { n.getBoundsInScreen(it) } }
        root.findAccessibilityNodeInfosByText("Shorts").orEmpty()
            .filter { it.isVisibleToUser && (ShortsShelf.isShortsHeading(it.text) || ShortsShelf.isShortsHeading(it.contentDescription)) }
            .mapNotNull { heading ->
                val h = Rect().also { heading.getBoundsInScreen(it) }
                if (bar != null && Rect.intersects(h, bar)) return@mapNotNull null
                val ancestors = generateSequence(heading.parent) { it.parent }.take(8)
                    .map { a -> Rect().also { a.getBoundsInScreen(it) } }.toList()
                ShortsShelf.shelfArea(h.toBox(), ancestors.map { it.toBox() }, screen.toBox())?.toRect()
            }
            // nur der sichtbare Teil, nicht über die untere Leiste hinaus
            .map { r -> if (bar != null && r.bottom > bar.top) Rect(r.left, r.top, r.right, bar.top) else r }
            .filter { !it.isEmpty }
    } catch (_: RuntimeException) {
        emptyList()
    }

    private fun Rect.toBox() = Box(left, top, right, bottom)
    private fun Box.toRect() = Rect(left, top, right, bottom)

    /**
     * Die Knöpfe einer Leiste: die äußersten antippbaren, sichtbaren Elemente darin – egal wie
     * tief sie verschachtelt sind (bei YouTube liegen sie nicht direkt unter `pivot_bar`).
     */
    private fun clickableButtonsIn(bar: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val result = ArrayList<AccessibilityNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        for (i in 0 until bar.childCount) {
            try {
                bar.getChild(i)
            } catch (_: RuntimeException) {
                null
            }?.let(queue::add)
        }
        var visited = 0
        while (queue.isNotEmpty() && visited < 200) {
            val n = queue.removeFirst()
            visited++
            if (!n.isVisibleToUser) continue
            if (n.isClickable) {
                result += n
                continue
            }
            for (i in 0 until n.childCount) {
                try {
                    n.getChild(i)
                } catch (_: RuntimeException) {
                    null
                }?.let(queue::add)
            }
        }
        return result
    }

    private fun shieldParams(rect: Rect) = WindowManager.LayoutParams(
        rect.width(),
        rect.height(),
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = rect.left
        y = rect.top
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    private fun removeShields() {
        handler.removeCallbacks(shieldWatch)
        shieldApp = null
        shieldRects.clear()
        shields.forEach {
            try {
                windows.removeView(it)
            } catch (_: RuntimeException) {
            }
        }
        shields.clear()
    }

    // ------------------------------------------------------------ Limit und Hürde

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
        removeShields()
        performGlobalAction(GLOBAL_ACTION_HOME)
        startActivity(
            Intent(this, HurdleActivity::class.java)
                .putExtra(HurdleActivity.EXTRA_APP, app.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    // ------------------------------------------------------------ Diagnose

    /**
     * Sammelt über [DIAGNOSIS_WINDOW_MS] alle unterschiedlichen Bildschirme – so kann man
     * durch mehrere Bildschirme wechseln. Nur Element-Namen und Merkmale, keine Texte.
     */
    private fun recordDiagnosis(app: TargetApp, root: AccessibilityNodeInfo) {
        val now = SystemClock.elapsedRealtime()
        if (diagnosisStartedAt == 0L) {
            diagnosisStartedAt = now
            diagnosisShots.clear()
            showToast("Diagnose läuft 15 Sekunden – wechsle jetzt durch die Bildschirme")
        }
        if (diagnosisShots.size >= MAX_DIAGNOSIS_SHOTS) return

        val screen = Rect().also { root.getBoundsInScreen(it) }
        val screenArea = screen.width().toLong() * screen.height()
        val lines = sortedSetOf<String>()
        val r = Rect()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val n = queue.removeFirst()
            visited++
            val shortsHeading = app == TargetApp.YOUTUBE &&
                (ShortsShelf.isShortsHeading(n.text) || ShortsShelf.isShortsHeading(n.contentDescription))
            // Unsichtbares nur, wenn es für die Erkennung zählt – sonst wird die Diagnose zu lang.
            val relevantHidden = n.viewIdResourceName?.let { id -> isRuleElement(stripIdPrefix(id)) } ?: false
            if (!n.isVisibleToUser && !relevantHidden) {
                for (i in 0 until n.childCount) {
                    try {
                        n.getChild(i)
                    } catch (_: RuntimeException) {
                        null
                    }?.let(queue::add)
                }
                continue
            }
            (n.viewIdResourceName ?: if (shortsHeading) "(ohne Namen)" else null)?.let {
                n.getBoundsInScreen(r)
                val flags = buildList {
                    if (shortsHeading) add("Shorts-Überschrift")
                    if (!n.isVisibleToUser) add("unsichtbar")
                    if (n.isVisibleToUser && isFullscreen(r.width().toLong() * r.height(), screenArea)) add("vollbild")
                    if (n.isSelected) add("ausgewählt")
                    if (n.isClickable) add("antippbar")
                }
                lines += stripIdPrefix(it) + if (flags.isEmpty()) "" else "  [${flags.joinToString()}]"
            }
            for (i in 0 until n.childCount) {
                try {
                    n.getChild(i)
                } catch (_: RuntimeException) {
                    null
                }?.let(queue::add)
            }
        }
        if (diagnosisShots.keys.any { it == lines }) return
        val classified = ScreenClassifier.classify(app, snapshotOf(root))
        val seconds = (now - diagnosisStartedAt) / 1000
        diagnosisShots[lines] = buildString {
            appendLine("--- Bildschirm ${diagnosisShots.size + 1} (${app.label}, nach $seconds s) erkannt als: $classified")
            lines.forEach { appendLine(it) }
        }
    }

    private fun isRuleElement(id: String): Boolean {
        val patterns = Rules.igReelViewer + Rules.igReelsPage + Rules.igDmThread + Rules.ytShortsPlayer +
            Rules.igTabBar + Rules.igReelsTab
        return patterns.any { id.contains(it) }
    }

    private fun finishDiagnosisIfDue() {
        if (diagnosisStartedAt == 0L) return
        if (SystemClock.elapsedRealtime() - diagnosisStartedAt < DIAGNOSIS_WINDOW_MS) return
        diagnosisStartedAt = 0L
        store.diagnosisArmed = false
        store.diagnosisText = buildString {
            appendLine("ScrollNo Diagnose")
            TargetApp.entries.forEach { appendLine("${it.label}: ${appVersion(this@BlockerService, it.packageName) ?: "?"}") }
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine()
            diagnosisShots.values.forEach { appendLine(it) }
        }
        diagnosisShots.clear()
        Toast.makeText(this, "Diagnose fertig – zurück zu ScrollNo", Toast.LENGTH_LONG).show()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeShields()
        hideCurtain()
        if (::store.isInitialized) flushUsage()
        super.onDestroy()
    }

    companion object {
        private const val INSPECTION_INTERVAL_MS = 250L
        private const val CONFIRM_DELAY_MS = 200L
        private const val SHIELD_FOLLOW_MS = 80L
        private const val MENU_WAIT_MS = 300L
        private const val CURTAIN_MS = 600L
        private const val CURTAIN_COLOR = 0xFF121212.toInt()
        private const val MAX_SHIELDS = 8
        private const val MAX_NODES = 2_500
        private const val DIAGNOSIS_WINDOW_MS = 15_000L
        private const val MAX_DIAGNOSIS_SHOTS = 8

        /** Leicht abgedunkelt, damit man sieht: dieser Knopf ist aus. */
        private const val SHIELD_COLOR = 0xB3121212.toInt()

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
