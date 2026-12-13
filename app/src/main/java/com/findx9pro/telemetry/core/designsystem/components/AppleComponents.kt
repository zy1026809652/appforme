package com.findx9pro.telemetry.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.findx9pro.telemetry.core.database.entity.MetricRegistryEntity
import com.findx9pro.telemetry.core.designsystem.AppleShapes
import com.findx9pro.telemetry.core.designsystem.AppleTheme
import com.findx9pro.telemetry.core.designsystem.AppleTypography

@Composable
fun AppleTierBadge(
    tier: String,
    onClick: (() -> Unit)? = null
) {
    val c = AppleTheme.colors
    val tint = when (tier) {
        "T1" -> c.systemGreen
        "T2" -> c.systemBlue
        "T3" -> c.systemOrange
        else -> c.systemPurple
    }
    Box(
        modifier = Modifier
            .clip(AppleShapes.chip)
            .background(tint.copy(alpha = 0.14f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = tier,
            style = AppleTypography.caption2,
            color = tint
        )
    }
}

@Composable
fun AppleMetricCard(
    title: String,
    value: String,
    unit: String,
    tier: String,
    accentColor: Color,
    subtitle: String? = null,
    sparkline: List<Float> = emptyList(),
    onTierClick: () -> Unit,
    onCardClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = AppleTheme.colors
    Surface(
        shape = AppleShapes.cardLarge,
        color = c.cardSurface,
        border = BorderStroke(0.5.dp, c.glassBorder),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, style = AppleTypography.headline, color = accentColor)
                AppleTierBadge(tier = tier, onClick = onTierClick)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = value,
                        style = AppleTypography.metricHero,
                        color = c.labelPrimary
                    )
                    if (unit.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = unit,
                            style = AppleTypography.metricUnit,
                            color = c.labelSecondary,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }
                if (sparkline.size >= 2) {
                    MiniSparkline(
                        points = sparkline,
                        color = accentColor,
                        modifier = Modifier
                            .width(88.dp)
                            .height(34.dp)
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = subtitle, style = AppleTypography.footnote, color = c.labelSecondary)
            }
        }
    }
}

@Composable
fun MiniSparkline(
    points: List<Float>,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val min = points.minOrNull() ?: 0f
        val max = points.maxOrNull() ?: 1f
        val range = (max - min).takeIf { it > 0.0001f } ?: 1f
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)
        val path = Path()
        points.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - ((v - min) / range) * (size.height - 6f) - 3f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = color, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
    }
}

@Composable
fun AppleGroupedSection(
    header: String? = null,
    title: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = AppleTheme.colors
    val sectionHeader = title ?: header
    Column(modifier = modifier.fillMaxWidth()) {
        if (!sectionHeader.isNullOrBlank()) {
            Text(
                text = sectionHeader,
                style = AppleTypography.footnote,
                color = c.labelSecondary,
                modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
            )
        }
        Surface(
            shape = AppleShapes.cardMedium,
            color = c.cardSurface,
            border = BorderStroke(0.5.dp, c.glassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                style = AppleTypography.caption2,
                color = c.labelSecondary,
                modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp)
            )
        }
    }
}

@Composable
fun AppleHairlineDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        thickness = 0.5.dp,
        color = AppleTheme.colors.separator
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TierProvenanceSheet(
    metricId: String,
    title: String,
    tier: String,
    sourceApi: String,
    availability: String,
    precisionNote: String,
    onDismiss: () -> Unit
) {
    val c = AppleTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.elevatedSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "$metricId · $title", style = AppleTypography.headline, color = c.labelPrimary)
                AppleTierBadge(tier = tier)
            }
            AppleGroupedSection {
                ProvenanceRow("真值等级", when (tier) {
                    "T1" -> "T1 · 硬件/内核直读（端侧绝对真值）"
                    "T2" -> "T2 · 确定性物理/统计派生"
                    "T3" -> "T3 · 间接代理/需外部基准标定"
                    else -> "T4 · 系统受限/需 Shizuku 特权"
                })
                AppleHairlineDivider()
                ProvenanceRow("数据来源 API / 路径", sourceApi)
                AppleHairlineDivider()
                ProvenanceRow("当前设备可用性", availability)
                AppleHairlineDivider()
                ProvenanceRow("精度边界与防失真说明", precisionNote)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TierProvenanceSheet(
    metric: MetricRegistryEntity,
    onDismiss: () -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onToggleHide: (Boolean) -> Unit
) {
    val c = AppleTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.elevatedSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${metric.metricId} · ${metric.title}",
                    style = AppleTypography.headline,
                    color = c.labelPrimary
                )
                AppleTierBadge(tier = metric.defaultTier)
            }
            AppleGroupedSection {
                ProvenanceRow("真值等级", when (metric.defaultTier) {
                    "T1" -> "T1 · 硬件/内核直读（端侧绝对真值）"
                    "T2" -> "T2 · 确定性物理/统计派生"
                    "T3" -> "T3 · 间接代理/需外部基准标定"
                    else -> "T4 · 系统受限/需 Shizuku 特权"
                })
                AppleHairlineDivider()
                ProvenanceRow("数据来源 API / 路径", metric.sourceApi)
                AppleHairlineDivider()
                ProvenanceRow("当前设备可用性", metric.availabilityStatus)
                AppleHairlineDivider()
                ProvenanceRow("精度边界与防失真说明", metric.precisionNote)
                AppleHairlineDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("置顶此指标", style = AppleTypography.subheadline, color = c.labelPrimary)
                    Switch(checked = metric.isPinnedSummary, onCheckedChange = onTogglePin)
                }
                AppleHairlineDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("隐藏此指标", style = AppleTypography.subheadline, color = c.labelPrimary)
                    Switch(checked = metric.isHiddenByUser, onCheckedChange = onToggleHide)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ProvenanceRow(label: String, value: String) {
    val c = AppleTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(text = label, style = AppleTypography.caption2, color = c.labelSecondary)
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = value, style = AppleTypography.subheadline, color = c.labelPrimary)
    }
}
