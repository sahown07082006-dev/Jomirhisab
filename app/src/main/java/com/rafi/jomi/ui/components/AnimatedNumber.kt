package com.rafi.jomi.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.rafi.jomi.core.Motion
import com.rafi.jomi.core.rememberReduceMotion

/**
 * Displays a numeric value that animates smoothly from its previous value to [value].
 */
@Composable
fun AnimatedNumber(
    value: Double,
    formatter: (Double) -> String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = 1
) {
    val reduceMotion = rememberReduceMotion()
    var previousValue by remember { mutableDoubleStateOf(value) }
    val animatable = remember { Animatable(if (value.isFinite()) value.toFloat() else 0f) }

    LaunchedEffect(value, reduceMotion) {
        if (!value.isFinite()) {
            previousValue = value
            return@LaunchedEffect
        }
        val duration = Motion.duration(Motion.EMPHASIZED_MS, reduceMotion)
        if (duration == 0 || !previousValue.isFinite()) {
            animatable.snapTo(value.toFloat())
        } else {
            animatable.animateTo(
                targetValue = value.toFloat(),
                animationSpec = tween(
                    durationMillis = duration,
                    easing = Motion.EmphasizedEasing
                )
            )
        }
        previousValue = value
    }

    val displayValue = if (!value.isFinite()) {
        value
    } else if (animatable.isRunning) {
        animatable.value.toDouble()
    } else {
        value
    }

    Text(
        text = formatter(displayValue),
        modifier = modifier,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}
