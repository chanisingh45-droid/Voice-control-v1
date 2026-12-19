package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.OrbState
import com.example.ui.theme.AmberThinking
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SkyPulse
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VoiceOrb(
    state: OrbState,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 204.dp
) {
    val accentColor by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> ElectricCyan
            OrbState.LISTENING -> SkyPulse
            OrbState.THINKING -> AmberThinking
            OrbState.EXECUTING -> EmeraldSuccess
            OrbState.SPEAKING -> ElectricCyan
            OrbState.ERROR -> CoralError
        },
        animationSpec = tween(260),
        label = "orbAccent"
    )

    val secondaryAccent by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> SkyPulse
            OrbState.LISTENING -> ElectricCyan
            OrbState.THINKING -> Color(0xFFF59E0B)
            OrbState.EXECUTING -> ElectricCyan
            OrbState.SPEAKING -> EmeraldSuccess
            OrbState.ERROR -> Color(0xFFE11D48)
        },
        animationSpec = tween(260),
        label = "orbSecondary"
    )

    val smoothRms by animateFloatAsState(
        targetValue = if (state == OrbState.LISTENING) rmsLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.6f),
        label = "smoothRms"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "orbPulse")
    val breath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.THINKING -> 1600
                    OrbState.EXECUTING -> 1200
                    OrbState.LISTENING -> 5000
                    else -> 14000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val coreScale by animateFloatAsState(
        targetValue = when (state) {
            OrbState.LISTENING -> 1.04f + smoothRms * 0.14f
            OrbState.SPEAKING -> 1.03f + breath * 0.06f
            OrbState.THINKING -> 0.96f + breath * 0.05f
            OrbState.EXECUTING -> 1.08f
            else -> 1f + breath * 0.025f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.68f),
        label = "coreScale"
    )

    val surfaceColor = MaterialTheme.colorScheme.surface
    val cdText = stringResource(R.string.cd_voice_orb)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = cdText }
            .testTag("voice_orb_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxRadius = this.size.minDimension / 2f

            // Outer ambient glow halo
            val haloAlpha = when (state) {
                OrbState.LISTENING -> 0.34f + smoothRms * 0.25f
                OrbState.SPEAKING -> 0.28f + breath * 0.12f
                OrbState.THINKING -> 0.26f
                OrbState.EXECUTING -> 0.38f
                OrbState.ERROR -> 0.28f
                OrbState.IDLE -> 0.18f + breath * 0.08f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = haloAlpha),
                        secondaryAccent.copy(alpha = haloAlpha * 0.25f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = center
            )

            // Concentric acoustic ripple rings
            val ringCount = if (state == OrbState.LISTENING || state == OrbState.SPEAKING) 3 else 2
            for (i in 0 until ringCount) {
                val baseRadius = maxRadius * (0.60f + i * 0.13f)
                val pulse = if (state == OrbState.LISTENING) {
                    sin(wavePhase + i * 1.4f) * (3.dp.toPx() + smoothRms * 9.dp.toPx())
                } else {
                    breath * (4.dp.toPx() + i * 2.dp.toPx())
                }
                val alpha = (0.28f - i * 0.08f).coerceAtLeast(0.06f)
                drawCircle(
                    color = accentColor.copy(alpha = alpha),
                    radius = (baseRadius + pulse).coerceAtMost(maxRadius - 2.dp.toPx()),
                    center = center,
                    style = Stroke(width = (1.5f - i * 0.3f).dp.toPx())
                )
            }

            // Rotating telemetry ring segments
            rotate(degrees = rotation, pivot = center) {
                val arcRadius = maxRadius * 0.64f
                val arcRect = Size(arcRadius * 2f, arcRadius * 2f)
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val sweep = when (state) {
                    OrbState.THINKING -> 75f
                    OrbState.EXECUTING -> 100f
                    OrbState.LISTENING -> 58f
                    else -> 36f
                }
                val strokeWidth = if (state == OrbState.THINKING || state == OrbState.EXECUTING) 3.dp.toPx() else 2.dp.toPx()
                for (i in 0 until 3) {
                    drawArc(
                        color = (if (i % 2 == 0) accentColor else secondaryAccent).copy(alpha = 0.78f),
                        startAngle = i * 120f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcRect,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                // Orbiting node ticks during active states
                if (state == OrbState.IDLE || state == OrbState.LISTENING || state == OrbState.SPEAKING) {
                    for (t in 0 until 24) {
                        val angleRad = (t * 15.0) * PI / 180.0
                        val outerTick = maxRadius * 0.77f
                        val innerTick = outerTick - if (t % 3 == 0) 6.dp.toPx() else 3.dp.toPx()
                        val tickBoost = if (state == OrbState.LISTENING) {
                            (sin(wavePhase + t * 0.7f).toFloat() * 0.5f + 0.5f) * smoothRms * 5.dp.toPx()
                        } else 0f
                        drawLine(
                            color = accentColor.copy(alpha = if (t % 3 == 0) 0.45f else 0.18f),
                            start = Offset(
                                center.x + (innerTick * cos(angleRad)).toFloat(),
                                center.y + (innerTick * sin(angleRad)).toFloat()
                            ),
                            end = Offset(
                                center.x + ((outerTick + tickBoost) * cos(angleRad)).toFloat(),
                                center.y + ((outerTick + tickBoost) * sin(angleRad)).toFloat()
                            ),
                            strokeWidth = if (t % 3 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Inner glass core disc
            val coreRadius = maxRadius * 0.46f * coreScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.28f),
                        surfaceColor.copy(alpha = 0.96f)
                    ),
                    center = Offset(center.x - coreRadius * 0.25f, center.y - coreRadius * 0.25f),
                    radius = coreRadius * 1.35f
                ),
                radius = coreRadius,
                center = center
            )

            // Crisp luminous rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(accentColor, secondaryAccent),
                    start = Offset(center.x - coreRadius, center.y - coreRadius),
                    end = Offset(center.x + coreRadius, center.y + coreRadius)
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 2.6.dp.toPx())
            )
        }

        // Interactive circular hit area centered on the orb core (well above 48.dp)
        Box(
            modifier = Modifier
                .size(size * 0.62f)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = accentColor),
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            val icon = when (state) {
                OrbState.IDLE -> Icons.Rounded.Mic
                OrbState.LISTENING -> Icons.Rounded.GraphicEq
                OrbState.THINKING -> Icons.Rounded.AutoAwesome
                OrbState.EXECUTING -> Icons.Rounded.RocketLaunch
                OrbState.SPEAKING -> Icons.Rounded.VolumeUp
                OrbState.ERROR -> Icons.Rounded.PriorityHigh
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}
