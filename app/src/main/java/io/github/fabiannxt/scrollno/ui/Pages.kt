package io.github.fabiannxt.scrollno.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.fabiannxt.scrollno.data.Store
import io.github.fabiannxt.scrollno.logic.HurdleMode
import io.github.fabiannxt.scrollno.logic.Settings
import io.github.fabiannxt.scrollno.logic.SettingsCodec
import io.github.fabiannxt.scrollno.logic.SetupItem
import io.github.fabiannxt.scrollno.logic.SetupState
import io.github.fabiannxt.scrollno.logic.SetupStep
import io.github.fabiannxt.scrollno.logic.setupItems
import io.github.fabiannxt.scrollno.logic.TargetApp
import io.github.fabiannxt.scrollno.service.BlockerService
import kotlinx.coroutines.delay

/** Gemeinsamer Rahmen: scrollbar, Tastatur verdeckt nichts. */
@Composable
private fun PageColumn(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        content()
        Spacer(Modifier.height(24.dp))
    }
}

/** Zählt jede Sekunde hoch, damit sich Anzeigen aktualisieren. */
@Composable
private fun secondsTicker(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }
    return now
}

fun hurdleName(mode: HurdleMode) = when (mode) {
    HurdleMode.WAIT -> "Warten"
    HurdleMode.SENTENCE -> "Satz abtippen"
    HurdleMode.LOCK -> "Sperre bis morgen"
}

// ------------------------------------------------------------------ Status

@Composable
fun StatusPage(store: Store) {
    val te = LocalTe.current
    val context = LocalContext.current
    val now = secondsTicker()
    val setup = remember(now) { SetupChecks.read(context) }
    val enabled = setup.serviceEnabled
    val settings = remember(now) { store.settings }

    PageColumn {
        SetupTile(setup)

        TargetApp.entries.forEach { app ->
            val rules = settings.rulesFor(app)
            val used = remember(now) { store.usedSeconds(app, now) }
            val grant = remember(now) { store.grantUntil(app, now) }
            Tile {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(app.label, style = TeType.title, color = te.text, modifier = Modifier.weight(1f))
                    Label(if (rules.blockShortVideos) "${app.shortsLabel} aus" else "${app.shortsLabel} an")
                }
                if (rules.limitEnabled) {
                    val limit = rules.dailyLimitMinutes * 60L
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${used / 60}", style = TeType.number, color = te.text)
                        Text(" / ${rules.dailyLimitMinutes} min heute", style = TeType.body, color = te.muted)
                    }
                    DotBar(progress = used.toFloat() / limit, over = used >= limit)
                    if (grant > now) {
                        Label("Freigabe noch ${formatMinSec((grant - now) / 1000)}", color = te.signal)
                    }
                } else {
                    Text("${used / 60} min heute · kein Limit", style = TeType.body, color = te.muted)
                }
            }
        }

        Tile {
            Label("Wenn das Limit erreicht ist")
            Text(hurdleName(settings.hurdle), style = TeType.title, color = te.text)
            Text("Neuer Tag beginnt um ${settings.resetHour}:00 Uhr.", style = TeType.body, color = te.muted)
        }
    }
}

/**
 * Einrichtung: Blocker-Status und alles, was noch fehlt – jeweils mit Knopf an die richtige Stelle.
 * Ist alles erledigt, bleibt nur eine kleine Zeile.
 */
@Composable
private fun SetupTile(setup: SetupState) {
    val te = LocalTe.current
    val context = LocalContext.current
    val items = setupItems(setup)
    val complete = items.all { it.done }
    Tile(highlighted = !complete) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (setup.serviceEnabled) te.signal else te.line))
            Spacer(Modifier.size(10.dp))
            Text(
                if (setup.serviceEnabled) "Blocker ist aktiv" else "Blocker ist aus",
                style = TeType.title,
                color = te.text,
                modifier = Modifier.weight(1f),
            )
            Label(if (complete) "Eingerichtet" else "${items.count { it.done }} von ${items.size} erledigt")
        }
        if (!complete) {
            items.forEach { item -> SetupRow(item) { openFor(context, item.step) } }
        }
    }
}

