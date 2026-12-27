package com.ruqah.chess.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.ruqah.chess.R

data class RuqahColors(
    val background: Color, val surface1: Color, val surface2: Color, val surface3: Color,
    val primary: Color, val onPrimary: Color, val secondary: Color, val onSecondary: Color,
    val accent: Color, val textPrimary: Color, val textSecondary: Color, val textMuted: Color,
    val border: Color, val boardLight: Color, val boardDark: Color, val isDark: Boolean
)

fun ruqahColors(mode: String): RuqahColors = when (mode) {
    "SHAH_CERAMIC" -> RuqahColors(Color(0xFF0D1021), Color(0xFF171B33), Color(0xFF23284A), Color(0xFF2F3561),
        Color(0xFF4F46E5), Color(0xFFF9F7F2), Color(0xFFE06D53), Color.White, Color(0xFFE5B96B),
        Color(0xFFF9F7F2), Color(0xFFC5C9E2), Color(0xFF8990B3), Color(0xFF2E355C), Color(0xFFF2EDE4), Color(0xFF52608C), true)
    "WARM_IVORY" -> RuqahColors(Color(0xFFF7F2E8), Color.White, Color(0xFFEFE7D8), Color(0xFFE5DAC6),
        Color(0xFF146C54), Color.White, Color(0xFFB8863B), Color.White, Color(0xFFB8863B),
        Color(0xFF1E1916), Color(0xFF5A5047), Color(0xFF857A6E), Color(0xFFDDD2C0), Color(0xFFF5E9D6), Color(0xFF9A6B4C), false)
    "AMOLED_PURE" -> RuqahColors(Color.Black, Color(0xFF0E1117), Color(0xFF181D26), Color(0xFF222936),
        Color(0xFF10B981), Color(0xFF031A12), Color(0xFFF59E0B), Color(0xFF1A1200), Color(0xFF3B82F6),
        Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF1F2937), Color(0xFFCBD5E1), Color(0xFF334155), true)
    else -> RuqahColors(Color(0xFF14110F), Color(0xFF1E1916), Color(0xFF2A231E), Color(0xFF362D27),
        Color(0xFF146C54), Color(0xFFF7F2E8), Color(0xFFD4A359), Color(0xFF1A140C), Color(0xFFD4A359),
        Color(0xFFF7F2E8), Color(0xFFC4B8A8), Color(0xFF8E8274), Color(0xFF3B312B), Color(0xFFEADBC8), Color(0xFF8C5A3C), true)
}

val LocalRuqahColors = staticCompositionLocalOf { ruqahColors("RUQAH_HERITAGE") }
val BestColor = Color(0xFF10B981)
val InaccuracyColor = Color(0xFFF59E0B)
val BlunderColor = Color(0xFFF43F5E)
val BookColor = Color(0xFF3B82F6)

val RuqahFont = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.SemiBold)
)

@Composable
fun RuqahTheme(mode: String, content: @Composable () -> Unit) {
    val c = ruqahColors(mode)
    val scheme = if (c.isDark) darkColorScheme(
        primary = c.primary, onPrimary = c.onPrimary, secondary = c.secondary, onSecondary = c.onSecondary,
        background = c.background, onBackground = c.textPrimary, surface = c.surface1, onSurface = c.textPrimary,
        surfaceVariant = c.surface2, onSurfaceVariant = c.textSecondary, outline = c.border
    ) else lightColorScheme(
        primary = c.primary, onPrimary = c.onPrimary, secondary = c.secondary, onSecondary = c.onSecondary,
        background = c.background, onBackground = c.textPrimary, surface = c.surface1, onSurface = c.textPrimary,
        surfaceVariant = c.surface2, onSurfaceVariant = c.textSecondary, outline = c.border
    )
    val type = Typography(
        displaySmall = TextStyle(fontFamily = RuqahFont, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
        headlineSmall = TextStyle(fontFamily = RuqahFont, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontFamily = RuqahFont, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = TextStyle(fontFamily = RuqahFont, fontSize = 15.sp, lineHeight = 23.sp),
        labelMedium = TextStyle(fontFamily = RuqahFont, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
        bodySmall = TextStyle(fontFamily = RuqahFont, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
    )
    CompositionLocalProvider(LocalRuqahColors provides c, LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}

@Composable
fun RuquahThemeAlias(mode: String, content: @Composable () -> Unit) = RuqahTheme(mode, content)
