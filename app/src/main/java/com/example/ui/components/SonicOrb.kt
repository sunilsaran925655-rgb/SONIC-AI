package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.OrbState
import com.example.ui.theme.SonicCyberCyan
import com.example.ui.theme.SonicElectricViolet
import com.example.ui.theme.SonicHotPink
import com.example.ui.theme.SonicLavenderGlow
import com.example.ui.theme.SonicMagentaPulse
import com.example.ui.theme.SonicNeonPink
import com.example.ui.theme.SonicVibrantPurple
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class OrbParticle(
    val orbitRadiusFactor: Float,
    val speed: Float,
    val phase: Float,
    val tiltX: Float,
    val tiltZ: Float,
    val sizeFactor: Float,
    val isPink: Boolean,
)

@Composable
fun SonicOrb(
    state: OrbState,
    modifier: Modifier = Modifier,
    audioLevel: Float = 0f,
    pulseEnabled: Boolean = true,
    size: Dp = 220.dp,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sonic_orb_loop")

    val primaryRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_rotation",
    )

    val secondaryRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orb_rotation_fast",
    )

    val breath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_breath",
    )

    val speakingWave by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 640, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_speaking_wave",
    )

    val targetEnergy = when {
        !pulseEnabled -> 0.1f
        state == OrbState.LISTENING -> 0.45f + (audioLevel.coerceIn(0f, 1f) * 0.85f)
        state == OrbState.THINKING -> 0.85f
        state == OrbState.SPEAKING -> 0.55f + (speakingWave * 0.45f)
        else -> 0.18f + (breath * 0.14f)
    }

    val smoothEnergy by animateFloatAsState(
        targetValue = targetEnergy,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 240f),
        label = "orb_energy",
    )

    val particles = remember {
        listOf(
            OrbParticle(0.68f, 1.0f, 0.3f, 0.65f, 0.25f, 0.017f, true),
            OrbParticle(0.75f, -0.8f, 1.7f, -0.45f, 0.7f, 0.014f, false),
            OrbParticle(0.62f, 1.35f, 2.9f, 0.9f, -0.35f, 0.013f, true),
            OrbParticle(0.82f, 0.65f, 4.1f, -0.8f, -0.6f, 0.015f, false),
            OrbParticle(0.71f, -1.1f, 5.2f, 0.35f, 1.1f, 0.012f, true),
            OrbParticle(0.86f, 0.9f, 0.95f, 1.15f, 0.4f, 0.011f, false),
            OrbParticle(0.65f, -1.4f, 3.6f, -0.25f, -0.95f, 0.016f, false),
            OrbParticle(0.78f, 1.2f, 2.15f, 0.55f, 0.85f, 0.012f, true),
        )
    }

    val speedMultiplier = when (state) {
        OrbState.THINKING -> 2.15f
        OrbState.LISTENING -> 1.5f
        OrbState.SPEAKING -> 1.65f
        OrbState.IDLE -> 1.0f
    }

    val phaseA = primaryRotation * speedMultiplier
    val phaseB = secondaryRotation * if (state == OrbState.THINKING) 1.85f else 1.0f

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = minOf(this.size.width, this.size.height)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = minDim * 0.285f
            val sphereRadius = baseRadius * (1f + (smoothEnergy * 0.08f))

            // 1. Deep Atmospheric Radial Aura
            val auraRadius = minDim * (0.48f + (smoothEnergy * 0.06f))
            val auraColorA = when (state) {
                OrbState.LISTENING -> SonicNeonPink
                OrbState.THINKING -> SonicElectricViolet
                OrbState.SPEAKING -> SonicHotPink
                OrbState.IDLE -> SonicVibrantPurple
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        auraColorA.copy(alpha = (0.34f + smoothEnergy * 0.22f).coerceAtMost(0.62f)),
                        SonicElectricViolet.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = auraRadius,
                ),
                radius = auraRadius,
                center = center,
            )

            // 2. Outer Expanding Harmonic Ripple Rings (Listening / Speaking)
            if (state == OrbState.LISTENING || state == OrbState.SPEAKING || state == OrbState.THINKING) {
                val rippleAlpha = (0.28f + smoothEnergy * 0.35f).coerceAtMost(0.65f)
                drawHarmonicRing(
                    center = center,
                    radius = sphereRadius * (1.28f + (breath * 0.16f)),
                    phase = phaseB,
                    amplitude = minDim * 0.014f * (0.6f + smoothEnergy),
                    lobes = if (state == OrbState.SPEAKING) 7 else 5,
                    color = SonicNeonPink.copy(alpha = rippleAlpha * 0.65f),
                    strokeWidth = minDim * 0.008f,
                )
                drawHarmonicRing(
                    center = center,
                    radius = sphereRadius * (1.42f + ((1f - breath) * 0.15f)),
                    phase = -phaseA,
                    amplitude = minDim * 0.012f * (0.5f + smoothEnergy),
                    lobes = 6,
                    color = SonicElectricViolet.copy(alpha = rippleAlpha * 0.45f),
                    strokeWidth = minDim * 0.0055f,
                )
            }

            // 3. Back halves of 3D Orbital Plasma Rings (depth-sorted behind sphere)
            drawOrbitalRing(
                center = center,
                radiusX = sphereRadius * 1.48f,
                radiusY = sphereRadius * 0.46f,
                tiltRad = 0.38f + sin(phaseA) * 0.08f,
                rotationOffset = phaseA,
                drawFrontHalf = false,
                primaryColor = SonicNeonPink,
                secondaryColor = SonicElectricViolet,
                strokeWidth = minDim * 0.014f,
            )
            drawOrbitalRing(
                center = center,
                radiusX = sphereRadius * 1.38f,
                radiusY = sphereRadius * 0.52f,
                tiltRad = -0.68f + cos(phaseB) * 0.10f,
                rotationOffset = -phaseB,
                drawFrontHalf = false,
                primaryColor = SonicCyberCyan,
                secondaryColor = SonicHotPink,
                strokeWidth = minDim * 0.012f,
            )
            drawOrbitalRing(
                center = center,
                radiusX = sphereRadius * 1.26f,
                radiusY = sphereRadius * 0.38f,
                tiltRad = 1.18f + sin(phaseA * 0.8f) * 0.12f,
                rotationOffset = phaseB * 1.2f,
                drawFrontHalf = false,
                primaryColor = SonicLavenderGlow,
                secondaryColor = SonicMagentaPulse,
                strokeWidth = minDim * 0.009f,
            )

            // 4. Volumetric 3D Glass Core Sphere
            val coreShift = Offset(
                x = center.x + cos(phaseA) * sphereRadius * 0.18f,
                y = center.y + sin(phaseB) * sphereRadius * 0.15f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF280D47),
                        Color(0xFF140626),
                        Color(0xFF0A0314),
                    ),
                    center = center,
                    radius = sphereRadius * 1.05f,
                ),
                radius = sphereRadius,
                center = center,
            )

            // Swirling internal plasma energy layers
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SonicNeonPink.copy(alpha = (0.72f + smoothEnergy * 0.2f).coerceAtMost(0.95f)),
                        SonicMagentaPulse.copy(alpha = 0.42f),
                        Color.Transparent,
                    ),
                    center = Offset(
                        x = center.x - sin(phaseA) * sphereRadius * 0.28f,
                        y = center.y + cos(phaseA * 1.1f) * sphereRadius * 0.24f,
                    ),
                    radius = sphereRadius * 0.85f,
                ),
                radius = sphereRadius * 0.96f,
                center = center,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SonicElectricViolet.copy(alpha = 0.85f),
                        SonicCyberCyan.copy(alpha = 0.35f),
                        Color.Transparent,
                    ),
                    center = coreShift,
                    radius = sphereRadius * 0.82f,
                ),
                radius = sphereRadius * 0.96f,
                center = center,
            )

            // Morphing inner harmonic plasma core
            drawHarmonicBlob(
                center = center,
                radius = sphereRadius * (0.48f + smoothEnergy * 0.12f),
                phase = phaseB,
                amplitude = sphereRadius * (0.09f + smoothEnergy * 0.08f),
                color = SonicLavenderGlow.copy(alpha = 0.55f),
            )

            // Bright radiant heart
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.9f),
                        SonicLavenderGlow.copy(alpha = 0.75f),
                        SonicNeonPink.copy(alpha = 0.35f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = sphereRadius * (0.42f + smoothEnergy * 0.16f),
                ),
                radius = sphereRadius * 0.58f,
                center = center,
            )

            // Rim fresnel glow around sphere edge
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        SonicNeonPink.copy(alpha = 0.95f),
                        SonicVibrantPurple.copy(alpha = 0.8f),
                        SonicLavenderGlow.copy(alpha = 0.95f),
                        SonicCyberCyan.copy(alpha = 0.75f),
                        SonicNeonPink.copy(alpha = 0.95f),
                    ),
                    center = center,
                ),
                radius = sphereRadius,
                center = center,
                style = Stroke(width = minDim * 0.013f),
            )

            // Specular curved glass highlight (gives crisp 3D depth)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = Offset(
                        x = center.x - sphereRadius * 0.34f,
                        y = center.y - sphereRadius * 0.36f,
                    ),
                    radius = sphereRadius * 0.42f,
                ),
                radius = sphereRadius * 0.42f,
                center = Offset(
                    x = center.x - sphereRadius * 0.34f,
                    y = center.y - sphereRadius * 0.36f,
                ),
            )

            // 5. Front halves of 3D Orbital Plasma Rings (in front of sphere)
            drawOrbitalRing(
                center = center,
                radiusX = sphereRadius * 1.48f,
                radiusY = sphereRadius * 0.46f,
                tiltRad = 0.38f + sin(phaseA) * 0.08f,
                rotationOffset = phaseA,
                drawFrontHalf = true,
                primaryColor = SonicNeonPink,
                secondaryColor = SonicElectricViolet,
                strokeWidth = minDim * 0.015f,
            )
            drawOrbitalRing(
                center = center,
                radiusX = sphereRadius * 1.38f,
                radiusY = sphereRadius * 0.52f,
                tiltRad = -0.68f + cos(phaseB) * 0.10f,
                rotationOffset = -phaseB,
                drawFrontHalf = true,
                primaryColor = SonicCyberCyan,
                secondaryColor = SonicHotPink,
                strokeWidth = minDim * 0.013f,
            )
            drawOrbitalRing(
                center = center,
                radiusX = sphereRadius * 1.26f,
                radiusY = sphereRadius * 0.38f,
                tiltRad = 1.18f + sin(phaseA * 0.8f) * 0.12f,
                rotationOffset = phaseB * 1.2f,
                drawFrontHalf = true,
                primaryColor = SonicLavenderGlow,
                secondaryColor = SonicMagentaPulse,
                strokeWidth = minDim * 0.010f,
            )

            // 6. Orbiting Neon Stardust Particles
            particles.forEach { p ->
                val angle = phaseA * p.speed + p.phase
                val orbitR = sphereRadius * (p.orbitRadiusFactor + 0.85f)
                val x0 = cos(angle) * orbitR
                val y0 = sin(angle) * orbitR * cos(p.tiltX)
                val zDepth = sin(angle) * sin(p.tiltX)
                val rotX = x0 * cos(p.tiltZ) - y0 * sin(p.tiltZ)
                val rotY = x0 * sin(p.tiltZ) + y0 * cos(p.tiltZ)

                val depthScale = (0.72f + (zDepth + 1f) * 0.25f)
                val dotRadius = minDim * p.sizeFactor * depthScale
                val particleCenter = Offset(center.x + rotX, center.y + rotY)
                val particleColor = if (p.isPink) SonicNeonPink else SonicLavenderGlow
                val alpha = (0.45f + (zDepth + 1f) * 0.27f).coerceIn(0.35f, 0.98f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = alpha),
                            particleColor.copy(alpha = alpha * 0.8f),
                            Color.Transparent,
                        ),
                        center = particleCenter,
                        radius = dotRadius * 3.0f,
                    ),
                    radius = dotRadius * 3.0f,
                    center = particleCenter,
                )
            }
        }
    }
}

