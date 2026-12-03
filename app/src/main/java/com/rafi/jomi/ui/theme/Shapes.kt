package com.rafi.jomi.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val CardShape = RoundedCornerShape(20.dp)
val ButtonShape = RoundedCornerShape(16.dp)
val TextFieldShape = RoundedCornerShape(14.dp)
val ChipShape = CircleShape

val JomiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = TextFieldShape,
    medium = ButtonShape,
    large = CardShape,
    extraLarge = RoundedCornerShape(28.dp),
)
