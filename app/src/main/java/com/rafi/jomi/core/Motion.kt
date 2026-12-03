package com.rafi.jomi.core

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

object Motion {
    const val MICRO_MS = 120
    const val STANDARD_MS = 250
    const val EMPHASIZED_MS = 400
    const val SKETCH_DRAW_MS = 600
    const val STAGGER_MS = 40
    const val MAX_STAGGER_ITEMS = 8

    const val PRESS_SCALE = 0.97f
    val SCREEN_SLIDE_OFFSET = 16.dp

    val StandardEasing: Easing = FastOutSlowInEasing
    val EmphasizedEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun duration(ms: Int, reduceMotion: Boolean): Int = if (reduceMotion) 0 else ms

    fun isReduceMotionEnabled(context: Context): Boolean {
        return try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { Motion.isReduceMotionEnabled(context) }
}
