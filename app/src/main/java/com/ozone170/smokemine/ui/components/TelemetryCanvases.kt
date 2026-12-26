package com.ozone170.smokemine.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozone170.smokemine.data.GasSample
import com.ozone170.smokemine.data.SentrySectorTrigger
import com.ozone170.smokemine.data.SentryState
import com.ozone170.smokemine.data.SerialCommands
import com.ozone170.smokemine.ui.theme.MineColors
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
fun DualRadarCanvas(
    dfCm: Int?,
    drCm: Int?,
    stopCm: Int,
    servoAngleDeg: Int,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val animatedAngle by animateFloatAsState(
        targetValue = servoAngleDeg.toFloat(),
        animationSpec = tween(durationMillis = 280),
        label = "servo_angle"
    )
    val animatedDf by animateFloatAsState(
        targetValue = (dfCm ?: 0).coerceIn(0, 400).toFloat(),
        animationSpec = tween(durationMillis = 250),
        label = "df_anim"
    )
    val animatedDr by animateFloatAsState(
        targetValue = (drCm ?: 0).coerceIn(0, 400).toFloat(),
        animationSpec = tween(durationMillis = 250),
        label = "dr_anim"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = min(cx, cy) - 18.dp.toPx()
        if (maxR <= 20f) return@Canvas

        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
        val ringRadii = listOf(100f, 200f, 300f, 400f)

        // Concentric 100cm..400cm rings
        for (cm in ringRadii) {
            val r = maxR * (cm / 400f)
            drawCircle(
                color = MineColors.BorderSubtle,
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx(), pathEffect = dash)
            )
            val label = if (cm == 400f) "4m" else "${cm.toInt()}"
            val measured = textMeasurer.measure(
                label,
                style = TextStyle(
                    color = MineColors.TextSecondary.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            )
            drawText(
                measured,
                topLeft = Offset(cx + 4.dp.toPx(), cy - r + 2.dp.toPx())
            )
        }

        // Crosshair axes
        drawLine(
            color = MineColors.BorderSubtle.copy(alpha = 0.55f),
            start = Offset(cx - maxR, cy),
            end = Offset(cx + maxR, cy),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = MineColors.BorderSubtle.copy(alpha = 0.55f),
            start = Offset(cx, cy - maxR),
            end = Offset(cx, cy + maxR),
            strokeWidth = 1.dp.toPx()
        )

        // Caution arc (amber) and stop/rearStop arcs (red)
        val cautionR = maxR * (SerialCommands.cautionCm(stopCm) / 400f)
        val frontStopR = maxR * (stopCm / 400f)
        val rearStopR = maxR * (SerialCommands.rearStopCm(stopCm) / 400f)

        drawArc(
            color = MineColors.WarnAmber.copy(alpha = 0.55f),
            startAngle = -165f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - cautionR, cy - cautionR),
            size = Size(cautionR * 2f, cautionR * 2f),
            style = Stroke(width = 1.2.dp.toPx(), pathEffect = dash)
        )
        drawArc(
            color = MineColors.WarnAmber.copy(alpha = 0.55f),
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - cautionR, cy - cautionR),
            size = Size(cautionR * 2f, cautionR * 2f),
            style = Stroke(width = 1.2.dp.toPx(), pathEffect = dash)
        )

        drawArc(
            color = MineColors.HazardRed.copy(alpha = 0.75f),
            startAngle = -165f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - frontStopR, cy - frontStopR),
            size = Size(frontStopR * 2f, frontStopR * 2f),
            style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash)
        )
        drawArc(
            color = MineColors.HazardRed.copy(alpha = 0.75f),
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - rearStopR, cy - rearStopR),
            size = Size(rearStopR * 2f, rearStopR * 2f),
            style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash)
        )

        // Front sweeping cone (UP, Cyan) oriented to servoAngleDeg
        val coneHalfSweep = 22f
        val frontCenterDeg = -animatedAngle // 90->-90 (UP), 150->-150 (Left), 30->-30 (Right)
        val frontDistR = maxR * (animatedDf / 400f)
        if (dfCm != null && frontDistR > 4f) {
            drawArc(
                brush = Brush.radialGradient(
                    colors = listOf(
                        MineColors.AccentCyan.copy(alpha = 0.48f),
                        MineColors.AccentCyan.copy(alpha = 0.08f)
                    ),
                    center = Offset(cx, cy),
                    radius = frontDistR
                ),
                startAngle = frontCenterDeg - coneHalfSweep,
                sweepAngle = coneHalfSweep * 2f,
                useCenter = true,
                topLeft = Offset(cx - frontDistR, cy - frontDistR),
                size = Size(frontDistR * 2f, frontDistR * 2f)
            )
            drawArc(
                color = MineColors.AccentCyan,
                startAngle = frontCenterDeg - coneHalfSweep,
                sweepAngle = coneHalfSweep * 2f,
                useCenter = false,
                topLeft = Offset(cx - frontDistR, cy - frontDistR),
                size = Size(frontDistR * 2f, frontDistR * 2f),
                style = Stroke(width = 2.dp.toPx())
            )
        } else {
            // Subtle sweep outline while awaiting reading
            drawArc(
                color = MineColors.AccentCyan.copy(alpha = 0.25f),
                startAngle = frontCenterDeg - coneHalfSweep,
                sweepAngle = coneHalfSweep * 2f,
                useCenter = true,
                topLeft = Offset(cx - maxR * 0.55f, cy - maxR * 0.55f),
                size = Size(maxR * 1.1f, maxR * 1.1f),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Rear sweeping cone (DOWN, Indigo)
        val rearCenterDeg = animatedAngle // 90->+90 (DOWN)
        val rearDistR = maxR * (animatedDr / 400f)
        if (drCm != null && rearDistR > 4f) {
            drawArc(
                brush = Brush.radialGradient(
                    colors = listOf(
                        MineColors.AccentIndigo.copy(alpha = 0.46f),
                        MineColors.AccentIndigo.copy(alpha = 0.08f)
                    ),
                    center = Offset(cx, cy),
                    radius = rearDistR
                ),
                startAngle = rearCenterDeg - coneHalfSweep,
                sweepAngle = coneHalfSweep * 2f,
                useCenter = true,
                topLeft = Offset(cx - rearDistR, cy - rearDistR),
                size = Size(rearDistR * 2f, rearDistR * 2f)
            )
            drawArc(
                color = MineColors.AccentIndigo,
                startAngle = rearCenterDeg - coneHalfSweep,
                sweepAngle = coneHalfSweep * 2f,
                useCenter = false,
                topLeft = Offset(cx - rearDistR, cy - rearDistR),
                size = Size(rearDistR * 2f, rearDistR * 2f),
                style = Stroke(width = 2.dp.toPx())
            )
        } else {
            drawArc(
                color = MineColors.AccentIndigo.copy(alpha = 0.25f),
                startAngle = rearCenterDeg - coneHalfSweep,
                sweepAngle = coneHalfSweep * 2f,
                useCenter = true,
                topLeft = Offset(cx - maxR * 0.55f, cy - maxR * 0.55f),
                size = Size(maxR * 1.1f, maxR * 1.1f),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Top-down robot silhouette in center
        val bodyW = 24.dp.toPx()
        val bodyH = 34.dp.toPx()
        drawRoundRect(
            color = MineColors.SurfaceElevated,
            topLeft = Offset(cx - bodyW / 2f, cy - bodyH / 2f),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        drawRoundRect(
            color = MineColors.TextPrimary.copy(alpha = 0.7f),
            topLeft = Offset(cx - bodyW / 2f, cy - bodyH / 2f),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = Stroke(width = 1.5.dp.toPx())
        )
        // Front bumper indicator (Cyan) & Back bumper indicator (Indigo)
        drawLine(
            color = MineColors.AccentCyan,
            start = Offset(cx - bodyW * 0.35f, cy - bodyH / 2f + 2.dp.toPx()),
            end = Offset(cx + bodyW * 0.35f, cy - bodyH / 2f + 2.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = MineColors.AccentIndigo,
            start = Offset(cx - bodyW * 0.35f, cy + bodyH / 2f - 2.dp.toPx()),
            end = Offset(cx + bodyW * 0.35f, cy + bodyH / 2f - 2.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun DualGasTrendChart(
    samples: List<GasSample>,
    baseFront: Int?,
    baseRear: Int?,
    warnDelta: Int,
    hazDelta: Int,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxSize()) {
        val left = 8.dp.toPx()
        val top = 10.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val bottom = size.height - 10.dp.toPx()
        val chartW = right - left
        val chartH = bottom - top
        if (chartW <= 0f || chartH <= 0f) return@Canvas

        // Background horizontal grid lines
        for (i in 0..2) {
            val y = top + chartH * (i / 2f)
            drawLine(
                color = MineColors.BorderSubtle,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        if (samples.isEmpty()) {
            val emptyMsg = textMeasurer.measure(
                "Awaiting GF / GR telemetry…",
                style = TextStyle(color = MineColors.TextSecondary, fontSize = 12.sp)
            )
            drawText(
                emptyMsg,
                topLeft = Offset(
                    left + (chartW - emptyMsg.size.width) / 2f,
                    top + (chartH - emptyMsg.size.height) / 2f
                )
            )
            return@Canvas
        }

        val refBase = baseFront ?: baseRear
        val warnLineVal = refBase?.plus(warnDelta)
        val hazLineVal = refBase?.plus(hazDelta)

        var minV = samples.minOf { min(it.gf, it.gr) }
        var maxV = samples.maxOf { max(it.gf, it.gr) }
        warnLineVal?.let {
            minV = min(minV, it)
            maxV = max(maxV, it)
        }
        hazLineVal?.let {
            minV = min(minV, it)
            maxV = max(maxV, it)
        }

        val rawSpan = max(25, maxV - minV)
        val yMin = minV - rawSpan * 0.12f
        val yMax = maxV + rawSpan * 0.12f
        val span = max(1f, yMax - yMin)

        fun yFor(v: Int): Float = (bottom - ((v - yMin) / span) * chartH).coerceIn(top, bottom)

        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
        warnLineVal?.let { w ->
            val y = yFor(w)
            drawLine(
                color = MineColors.WarnAmber,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = dash
            )
            val txt = textMeasurer.measure(
                "WARN",
                style = TextStyle(
                    color = MineColors.WarnAmber,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(txt, topLeft = Offset(right - txt.size.width - 2.dp.toPx(), max(top, y - txt.size.height - 2.dp.toPx())))
        }

        hazLineVal?.let { h ->
            val y = yFor(h)
            drawLine(
                color = MineColors.HazardRed,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = dash
            )
            val txt = textMeasurer.measure(
                "HAZ!",
                style = TextStyle(
                    color = MineColors.HazardRed,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(txt, topLeft = Offset(right - txt.size.width - 2.dp.toPx(), max(top, y - txt.size.height - 2.dp.toPx())))
        }

        val maxPoints = 60
        val count = samples.size
        val stepX = chartW / (maxPoints - 1).coerceAtLeast(1)
        val startX = if (count == 1) right else right - (count - 1) * stepX

        fun drawSeries(values: List<Int>, color: Color) {
            val linePath = Path()
            val fillPath = Path()
            var lastX = startX
            var lastY = yFor(values.first())
            values.forEachIndexed { i, v ->
                val x = if (count == 1) right else startX + i * stepX
                val y = yFor(v)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, bottom)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                lastX = x
                lastY = y
            }
            fillPath.lineTo(lastX, bottom)
            fillPath.close()

            if (count > 1) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.25f), color.copy(alpha = 0.02f)),
                        startY = top,
                        endY = bottom
                    )
                )
                drawPath(
                    path = linePath,
                    color = color,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            drawCircle(color = color, radius = 3.5.dp.toPx(), center = Offset(lastX, lastY))
        }

        drawSeries(samples.map { it.gr }, MineColors.AccentIndigo)
        drawSeries(samples.map { it.gf }, MineColors.AccentCyan)
    }
}

@Composable
fun SentryRoomMapCanvas(
    sentryState: SentryState,
    activeSweepIsFront: Boolean,
    activeSweepAngleDeg: Int,
    triggeredSector: SentrySectorTrigger?,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val pulseTransition = rememberInfiniteTransition(label = "sector_pulse")
    val flashAlpha by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(380),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sector_flash"
    )

    data class SectorSpec(
        val isFront: Boolean,
        val angleDeg: Int,
        val startCanvasDeg: Float,
        val sweepDeg: Float,
        val shortLabel: String
    )

    val sectors = listOf(
        SectorSpec(true, 150, -180f, 60f, "F 150°\nLeft"),
        SectorSpec(true, 90, -120f, 60f, "F 90°\nCenter"),
        SectorSpec(true, 30, -60f, 60f, "F 30°\nRight"),
        SectorSpec(false, 30, 0f, 60f, "R 30°"),
        SectorSpec(false, 90, 60f, 60f, "R 90°"),
        SectorSpec(false, 150, 120f, 60f, "R 150°")
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = min(cx, cy) - 10.dp.toPx()
        if (radius <= 24f) return@Canvas

        val arcSize = Size(radius * 2f, radius * 2f)
        val topLeft = Offset(cx - radius, cy - radius)

        for (sector in sectors) {
            val isTriggered = triggeredSector != null &&
                triggeredSector.isFront == sector.isFront &&
                triggeredSector.angleDeg == sector.angleDeg

            val isSweepingHere = sentryState == SentryState.ARMED &&
                activeSweepIsFront == sector.isFront &&
                activeSweepAngleDeg == sector.angleDeg

            val fillColor = when {
                isTriggered -> MineColors.HazardRed.copy(alpha = flashAlpha)
                isSweepingHere -> MineColors.SentryViolet.copy(alpha = 0.34f)
                sentryState == SentryState.CALIBRATING -> MineColors.WarnAmber.copy(alpha = 0.14f)
                else -> MineColors.SurfaceElevated
            }
            val borderColor = when {
                isTriggered -> MineColors.HazardRed
                isSweepingHere -> MineColors.SentryViolet
                else -> MineColors.BorderSubtle
            }

            drawArc(
                color = fillColor,
                startAngle = sector.startCanvasDeg,
                sweepAngle = sector.sweepDeg,
                useCenter = true,
                topLeft = topLeft,
                size = arcSize
            )
            drawArc(
                color = borderColor,
                startAngle = sector.startCanvasDeg,
                sweepAngle = sector.sweepDeg,
                useCenter = true,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = if (isTriggered || isSweepingHere) 2.dp.toPx() else 1.dp.toPx())
            )

            // Wedge label + distance if triggered
            val midRad = Math.toRadians((sector.startCanvasDeg + sector.sweepDeg / 2f).toDouble())
            val labelR = radius * 0.64f
            val lx = cx + (labelR * cos(midRad)).toFloat()
            val ly = cy + (labelR * sin(midRad)).toFloat()

            val textContent = if (isTriggered) {
                "${sector.shortLabel}\n${triggeredSector!!.distanceCm} cm"
            } else {
                sector.shortLabel
            }

            val measured = textMeasurer.measure(
                text = textContent,
                style = TextStyle(
                    color = if (isTriggered) Color.White else MineColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = if (isTriggered) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
            )
            drawText(
                measured,
                topLeft = Offset(lx - measured.size.width / 2f, ly - measured.size.height / 2f)
            )
        }

        // Center robot hub circle
        drawCircle(
            color = MineColors.BgCanvas,
            radius = radius * 0.24f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = if (sentryState == SentryState.INTRUDER) MineColors.HazardRed else MineColors.SentryViolet,
            radius = radius * 0.24f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )
        val hubLabel = textMeasurer.measure(
            text = "SCOUT",
            style = TextStyle(
                color = MineColors.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        )
        drawText(
            hubLabel,
            topLeft = Offset(cx - hubLabel.size.width / 2f, cy - hubLabel.size.height / 2f)
        )
    }
}
