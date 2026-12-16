@file:OptIn(ExperimentalTextApi::class)

package io.github.fabiannxt.scrollno.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.fabiannxt.scrollno.R

/** TE-Stil: Punktraster, ruhige Flächen, eine Signalfarbe. Keine weißen Flächen. */
data class TeColors(
    val bg: Color,
    val surface: Color,
    val line: Color,
    val dot: Color,
    val text: Color,
    val muted: Color,
    val signal: Color,
    val onSignal: Color,
)

val DarkTe = TeColors(
    bg = Color(0xFF121212),
    surface = Color(0xFF1C1C1B),
    line = Color(0xFF2E2D2B),
    dot = Color(0xFF262524),
    text = Color(0xFFECE8E1),
    muted = Color(0xFF8F8A82),
    signal = Color(0xFFFF5A1F),
    onSignal = Color(0xFF121212),
)

val LightTe = TeColors(
    bg = Color(0xFFE4E0D8),
    surface = Color(0xFFECE8E0),
    line = Color(0xFFCBC5BA),
    dot = Color(0xFFD2CDC3),
    text = Color(0xFF1B1A19),
    muted = Color(0xFF6A665F),
    signal = Color(0xFFE84A12),
    onSignal = Color(0xFF1B1A19),
)

val LocalTe = staticCompositionLocalOf { DarkTe }

object Fonts {
    val doto = FontFamily(
        Font(R.font.doto, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900))),
    )
    val grotesk = FontFamily(
        Font(R.font.space_grotesk, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
        Font(R.font.space_grotesk, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.space_grotesk, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    )
    val mono = FontFamily(
        Font(R.font.space_mono, FontWeight.Normal),
        Font(R.font.space_mono_bold, FontWeight.Bold),
    )
}

object TeType {
    val display = TextStyle(fontFamily = Fonts.doto, fontWeight = FontWeight.Black, fontSize = 34.sp, lineHeight = 38.sp)
    val number = TextStyle(fontFamily = Fonts.doto, fontWeight = FontWeight.Black, fontSize = 26.sp, lineHeight = 30.sp)
    val title = TextStyle(fontFamily = Fonts.grotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp)
    val body = TextStyle(fontFamily = Fonts.grotesk, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp)
    val bodyStrong = body.copy(fontWeight = FontWeight.Medium)
    val label = TextStyle(fontFamily = Fonts.mono, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 1.sp)
    val mono = TextStyle(fontFamily = Fonts.mono, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
fun ScrollNoTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val te = if (dark) DarkTe else LightTe
    val scheme = if (dark) {
        darkColorScheme(
            primary = te.signal, onPrimary = te.onSignal, background = te.bg, surface = te.surface,
            onBackground = te.text, onSurface = te.text, surfaceVariant = te.line, onSurfaceVariant = te.muted,
            surfaceContainerHigh = te.surface, outline = te.line,
        )
    } else {
        lightColorScheme(
            primary = te.signal, onPrimary = te.onSignal, background = te.bg, surface = te.surface,
            onBackground = te.text, onSurface = te.text, surfaceVariant = te.line, onSurfaceVariant = te.muted,
            surfaceContainerHigh = te.surface, outline = te.line,
        )
    }
    CompositionLocalProvider(LocalTe provides te) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
