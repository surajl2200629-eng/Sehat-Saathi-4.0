package com.sehatsaathi.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SaathiGreen = Color(0xFF18E05A)
val SaathiEmerald = Color(0xFF10B951)
val SaathiObsidian = Color(0xFF080D0A)
val SaathiSurfaceDark = Color(0xFF111A14)
val SaathiLightCanvas = Color(0xFFF4F7F4)
val SaathiLightInk = Color(0xFF0D1610)

private val DarkPalette = darkColorScheme(
    primary = SaathiGreen,
    onPrimary = SaathiObsidian,
    background = SaathiObsidian,
    onBackground = Color(0xFFF1F6F2),
    surface = SaathiSurfaceDark,
    onSurface = Color(0xFFF1F6F2),
    surfaceVariant = Color(0xFF16221A),
    outline = Color(0xFF213427)
)

private val LightPalette = lightColorScheme(
    primary = SaathiEmerald,
    onPrimary = Color.White,
    background = SaathiLightCanvas,
    onBackground = SaathiLightInk,
    surface = Color.White,
    onSurface = SaathiLightInk,
    surfaceVariant = Color(0xFFEAF0EB),
    outline = Color(0xFFDAE4DB)
)

@Composable
fun SehatSaathiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkPalette else LightPalette,
        content = content
    )
}