@Composable
private fun SetupRow(item: SetupItem, onOpen: () -> Unit) {
    val te = LocalTe.current
    val (title, how, button) = when (item.step) {
        SetupStep.ALLOW_RESTRICTED -> Triple(
            "Eingeschränkte Einstellungen zulassen",
            "App-Infos → ⋮ oben rechts → „Eingeschränkte Einstellungen zulassen“. Nötig, damit sich der Blocker einschalten lässt.",
            "App-Infos öffnen",
        )
        SetupStep.ENABLE_SERVICE -> Triple(
            "Blocker einschalten",
            "Bedienungshilfen → Installierte Apps → ScrollNo – Blocker → einschalten.",
            "Bedienungshilfen öffnen",
        )
        SetupStep.BATTERY_UNRESTRICTED -> Triple(
            "Akku nicht einschränken",
            "App-Infos → Akku → „Nicht eingeschränkt“. Sonst kann das Handy den Blocker schlafen legen.",
            "App-Infos öffnen",
        )
        SetupStep.OTHER_VARIANT_ACTIVE -> Triple(
            "Zwei Blocker aktiv",
            "ScrollNo und ScrollNo Test sind beide eingeschaltet und greifen doppelt ein. Schalte einen davon aus.",
            "Bedienungshilfen öffnen",
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (item.done) "✓" else "○", style = TeType.title, color = if (item.done) te.signal else te.muted)
            Spacer(Modifier.size(10.dp))
            Text(title, style = TeType.bodyStrong, color = if (item.done) te.muted else te.text)
        }
        if (!item.done) {
            Text(how, style = TeType.body, color = te.muted)
            TeButton(button, signal = true, onClick = onOpen)
        }
    }
}

private fun openFor(context: Context, step: SetupStep) = when (step) {
    SetupStep.ENABLE_SERVICE, SetupStep.OTHER_VARIANT_ACTIVE -> openAccessibilitySettings(context)
    SetupStep.ALLOW_RESTRICTED, SetupStep.BATTERY_UNRESTRICTED -> openAppInfo(context)
}

