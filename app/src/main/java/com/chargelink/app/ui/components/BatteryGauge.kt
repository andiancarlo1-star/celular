package com.chargelink.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.chargelink.app.ui.theme.BatteryAmber
import com.chargelink.app.ui.theme.BatteryGreen
import com.chargelink.app.ui.theme.BatteryRed

@Composable
fun BatteryGauge(
    percentage: Int,
    isCharging: Boolean,
    outlineColor: Color,
    modifier: Modifier = Modifier
) {
    val target = percentage.coerceIn(0, 100).toFloat()
    val animatedPercent by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "batteryFill"
    )

    val fillColor = when {
        percentage >= 50 -> BatteryGreen
        percentage >= 20 -> BatteryAmber
        else -> BatteryRed
    }

    val glowTransition = rememberInfiniteTransition(label = "chargingGlow")
    val glowAlpha by glowTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.07f
        val capWidth = w * 0.13f
        val capHeight = h * 0.36f
        val corner = h * 0.24f

        val bodyRight = w - capWidth
        val bodyLeft = 0f
        val bodyTop = 0f
        val bodyBottom = h

        drawRoundRect(
            color = outlineColor,
            style = Stroke(width = stroke),
            cornerRadius = CornerRadius(corner, corner),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyRight, bodyBottom)
        )

        drawRoundRect(
            color = outlineColor,
            cornerRadius = CornerRadius(corner * 0.3f, corner * 0.3f),
            topLeft = Offset(bodyRight + stroke * 0.4f, (h - capHeight) / 2f),
            size = Size(capWidth, capHeight)
        )

        val innerPadding = stroke * 1.4f
        val fillLeft = bodyLeft + innerPadding
        val fillTop = bodyTop + innerPadding
        val fillRight = bodyRight - innerPadding
        val fillBottom = bodyBottom - innerPadding
        val fillWidth = (fillRight - fillLeft) * (animatedPercent / 100f)

        if (fillWidth > 0f) {
            val fillBrush = Brush.horizontalGradient(
                colors = listOf(lerp(fillColor, Color.White, 0.25f), fillColor)
            )
            drawRoundRect(
                brush = fillBrush,
                cornerRadius = CornerRadius(corner * 0.55f, corner * 0.55f),
                topLeft = Offset(fillLeft, fillTop),
                size = Size(fillWidth, fillBottom - fillTop)
            )
            val shineWidth = w * 0.03f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.0f), Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.0f))
                ),
                cornerRadius = CornerRadius(corner * 0.4f, corner * 0.4f),
                topLeft = Offset(fillLeft + fillWidth * 0.18f, fillTop),
                size = Size(shineWidth, fillBottom - fillTop)
            )
        }

        if (isCharging) {
            val cx = (bodyLeft + bodyRight) / 2f
            val cy = (bodyTop + bodyBottom) / 2f
            val boltSize = h * 0.4f
            val glowRadius = boltSize * 1.1f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fillColor.copy(alpha = 0.55f * glowAlpha), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(cx, cy)
            )

            val bolt = Path().apply {
                moveTo(cx + boltSize * 0.3f, cy - boltSize * 0.55f)
                lineTo(cx - boltSize * 0.4f, cy + boltSize * 0.15f)
                lineTo(cx - boltSize * 0.05f, cy + boltSize * 0.15f)
                lineTo(cx - boltSize * 0.3f, cy + boltSize * 0.55f)
                lineTo(cx + boltSize * 0.4f, cy - boltSize * 0.15f)
                lineTo(cx + boltSize * 0.05f, cy - boltSize * 0.15f)
                close()
            }
            drawPath(bolt, color = Color.White)
            drawPath(bolt, color = fillColor, style = Stroke(width = stroke * 0.7f))
        }
    }
}
