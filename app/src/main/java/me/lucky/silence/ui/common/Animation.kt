package me.lucky.silence.ui.common

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset

object Animation {
    private const val ENTER_MILLIS = 220
    private const val EXIT_MILLIS = 160

    val slideInEffect = tween<IntOffset>(
        durationMillis = ENTER_MILLIS,
        easing = FastOutSlowInEasing,
    )
    val slideOutEffect = tween<IntOffset>(
        durationMillis = EXIT_MILLIS,
        easing = FastOutLinearInEasing,
    )
    val fadeOutEffect = tween<Float>(
        durationMillis = EXIT_MILLIS,
        easing = FastOutLinearInEasing,
    )
    val fadeInEffect = tween<Float>(
        durationMillis = ENTER_MILLIS,
        easing = FastOutSlowInEasing,
    )
    val offsetFunc: (offsetForFullSlide: Int) -> Int = { (it * 0.18f).toInt() }
}
