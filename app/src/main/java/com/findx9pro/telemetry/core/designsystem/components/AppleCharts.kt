package com.findx9pro.telemetry.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.findx9pro.telemetry.core.designsystem.AppleHaptics
import com.findx9pro.telemetry.core.designsystem.AppleTheme
import com.findx9pro.telemetry.core.designsystem.AppleTypography
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Apple Health-style Segmented Control with hairline elevation and X-axis haptic click.
 */
@Composable
fun AppleSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    haptics: AppleHaptics,
    modifier: Modifier = Modifier
) {
    val c = AppleTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.secondaryFill.copy(alpha = 0.65f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) c.elevatedSurface else Color.Transparent)
                    .clickable {
                        if (!selected) {
                            haptics.click()
                            onSelect(idx)
                        }
                    }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = AppleTypography.footnote.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (selected) c.labelPrimary else c.labelSecondary
                )
            }
        }
    }
}

/**
 * Interactive Apple Health-style dual-series Power & Thermal chart with finger scrubbing
 * and Find X9 Pro X-axis linear motor PRIMITIVE_TICK feedback per sample point.
 * Zero-Fallback: renders honest waiting state if fewer than 2 real samples exist.
 */
@Composable
fun AppleScrubbingPowerChart(
    powerPoints: List<Float>,
    tempPoints: List<Float>,
    accentColor: Color,
    thermalColor: Color,
    haptics: AppleHaptics,
    onScrubIndexChange: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AppleTheme.colors
    var scrubIdx by remember { mutableStateOf<Int?>(null) }

    if (powerPoints.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(c.secondaryFill.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "正在采集真实 T1 功率曲线（需 ≥ 2 秒采样）",
                style = AppleTypography.footnote,
                color = c.labelSecondary
            )
        }
        return
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(156.dp)
            .pointerInput(powerPoints.size) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scrubIdx = null
                        onScrubIndexChange(null)
                    },
                    onDragCancel = {
                        scrubIdx = null
                        onScrubIndexChange(null)
                    },
                    onHorizontalDrag = { change, _ ->
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val idx = (frac * (powerPoints.size - 1)).roundToInt()
                        if (idx != scrubIdx) {
                            scrubIdx = idx
                            onScrubIndexChange(idx)
                            haptics.tick()
                        }
                    }
                )
            }
            .pointerInput(powerPoints.size) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val idx = (frac * (powerPoints.size - 1)).roundToInt()
                    scrubIdx = idx
                    onScrubIndexChange(idx)
                    haptics.tick()
                }
            }
    ) {
        val padH = 8.dp.toPx()
        val padV = 14.dp.toPx()
        val plotW = (size.width - padH * 2).coerceAtLeast(1f)
        val plotH = (size.height - padV * 2).coerceAtLeast(1f)

        // Subtle horizontal hairline guides
        for (i in 0..2) {
            val y = padV + (i / 2f) * plotH
            drawLine(
                color = c.separator,
                start = Offset(padH, y),
                end = Offset(size.width - padH, y),
                strokeWidth = 0.7.dp.toPx()
            )
        }

        val minP = (powerPoints.minOrNull() ?: 0f)
        val maxP = (powerPoints.maxOrNull() ?: 1f)
        val spanP = (maxP - minP).coerceAtLeast(1f)

        val coords = powerPoints.mapIndexed { idx, v ->
            val x = padH + (idx.toFloat() / (powerPoints.size - 1)) * plotW
            val y = padV + (1f - ((v - minP) / spanP)) * plotH
            Offset(x, y)
        }

        // Smooth cubic Bezier curve + vertical gradient fill
        val linePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                val prev = coords[i - 1]
                val curr = coords[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, size.height - padV)
            lineTo(coords.first().x, size.height - padV)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.24f), Color.Transparent),
                startY = padV,
                endY = size.height - padV
            )
        )

        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
        )

        // Optional dashed thermal overlay
        if (tempPoints.size >= 2) {
            val minT = (tempPoints.minOrNull() ?: 25f) - 2f
            val maxT = (tempPoints.maxOrNull() ?: 45f) + 2f
            val spanT = (maxT - minT).coerceAtLeast(2f)
            val tempPath = Path()
            tempPoints.forEachIndexed { idx, t ->
                val x = padH + (idx.toFloat() / (tempPoints.size - 1)) * plotW
                val y = padV + (1f - ((t - minT) / spanT)) * plotH
                if (idx == 0) tempPath.moveTo(x, y) else tempPath.lineTo(x, y)
            }
            drawPath(
                path = tempPath,
                color = thermalColor.copy(alpha = 0.85f),
                style = Stroke(
                    width = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            )
        }

        // Active scrub cursor or latest point dot
        val activeIdx = (scrubIdx ?: (coords.size - 1)).coerceIn(0, coords.lastIndex)
        val activePt = coords[activeIdx]
        drawLine(
            color = accentColor.copy(alpha = 0.65f),
            start = Offset(activePt.x, padV),
            end = Offset(activePt.x, size.height - padV),
            strokeWidth = 1.dp.toPx()
        )
        drawCircle(color = accentColor, radius = 5.dp.toPx(), center = activePt)
        drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = activePt)
    }
}

