package com.Nuzhat.assistant.ui.orb

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Nuzhat.assistant.ui.theme.LocalNovaColors
import com.Nuzhat.assistant.ui.theme.LocalNovaReducedMotion
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Canvas orb fallback (works on every API level). Reacts to [state] and [amplitude].
 */
@Composable
fun NovaOrb(
    state: NovaOrbState,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    amplitude: Float = 0f,
    name: String = "Nuzhat",
) {
    val colors = LocalNovaColors.current
    val reduced = LocalNovaReducedMotion.current

    val (core, rim, glow) = when (state) {
        NovaOrbState.IDLE -> Triple(colors.lotus, Color(0xFF8B5CF6), colors.lotus)
        NovaOrbState.LISTENING -> Triple(colors.lagoon, Color(0xFF5EEAD4), colors.lagoon)
        NovaOrbState.THINKING -> Triple(Color(0xFF9B8CFF), Color(0xFFC4B5FD), Color(0xFF9B8CFF))
        NovaOrbState.SPEAKING -> Triple(colors.accent, colors.lotus, colors.accent)
        NovaOrbState.CONNECTING -> Triple(colors.warning, Color(0xFFFFD38A), colors.warning)
        NovaOrbState.ERROR -> Triple(colors.error, Color(0xFFFFA3AA), colors.error)
    }

    val transition = rememberInfiniteTransition(label = "orb")
    val breath by transition.animateFloat(
        initialValue = 0.965f, targetValue = 1.035f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
        label = "breath"
    )
    val rotation by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(if (state == NovaOrbState.THINKING) 2600 else if (state == NovaOrbState.CONNECTING) 1100 else 9000, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "rot"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.2f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    val scale = if (reduced) 1f else breath + (amplitude * 0.08f)
    val rot = if (reduced) 0f else rotation

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "$name status: ${state.name.lowercase()}" }
    ) {
        val r = min(this.size.width, this.size.height) / 2f
        val c = center
        val orbR = r * 0.62f * scale

        // Outer glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.28f), Color.Transparent),
                center = c, radius = r * 0.98f
            ),
            radius = r * 0.98f, center = c
        )

        // Listening rings
        if (state == NovaOrbState.LISTENING && !reduced) {
            val ringR = orbR + (r * 0.18f * pulse)
            drawCircle(color = rim.copy(alpha = 0.25f * (1f - pulse)), radius = ringR, center = c, style = Stroke(width = 3f))
        }

        // Core sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    core.copy(alpha = 0.95f),
                    rim.copy(alpha = 0.85f),
                    Color(0xFF120D2E).copy(alpha = 0.95f),
                ),
                center = Offset(c.x - orbR * 0.28f, c.y - orbR * 0.28f),
                radius = orbR * 1.35f
            ),
            radius = orbR, center = c
        )

        // Highlight arc
        drawArc(
            color = Color.White.copy(alpha = 0.35f),
            startAngle = rot - 120f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = Offset(c.x - orbR * 0.75f, c.y - orbR * 0.75f),
            size = androidx.compose.ui.geometry.Size(orbR * 1.5f, orbR * 1.5f),
            style = Stroke(width = 5f)
        )

        // Orbiting particles
        if (state != NovaOrbState.ERROR) {
            val count = when (state) { NovaOrbState.SPEAKING -> 8; NovaOrbState.THINKING -> 7; else -> 5 }
            for (i in 0 until count) {
                val a = Math.toRadians((rot + i * (360.0 / count)).toDouble())
                val pr = orbR * (0.95f + (if (i % 2 == 0) 0.18f else 0.28f))
                val px = c.x + cos(a).toFloat() * pr
                val py = c.y + sin(a).toFloat() * pr * 0.55f
                drawCircle(color = rim.copy(alpha = 0.8f), radius = 4f + (amplitude * 4f), center = Offset(px, py))
            }
        }

        // Connecting spinner arc
        if (state == NovaOrbState.CONNECTING) {
            drawArc(
                color = rim.copy(alpha = 0.9f),
                startAngle = rot,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = Offset(c.x - orbR - 12f, c.y - orbR - 12f),
                size = androidx.compose.ui.geometry.Size((orbR + 12f) * 2f, (orbR + 12f) * 2f),
                style = Stroke(width = 6f)
            )
        }

        // Error ring
        if (state == NovaOrbState.ERROR) {
            drawCircle(color = colors.error.copy(alpha = 0.35f), radius = orbR + 10f, center = c, style = Stroke(width = 4f))
        }
    }
}
