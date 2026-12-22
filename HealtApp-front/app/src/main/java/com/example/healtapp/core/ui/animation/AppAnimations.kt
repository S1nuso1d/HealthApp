package com.example.healtapp.core.ui.animation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.animation.ValueAnimator
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
internal fun appMotionEnabled(): Boolean {
    val composeScale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor
    return composeScale?.let(::isAnimationScaleEnabled) ?: ValueAnimator.areAnimatorsEnabled()
}

internal fun isAnimationScaleEnabled(scale: Float): Boolean = scale.isFinite() && scale > 0f

internal fun appearanceDelayMillis(requestedDelay: Int, motionEnabled: Boolean): Long =
    if (motionEnabled) requestedDelay.coerceIn(0, 180).toLong() else 0L

object AppAnimations {
    fun fadeSlideUpEnter(offsetFraction: Float = 5f): EnterTransition =
        fadeIn(AppMotion.tweenMedium()) + slideInVertically(AppMotion.tweenMedium()) { full -> full / offsetFraction.toInt().coerceAtLeast(1) }

    fun fadeSlideUpExit(offsetFraction: Float = 5f): ExitTransition =
        fadeOut(AppMotion.tweenShort()) + slideOutVertically(AppMotion.tweenShort()) { full -> full / offsetFraction.toInt().coerceAtLeast(1) }

    fun fadeSlideInFromEnd(): EnterTransition =
        fadeIn(AppMotion.tweenMedium()) + slideInHorizontally(AppMotion.tweenMedium()) { full -> full / 4 }

    fun fadeSlideOutToStart(): ExitTransition =
        fadeOut(AppMotion.tweenMedium()) + slideOutHorizontally(AppMotion.tweenMedium()) { full -> -full / 4 }

    fun fadeSlideInFromStart(): EnterTransition =
        fadeIn(AppMotion.tweenMedium()) + slideInHorizontally(AppMotion.tweenMedium()) { full -> -full / 4 }

    fun fadeSlideOutToEnd(): ExitTransition =
        fadeOut(AppMotion.tweenMedium()) + slideOutHorizontally(AppMotion.tweenMedium()) { full -> full / 4 }

    fun expandFadeEnter(): EnterTransition =
        fadeIn(AppMotion.tweenMedium()) + expandVertically(AppMotion.tweenMedium())

    fun shrinkFadeExit(): ExitTransition =
        fadeOut(AppMotion.tweenShort()) + shrinkVertically(AppMotion.tweenShort())

    fun tabCrossfade(): ContentTransform =
        fadeIn(AppMotion.tweenMedium()) togetherWith fadeOut(AppMotion.tweenShort())

    fun horizontalSlide(): ContentTransform =
        (fadeIn(AppMotion.tweenMedium()) + slideInHorizontally(AppMotion.tweenMedium()) { it / 4 })
            .togetherWith(fadeOut(AppMotion.tweenShort()) + slideOutHorizontally(AppMotion.tweenShort()) { -it / 4 })
}

@Composable
fun AppAppearOnce(
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    content: @Composable () -> Unit,
) {
    val motionEnabled = appMotionEnabled()
    var visible by remember { mutableStateOf(!motionEnabled) }
    LaunchedEffect(motionEnabled, delayMillis) {
        if (!visible) {
            val wait = appearanceDelayMillis(delayMillis, motionEnabled)
            if (wait > 0L) delay(wait)
            visible = true
        }
    }
    val progress by animateFloatAsState(
        targetValue = if (visible || !motionEnabled) 1f else 0f,
        animationSpec = AppMotion.tweenShort(),
        label = "appear_draw_progress",
    )
    // Reserve the final layout immediately, even for lazy items. Only the layer animates,
    // so the list, header and child text are not measured again every animation frame.
    Box(modifier = modifier.graphicsLayer {
        val fraction = if (motionEnabled) progress else 1f
        alpha = 0.88f + 0.12f * fraction
        translationY = 6.dp.toPx() * (1f - fraction)
    }) { content() }
}

@Composable
fun AppAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motion = appMotionEnabled()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (motion) AppAnimations.fadeSlideUpEnter() else EnterTransition.None,
        exit = if (motion) AppAnimations.fadeSlideUpExit() else ExitTransition.None,
    ) {
        content()
    }
}

@Composable
fun <T> AppTabAnimatedContent(
    targetState: T,
    modifier: Modifier = Modifier,
    label: String = "appTab",
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = { AppAnimations.tabCrossfade() },
        label = label,
        content = { state -> content(state) },
    )
}

@Composable
fun <T> AppPaneAnimatedContent(
    targetState: T,
    modifier: Modifier = Modifier,
    label: String = "appPane",
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            val forward = targetState.hashCode() >= initialState.hashCode()
            val dir = if (forward) 1 else -1
            (fadeIn(AppMotion.tweenMedium()) + slideInHorizontally(AppMotion.tweenMedium()) { full -> full / 3 * dir })
                .togetherWith(fadeOut(AppMotion.tweenShort()) + slideOutHorizontally(AppMotion.tweenShort()) { full -> -full / 3 * dir })
        },
        label = label,
        content = { state -> content(state) },
    )
}

fun Modifier.appPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
): Modifier = composed {
    if (!appMotionEnabled()) return@composed Modifier
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = AppMotion.springSnappy(),
        label = "appPressScale",
    )
    scale(scale)
}

fun Modifier.appSelectionScale(selected: Boolean, selectedScale: Float = 1.04f): Modifier = composed {
    if (!appMotionEnabled()) return@composed Modifier
    val scale by animateFloatAsState(
        targetValue = if (selected) selectedScale else 1f,
        animationSpec = AppMotion.springGentle(),
        label = "appSelectionScale",
    )
    scale(scale)
}

@OptIn(ExperimentalFoundationApi::class)
fun LazyItemScope.appListItemModifier(): Modifier =
    Modifier.animateItem(
        fadeInSpec = AppMotion.tweenMedium(),
        fadeOutSpec = AppMotion.tweenShort(),
        placementSpec = AppMotion.tweenMedium(),
    )
