package ai.antigem.ui.components

import ai.antigem.ui.foundation.LocalReducedMotion
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Subtle GPU-accelerated spring scale and alpha feedback for buttons and controls.
 * Preserves existing layout measurements and respects the system reduced-motion setting.
 */
@Composable
internal fun Modifier.masTapScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.94f,
    pressedAlpha: Float = 0.90f,
): Modifier {
    if (LocalReducedMotion.current) return this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "masTapScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) pressedAlpha else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "masTapAlpha",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}

/**
 * Gentle press response for full-width list and settings card rows.
 */
@Composable
internal fun Modifier.masRowPress(
    interactionSource: InteractionSource,
): Modifier = masTapScale(
    interactionSource = interactionSource,
    pressedScale = 0.985f,
    pressedAlpha = 0.94f,
)

/**
 * Returns a lightweight tactile tap callback for primary controls.
 */
@Composable
internal fun rememberMasTapHaptic(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return { haptics.performHapticFeedback(HapticFeedbackType.ContextClick) }
}
