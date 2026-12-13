package com.findx9pro.telemetry.core.designsystem

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object AppleShapes {
    val cardLarge = RoundedCornerShape(22.dp)
    val cardMedium = RoundedCornerShape(16.dp)
    val chip = RoundedCornerShape(10.dp)
    val floatingBar = RoundedCornerShape(28.dp)
}

object AppleMotion {
    fun <T> standardSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = 400f
    )
}