private fun DrawScope.drawOrbitalRing(
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    tiltRad: Float,
    rotationOffset: Float,
    drawFrontHalf: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    strokeWidth: Float,
) {
    val startAngle = if (drawFrontHalf) 0.0 else PI
    val endAngle = if (drawFrontHalf) PI else 2 * PI
    val steps = 40
    val path = Path()
    val cosT = cos(tiltRad)
    val sinT = sin(tiltRad)

    for (i in 0..steps) {
        val theta = startAngle + (endAngle - startAngle) * (i.toDouble() / steps.toDouble())
        val ex = (cos(theta) * radiusX).toFloat()
        val ey = (sin(theta) * radiusY).toFloat()
        val px = center.x + ex * cosT - ey * sinT
        val py = center.y + ex * sinT + ey * cosT
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }

    val glowAlpha = if (drawFrontHalf) 0.36f else 0.16f
    val coreAlpha = if (drawFrontHalf) 0.92f else 0.42f

    // Outer neon glow pass
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(
                primaryColor.copy(alpha = glowAlpha),
                secondaryColor.copy(alpha = glowAlpha),
            ),
            start = Offset(center.x - radiusX, center.y),
            end = Offset(center.x + radiusX, center.y),
        ),
        style = Stroke(width = strokeWidth * 2.8f, cap = StrokeCap.Round),
    )

    // Crisp luminous ribbon pass
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(
                primaryColor.copy(alpha = coreAlpha),
                Color.White.copy(alpha = if (drawFrontHalf) 0.85f else 0.3f),
                secondaryColor.copy(alpha = coreAlpha),
            ),
            start = Offset(
                center.x + cos(rotationOffset) * radiusX,
                center.y + sin(rotationOffset) * radiusY,
            ),
            end = Offset(
                center.x - cos(rotationOffset) * radiusX,
                center.y - sin(rotationOffset) * radiusY,
            ),
        ),
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawHarmonicRing(
    center: Offset,
    radius: Float,
    phase: Float,
    amplitude: Float,
    lobes: Int,
    color: Color,
    strokeWidth: Float,
) {
    val steps = 72
    val path = Path()
    for (i in 0..steps) {
        val theta = (2 * PI) * (i.toDouble() / steps.toDouble())
        val wave = sin(theta * lobes + phase).toFloat() * amplitude
        val r = radius + wave
        val px = center.x + (cos(theta) * r).toFloat()
        val py = center.y + (sin(theta) * r).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth),
    )
}

private fun DrawScope.drawHarmonicBlob(
    center: Offset,
    radius: Float,
    phase: Float,
    amplitude: Float,
    color: Color,
) {
    val steps = 48
    val path = Path()
    for (i in 0..steps) {
        val theta = (2 * PI) * (i.toDouble() / steps.toDouble())
        val wave = (sin(theta * 3 + phase) + cos(theta * 2 - phase * 1.4f)).toFloat() * 0.5f * amplitude
        val r = radius + wave
        val px = center.x + (cos(theta) * r).toFloat()
        val py = center.y + (sin(theta) * r).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path = path, color = color)
}