fun openAccessibilitySettings(context: Context) {
    context.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun openAppInfo(context: Context) {
    context.startActivity(
        Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

// ------------------------------------------------------------------ Regeln

@Composable
fun RulesPage(store: Store, resumed: Boolean) {
    val te = LocalTe.current
    val context = LocalContext.current
    val now = secondsTicker()
    var settings by remember { mutableStateOf(store.settings) }
    val editable = store.settingsEditable(now)

    fun update(s: Settings) {
        settings = s.sanitized()
        store.settings = settings
    }

    PageColumn {
        UnlockTile(store, settings.lockRules, editable, now, resumed)

        TargetApp.entries.forEach { app ->
            val r = settings.rulesFor(app)
            Section("rules_${app.name}", app.label, store) {
                ToggleRow(
                    "${app.shortsLabel} blockieren",
                    r.blockShortVideos,
                    editable,
                    { update(settings.withRules(app, r.copy(blockShortVideos = it))) },
                    subtitle = if (app == TargetApp.INSTAGRAM) {
                        "Reels, die dir jemand im Chat schickt, gehen trotzdem."
                    } else {
                        "Shorts, die du im Bereich „Du“ öffnest (z. B. aus Playlists), gehen trotzdem."
                    },
                )
                if (app == TargetApp.INSTAGRAM) {
                    Text("Startseite beim Öffnen", style = TeType.bodyStrong, color = te.text)
                    ChoiceTiles(
                        listOf(false to "Für dich", true to "Gefolgt"),
                        settings.instagramFollowingFeed,
                        editable,
                    ) { update(settings.copy(instagramFollowingFeed = it)) }
                    Text(
                        "Du fängst nur auf dieser Seite an – die andere bleibt ganz normal erreichbar.",
                        style = TeType.body,
                        color = te.muted,
                    )
                    ToggleRow(
                        "Pausen",
                        settings.instagramPause,
                        editable,
                        { update(settings.copy(instagramPause = it)) },
                        subtitle = "Alle ${settings.pauseEveryMinutes} min hält Instagram für ${settings.pauseSeconds} s an " +
                            "und fragt dich: „${settings.pauseText}“",
                    )
                    if (settings.instagramPause) {
                        Stepper(
                            "Alle", settings.pauseEveryMinutes, { "$it min" },
                            Settings.PAUSE_EVERY_MIN, Settings.PAUSE_EVERY_MAX, 1, editable,
                        ) { update(settings.copy(pauseEveryMinutes = it)) }
                        Stepper(
                            "Dauer", settings.pauseSeconds, { "$it s" },
                            Settings.PAUSE_SECONDS_MIN, Settings.PAUSE_SECONDS_MAX, 5, editable,
                        ) { update(settings.copy(pauseSeconds = it)) }
                        Label("Text der Pause")
                        TeTextField(settings.pauseText, editable, minLines = 2) {
                            // nicht sofort kürzen, sonst ließen sich keine Leerzeichen tippen
                            settings = settings.copy(pauseText = it)
                            store.settings = settings
                        }
                    }
                }
                ToggleRow("Tageslimit", r.limitEnabled, editable, { update(settings.withRules(app, r.copy(limitEnabled = it))) })
                if (r.limitEnabled) {
                    Stepper(
                        "Minuten pro Tag", r.dailyLimitMinutes, { "$it" },
                        Settings.LIMIT_MIN, Settings.LIMIT_MAX, 5, editable,
                    ) { update(settings.withRules(app, r.copy(dailyLimitMinutes = it))) }
                }
            }
        }

        Section("rules_hurdle", "Wenn das Limit erreicht ist", store) {
            ChoiceTiles(
                listOf(HurdleMode.WAIT to "Warten", HurdleMode.SENTENCE to "Satz", HurdleMode.LOCK to "Sperre"),
                settings.hurdle,
                editable,
            ) { update(settings.copy(hurdle = it)) }
            Text(
                when (settings.hurdle) {
                    HurdleMode.WAIT -> "Du musst eine Weile warten (ohne die Seite zu verlassen), dann darfst du kurz wieder rein."
                    HurdleMode.SENTENCE -> "Du musst einen Satz fehlerfrei abtippen (Einfügen geht nicht), dann darfst du kurz wieder rein."
                    HurdleMode.LOCK -> "Die App bleibt bis zum nächsten Tag gesperrt. Keine Ausnahme."
                },
                style = TeType.body,
                color = te.muted,
            )
            if (settings.hurdle == HurdleMode.WAIT) {
                Stepper(
                    "Wartezeit", settings.waitSeconds, { formatMinSec(it.toLong()) },
                    Settings.WAIT_MIN, Settings.WAIT_MAX, 30, editable,
                ) { update(settings.copy(waitSeconds = it)) }
            }
            if (settings.hurdle == HurdleMode.SENTENCE) {
                Label("Satz")
                TeTextField(settings.sentence, editable, minLines = 3) {
                    // Nicht sofort kürzen, sonst ließen sich keine Leerzeichen tippen.
                    settings = settings.copy(sentence = it)
                    store.settings = settings
                }
            }
            if (settings.hurdle != HurdleMode.LOCK) {
                Stepper(
                    "Danach frei für", settings.grantMinutes, { "$it min" },
                    Settings.GRANT_MIN, Settings.GRANT_MAX, 1, editable,
                ) { update(settings.copy(grantMinutes = it)) }
            }
        }

        Section("rules_reset", "Tageswechsel", store, defaultExpanded = false) {
            Stepper("Neuer Tag ab", settings.resetHour, { "$it:00" }, 0, 23, 1, editable) {
                update(settings.copy(resetHour = it))
            }
            Text("Spätes Scrollen nach Mitternacht zählt so noch zum Vortag.", style = TeType.body, color = te.muted)
        }

        Section("rules_lock", "Regeln sperren", store, defaultExpanded = false) {
            ToggleRow(
                "Ändern nur nach Wartezeit",
                settings.lockRules,
                // Einschalten geht immer (strenger), Ausschalten nur, wenn die Regeln gerade offen sind.
                enabled = editable || !settings.lockRules,
                onChange = { update(settings.copy(lockRules = it)) },
                subtitle = "Zum Ändern musst du ${formatMinSec(Store.UNLOCK_WAIT_SECONDS.toLong())} Minuten warten. " +
                    "Schützt davor, Limits spontan zu lockern.",
            )
        }

        BackupSection(store, editable) { settings = it }
    }
}

@Composable
private fun UnlockTile(store: Store, lockRules: Boolean, editable: Boolean, now: Long, resumed: Boolean) {
    val te = LocalTe.current
    var counting by remember { mutableStateOf(false) }
    var remaining by remember { mutableIntStateOf(Store.UNLOCK_WAIT_SECONDS) }

    // Wartezeit läuft nur, solange die Seite sichtbar ist – wer weggeht, fängt von vorn an.
    LaunchedEffect(counting, resumed) {
        if (!counting) return@LaunchedEffect
        if (!resumed) {
            remaining = Store.UNLOCK_WAIT_SECONDS
            return@LaunchedEffect
        }
        while (remaining > 0) {
            delay(1_000)
            remaining--
        }
        store.settingsUnlockedUntil = System.currentTimeMillis() + Store.UNLOCK_WINDOW_MS
        counting = false
    }

    Tile(highlighted = !editable) {
        if (editable) {
            val until = store.settingsUnlockedUntil
            Label(if (lockRules) "Regeln offen" else "Regeln nicht gesperrt", color = te.signal)
            Text(
                when {
                    !lockRules -> "Sperre ist aus – du kannst alles jederzeit ändern."
                    until > now -> "Noch ${formatMinSec((until - now) / 1000)} änderbar."
                    else -> "Einrichtung: alles frei änderbar."
                },
                style = TeType.body,
                color = te.text,
            )
        } else if (counting) {
            Label("Entsperren")
            Text(formatMinSec(remaining.toLong()), style = TeType.display, color = te.text)
            Text("Bleib auf dieser Seite. Wenn du weggehst, beginnt die Wartezeit von vorn.", style = TeType.body, color = te.muted)
            TeButton("Abbrechen") {
                counting = false
                remaining = Store.UNLOCK_WAIT_SECONDS
            }
        } else {
            Label("Regeln gesperrt")
            Text("Damit du deine Limits nicht spontan lockerst.", style = TeType.body, color = te.text)
            TeButton("Entsperren (${formatMinSec(Store.UNLOCK_WAIT_SECONDS.toLong())} warten)", signal = true) {
                remaining = Store.UNLOCK_WAIT_SECONDS
                counting = true
            }
        }
    }
}

@Composable
private fun BackupSection(store: Store, editable: Boolean, onLoaded: (Settings) -> Unit) {
    val te = LocalTe.current
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Settings?>(null) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(SettingsCodec.encode(store.settings).toByteArray()) }
        }.isSuccess
        toast(context, if (ok) "Sicherung gespeichert" else "Speichern hat nicht geklappt. Versuch einen anderen Ort.")
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull()
        val s = text?.let { SettingsCodec.decode(it) }
        if (s == null) toast(context, "Das ist keine ScrollNo-Sicherung.") else pending = s
    }

    Section("rules_backup", "Sicherung", store, defaultExpanded = false) {
        Text(
            "Deine Regeln als Datei – z. B. für ein neues Handy. Die Nutzungszeiten werden nicht gesichert.",
            style = TeType.body,
            color = te.muted,
        )
        TeButton("Als Datei speichern") { save.launch("scrollno-regeln.txt") }
        TeButton("Aus Datei laden", enabled = editable) { load.launch(arrayOf("text/*", "application/octet-stream")) }
    }

    pending?.let { s ->
        ConfirmDialog(
            title = "Sicherung laden?",
            text = "Deine aktuellen Regeln werden durch die aus der Datei ersetzt.",
            confirm = "Ersetzen",
            onConfirm = {
                store.settings = s
                onLoaded(store.settings)
                pending = null
                toast(context, "Regeln geladen")
            },
            onDismiss = { pending = null },
        )
    }
}

