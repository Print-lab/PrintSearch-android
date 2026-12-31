package org.printlab.printsearch.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import org.printlab.printsearch.data.Accent

/** The palette of the desktop interface (web/index.html, :root variables), light and dark. */
@Immutable
data class PSColors(
    val bg: Color, val card: Color, val text: Color, val muted: Color, val line: Color,
    val accent: Color, val onAccent: Color, val ok: Color, val bad: Color,
)

private val Light = PSColors(
    bg = Color(0xFFF6F7F9), card = Color(0xFFFFFFFF), text = Color(0xFF1B1F24), muted = Color(0xFF6A7480),
    line = Color(0xFFE2E6EA), accent = Color(0xFF2F6FED), onAccent = Color.White, ok = Color(0xFF1F9D55), bad = Color(0xFFD64545),
)
private val Dark = PSColors(
    bg = Color(0xFF14171A), card = Color(0xFF1D2125), text = Color(0xFFE8EBEE), muted = Color(0xFF9099A3),
    line = Color(0xFF2B3138), accent = Color(0xFF6B9BFF), onAccent = Color.White, ok = Color(0xFF1F9D55), bad = Color(0xFFD64545),
)

private val LocalPS = staticCompositionLocalOf { Light }

object PS {
    val colors: PSColors @Composable get() = LocalPS.current
}

/** The theme setting ("system", "light", "dark") as an AppCompat night mode: the whole window follows it. */
internal fun nightModeFor(theme: String): Int = when (theme) {
    "light" -> AppCompatDelegate.MODE_NIGHT_NO
    "dark" -> AppCompatDelegate.MODE_NIGHT_YES
    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
}

/** [accent]: main colour chosen in the settings ("#rrggbb"), "" = the default blue. */
@Composable
fun PrintSearchTheme(accent: String = "", content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val c = remember(accent, dark) {
        val (rgb, on) = Accent.resolve(accent, dark)
        (if (dark) Dark else Light).copy(accent = Color(0xFF000000.toInt() or rgb), onAccent = Color(0xFF000000.toInt() or on))
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = c.bg, onBackground = c.text,
            surface = c.card, onSurface = c.text, surfaceVariant = c.line, onSurfaceVariant = c.muted,
            outline = c.line, outlineVariant = c.line, error = c.bad, surfaceContainer = c.card,
            surfaceContainerHigh = c.card, surfaceContainerHighest = c.card,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = c.bg, onBackground = c.text,
            surface = c.card, onSurface = c.text, surfaceVariant = c.line, onSurfaceVariant = c.muted,
            outline = c.line, outlineVariant = c.line, error = c.bad, surfaceContainer = c.card,
            surfaceContainerHigh = c.card, surfaceContainerHighest = c.card,
        )
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPS provides c) {
            Surface(color = c.bg, contentColor = c.text, content = content)
        }
    }
}
