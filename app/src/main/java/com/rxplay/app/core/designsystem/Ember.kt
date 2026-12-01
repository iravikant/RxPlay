package com.rxplay.app.core.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** "Ember": the glowing orange-on-night look used by the full player and Home. */
val Ember = Color(0xFFFF8A1F)
val EmberDeep = Color(0xFFE5670A)
val EmberGlow = Color(0xFFFFB347)
val Night0 = Color(0xFF0A0B0D)
val Night1 = Color(0xFF14151A)
val NightPanel = Color(0xFF1D1F25)

object EmberGradients {
    val backdrop: Brush = Brush.verticalGradient(listOf(Night1, Night0, Color(0xFF110C08)))
    val button: Brush = Brush.linearGradient(listOf(EmberGlow, Ember, EmberDeep))
    val border: Brush = Brush.linearGradient(listOf(EmberGlow.copy(alpha = 0.95f), EmberDeep.copy(alpha = 0.55f)))
    val banner: Brush = Brush.horizontalGradient(listOf(Color(0xFF23160B), Color(0xFF6E3A10), Color(0xFFB8641A)))
}

/** Soft orange glows in two corners; cheap (two radial gradients, no blur). */
fun Modifier.emberAmbient(strength: Float = 1f): Modifier = drawBehind {
    val r = size.maxDimension * 0.75f
    drawCircle(
        Brush.radialGradient(listOf(Ember.copy(alpha = 0.22f * strength), Color.Transparent), center = Offset(size.width * 0.05f, size.height * 0.98f), radius = r),
        radius = r, center = Offset(size.width * 0.05f, size.height * 0.98f),
    )
    drawCircle(
        Brush.radialGradient(listOf(Ember.copy(alpha = 0.14f * strength), Color.Transparent), center = Offset(size.width * 0.95f, size.height * 0.02f), radius = r * 0.8f),
        radius = r * 0.8f, center = Offset(size.width * 0.95f, size.height * 0.02f),
    )
}
