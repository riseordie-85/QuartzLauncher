package com.tim.launcher

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Dark text for light cards and wallpapers, white for dark ones. */
object Ink {
    val Dark = Color(0xFF15141C)
    val Light = Color.White

    /** How light a [tint] at its alpha looks over something [behind] bright (0 dark – 1 light). */
    fun brightness(tint: Color, behind: Float): Float = tint.alpha * tint.copy(alpha = 1f).luminance().perceived() + (1 - tint.alpha) * behind

    fun on(brightness: Float): Color = if (brightness > 0.55f) Dark else Light

    // Compose's luminance() is linear light; people judge brightness closer to its square root
    private fun Float.perceived() = kotlin.math.sqrt(this)
}
