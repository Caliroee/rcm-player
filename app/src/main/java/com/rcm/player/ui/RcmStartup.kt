package com.rcm.player.ui

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Resources
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.RenderMode
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieAnimatable
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.rcm.player.R
import com.rcm.player.settings.AppTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal fun Context.startupMotionEnabled(): Boolean =
    ValueAnimator.areAnimatorsEnabled() && getSystemService(PowerManager::class.java)?.isPowerSaveMode != true

@Composable
internal fun RcmStartup(onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val composition = rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.rcm_startup))
    val timeline = rememberLottieAnimatable()
    val fade = remember { Animatable(1f) }
    val progress = remember(timeline) { derivedStateOf { (timeline.progress * (700f / 120f)).coerceIn(0f, 1f) } }

    LaunchedEffect(composition) {
        val ready = withTimeoutOrNull(300) {
            snapshotFlow { composition.value }.first { it != null }
        }
        if (ready != null) {
            // O relógio de quadros da tela amostra a animação por tempo contínuo.
            timeline.animate(ready, useCompositionFrameRate = false)
            fade.animateTo(0f, tween(105, easing = LinearOutSlowInEasing))
        }
        finish()
    }

    val target = startupPalette(LocalAppTheme.current, isSystemInDarkTheme())
    val impact = LocalAppTheme.current == AppTheme.RCM_BRAND_IMPACT
    val background = if (impact) lerp(RcmObsidian, target.background, progress.value) else target.background
    val chevron = if (impact) lerp(RcmCrimson, target.chevron, progress.value) else target.chevron
    val size = Modifier.size(288.dp)
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(background)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val activeComposition = timeline.composition
        if (activeComposition == null) {
            Image(painterResource(R.drawable.rcm_starting_chevron), contentDescription = null, modifier = size)
        } else {
            val colors = rememberLottieDynamicProperties(
                startupFill("BG_Canvas", background),
                startupFill("Letter_R", target.letters),
                startupFill("Letter_C_Play", chevron),
                startupFill("Letter_M", target.letters),
                startupFill("Sparkle_Neon", RcmNeon),
            )
            LottieAnimation(
                composition = activeComposition,
                progress = { timeline.progress },
                modifier = size,
                renderMode = RenderMode.HARDWARE,
                dynamicProperties = colors,
            )
        }
    }
}

@Composable
private fun startupFill(layer: String, color: Color) = rememberLottieDynamicProperty(
    property = LottieProperty.COLOR,
    value = color.toArgb(),
    keyPath = arrayOf(layer, "Fill"),
)

internal data class StartupPalette(val background: Color, val letters: Color, val chevron: Color)

internal fun startupWindowTheme(theme: AppTheme): Int = when (theme) {
    AppTheme.RCM_LIGHT, AppTheme.LIGHT -> R.style.Theme_RcmPlayer_Launch_Light
    AppTheme.SYSTEM, AppTheme.DYNAMIC -> R.style.Theme_RcmPlayer_Launch_System
    else -> Resources.ID_NULL
}

internal fun startupPalette(theme: AppTheme, darkSystem: Boolean): StartupPalette {
    val light = when (theme) {
        AppTheme.RCM_LIGHT, AppTheme.LIGHT -> true
        AppTheme.SYSTEM, AppTheme.DYNAMIC -> !darkSystem
        else -> false
    }
    return when {
        light -> StartupPalette(Color(0xFFF8F7F5), RcmObsidian, RcmCrimson)
        theme == AppTheme.RCM_BRAND_IMPACT -> StartupPalette(RcmCrimson, RcmObsidian, RcmObsidian)
        else -> StartupPalette(RcmObsidian, RcmWhite, RcmCrimson)
    }
}
