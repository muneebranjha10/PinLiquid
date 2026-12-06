package com.pinliquid.preview

import kotlin.math.min
import kotlin.math.sin
import kotlin.math.pow
import kotlin.math.PI

object ReferenceSpec {
    const val DESIGN_WIDTH = 360f
    const val REFERENCE_PX = 1080f
    const val REVEAL_MS = 105
    const val DOT_POP_MS = 100
    const val DOT_PEAK_MS = 16
    const val DOT_POP_SCALE = 1.40f
    const val PRESS_IN_MS = 125
    const val PRESS_OUT_MS = 125
    const val ERROR_MS = 325
    const val SHAKE_REFERENCE_PX = 10f
    const val SHAKE_CYCLES = 4f
    const val BLUR_REFERENCE_PX = 30f
    const val SCRIM = 0.40f
    const val GLASS_TINT = 0.25f
    const val LOCK_Y = 0.08f
    const val LABEL_Y = 0.225f
    const val DOT_Y = 0.31f
    const val GRID_Y = 0.63f
    const val EMERGENCY_Y = 0.93f
    const val KEY_DIAMETER = 66f
    const val PITCH = 89f
    const val DIGIT_FONT = 35f
    const val LABEL_FONT = 17f
    const val DOT_DIAMETER = 6f
    const val DOT_PITCH = 22f
    const val EMERGENCY_WIDTH = 126f
    const val EMERGENCY_HEIGHT = 32f
    // Source-based dome model; strengths are exposed for optical comparison.
    const val LIQUID = 0.85f
    const val REFRACTION = 0.65f
    const val DISPERSION = 0.12f
    const val BODY_SOFTNESS = 0.55f
    const val SPECULAR_RADIUS = 0.18f
    fun shake(progress: Float, width: Float): Float {
        val t = progress.coerceIn(0f,1f)
        if(t == 0f || t == 1f) return 0f
        return width / REFERENCE_PX * SHAKE_REFERENCE_PX *
            sin(2f * PI.toFloat() * SHAKE_CYCLES * t) * (1f-t).pow(1.6f)
    }
}

/** Coordinates are in a common screen-relative unit (dp or px). */
data class KeyGeometry(val digit: Int, val x: Float, val y: Float)
class ReferenceGeometry(val width: Float, val height: Float) {
    val unit = width / ReferenceSpec.DESIGN_WIDTH
    // 89pt at the reference aspect ratio; only compress on shorter screens.
    val pitch = min(ReferenceSpec.PITCH * unit, height * 0.42f / (3f + 66f/89f))
    val diameter = pitch * ReferenceSpec.KEY_DIAMETER / ReferenceSpec.PITCH
    val gridCenter = height * ReferenceSpec.GRID_Y
    val keys = (1..9).map { n ->
        KeyGeometry(n, width/2f + ((n-1)%3-1)*pitch, gridCenter + ((n-1)/3-1.5f)*pitch)
    } + KeyGeometry(0,width/2f,gridCenter+1.5f*pitch)
    fun dotX(index: Int,length: Int) = width/2f + (index-(length-1)/2f)*ReferenceSpec.DOT_PITCH*unit
}

/** Public demo sequence 123456 or 1234; never stores an entered PIN or uses device credentials. */
data class DemoProgress(val count: Int = 0, val matches: Boolean = true) {
    fun press(digit: Int, length: Int): DemoProgress {
        if(count >= length) return this
        return DemoProgress(count+1, matches && digit==count+1)
    }
}