@Composable
fun TeTextField(
    value: String,
    enabled: Boolean,
    minLines: Int = 1,
    autoCorrect: Boolean = true,
    onChange: (String) -> Unit,
) {
    val te = LocalTe.current
    BasicTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        minLines = minLines,
        textStyle = TeType.body.copy(color = te.text),
        cursorBrush = SolidColor(te.signal),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = autoCorrect),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(te.bg)
            .border(1.dp, te.line, RoundedCornerShape(8.dp))
            .padding(12.dp),
    )
}

// ------------------------------------------------------------------ Diagnose

@Composable
fun DiagnosePage(store: Store) {
    val te = LocalTe.current
    val context = LocalContext.current
    val now = secondsTicker()
    val armed = remember(now) { store.diagnosisArmed }
    val text = remember(now) { store.diagnosisText }
    var confirmDelete by remember { mutableStateOf(false) }

    PageColumn {
        Tile {
            Label("Gerät")
            Text(
                buildString {
                    appendLine("Blocker aktiv: ${if (BlockerService.isEnabled(context)) "ja" else "nein"}")
                    appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    TargetApp.entries.forEach {
                        appendLine("${it.label}: ${BlockerService.appVersion(context, it.packageName) ?: "nicht installiert"}")
                    }
                }.trim(),
                style = TeType.mono,
                color = te.text,
            )
        }

        Tile(highlighted = armed) {
            Label("Bildschirm erfassen")
            if (armed) {
                Text(
                    "Bereit. Öffne jetzt Instagram oder YouTube. Ab dann hast du 15 Sekunden: Wechsle durch die " +
                        "Bildschirme, die nicht richtig erkannt werden. Danach kommst du hierher zurück.",
                    style = TeType.body,
                    color = te.text,
                )
                TeButton("Abbrechen") { store.diagnosisArmed = false }
            } else {
                Text(
                    "Erfasst 15 Sekunden lang die technischen Namen der Elemente auf den Instagram- oder " +
                        "YouTube-Bildschirmen, die du öffnest – keine Texte, keine Namen.",
                    style = TeType.body,
                    color = te.text,
                )
                TeButton("Bildschirme erfassen", signal = true, enabled = BlockerService.isEnabled(context)) {
                    store.diagnosisText = null // altes Ergebnis weg, damit nichts verwechselt wird
                    store.diagnosisArmed = true
                    toast(context, "Öffne jetzt Instagram oder YouTube")
                }
            }
        }

        if (text != null) {
            Tile {
                Label("Ergebnis")
                SelectionContainer { Text(text, style = TeType.mono, color = te.text) }
                TeButton("Teilen", signal = true) {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, "Diagnose teilen"))
                }
                TeButton("Löschen") { confirmDelete = true }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Diagnose löschen?",
            text = "Das erfasste Ergebnis wird von diesem Handy entfernt.",
            confirm = "Löschen",
            onConfirm = {
                store.diagnosisText = null
                confirmDelete = false
                toast(context, "Diagnose gelöscht")
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