/**
 * 3-Axis IMU real-time oscilloscope (X/Y/Z from UNCALIBRATED accelerometer).
 */
@Composable
fun AppleImuOscilloscope(
    xHistory: List<Float>,
    yHistory: List<Float>,
    zHistory: List<Float>,
    modifier: Modifier = Modifier
) {
    val c = AppleTheme.colors
    if (xHistory.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(c.secondaryFill.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Text("等待 IMU 硬件通道采样...", style = AppleTypography.footnote, color = c.labelSecondary)
        }
        return
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(108.dp)
    ) {
        val midY = size.height / 2f
        drawLine(
            color = c.separator,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 0.7.dp.toPx()
        )

        fun drawAxis(points: List<Float>, color: Color, baseline: Float, range: Float) {
            if (points.size < 2) return
            val path = Path()
            points.forEachIndexed { i, v ->
                val x = (i.toFloat() / (points.size - 1)) * size.width
                val norm = ((v - baseline) / range).coerceIn(-1f, 1f)
                val y = midY - norm * (size.height * 0.42f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = color, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
        }

        drawAxis(xHistory, c.systemBlue, 0f, 12f)
        drawAxis(yHistory, c.systemGreen, 0f, 12f)
        drawAxis(zHistory, c.systemOrange, 9.81f, 12f)
    }
}

/**
 * 9-Channel Spectral Sensor Bar Chart (415nm-680nm + NIR).
 * Strictly Zero-Fallback: displays N/A notice if vendor spectral channel is not yet opened.
 */
@Composable
fun AppleSpectral9ChannelChart(
    channelEnergies: List<Float>?,
    modifier: Modifier = Modifier
) {
    val c = AppleTheme.colors
    val labels = listOf("415", "445", "480", "515", "555", "590", "630", "680", "NIR")
    val barColors = listOf(
        Color(0xFF7B2CBF), Color(0xFF3A86FF), Color(0xFF00B4D8),
        Color(0xFF2EC4B6), Color(0xFF38B000), Color(0xFFFFB703),
        Color(0xFFFB8500), Color(0xFFE63946), Color(0xFF8D99AE)
    )

    if (channelEnergies == null || channelEnergies.size < 9) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(c.secondaryFill.copy(alpha = 0.45f))
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "N/A（9 通道光谱私有 HAL 待 Phase 1 探测绑定 · 零虚构）",
                style = AppleTypography.footnote,
                color = c.labelSecondary,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        val maxV = (channelEnergies.maxOrNull() ?: 1f).coerceAtLeast(1f)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val slot = size.width / labels.size
            val bw = (slot * 0.56f).coerceAtLeast(8.dp.toPx())
            channelEnergies.take(9).forEachIndexed { idx, v ->
                val x = idx * slot + (slot - bw) / 2f
                val bh = ((v / maxV) * (size.height - 6.dp.toPx())).coerceAtLeast(4.dp.toPx())
                drawRoundRect(
                    color = barColors[idx],
                    topLeft = Offset(x, size.height - bh),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            labels.forEach { nm ->
                Text(nm, style = AppleTypography.caption2, color = c.labelSecondary)
            }
        }
    }
}

data class GnssSatellitePoint(
    val svid: String,
    val constellation: String,
    val azimuthDeg: Float,
    val elevationDeg: Float,
    val cn0DbHz: Float,
    val usedInFix: Boolean
)

/**
 * 5-Constellation GNSS Polar Sky Plot (BDS / GPS / GLONASS / Galileo / QZSS).
 * Strictly Zero-Fallback: draws empty calibrated polar reticle when no real fix is active.
 */
@Composable
fun AppleGnssSkyPlot(
    satellites: List<GnssSatellitePoint>,
    haptics: AppleHaptics,
    onSelectSatellite: (GnssSatellitePoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AppleTheme.colors
    var selectedSvid by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .size(196.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(satellites) {
                    detectTapGestures { tap ->
                        if (satellites.isEmpty()) return@detectTapGestures
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = minOf(cx, cy) - 14.dp.toPx()
                        var best: GnssSatellitePoint? = null
                        var bestDist = 36.dp.toPx()
                        satellites.forEach { sat ->
                            val rad = ((sat.azimuthDeg - 90f) * PI / 180.0)
                            val dist = ((90f - sat.elevationDeg) / 90f) * r
                            val sx = cx + (cos(rad) * dist).toFloat()
                            val sy = cy + (sin(rad) * dist).toFloat()
                            val d = hypot(tap.x - sx, tap.y - sy)
                            if (d < bestDist) {
                                bestDist = d
                                best = sat
                            }
                        }
                        best?.let {
                            selectedSvid = it.svid
                            haptics.tick()
                            onSelectSatellite(it)
                        }
                    }
                }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = minOf(cx, cy) - 12.dp.toPx()

            listOf(1f, 0.66f, 0.33f).forEach { frac ->
                drawCircle(
                    color = c.separator,
                    radius = r * frac,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            drawLine(c.separator, Offset(cx - r, cy), Offset(cx + r, cy), 1.dp.toPx())
            drawLine(c.separator, Offset(cx, cy - r), Offset(cx, cy + r), 1.dp.toPx())

            satellites.forEach { sat ->
                val rad = ((sat.azimuthDeg - 90f) * PI / 180.0)
                val dist = ((90f - sat.elevationDeg) / 90f) * r
                val sx = cx + (cos(rad) * dist).toFloat()
                val sy = cy + (sin(rad) * dist).toFloat()
                val satColor = when (sat.constellation) {
                    "BDS" -> c.systemRed
                    "GPS" -> c.systemBlue
                    "GAL" -> c.systemGreen
                    "GLO" -> c.systemOrange
                    else -> c.systemPurple
                }
                val isSel = sat.svid == selectedSvid
                if (isSel) {
                    drawCircle(satColor.copy(alpha = 0.22f), 11.dp.toPx(), Offset(sx, sy))
                }
                drawCircle(satColor, if (isSel) 5.5.dp.toPx() else 4.dp.toPx(), Offset(sx, sy))
            }
        }

        if (satellites.isEmpty()) {
            Text(
                text = "等待真实 GNSS\n星历与定位授权",
                style = AppleTypography.caption2,
                color = c.labelSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Multi-Dimensional Pearson Correlation Matrix (6x6).
 * Strictly Zero-Fallback: shows real sample progress notice when Room WAL has < 30 paired records.
 */
@Composable
fun AppleCorrelationMatrix(
    labels: List<String>,
    matrix: List<List<Float>>?,
    sampleCount: Long,
    haptics: AppleHaptics,
    onCellSelected: (Int, Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AppleTheme.colors
    if (matrix == null || sampleCount < 30L) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.secondaryFill.copy(alpha = 0.45f))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "样本积累中（当前本地 WAL 采样 $sampleCount 条，达 30 组配对样本后自动计算真实 Pearson 相关矩阵）",
                style = AppleTypography.footnote,
                color = c.labelSecondary,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Spacer(Modifier.weight(1.1f))
            labels.forEach { lbl ->
                Text(
                    text = lbl,
                    style = AppleTypography.caption2,
                    color = c.labelSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
            }
        }
        matrix.forEachIndexed { rIdx, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = labels[rIdx],
                    style = AppleTypography.caption2,
                    color = c.labelSecondary,
                    modifier = Modifier.weight(1.1f),
                    maxLines = 1
                )
                row.forEachIndexed { cIdx, rVal ->
                    val alpha = (0.14f + abs(rVal) * 0.56f).coerceIn(0.14f, 0.72f)
                    val bg = when {
                        rIdx == cIdx -> c.secondaryFill.copy(alpha = 0.5f)
                        rVal >= 0f -> c.systemOrange.copy(alpha = alpha)
                        else -> c.systemBlue.copy(alpha = alpha)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(bg)
                            .clickable {
                                haptics.tick()
                                onCellSelected(rIdx, cIdx, rVal)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = String.format("%.2f", rVal),
                            style = AppleTypography.caption2.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (rIdx != cIdx && abs(rVal) > 0.55f) Color.White else c.labelPrimary
                        )
                    }
                }
            }
        }
    }
}
