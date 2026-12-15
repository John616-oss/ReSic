package com.resic.music.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.resic.music.domain.model.AccentTheme
import com.resic.music.domain.model.AppSettings

val PureBlack = Color(0xFF000000)
val CharcoalSurface = Color(0xFF09090B)
val ZincCardSurface = Color(0xD909090B)
val SoftGrayText = Color(0xFFA1A1AA)
val MutedText = Color(0xFF71717A)
val VioletAccent = Color(0xFFA78BFA)
val BlueAccent = Color(0xFF38BDF8)
val SilverAccent = Color(0xFFE4E4E7)

@Immutable
data class AccentTokens(
    val solidBg: Color,
    val solidOnBg: Color,
    val highlight: Color,
    val softBg: Color,
    val softBorder: Color
)

fun accentTokensFor(theme: AccentTheme): AccentTokens = when (theme) {
    AccentTheme.BLUE -> AccentTokens(
        solidBg = Color(0xFF0EA5E9),
        solidOnBg = Color(0xFF020617),
        highlight = Color(0xFF38BDF8),
        softBg = Color(0x260EA5E9),
        softBorder = Color(0x6638BDF8)
    )
    AccentTheme.SILVER -> AccentTokens(
        solidBg = Color(0xFFF4F4F5),
        solidOnBg = Color(0xFF09090B),
        highlight = Color(0xFFE4E4E7),
        softBg = Color(0x26E4E4E7),
        softBorder = Color(0x66D4D4D8)
    )
    AccentTheme.VIOLET -> AccentTokens(
        solidBg = Color(0xFF8B5CF6),
        solidOnBg = Color.White,
        highlight = Color(0xFFA78BFA),
        softBg = Color(0x268B5CF6),
        softBorder = Color(0x66A78BFA)
    )
}

val LocalAccentTokens = staticCompositionLocalOf { accentTokensFor(AccentTheme.VIOLET) }
val LocalGlassIntensity = staticCompositionLocalOf { 0.68f }
val LocalAccentTheme = staticCompositionLocalOf { AccentTheme.VIOLET }

object ReSicThemeTokens {
    val accent: AccentTokens
        @Composable get() = LocalAccentTokens.current

    val glassIntensity: Float
        @Composable get() = LocalGlassIntensity.current

    val accentTheme: AccentTheme
        @Composable get() = LocalAccentTheme.current
}

private val ReSicTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium
    )
)

val MonoTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

@Composable
fun ReSicTheme(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val tokens = accentTokensFor(settings.accentTheme)
    val bg = if (settings.pureBlackAmoled) PureBlack else Color(0xFF0A0A0E)

    val scheme = darkColorScheme(
        primary = tokens.solidBg,
        onPrimary = tokens.solidOnBg,
        secondary = tokens.highlight,
        onSecondary = tokens.solidOnBg,
        background = bg,
        onBackground = Color.White,
        surface = CharcoalSurface,
        onSurface = Color.White,
        surfaceVariant = Color(0xFF141418),
        onSurfaceVariant = SoftGrayText,
        outline = Color.White.copy(alpha = 0.12f)
    )

    CompositionLocalProvider(
        LocalAccentTokens provides tokens,
        LocalGlassIntensity provides settings.glassIntensity,
        LocalAccentTheme provides settings.accentTheme
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ReSicTypography,
            content = content
        )
    }
}
