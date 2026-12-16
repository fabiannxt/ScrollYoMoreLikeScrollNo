package io.github.fabiannxt.scrollno.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.fabiannxt.scrollno.data.Store

private val Shape = RoundedCornerShape(10.dp)

/** Hintergrund mit Punktraster. */
@Composable
fun DotGrid(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val te = LocalTe.current
    Box(
        modifier
            .fillMaxSize()
            .background(te.bg)
            .drawBehind {
                val step = 16.dp.toPx()
                val r = 1.dp.toPx()
                var y = step / 2
                while (y < size.height) {
                    var x = step / 2
                    while (x < size.width) {
                        drawCircle(te.dot, r, Offset(x, y))
                        x += step
                    }
                    y += step
                }
            },
        content = content,
    )
}

/** Kleines Etikett in Großbuchstaben (Mono). Darf umbrechen. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color? = null) {
    Text(text.uppercase(), modifier = modifier, style = TeType.label, color = color ?: LocalTe.current.muted)
}

/** Kachel wie eine Geräte-Taste. */
@Composable
fun Tile(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val te = LocalTe.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(Shape)
            .background(te.surface)
            .border(BorderStroke(1.dp, if (highlighted) te.signal else te.line), Shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Auf-/zuklappbarer Abschnitt; der Zustand wird dauerhaft gemerkt. */
@Composable
fun Section(
    key: String,
    title: String,
    store: Store,
    defaultExpanded: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val te = LocalTe.current
    var expanded by remember { mutableStateOf(store.isExpanded(key, defaultExpanded)) }
    Tile {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) {
                    expanded = !expanded
                    store.setExpanded(key, expanded)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = TeType.title, color = te.text, modifier = Modifier.weight(1f))
            Text(if (expanded) "–" else "+", style = TeType.title, color = te.muted)
        }
        if (expanded) content()
    }
}

/** Fortschritt als Punktreihe. */
@Composable
fun DotBar(progress: Float, over: Boolean, dots: Int = 24) {
    val te = LocalTe.current
    val filled = (progress.coerceIn(0f, 1f) * dots).toInt()
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        repeat(dots) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            i < filled && over -> te.signal
                            i < filled -> te.text
                            else -> te.line
                        },
                    ),
            )
        }
    }
}

@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    val te = LocalTe.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.55f)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = TeType.bodyStrong, color = te.text)
            if (subtitle != null) Text(subtitle, style = TeType.body, color = te.muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = te.onSignal,
                checkedTrackColor = te.signal,
                uncheckedThumbColor = te.muted,
                uncheckedTrackColor = te.bg,
                uncheckedBorderColor = te.line,
                disabledCheckedTrackColor = te.signal.copy(alpha = 0.5f),
                disabledUncheckedTrackColor = te.bg,
            ),
        )
    }
}

/** Zahl mit − / + Tasten. */
@Composable
fun Stepper(
    label: String,
    value: Int,
    format: (Int) -> String,
    min: Int,
    max: Int,
    step: Int,
    enabled: Boolean,
    onChange: (Int) -> Unit,
) {
    val te = LocalTe.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.55f)) {
        Text(label, style = TeType.bodyStrong, color = te.text, modifier = Modifier.weight(1f))
        KeyButton("−", enabled && value > min) { onChange((value - step).coerceAtLeast(min)) }
        Text(
            format(value),
            style = TeType.number,
            color = te.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(96.dp),
        )
        KeyButton("+", enabled && value < max) { onChange((value + step).coerceAtMost(max)) }
    }
}

@Composable
fun KeyButton(text: String, enabled: Boolean, size: Dp = 40.dp, onClick: () -> Unit) {
    val te = LocalTe.current
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(te.bg)
            .border(1.dp, te.line, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = TeType.title, color = te.text) }
}

/** Großer Knopf. `signal` = Hauptaktion in Signalfarbe. */
@Composable
fun TeButton(text: String, modifier: Modifier = Modifier, signal: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val te = LocalTe.current
    Box(
        modifier
            .fillMaxWidth()
            .clip(Shape)
            .background(if (signal) te.signal else te.bg)
            .border(1.dp, if (signal) te.signal else te.line, Shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TeType.bodyStrong, color = if (signal) te.onSignal else te.text, textAlign = TextAlign.Center)
    }
}

/** Auswahl aus mehreren Kacheln (eine aktiv). */
@Composable
fun <T> ChoiceTiles(options: List<Pair<T, String>>, selected: T, enabled: Boolean, onSelect: (T) -> Unit) {
    val te = LocalTe.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { (value, title) ->
            val active = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(Shape)
                    .background(if (active) te.signal else te.bg)
                    .border(1.dp, if (active) te.signal else te.line, Shape)
                    .clickable(enabled = enabled, role = Role.RadioButton) { onSelect(value) }
                    .alpha(if (enabled || active) 1f else 0.5f)
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(title, style = TeType.bodyStrong, color = if (active) te.onSignal else te.text, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Info-Knopf (i) mit kurzer Erklärung. */
@Composable
fun InfoButton(title: String, text: String) {
    val te = LocalTe.current
    var open by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .border(1.dp, te.line, CircleShape)
            .clickable(role = Role.Button) { open = true },
        contentAlignment = Alignment.Center,
    ) { Text("i", style = TeType.label, color = te.text) }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Verstanden", color = te.signal) } },
            title = { Text(title, style = TeType.title, color = te.text) },
            text = { Text(text, style = TeType.body, color = te.text) },
            containerColor = te.surface,
        )
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val te = LocalTe.current
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = te.signal) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen", color = te.text) } },
        title = { Text(title, style = TeType.title, color = te.text) },
        text = { Text(text, style = TeType.body, color = te.text) },
        containerColor = te.surface,
    )
}

fun formatMinSec(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
