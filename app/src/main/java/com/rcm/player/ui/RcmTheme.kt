package com.rcm.player.ui

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rcm.player.R
import com.rcm.player.settings.AppSettings
import com.rcm.player.settings.AppTheme

private val Day = lightColorScheme(
    primary = Color(0xFF795119),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB3),
    onPrimaryContainer = Color(0xFF281900),
    secondary = Color(0xFF3F6273),
    secondaryContainer = Color(0xFFD5E9F6),
    onSecondaryContainer = Color(0xFF142C39),
    tertiary = Color(0xFF46624D),
    surface = Color(0xFFF9F8F4),
    background = Color(0xFFF9F8F4),
    onSurface = Color(0xFF21272B),
    onBackground = Color(0xFF21272B),
    onSurfaceVariant = Color(0xFF4C575B),
    surfaceVariant = Color(0xFFE4E8E7),
    surfaceContainer = Color(0xFFEDEEEA),
    surfaceContainerLow = Color(0xFFF3F2EE),
    surfaceContainerHigh = Color(0xFFE7EAE7),
    outline = Color(0xFF727D7F),
    outlineVariant = Color(0xFFC6CFCC),
)

private val Night = darkColorScheme(
    primary = Color(0xFFFFC880),
    onPrimary = Color(0xFF402900),
    primaryContainer = Color(0xFF5E431B),
    onPrimaryContainer = Color(0xFFFFE2BB),
    secondary = Color(0xFFB2D4E5),
    secondaryContainer = Color(0xFF2C4655),
    onSecondaryContainer = Color(0xFFD6E9F5),
    tertiary = Color(0xFFB0D1B7),
    surface = Color(0xFF10171D),
    background = Color(0xFF10171D),
    onSurface = Color(0xFFE8EFEE),
    onBackground = Color(0xFFE8EFEE),
    onSurfaceVariant = Color(0xFFBAC9C8),
    surfaceVariant = Color(0xFF26363C),
    surfaceContainer = Color(0xFF19242A),
    surfaceContainerLow = Color(0xFF151E24),
    surfaceContainerHigh = Color(0xFF233138),
    outline = Color(0xFF8B9C9C),
    outlineVariant = Color(0xFF3E5052),
)

private val Amoled = Night.copy(
    surface = Color.Black,
    background = Color.Black,
    surfaceContainer = Color(0xFF111617),
    surfaceContainerLow = Color(0xFF0A0E0F),
    surfaceContainerHigh = Color(0xFF181F20),
)

internal val RcmCrimson = Color(0xFFFA124E)
internal val RcmNeon = Color(0xFF04EC18)
internal val RcmObsidian = Color(0xFF121212)
internal val RcmWhite = Color(0xFFFFFFFF)

private val RcmDark = darkColorScheme(
    primary = RcmCrimson,
    onPrimary = RcmObsidian,
    primaryContainer = RcmCrimson,
    onPrimaryContainer = RcmObsidian,
    inversePrimary = RcmObsidian,
    secondary = RcmNeon,
    onSecondary = RcmObsidian,
    secondaryContainer = RcmNeon,
    onSecondaryContainer = RcmObsidian,
    tertiary = RcmNeon,
    onTertiary = RcmObsidian,
    tertiaryContainer = RcmNeon,
    onTertiaryContainer = RcmObsidian,
    background = RcmObsidian,
    onBackground = RcmWhite,
    surface = RcmObsidian,
    onSurface = RcmWhite,
    surfaceVariant = RcmObsidian,
    onSurfaceVariant = RcmWhite,
    surfaceTint = RcmObsidian,
    inverseSurface = RcmWhite,
    inverseOnSurface = RcmObsidian,
    error = RcmCrimson,
    onError = RcmObsidian,
    errorContainer = RcmCrimson,
    onErrorContainer = RcmObsidian,
    outline = RcmWhite,
    outlineVariant = RcmWhite,
    scrim = RcmObsidian,
    surfaceBright = RcmObsidian,
    surfaceDim = RcmObsidian,
    surfaceContainerLowest = RcmObsidian,
    surfaceContainerLow = RcmObsidian,
    surfaceContainer = RcmObsidian,
    surfaceContainerHigh = RcmObsidian,
    surfaceContainerHighest = RcmObsidian,
    primaryFixed = RcmCrimson,
    primaryFixedDim = RcmCrimson,
    onPrimaryFixed = RcmObsidian,
    onPrimaryFixedVariant = RcmObsidian,
    secondaryFixed = RcmNeon,
    secondaryFixedDim = RcmNeon,
    onSecondaryFixed = RcmObsidian,
    onSecondaryFixedVariant = RcmObsidian,
    tertiaryFixed = RcmNeon,
    tertiaryFixedDim = RcmNeon,
    onTertiaryFixed = RcmObsidian,
    onTertiaryFixedVariant = RcmObsidian,
)

