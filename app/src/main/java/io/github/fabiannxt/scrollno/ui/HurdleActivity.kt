package io.github.fabiannxt.scrollno.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.fabiannxt.scrollno.data.Store
import io.github.fabiannxt.scrollno.logic.Access
import io.github.fabiannxt.scrollno.logic.HurdleMode
import io.github.fabiannxt.scrollno.logic.TargetApp
import io.github.fabiannxt.scrollno.logic.accessFor
import io.github.fabiannxt.scrollno.logic.looksPasted
import io.github.fabiannxt.scrollno.logic.nextResetAt
import io.github.fabiannxt.scrollno.logic.sentenceMatches
import kotlinx.coroutines.delay
import java.time.ZoneId

/**
 * Erscheint, wenn das Tageslimit erreicht ist. Je nach Einstellung:
 * warten, Satz abtippen oder gesperrt bis zum nächsten Tag.
 */
class HurdleActivity : ComponentActivity() {

    private val resumed = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Zurück führt zum Startbildschirm, nicht zurück in die gesperrte App.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        render()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render()
    }

    private fun render() {
        val app = TargetApp.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_APP) }
        if (app == null) {
            finish()
            return
        }
        val store = Store.get(this)
        setContent {
            ScrollNoTheme {
                HurdleScreen(app, store, resumed.value, onGranted = { openApp(app) }, onGiveUp = ::goHome)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumed.value = true
    }

    override fun onPause() {
        resumed.value = false
        super.onPause()
    }

    private fun openApp(app: TargetApp) {
        packageManager.getLaunchIntentForPackage(app.packageName)?.let {
            startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        const val EXTRA_APP = "app"
    }
}

@Composable
private fun HurdleScreen(
    app: TargetApp,
    store: Store,
    resumed: Boolean,
    onGranted: () -> Unit,
    onGiveUp: () -> Unit,
) {
    val te = LocalTe.current
    val settings = remember { store.settings }
    val now = System.currentTimeMillis()
    val access = remember {
        accessFor(app, settings, store.usedSeconds(app, now), store.grantUntil(app, now), now)
    }

    LaunchedEffect(access) { if (access == Access.Allowed) onGranted() }

    fun grant() {
        store.grant(app, System.currentTimeMillis() + settings.grantMinutes * 60_000L)
        onGranted()
    }

    DotGrid {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Label("Tageslimit erreicht", color = te.signal)
            Text(app.label.uppercase(), style = TeType.display, color = te.text)
            Text(
                "Du hast heute ${settings.rulesFor(app).dailyLimitMinutes} Minuten in ${app.label} verbracht.",
                style = TeType.body,
                color = te.text,
            )

            when (access) {
                Access.LockedForToday -> LockedContent(settings.resetHour)
                is Access.NeedsHurdle -> when (access.mode) {
                    HurdleMode.WAIT -> WaitContent(settings.waitSeconds, settings.grantMinutes, resumed, ::grant)
                    HurdleMode.SENTENCE -> SentenceContent(settings.sentence, settings.grantMinutes, ::grant)
                    HurdleMode.LOCK -> LockedContent(settings.resetHour)
                }
                Access.Allowed -> Unit
            }

            TeButton("Lieber nicht – zum Startbildschirm", signal = access == Access.LockedForToday, onClick = onGiveUp)
        }
    }
}

@Composable
private fun LockedContent(resetHour: Int) {
    val te = LocalTe.current
    val reset = remember { nextResetAt(System.currentTimeMillis(), ZoneId.systemDefault(), resetHour) }
    val hours = ((reset - System.currentTimeMillis()) / 3_600_000L).coerceAtLeast(0)
    Tile {
        Label("Gesperrt")
        Text("Für heute ist Schluss.", style = TeType.title, color = te.text)
        Text(
            "Wieder frei ab $resetHour:00 Uhr" + if (hours >= 1) " (in etwa $hours Std.)." else ".",
            style = TeType.body,
            color = te.muted,
        )
    }
}

@Composable
private fun WaitContent(waitSeconds: Int, grantMinutes: Int, resumed: Boolean, onDone: () -> Unit) {
    val te = LocalTe.current
    var remaining by remember { mutableIntStateOf(waitSeconds) }

    // Läuft nur, solange dieser Bildschirm sichtbar ist. Wer weggeht, fängt von vorn an.
    LaunchedEffect(resumed) {
        if (!resumed) {
            remaining = waitSeconds
            return@LaunchedEffect
        }
        while (remaining > 0) {
            delay(1_000)
            remaining--
        }
    }

    Tile {
        Label("Warten")
        Text(formatMinSec(remaining.toLong()), style = TeType.display, color = te.text)
        DotBar(progress = 1f - remaining.toFloat() / waitSeconds, over = false)
        Text(
            "Bleib auf diesem Bildschirm. Wenn du weggehst, beginnt die Wartezeit von vorn. " +
                "Danach hast du $grantMinutes Minuten.",
            style = TeType.body,
            color = te.muted,
        )
        TeButton("Weiter ($grantMinutes min)", signal = true, enabled = remaining == 0, onClick = onDone)
    }
}

@Composable
private fun SentenceContent(sentence: String, grantMinutes: Int, onDone: () -> Unit) {
    val te = LocalTe.current
    var typed by remember { mutableStateOf("") }
    var pastedHint by remember { mutableStateOf(false) }
    val ok = sentenceMatches(sentence, typed)

    Tile {
        Label("Tippe diesen Satz ab")
        Text(sentence, style = TeType.bodyStrong, color = te.text)
        TeTextField(typed, enabled = true, minLines = 3, autoCorrect = false) { new ->
            if (looksPasted(typed, new)) {
                pastedHint = true
            } else {
                pastedHint = false
                typed = new
            }
        }
        if (pastedHint) Label("Bitte selbst tippen – Einfügen zählt nicht.", color = te.signal)
        Text("Groß- und Kleinschreibung zählen. Danach hast du $grantMinutes Minuten.", style = TeType.body, color = te.muted)
        TeButton("Weiter ($grantMinutes min)", signal = true, enabled = ok, onClick = onDone)
    }
}
