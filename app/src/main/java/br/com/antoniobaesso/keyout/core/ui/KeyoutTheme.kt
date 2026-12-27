package br.com.antoniobaesso.keyout.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import br.com.antoniobaesso.keyout.R
import br.com.antoniobaesso.keyout.core.ui.HeroColors

@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: FontWeight) =
    Font(R.font.manrope, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Manrope = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map(::manrope),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B3BB3),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9DFFC),
    onPrimaryContainer = Color(0xFF40258F),
    secondary = Color(0xFF5B3BB3),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9DFFC),
    onSecondaryContainer = Color(0xFF40258F),
    tertiaryContainer = Color(0xFFE2F3DC),
    onTertiaryContainer = Color(0xFF285A1E),
    background = Color(0xFFF7F5FC),
    onBackground = Color(0xFF221A38),
    surface = Color(0xFFF7F5FC),
    onSurface = Color(0xFF221A38),
    surfaceVariant = Color(0xFFF0EAFB),
    onSurfaceVariant = Color(0xFF5D5670),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    outline = Color(0xFF827A94),
    outlineVariant = Color(0xFFE2DDEC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFCDBBFF),
    onPrimary = Color(0xFF32177F),
    primaryContainer = Color(0xFF47309A),
    onPrimaryContainer = Color(0xFFE9DFFC),
    secondary = Color(0xFFCDBBFF),
    onSecondary = Color(0xFF32177F),
    secondaryContainer = Color(0xFF3B2C6E),
    onSecondaryContainer = Color(0xFFE9DFFC),
    tertiaryContainer = Color(0xFF234A1D),
    onTertiaryContainer = Color(0xFFC5EBB8),
    background = Color(0xFF14101F),
    onBackground = Color(0xFFECE6F7),
    surface = Color(0xFF14101F),
    onSurface = Color(0xFFECE6F7),
    surfaceVariant = Color(0xFF2E2645),
    onSurfaceVariant = Color(0xFFC9C1DA),
    surfaceContainerLowest = Color(0xFF1F1930),
    surfaceContainerLow = Color(0xFF1F1930),
    surfaceContainer = Color(0xFF1B152A),
    surfaceContainerHigh = Color(0xFF282140),
    outline = Color(0xFF938BA6),
    outlineVariant = Color(0xFF3A3152),
)

/** Cores do cartão de destaque, iguais nos temas claro e escuro. */
object HeroColors {
    val background = Brush.linearGradient(listOf(Color(0xFF26194F), Color(0xFF5335A6)))
    val text = Color.White
    val mutedText = Color(0xFFD9CFF5)
    val action = Color(0xFFDDFB7F)
    val onAction = Color(0xFF26194F)
}

/** Tons claros dos cartões de apps com limite de tempo. */
object LimitTints {
    val withinLimit: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF4A3420) else Color(0xFFFFE8CF)
    val exhausted: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF4E2429) else Color(0xFFFFDEDB)
}

private val KeyoutTypography = Typography().run {
    fun TextStyle.manrope(weight: FontWeight? = null) = copy(fontFamily = Manrope, fontWeight = weight ?: fontWeight)
    copy(
        displayLarge = displayLarge.manrope(),
        displayMedium = displayMedium.manrope(),
        displaySmall = displaySmall.manrope(FontWeight.ExtraBold),
        headlineLarge = headlineLarge.manrope(FontWeight.ExtraBold),
        headlineMedium = headlineMedium.manrope(FontWeight.ExtraBold),
        headlineSmall = headlineSmall.manrope(FontWeight.Bold),
        titleLarge = titleLarge.manrope(FontWeight.Bold),
        titleMedium = titleMedium.manrope(FontWeight.Bold),
        titleSmall = titleSmall.manrope(FontWeight.Bold),
        bodyLarge = bodyLarge.manrope(),
        bodyMedium = bodyMedium.manrope(),
        bodySmall = bodySmall.manrope(),
        labelLarge = labelLarge.manrope(FontWeight.SemiBold),
        labelMedium = labelMedium.manrope(FontWeight.SemiBold),
        labelSmall = labelSmall.manrope(FontWeight.SemiBold),
    )
}

@Composable
fun KeyoutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = KeyoutTypography,
        content = content,
    )
}
