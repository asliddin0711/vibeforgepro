package uz.devprof.vibeforgepro.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioBgDark = Color(0xFF0A0D14)
val StudioCardDark = Color(0xFF131824)
val StudioCardBorder = Color(0xFF232B3E)
val NeonCyan = Color(0xFF00F0FF)
val NeonPurple = Color(0xFF9D4EDD)
val NeonGreen = Color(0xFF00E676)
val NeonAmber = Color(0xFFFFB300)
val TextPrimary = Color(0xFFF2F5FA)
val TextSecondary = Color(0xFF8E9BB0)

private val StudioColorScheme = darkColorScheme(
    primary = NeonCyan,
    secondary = NeonPurple,
    tertiary = NeonGreen,
    background = StudioBgDark,
    surface = StudioCardDark,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

@Composable
fun VibeForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioColorScheme,
        content = content
    )
}
