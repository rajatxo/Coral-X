package com.rajatxo.coral.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.rajatxo.coral.ui.components.EffectVisual

/** Search tab — intentionally empty for now. */
@Composable
fun CoralSearchScreen() {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black))
}

/** Effect tab — Glass Bubble 8D page ported from Lutea. */
@Composable
fun CoralEffectScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xF2000000),
                        0.25f to Color(0xF2000000),
                        1.0f to Color(0xFF000000),
                    )
                )
            ),
    ) {
        EffectVisual()
    }
}
