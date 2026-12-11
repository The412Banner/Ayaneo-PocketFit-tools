package com.the412banner.pocketfit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Same visual system as O3P Tools; only the accent is the Pocket FIT green. */
@Immutable
data class Extra(
    val ok: Color, val okC: Color, val warn: Color, val warnC: Color, val err: Color, val errC: Color,
    val console: Color, val consoleOn: Color, val consoleHead: Color, val consoleDim: Color,
    val cOk: Color, val cErr: Color, val cWarn: Color, val cCmd: Color, val cHead: Color,
    val surf1: Color, val surf2: Color, val surf3: Color, val outlineV: Color,
)

private val DarkExtra = Extra(
    ok = Color(0xFF6FDC8C), okC = Color(0xFF123A22), warn = Color(0xFFFFCC66), warnC = Color(0xFF3D2E0A),
    err = Color(0xFFFF8A80), errC = Color(0xFF4A1512),
    console = Color(0xFF07090B), consoleOn = Color(0xFFCFD6DD), consoleHead = Color(0xFF0F1418), consoleDim = Color(0xFF6C7883),
    cOk = Color(0xFF7FE3A0), cErr = Color(0xFFFF8F86), cWarn = Color(0xFFFFD27A), cCmd = Color(0xFF7FD6FF), cHead = Color(0xFFE6EDF3),
    surf1 = Color(0xFF171B20), surf2 = Color(0xFF1C2127), surf3 = Color(0xFF232931), outlineV = Color(0xFF2A3139),
)
private val LightExtra = Extra(
    ok = Color(0xFF1E7D3C), okC = Color(0xFFD3F2DC), warn = Color(0xFF8A5A00), warnC = Color(0xFFFBE9C4),
    err = Color(0xFFB3261E), errC = Color(0xFFF9DEDC),
    console = Color(0xFF0D1114), consoleOn = Color(0xFFD6DDE3), consoleHead = Color(0xFF141A1F), consoleDim = Color(0xFF75818C),
    cOk = Color(0xFF7FE3A0), cErr = Color(0xFFFF8F86), cWarn = Color(0xFFFFD27A), cCmd = Color(0xFF7FD6FF), cHead = Color(0xFFE6EDF3),
    surf1 = Color(0xFFF1F4F6), surf2 = Color(0xFFEAEEF1), surf3 = Color(0xFFE2E7EB), outlineV = Color(0xFFDDE3E8),
)

val LocalExtra = staticCompositionLocalOf { DarkExtra }

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF4FD88A), onPrimary = Color(0xFF00391B),
    primaryContainer = Color(0xFF0F4A2A), onPrimaryContainer = Color(0xFFA6F2C3),
    secondary = Color(0xFFB3C8FF), onSecondary = Color(0xFF0E1E45),
    secondaryContainer = Color(0xFF26334F), onSecondaryContainer = Color(0xFFDCE4FF),
    background = Color(0xFF0B0D10), onBackground = Color(0xFFE3E6EA),
    surface = Color(0xFF111418), onSurface = Color(0xFFE3E6EA),
    surfaceVariant = Color(0xFF1C2127), onSurfaceVariant = Color(0xFFA9B2BC),
    surfaceContainer = Color(0xFF171B20), surfaceContainerHigh = Color(0xFF1C2127), surfaceContainerHighest = Color(0xFF232931),
    surfaceContainerLow = Color(0xFF13161A), surfaceContainerLowest = Color(0xFF0B0D10),
    outline = Color(0xFF3A434E), outlineVariant = Color(0xFF2A3139),
    error = Color(0xFFFF8A80), onError = Color(0xFF3B0907), errorContainer = Color(0xFF4A1512), onErrorContainer = Color(0xFFFFDAD6),
)
private val LightScheme = lightColorScheme(
    primary = Color(0xFF1B7A45), onPrimary = Color.White,
    primaryContainer = Color(0xFFB9F0CE), onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF3A5BA9), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBE4FF), onSecondaryContainer = Color(0xFF0E1E45),
    background = Color(0xFFF4F6F8), onBackground = Color(0xFF171C20),
    surface = Color(0xFFFBFCFD), onSurface = Color(0xFF171C20),
    surfaceVariant = Color(0xFFEAEEF1), onSurfaceVariant = Color(0xFF4A545D),
    surfaceContainer = Color(0xFFF1F4F6), surfaceContainerHigh = Color(0xFFEAEEF1), surfaceContainerHighest = Color(0xFFE2E7EB),
    surfaceContainerLow = Color(0xFFF6F8FA), surfaceContainerLowest = Color.White,
    outline = Color(0xFFC0C8CF), outlineVariant = Color(0xFFDDE3E8),
    error = Color(0xFFB3261E), onError = Color.White, errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
)

val Mono = FontFamily.Monospace

private val AppType = Typography().let { t ->
    t.copy(
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Medium),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
    )
}

/** The app has always been dark; the light scheme is kept from O3P Tools but not switched on. */
@Composable
fun FitTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtra provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = AppType, content = content)
    }
}