private val RcmLight = RcmDark.copy(
    // Ações em texto pequeno usam Obsidian para manter contraste no fundo branco.
    primary = RcmObsidian,
    onPrimary = RcmWhite,
    inversePrimary = RcmNeon,
    secondary = RcmObsidian,
    onSecondary = RcmWhite,
    secondaryContainer = RcmCrimson,
    onSecondaryContainer = RcmObsidian,
    tertiary = RcmObsidian,
    onTertiary = RcmWhite,
    background = RcmWhite,
    onBackground = RcmObsidian,
    surface = RcmWhite,
    onSurface = RcmObsidian,
    surfaceVariant = RcmWhite,
    onSurfaceVariant = RcmObsidian,
    surfaceTint = RcmWhite,
    inverseSurface = RcmObsidian,
    inverseOnSurface = RcmWhite,
    error = RcmObsidian,
    onError = RcmWhite,
    outline = RcmObsidian,
    outlineVariant = RcmObsidian,
    surfaceBright = RcmWhite,
    surfaceDim = RcmWhite,
    surfaceContainerLowest = RcmWhite,
    surfaceContainerLow = RcmWhite,
    surfaceContainer = RcmWhite,
    surfaceContainerHigh = RcmWhite,
    surfaceContainerHighest = RcmWhite,
)

private val RcmImpact = RcmDark.copy(
    secondary = RcmCrimson,
    secondaryContainer = Color(0xFF242424),
    onSecondaryContainer = RcmCrimson,
    outline = RcmWhite.copy(alpha = 0.32f),
    outlineVariant = RcmWhite.copy(alpha = 0.16f),
)

internal val LocalAppTheme = staticCompositionLocalOf { AppTheme.RCM_DARK }

@Composable
@DrawableRes
internal fun rcmLogoResource(): Int = when (LocalAppTheme.current) {
    AppTheme.RCM_LIGHT -> R.drawable.rcm_light
    AppTheme.RCM_BRAND_IMPACT -> R.drawable.rcm_brand_impact
    else -> R.drawable.rcm_original
}

@Composable
internal fun rcmCardBorder() = if (LocalAppTheme.current.usesRcmPalette) {
    BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
} else {
    null
}

@Composable
internal fun rcmButtonColors() = if (LocalAppTheme.current.usesRcmPalette) {
    ButtonDefaults.buttonColors(containerColor = RcmCrimson, contentColor = RcmObsidian)
} else {
    ButtonDefaults.buttonColors()
}

@Composable
fun RcmTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val darkSystem = isSystemInDarkTheme()
    val colors = when (settings.theme) {
        AppTheme.RCM_DARK -> RcmDark
        AppTheme.RCM_LIGHT -> RcmLight
        AppTheme.RCM_BRAND_IMPACT -> RcmImpact
        AppTheme.LIGHT -> Day
        AppTheme.DARK -> Night
        AppTheme.AMOLED -> Amoled
        AppTheme.SYSTEM -> if (darkSystem) Night else Day
        AppTheme.DYNAMIC -> when {
            Build.VERSION.SDK_INT >= 31 && darkSystem -> dynamicDarkColorScheme(context)
            Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(context)
            darkSystem -> Night
            else -> Day
        }
    }
    CompositionLocalProvider(LocalAppTheme provides settings.theme) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
