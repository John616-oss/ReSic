package com.resic.music.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.resic.music.domain.model.AccentTheme
import com.resic.music.domain.model.AppSettings

val PureBlack = Color(0xFF000000)
val CharcoalSurface = Color(0xFF0D0E12)
val SoftGrayText = Color(0xFFA1A1AA)
val VioletAccent = Color(0xFFA78BFA)
val BlueAccent = Color(0xFF38BDF8)
val SilverAccent = Color(0xFFE4E4E7)

private val ReSicTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun ReSicTheme(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val accent = when (settings.accentTheme) {
        AccentTheme.BLUE -> BlueAccent
        AccentTheme.SILVER -> SilverAccent
        AccentTheme.VIOLET -> VioletAccent
    }
    val bg = if (settings.pureBlackAmoled) PureBlack else CharcoalSurface

    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = PureBlack,
        background = bg,
        onBackground = Color.White,
        surface = CharcoalSurface,
        onSurface = Color.White,
        surfaceVariant = Color(0xFF16181F),
        onSurfaceVariant = SoftGrayText
    )

    MaterialTheme(
        colorScheme = scheme,
        typography = ReSicTypography,
        content = content
    )
}
