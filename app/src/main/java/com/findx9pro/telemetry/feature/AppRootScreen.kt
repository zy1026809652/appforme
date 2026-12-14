package com.findx9pro.telemetry.feature

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.findx9pro.telemetry.CalibrationUiState
import com.findx9pro.telemetry.LiveBatteryT1
import com.findx9pro.telemetry.LiveImuT1
import com.findx9pro.telemetry.LiveLightT1
import com.findx9pro.telemetry.ThemeMode
import com.findx9pro.telemetry.core.analytics.LabMetricAction
import com.findx9pro.telemetry.core.analytics.MetricLiveStatus
import com.findx9pro.telemetry.core.analytics.OtaDiffReport
import com.findx9pro.telemetry.core.analytics.ResolvedMetricReading
import com.findx9pro.telemetry.core.analytics.RuleAlertEvent
import com.findx9pro.telemetry.core.capability.DeviceCapabilityManifest
import com.findx9pro.telemetry.core.collectors.DisplayUsageSnapshot
import com.findx9pro.telemetry.core.collectors.LiveAcousticSnapshot
import com.findx9pro.telemetry.core.collectors.LiveGnssSnapshot
import com.findx9pro.telemetry.core.collectors.LiveRadioSnapshot
import com.findx9pro.telemetry.core.collectors.ShizukuSocSnapshot
import com.findx9pro.telemetry.core.database.entity.CapabilitySnapshotEntity
import com.findx9pro.telemetry.core.database.entity.MetricRegistryEntity
import com.findx9pro.telemetry.core.designsystem.AppleHaptics
import com.findx9pro.telemetry.core.designsystem.AppleShapes
import com.findx9pro.telemetry.core.designsystem.AppleTheme
import com.findx9pro.telemetry.core.designsystem.AppleTypography
import com.findx9pro.telemetry.core.designsystem.components.AppleCorrelationMatrix
import com.findx9pro.telemetry.core.designsystem.components.AppleGnssSkyPlot
import com.findx9pro.telemetry.core.designsystem.components.AppleGroupedSection
import com.findx9pro.telemetry.core.designsystem.components.AppleHairlineDivider
import com.findx9pro.telemetry.core.designsystem.components.AppleImuOscilloscope
import com.findx9pro.telemetry.core.designsystem.components.AppleMetricCard
import com.findx9pro.telemetry.core.designsystem.components.AppleScrubbingPowerChart
import com.findx9pro.telemetry.core.designsystem.components.AppleSegmentedControl
import com.findx9pro.telemetry.core.designsystem.components.AppleSpectral9ChannelChart
import com.findx9pro.telemetry.core.designsystem.components.AppleTierBadge
import com.findx9pro.telemetry.core.designsystem.components.GnssSatellitePoint
import com.findx9pro.telemetry.core.nativebridge.UfsDirectIoResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class NavTab(val label: String, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRootScreen(
    metrics: List<MetricRegistryEntity>,
    resolvedMetrics: Map<String, ResolvedMetricReading>,
    manifest: DeviceCapabilityManifest?,
    liveBattery: LiveBatteryT1,
    liveImu: LiveImuT1,
    liveLight: LiveLightT1,
    liveRadio: LiveRadioSnapshot,
    liveGnss: LiveGnssSnapshot,
    liveAcoustic: LiveAcousticSnapshot,
    displayUsage: DisplayUsageSnapshot,
    shizukuSoc: ShizukuSocSnapshot,
    ufsBench: UfsDirectIoResult?,
    isBenchmarking: Boolean,
    ruleAlerts: List<RuleAlertEvent>,
    pearsonMatrix: List<List<Float>>?,
    otaDiff: OtaDiffReport,
    lanServerUrl: String?,
    calibration: CalibrationUiState,
    themeMode: ThemeMode,
    hideUnavailable: Boolean,
    sampleCount: Long,
    snapshots: List<CapabilitySnapshotEntity>,
    isProbing: Boolean,
    onRescan: () -> Unit,
    onExportManifest: () -> Unit,
    onExportCsv: () -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onRequestShizuku: () -> Unit,
    onRunUfsBenchmark: () -> Unit,
    onToggleLanServer: () -> Unit,
    onTriggerIrTest: () -> Unit,
    onRecordMetricSnapshot: (MetricRegistryEntity, ResolvedMetricReading) -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onToggleHide: (String, Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onHideUnavailableChange: (Boolean) -> Unit,
    onCalibrationChange: (CalibrationUiState) -> Unit
) {
    val context = LocalContext.current
    val haptics = remember { AppleHaptics(context) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeMetricId by remember { mutableStateOf<String?>(null) }

    val tabs = listOf(
        NavTab("概览", Icons.Default.Favorite),
        NavTab("实时", Icons.Default.Bolt),
        NavTab("洞察", Icons.Default.Insights),
        NavTab("实验室", Icons.Default.Science),
        NavTab("设备", Icons.Default.PhoneAndroid)
    )

    val c = AppleTheme.colors

    Scaffold(
        containerColor = c.groupedBackground,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = AppleShapes.floatingBar,
                    color = c.glassSurface,
                    border = BorderStroke(0.5.dp, c.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = idx == selectedTab
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(if (selected) c.systemBlue.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable {
                                        haptics.click()
                                        selectedTab = idx
                                    }
                                    .padding(vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) c.systemBlue else c.labelSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    style = AppleTypography.caption2,
                                    color = if (selected) c.systemBlue else c.labelSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (selectedTab) {
                0 -> SummaryTab(
                    liveBattery = liveBattery,
                    liveLight = liveLight,
                    liveRadio = liveRadio,
                    liveAcoustic = liveAcoustic,
                    shizukuSoc = shizukuSoc,
                    ruleAlerts = ruleAlerts,
                    calibration = calibration,
                    hideUnavailable = hideUnavailable,
                    sampleCount = sampleCount,
                    metrics = metrics,
                    resolvedMetrics = resolvedMetrics,
                    haptics = haptics,
                    onOpenMetric = { id ->
                        haptics.tick()
                        activeMetricId = id
                    },
                    onOpenLiveTab = {
                        haptics.click()
                        selectedTab = 1
                    }
                )
                1 -> LiveTab(
                    liveImu = liveImu,
                    liveLight = liveLight,
                    liveRadio = liveRadio,
                    liveGnss = liveGnss,
                    liveAcoustic = liveAcoustic,
                    ufsBench = ufsBench,
                    isBenchmarking = isBenchmarking,
                    calibration = calibration,
                    manifest = manifest,
                    haptics = haptics,
                    onRunUfsBenchmark = onRunUfsBenchmark,
                    onBadgeClick = { id ->
                        haptics.tick()
                        activeMetricId = id
                    }
                )
                2 -> InsightsTab(
                    sampleCount = sampleCount,
                    liveBattery = liveBattery,
                    displayUsage = displayUsage,
                    pearsonMatrix = pearsonMatrix,
                    haptics = haptics,
                    onBadgeClick = { id ->
                        haptics.tick()
                        activeMetricId = id
                    }
                )
                3 -> LabCatalogTab(
                    metrics = metrics,
                    resolvedMetrics = resolvedMetrics,
                    hideUnavailable = hideUnavailable,
                    shizukuGranted = shizukuSoc.shizukuGranted,
                    haptics = haptics,
                    onSelectMetric = { m ->
                        haptics.tick()
                        activeMetricId = m.metricId
                    }
                )
                4 -> DeviceTab(
                    manifest = manifest,
                    snapshots = snapshots,
                    otaDiff = otaDiff,
                    lanServerUrl = lanServerUrl,
                    isProbing = isProbing,
                    themeMode = themeMode,
                    hideUnavailable = hideUnavailable,
                    calibration = calibration,
                    haptics = haptics,
                    onRescan = onRescan,
                    onExportManifest = onExportManifest,
                    onExportCsv = onExportCsv,
                    onRequestRuntimePermissions = onRequestRuntimePermissions,
                    onRequestShizuku = onRequestShizuku,
                    onToggleLanServer = onToggleLanServer,
                    onThemeModeChange = onThemeModeChange,
                    onHideUnavailableChange = onHideUnavailableChange,
                    onCalibrationChange = onCalibrationChange
                )
            }
        }
    }

    val activeMetric = activeMetricId?.let { id -> metrics.firstOrNull { it.metricId == id } }
    if (activeMetric != null) {
        val reading = resolvedMetrics[activeMetric.metricId]
        InteractiveLabMetricSheet(
            metric = activeMetric,
            reading = reading,
            haptics = haptics,
            onDismiss = { activeMetricId = null },
            onAction = { action ->
                haptics.click()
                when (action) {
                    LabMetricAction.RUN_UFS_BENCH -> onRunUfsBenchmark()
                    LabMetricAction.TEST_HAPTIC -> {
                        haptics.click()
                        haptics.tick()
                    }
                    LabMetricAction.TEST_IR -> onTriggerIrTest()
                    LabMetricAction.REQUEST_PERMISSIONS -> onRequestRuntimePermissions()
                    LabMetricAction.REQUEST_SHIZUKU -> onRequestShizuku()
                    LabMetricAction.TOGGLE_LAN -> onToggleLanServer()
                    LabMetricAction.EXPORT_CSV -> onExportCsv()
                    LabMetricAction.RESCAN_HAL -> onRescan()
                    LabMetricAction.NONE -> Unit
                }
            },
            onRecordSnapshot = {
                if (reading != null) {
                    haptics.click()
                    onRecordMetricSnapshot(activeMetric, reading)
                }
            },
            onTogglePin = { pinned ->
                haptics.click()
                onTogglePin(activeMetric.metricId, pinned)
            },
            onToggleHide = { hidden ->
                haptics.click()
                onToggleHide(activeMetric.metricId, hidden)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InteractiveLabMetricSheet(
    metric: MetricRegistryEntity,
    reading: ResolvedMetricReading?,
    haptics: AppleHaptics,
    onDismiss: () -> Unit,
    onAction: (LabMetricAction) -> Unit,
    onRecordSnapshot: () -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onToggleHide: (Boolean) -> Unit
) {
    val c = AppleTheme.colors
    val statusColor = when (reading?.status) {
        MetricLiveStatus.LIVE -> c.systemGreen
        MetricLiveStatus.WAITING_SAMPLES -> c.systemBlue
        MetricLiveStatus.PERMISSION_REQUIRED -> c.systemOrange
        MetricLiveStatus.SHIZUKU_REQUIRED -> c.systemPurple
        else -> c.labelSecondary
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(metric.metricId, style = AppleTypography.caption2, color = c.labelSecondary)
                    AppleTierBadge(tier = metric.defaultTier)
                }
                Text(
                    text = reading?.status?.label ?: "初始化中",
                    style = AppleTypography.caption2,
                    color = statusColor
                )
            }

            Text(metric.title, style = AppleTypography.title2, color = c.labelPrimary)
            Text("模块 ${metric.moduleId} · ${metric.moduleName}", style = AppleTypography.footnote, color = c.labelSecondary)

            // Live Readout Box
            Surface(
                shape = AppleShapes.cardMedium,
                color = c.secondaryFill.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = reading?.valueText ?: "--",
                            style = AppleTypography.metricHero,
                            color = if (reading?.status == MetricLiveStatus.LIVE) statusColor else c.labelPrimary
                        )
                        if (!reading?.unit.isNullOrEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = reading?.unit.orEmpty(),
                                style = AppleTypography.metricUnit,
                                color = c.labelSecondary,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }
                    Text(
                        text = reading?.detail ?: metric.precisionNote,
                        style = AppleTypography.footnote,
                        color = c.labelSecondary
                    )
                }
            }

            // Hardware Provenance
            AppleGroupedSection(title = "真实硬件溯源") {
                DeviceInfoRow("数据通道 / API", metric.sourceApi)
                AppleHairlineDivider()
                DeviceInfoRow("精度与约束", metric.precisionNote)
            }

            // Contextual 1-Tap Hardware Action Button (when applicable)
            val action = reading?.action ?: LabMetricAction.NONE
            if (action != LabMetricAction.NONE) {
                Button(
                    onClick = { onAction(action) },
                    shape = AppleShapes.cardMedium,
                    colors = ButtonDefaults.buttonColors(containerColor = c.systemBlue),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(action.buttonLabel)
                }
            }

            // Record to Room + Pin to Summary
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRecordSnapshot,
                    shape = AppleShapes.cardMedium,
                    colors = ButtonDefaults.buttonColors(containerColor = c.systemGreen),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("记录到 Room")
                }
                OutlinedButton(
                    onClick = { onTogglePin(!metric.isPinnedSummary) },
                    shape = AppleShapes.cardMedium,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (metric.isPinnedSummary) "★ 已置顶概览" else "☆ 置顶到概览")
                }
            }

            OutlinedButton(
                onClick = { onToggleHide(!metric.isHiddenByUser) },
                shape = AppleShapes.cardMedium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (metric.isHiddenByUser) "恢复显示该指标" else "隐藏该指标")
            }
        }
    }
}

@Composable
private fun SummaryTab(
    liveBattery: LiveBatteryT1,
    liveLight: LiveLightT1,
    liveRadio: LiveRadioSnapshot,
    liveAcoustic: LiveAcousticSnapshot,
    shizukuSoc: ShizukuSocSnapshot,
    ruleAlerts: List<RuleAlertEvent>,
    calibration: CalibrationUiState,
    hideUnavailable: Boolean,
    sampleCount: Long,
    metrics: List<MetricRegistryEntity>,
    resolvedMetrics: Map<String, ResolvedMetricReading>,
    haptics: AppleHaptics,
    onOpenMetric: (String) -> Unit,
    onOpenLiveTab: () -> Unit
) {
    val c = AppleTheme.colors
    var scrubIdx by remember { mutableStateOf<Int?>(null) }
    val pinnedMetrics = remember(metrics) { metrics.filter { it.isPinnedSummary && !it.isHiddenByUser } }
    val liveActiveCount = remember(resolvedMetrics) {
        resolvedMetrics.values.count { it.status == MetricLiveStatus.LIVE }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("PLG110 · COLOROS 17 · ALL 240 LIVE", style = AppleTypography.caption2, color = c.systemBlue)
        Text("概览", style = AppleTypography.largeTitle, color = c.labelPrimary)

        ruleAlerts.forEach { alert ->
            Surface(
                shape = AppleShapes.cardMedium,
                color = if (alert.severity == "CRITICAL") c.systemRed.copy(alpha = 0.14f) else c.systemOrange.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        alert.title,
                        style = AppleTypography.headline,
                        color = if (alert.severity == "CRITICAL") c.systemRed else c.systemOrange
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(alert.detail, style = AppleTypography.footnote, color = c.labelPrimary)
                }
            }
        }

        // Hero Power & Thermal Scrubbing Card
        Surface(
            shape = AppleShapes.cardLarge,
            color = c.cardSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("硅碳电池实时功率与库仑健康", style = AppleTypography.headline, color = c.labelPrimary)
                        Text(
                            "${liveBattery.protocolGuess} · 7500/7290 mAh (28.13 Wh)",
                            style = AppleTypography.footnote,
                            color = c.labelSecondary
                        )
                    }
                    AppleTierBadge(tier = "T1", onClick = { onOpenMetric("M001") })
                }

                Spacer(Modifier.height(12.dp))

                val displayedWatt = scrubIdx?.let { idx ->
                    liveBattery.wattHistory.getOrNull(idx)?.toDouble()
                } ?: abs(liveBattery.watts)
                val displayedTemp = scrubIdx?.let { idx ->
                    liveBattery.tempHistory.getOrNull(idx)?.toDouble()
                } ?: liveBattery.tempC

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = String.format(Locale.US, "%.1f", displayedWatt),
                            style = AppleTypography.metricHero,
                            color = if (liveBattery.isCharging) c.systemGreen else c.labelPrimary
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "W",
                            style = AppleTypography.metricUnit,
                            color = c.labelSecondary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = String.format(Locale.US, "%.1f °C · %d%%", displayedTemp, liveBattery.socPct),
                            style = AppleTypography.metricInline,
                            color = c.systemOrange
                        )
                        Text(
                            text = if (scrubIdx != null) "游标定位采样 #$scrubIdx"
                            else String.format(Locale.US, "%.2f V · %.0f mA", liveBattery.voltageV, liveBattery.currentMa),
                            style = AppleTypography.caption2,
                            color = c.labelSecondary
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                AppleScrubbingPowerChart(
                    powerPoints = liveBattery.wattHistory,
                    tempPoints = liveBattery.tempHistory,
                    accentColor = if (liveBattery.isCharging) c.systemGreen else c.systemBlue,
                    thermalColor = c.systemOrange,
                    haptics = haptics,
                    onScrubIndexChange = { scrubIdx = it }
                )
            }
        }

        // Core 2x2 Cards
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppleMetricCard(
                title = "5G & Wi-Fi 7",
                value = liveRadio.rsrpDbm?.toString() ?: liveRadio.wifiRssiDbm?.toString() ?: "N/A",
                unit = if (liveRadio.rsrpDbm != null || liveRadio.wifiRssiDbm != null) "dBm" else "",
                subtitle = if (liveRadio.cellularAvailable) liveRadio.networkTypeLabel else liveRadio.wifiStandard,
                tier = "T1",
                accentColor = c.systemBlue,
                onTierClick = { onOpenMetric("M081") },
                onCardClick = onOpenLiveTab,
                modifier = Modifier.weight(1f)
            )
            AppleMetricCard(
                title = "环境照度",
                value = if (liveLight.available) String.format(Locale.US, "%.0f", liveLight.lux * calibration.luxFactor) else "N/A",
                unit = if (liveLight.available) "lx" else "",
                subtitle = if (liveLight.spectralChannels != null) "9 通道光谱在线" else "TYPE_LIGHT 直读",
                tier = "T1",
                accentColor = c.systemPurple,
                sparkline = liveLight.luxHistory,
                onTierClick = { onOpenMetric("M041") },
                onCardClick = onOpenLiveTab,
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppleMetricCard(
                title = "环境声压",
                value = if (liveAcoustic.running) String.format(Locale.US, "%.1f", liveAcoustic.dbaCalibrated) else "N/A",
                unit = if (liveAcoustic.running) "dB(A)" else "",
                subtitle = if (liveAcoustic.running) String.format(Locale.US, "NIOSH %.2f%%", liveAcoustic.nioshDosePct) else "需麦克风权限",
                tier = "T3",
                accentColor = c.systemTeal,
                onTierClick = { onOpenMetric("M101") },
                onCardClick = onOpenLiveTab,
                modifier = Modifier.weight(1f)
            )
            AppleMetricCard(
                title = "深睡占比",
                value = String.format(Locale.US, "%.1f", liveBattery.deepSleepPct),
                unit = "%",
                subtitle = "温控：${liveBattery.thermalStatusLabel}",
                tier = "T2",
                accentColor = c.systemGreen,
                sparkline = liveBattery.tempHistory,
                onTierClick = { onOpenMetric("M009") },
                onCardClick = onOpenLiveTab,
                modifier = Modifier.weight(1f)
            )
        }

        // Dynamic User-Pinned Lab Metrics Section
        if (pinnedMetrics.isNotEmpty()) {
            AppleGroupedSection(title = "已置顶的实验室实时功能（${pinnedMetrics.size} 项）") {
                pinnedMetrics.forEachIndexed { idx, pm ->
                    if (idx > 0) AppleHairlineDivider()
                    val r = resolvedMetrics[pm.metricId]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMetric(pm.metricId) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("${pm.metricId} · ${pm.title}", style = AppleTypography.subheadline, color = c.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(r?.detail ?: pm.sourceApi, style = AppleTypography.caption2, color = c.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            text = "${r?.valueText ?: "--"} ${r?.unit ?: ""}".trim(),
                            style = AppleTypography.metricInline,
                            color = if (r?.status == MetricLiveStatus.LIVE) c.systemBlue else c.labelSecondary
                        )
                    }
                }
            }
        }

        if (shizukuSoc.shizukuGranted || shizukuSoc.maxCoreMhz != null || !hideUnavailable) {
            Surface(
                shape = AppleShapes.cardMedium,
                color = c.cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenMetric("M011") }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("天玑 9500 大核频率与内核循环", style = AppleTypography.headline, color = c.labelPrimary)
                        Spacer(Modifier.height(4.dp))
                        val freqText = shizukuSoc.maxCoreMhz?.let { "最高活跃频点 $it MHz" }
                            ?: "N/A（HAL 未开放 / 需 Shizuku 授权 · 零虚构）"
                        val cycleText = shizukuSoc.batteryCycleCount?.let { " · 循环 $it 次" } ?: ""
                        Text(
                            text = freqText + cycleText,
                            style = AppleTypography.footnote,
                            color = if (shizukuSoc.maxCoreMhz != null) c.systemOrange else c.labelSecondary
                        )
                    }
                    AppleTierBadge(tier = "T4", onClick = { onOpenMetric("M011") })
                }
            }
        }

        AppleGroupedSection(title = "240 项指标实时在线状态") {
            DeviceInfoRow("实时真值在线", "$liveActiveCount / ${metrics.size} 项（可点击实验室任意项体验）")
            AppleHairlineDivider()
            DeviceInfoRow("本地 Room WAL 采样", "$sampleCount 条")
        }
    }
}

@Composable
private fun LiveTab(
    liveImu: LiveImuT1,
    liveLight: LiveLightT1,
    liveRadio: LiveRadioSnapshot,
    liveGnss: LiveGnssSnapshot,
    liveAcoustic: LiveAcousticSnapshot,
    ufsBench: UfsDirectIoResult?,
    isBenchmarking: Boolean,
    calibration: CalibrationUiState,
    manifest: DeviceCapabilityManifest?,
    haptics: AppleHaptics,
    onRunUfsBenchmark: () -> Unit,
    onBadgeClick: (String) -> Unit
) {
    val c = AppleTheme.colors
    var selectedCameraIdx by remember { mutableIntStateOf(0) }
    var selectedSat by remember { mutableStateOf<GnssSatellitePoint?>(null) }
    val cameraLabels = listOf("50MP 主摄", "200MP 潜望", "50MP 超广角", "50MP 前置")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("MONOTONIC NANOSECOND ALIGNED", style = AppleTypography.caption2, color = c.systemTeal)
        Text("实时", style = AppleTypography.largeTitle, color = c.labelPrimary)

        Surface(shape = AppleShapes.cardLarge, color = c.cardSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("三轴 IMU 惯导 & ISO 2631 振动", style = AppleTypography.headline, color = c.labelPrimary)
                        Text(
                            String.format(Locale.US, "RMS %.3f m/s² · VDV %.3f · 无气压计依赖", liveImu.iso2631.weightedRms, liveImu.iso2631.vdv),
                            style = AppleTypography.footnote,
                            color = c.labelSecondary
                        )
                    }
                    AppleTierBadge(tier = "T1", onClick = { onBadgeClick("M031") })
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = String.format(Locale.US, "X: %.2f   Y: %.2f   Z: %.2f m/s²", liveImu.x, liveImu.y, liveImu.z),
                    style = AppleTypography.metricInline,
                    color = c.labelPrimary
                )
                Spacer(Modifier.height(10.dp))
                AppleImuOscilloscope(liveImu.xHistory, liveImu.yHistory, liveImu.zHistory)
            }
        }

        Surface(shape = AppleShapes.cardLarge, color = c.cardSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("声学 1/3 倍频程 & YIN 基频", style = AppleTypography.headline, color = c.labelPrimary)
                        Text(
                            if (liveAcoustic.running)
                                String.format(Locale.US, "%.1f dB(A) · 峰值 %.0f Hz · YIN %.0f Hz", liveAcoustic.dbaCalibrated, liveAcoustic.peakHz, liveAcoustic.yinPitchHz)
                            else "N/A（需在设备页授予麦克风权限 · UNPROCESSED）",
                            style = AppleTypography.footnote,
                            color = c.labelSecondary
                        )
                    }
                    AppleTierBadge(tier = "T2", onClick = { onBadgeClick("M101") })
                }
                Spacer(Modifier.height(10.dp))
                if (liveAcoustic.octaveBandsDb.isNotEmpty()) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                        val bands = liveAcoustic.octaveBandsDb
                        val slot = size.width / bands.size
                        val bw = (slot * 0.56f).coerceAtLeast(6.dp.toPx())
                        bands.forEachIndexed { idx, db ->
                            val x = idx * slot + (slot - bw) / 2f
                            val bh = ((db / 100f) * size.height).coerceIn(4.dp.toPx(), size.height)
                            drawRoundRect(
                                color = c.systemTeal,
                                topLeft = Offset(x, size.height - bh),
                                size = Size(bw, bh),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        Surface(shape = AppleShapes.cardLarge, color = c.cardSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("9 通道 48 分区光谱阵列", style = AppleTypography.headline, color = c.labelPrimary)
                        Text(
                            if (liveLight.available) String.format(Locale.US, "当前照度 %.0f lx（系数 %.2f×）", liveLight.lux * calibration.luxFactor, calibration.luxFactor)
                            else "等待环境光通道",
                            style = AppleTypography.footnote,
                            color = c.labelSecondary
                        )
                    }
                    AppleTierBadge(tier = "T1", onClick = { onBadgeClick("M046") })
                }
                Spacer(Modifier.height(12.dp))
                AppleSpectral9ChannelChart(channelEnergies = liveLight.spectralChannels)
            }
        }

        Surface(shape = AppleShapes.cardLarge, color = c.cardSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("五星 GNSS 天空图（Sky Plot）", style = AppleTypography.headline, color = c.labelPrimary)
                        Text(
                            "参与解算 ${liveGnss.usedInFixCount}/${liveGnss.satellites.size} 颗 · 精度 ${liveGnss.accuracyMeters?.let { String.format(Locale.US, "%.1f m", it) } ?: "N/A"}",
                            style = AppleTypography.footnote,
                            color = c.labelSecondary
                        )
                    }
                    AppleTierBadge(tier = "T1", onClick = { onBadgeClick("M091") })
                }
                Spacer(Modifier.height(10.dp))
                AppleGnssSkyPlot(
                    satellites = liveGnss.satellites,
                    haptics = haptics,
                    onSelectSatellite = { selectedSat = it }
                )
                selectedSat?.let { sat ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${sat.svid} · 仰角 ${sat.elevationDeg.toInt()}° · 方位 ${sat.azimuthDeg.toInt()}° · C/N0 ${String.format(Locale.US, "%.1f", sat.cn0DbHz)} dB-Hz",
                        style = AppleTypography.caption2,
                        color = c.systemBlue
                    )
                }
            }
        }

        Surface(shape = AppleShapes.cardLarge, color = c.cardSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("UFS 4.1 O_DIRECT 绕过缓存压测", style = AppleTypography.headline, color = c.labelPrimary)
                        Text("NDK C++ 4KB 对齐真实落盘测速", style = AppleTypography.footnote, color = c.labelSecondary)
                    }
                    AppleTierBadge(tier = "T2", onClick = { onBadgeClick("M016") })
                }
                ufsBench?.let { r ->
                    Text(
                        text = if (r.nativeLoaded)
                            String.format(Locale.US, "顺序写 %.0f MB/s · 顺序读 %.0f MB/s · 4K 随机读 %.0f IOPS", r.seqWriteMBs, r.seqReadMBs, r.rand4kReadIops)
                        else "原生库未加载",
                        style = AppleTypography.metricInline,
                        color = c.systemGreen
                    )
                }
                Button(
                    onClick = { haptics.click(); onRunUfsBenchmark() },
                    enabled = !isBenchmarking,
                    shape = AppleShapes.cardMedium,
                    colors = ButtonDefaults.buttonColors(containerColor = c.systemIndigo),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBenchmarking) "O_DIRECT 实测中..." else "运行 16MB UFS 4.1 实测")
                }
            }
        }

        Surface(shape = AppleShapes.cardLarge, color = c.cardSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("哈苏 Camera2 & 实时吞吐", style = AppleTypography.headline, color = c.labelPrimary)
                        Text(
                            String.format(Locale.US, "下行 %.1f KB/s · 上行 %.1f KB/s · %s", liveRadio.rxKbps, liveRadio.txKbps, liveRadio.wifiStandard),
                            style = AppleTypography.footnote,
                            color = c.labelSecondary
                        )
                    }
                    AppleTierBadge(tier = "T1", onClick = { onBadgeClick("M061") })
                }
                Spacer(Modifier.height(10.dp))
                AppleSegmentedControl(
                    options = cameraLabels,
                    selectedIndex = selectedCameraIdx,
                    onSelect = { selectedCameraIdx = it },
                    haptics = haptics
                )
                Spacer(Modifier.height(8.dp))
                val camInfo = manifest?.cameras?.getOrNull(selectedCameraIdx)
                Text(
                    text = if (camInfo != null) {
                        "Camera ID ${camInfo.cameraId} · ${camInfo.facing} · 焦距 ${camInfo.focalLengthsMm.joinToString("/")}mm · f/${camInfo.apertures.firstOrNull() ?: "-"}"
                    } else "等待 Camera2 HAL 探测完成",
                    style = AppleTypography.footnote,
                    color = c.labelSecondary
                )
            }
        }
    }
}

@Composable
private fun InsightsTab(
    sampleCount: Long,
    liveBattery: LiveBatteryT1,
    displayUsage: DisplayUsageSnapshot,
    pearsonMatrix: List<List<Float>>?,
    haptics: AppleHaptics,
    onBadgeClick: (String) -> Unit
) {
    val c = AppleTheme.colors
    var rangeIdx by remember { mutableIntStateOf(0) }
    var selectedCorrNote by remember { mutableStateOf<String?>(null) }
    val ranges = listOf("日", "周", "月", "年")
    val corrLabels = listOf("功率", "电池温", "信号", "照度", "大核", "电量")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("LONGITUDINAL QUANTIFIED ANALYTICS", style = AppleTypography.caption2, color = c.systemIndigo)
        Text("洞察", style = AppleTypography.largeTitle, color = c.labelPrimary)

        AppleSegmentedControl(
            options = ranges,
            selectedIndex = rangeIdx,
            onSelect = { rangeIdx = it },
            haptics = haptics
        )

        Surface(shape = AppleShapes.cardLarge, color = c.cardSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("屏幕刷新率与 UsageEvents 精确统计", style = AppleTypography.headline, color = c.labelPrimary)
                    AppleTierBadge(tier = "T1", onClick = { onBadgeClick("M021") })
                }
                Text(
                    text = String.format(Locale.US, "当前刷新率 %.0f Hz · 24h 解锁 %d 次 · 亮屏 %d min", displayUsage.refreshRateHz, displayUsage.todayUnlockCount, displayUsage.todayScreenOnMinutes),
                    style = AppleTypography.metricInline,
                    color = c.systemBlue
                )
                Text("最常使用：${displayUsage.topForegroundApp}", style = AppleTypography.footnote, color = c.labelSecondary)
            }
        }

        Surface(shape = AppleShapes.cardLarge, color = c.cardSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("多维硬件遥测相关性矩阵（Pearson r）", style = AppleTypography.headline, color = c.labelPrimary)
                        Text("统计周期：${ranges[rangeIdx]} · 本地实时样本计算", style = AppleTypography.footnote, color = c.labelSecondary)
                    }
                    AppleTierBadge(tier = "T2", onClick = { onBadgeClick("M211") })
                }
                Spacer(Modifier.height(12.dp))
                AppleCorrelationMatrix(
                    labels = corrLabels,
                    matrix = pearsonMatrix,
                    sampleCount = if (pearsonMatrix != null) 30L else sampleCount,
                    haptics = haptics,
                    onCellSelected = { r, col, v ->
                        selectedCorrNote = "${corrLabels[r]} × ${corrLabels[col]}：Pearson r = ${String.format(Locale.US, "%+.2f", v)}"
                    }
                )
                selectedCorrNote?.let { note ->
                    Spacer(Modifier.height(8.dp))
                    Text(note, style = AppleTypography.footnote, color = c.systemIndigo)
                }
            }
        }

        Surface(shape = AppleShapes.cardLarge, color = c.cardSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("硅碳电池库仑积分实测健康度", style = AppleTypography.headline, color = c.labelPrimary)
                    AppleTierBadge(tier = "T2", onClick = { onBadgeClick("M005") })
                }
                val estText = liveBattery.estimatedCapacityMah?.let { est ->
                    val pct = (est / 7500.0) * 100.0
                    String.format(Locale.US, "实测估算容量 %.0f mAh（约 %.1f%% 典型值）", est, pct)
                } ?: String.format(Locale.US, "本次已积分 %.1f mAh（需单次连续充入 ≥15%% 电量完成实测）", liveBattery.coulombMahAccumulated)
                Text(estText, style = AppleTypography.metricInline, color = c.systemGreen)
                Text(
                    "参考基线：7500 mAh 典型值 / 7290 mAh 额定值（28.13 Wh）。",
                    style = AppleTypography.footnote,
                    color = c.labelSecondary
                )
            }
        }
    }
}

@Composable
private fun LabCatalogTab(
    metrics: List<MetricRegistryEntity>,
    resolvedMetrics: Map<String, ResolvedMetricReading>,
    hideUnavailable: Boolean,
    shizukuGranted: Boolean,
    haptics: AppleHaptics,
    onSelectMetric: (MetricRegistryEntity) -> Unit
) {
    val c = AppleTheme.colors
    var query by remember { mutableStateOf("") }
    var selectedTier by remember { mutableStateOf("ALL") }
    var selectedModule by remember { mutableIntStateOf(0) }

    val modulesList = remember(metrics) {
        metrics.map { it.moduleId to it.moduleName }.distinctBy { it.first }.sortedBy { it.first }
    }

    val filtered = remember(metrics, resolvedMetrics, query, selectedTier, selectedModule, hideUnavailable, shizukuGranted) {
        metrics.filter { m ->
            if (m.isHiddenByUser) return@filter false
            if (hideUnavailable && m.defaultTier == "T4" && !shizukuGranted) return@filter false
            if (selectedModule != 0 && m.moduleId != selectedModule) return@filter false
            val tierOk = when (selectedTier) {
                "ALL" -> true
                "LIVE" -> resolvedMetrics[m.metricId]?.status == MetricLiveStatus.LIVE
                "PIN" -> m.isPinnedSummary
                else -> m.defaultTier == selectedTier
            }
            val q = query.trim()
            val textOk = q.isEmpty() ||
                m.metricId.contains(q, ignoreCase = true) ||
                m.title.contains(q, ignoreCase = true) ||
                m.moduleName.contains(q, ignoreCase = true) ||
                m.sourceApi.contains(q, ignoreCase = true)
            tierOk && textOk
        }
    }

    val liveTotal = remember(resolvedMetrics) {
        resolvedMetrics.values.count { it.status == MetricLiveStatus.LIVE }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text("24 MODULES · 240 LIVE TELEMETRY TOOLS", style = AppleTypography.caption2, color = c.systemPurple)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text("实验室", style = AppleTypography.largeTitle, color = c.labelPrimary)
            Text("在线 $liveTotal · 显示 ${filtered.size}/${metrics.size}", style = AppleTypography.footnote, color = c.labelSecondary)
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("搜索 M001–M240、传感器、物理公式或模块", style = AppleTypography.footnote) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = AppleShapes.cardMedium,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        // Tier & Live Status Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "ALL" to "全部",
                "LIVE" to "● 实时在线",
                "T1" to "T1 直读",
                "T2" to "T2 派生",
                "T3" to "T3 标定",
                "T4" to "T4 特权",
                "PIN" to "★ 已置顶"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = selectedTier == key,
                    onClick = {
                        haptics.tick()
                        selectedTier = key
                    },
                    label = { Text(label, style = AppleTypography.caption2) }
                )
            }
        }

        // 24-Module Quick Filter Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedModule == 0,
                onClick = { haptics.tick(); selectedModule = 0 },
                label = { Text("全 24 模块", style = AppleTypography.caption2) }
            )
            modulesList.forEach { (idx, name) ->
                val shortName = name.take(6)
                FilterChip(
                    selected = selectedModule == idx,
                    onClick = { haptics.tick(); selectedModule = idx },
                    label = { Text("$idx.$shortName", style = AppleTypography.caption2) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.metricId }) { m ->
                val reading = resolvedMetrics[m.metricId]
                val isLive = reading?.status == MetricLiveStatus.LIVE
                Surface(
                    shape = AppleShapes.cardMedium,
                    color = c.cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMetric(m) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${m.metricId} · ${m.title}",
                                    style = AppleTypography.headline.copy(fontSize = 15.sp),
                                    color = c.labelPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (m.isPinnedSummary) {
                                    Text("★", style = AppleTypography.caption2, color = c.systemOrange)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = reading?.detail ?: "模块 ${m.moduleId} · ${m.sourceApi}",
                                style = AppleTypography.footnote,
                                color = c.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${reading?.valueText ?: "--"} ${reading?.unit ?: ""}".trim(),
                                style = AppleTypography.metricInline.copy(fontSize = 15.sp),
                                color = if (isLive) c.systemGreen else c.labelSecondary
                            )
                            AppleTierBadge(tier = m.defaultTier, onClick = { onSelectMetric(m) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceTab(
    manifest: DeviceCapabilityManifest?,
    snapshots: List<CapabilitySnapshotEntity>,
    otaDiff: OtaDiffReport,
    lanServerUrl: String?,
    isProbing: Boolean,
    themeMode: ThemeMode,
    hideUnavailable: Boolean,
    calibration: CalibrationUiState,
    haptics: AppleHaptics,
    onRescan: () -> Unit,
    onExportManifest: () -> Unit,
    onExportCsv: () -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onRequestShizuku: () -> Unit,
    onToggleLanServer: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onHideUnavailableChange: (Boolean) -> Unit,
    onCalibrationChange: (CalibrationUiState) -> Unit
) {
    val c = AppleTheme.colors
    val themeLabels = listOf("跟随系统", "亮色", "OLED 纯黑")
    val themeIdx = when (themeMode) {
        ThemeMode.SYSTEM -> 0
        ThemeMode.LIGHT -> 1
        ThemeMode.OLED_DARK -> 2
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("HARDWARE BASELINE & CALIBRATION", style = AppleTypography.caption2, color = c.systemGreen)
        Text("设备", style = AppleTypography.largeTitle, color = c.labelPrimary)

        AppleGroupedSection(title = "显示主题与零虚构策略") {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("外观模式", style = AppleTypography.subheadline, color = c.labelPrimary)
                AppleSegmentedControl(
                    options = themeLabels,
                    selectedIndex = themeIdx,
                    onSelect = { idx ->
                        onThemeModeChange(
                            when (idx) {
                                1 -> ThemeMode.LIGHT
                                2 -> ThemeMode.OLED_DARK
                                else -> ThemeMode.SYSTEM
                            }
                        )
                    },
                    haptics = haptics
                )
            }
            AppleHairlineDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("自动隐藏未授权 T4 通道", style = AppleTypography.subheadline, color = c.labelPrimary)
                    Text("隐藏 N/A 卡片，保持界面克制整洁", style = AppleTypography.caption2, color = c.labelSecondary)
                }
                Switch(checked = hideUnavailable, onCheckedChange = { haptics.click(); onHideUnavailableChange(it) })
            }
        }

        AppleGroupedSection(title = "外部计量基准校准中心") {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("USB 功率计修正系数", style = AppleTypography.footnote, color = c.labelPrimary)
                    Text(String.format(Locale.US, "%.3f×", calibration.usbWattFactor), style = AppleTypography.metricInline, color = c.systemGreen)
                }
                Slider(
                    value = calibration.usbWattFactor,
                    onValueChange = { onCalibrationChange(calibration.copy(usbWattFactor = it)) },
                    valueRange = 0.90f..1.10f,
                    colors = SliderDefaults.colors(thumbColor = c.systemGreen, activeTrackColor = c.systemGreen)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("专业声级计 dB 偏置", style = AppleTypography.footnote, color = c.labelPrimary)
                    Text(String.format(Locale.US, "%+.1f dB", calibration.acousticSplOffsetDb), style = AppleTypography.metricInline, color = c.systemTeal)
                }
                Slider(
                    value = calibration.acousticSplOffsetDb,
                    onValueChange = { onCalibrationChange(calibration.copy(acousticSplOffsetDb = it)) },
                    valueRange = -8f..8f,
                    colors = SliderDefaults.colors(thumbColor = c.systemTeal, activeTrackColor = c.systemTeal)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("照度计修正系数", style = AppleTypography.footnote, color = c.labelPrimary)
                    Text(String.format(Locale.US, "%.2f×", calibration.luxFactor), style = AppleTypography.metricInline, color = c.systemPurple)
                }
                Slider(
                    value = calibration.luxFactor,
                    onValueChange = { onCalibrationChange(calibration.copy(luxFactor = it)) },
                    valueRange = 0.80f..1.25f,
                    colors = SliderDefaults.colors(thumbColor = c.systemPurple, activeTrackColor = c.systemPurple)
                )
            }
        }

        AppleGroupedSection(title = "权限授权与局域网实时监控") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("局域网 HTTP 遥测看板 (8765)", style = AppleTypography.subheadline, color = c.labelPrimary)
                    Text(lanServerUrl ?: "默认关闭 · 开启后可在同局域网电脑浏览器查看", style = AppleTypography.caption2, color = c.labelSecondary)
                }
                Switch(checked = lanServerUrl != null, onCheckedChange = { haptics.click(); onToggleLanServer() })
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { haptics.click(); onRequestRuntimePermissions() },
                shape = AppleShapes.cardMedium,
                colors = ButtonDefaults.buttonColors(containerColor = c.systemBlue),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("授予硬件权限")
            }
            Button(
                onClick = { haptics.click(); onRequestShizuku() },
                shape = AppleShapes.cardMedium,
                colors = ButtonDefaults.buttonColors(containerColor = c.systemPurple),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Shizuku 授权")
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { haptics.click(); onExportManifest() },
                shape = AppleShapes.cardMedium,
                colors = ButtonDefaults.buttonColors(containerColor = c.systemGreen),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("导出 JSON")
            }
            Button(
                onClick = { haptics.click(); onExportCsv() },
                shape = AppleShapes.cardMedium,
                colors = ButtonDefaults.buttonColors(containerColor = c.systemTeal),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("导出 CSV")
            }
        }

        Button(
            onClick = { haptics.click(); onRescan() },
            enabled = !isProbing,
            shape = AppleShapes.cardMedium,
            colors = ButtonDefaults.buttonColors(containerColor = c.systemOrange),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isProbing) "正在重新探测 HAL..." else "重新探测 PLG110 硬件并保存快照")
        }

        AppleGroupedSection(title = "PLG110 硬件基线与 OTA 回归对比") {
            DeviceInfoRow("机型 / 构建", manifest?.buildDisplay ?: "探测中...")
            AppleHairlineDivider()
            DeviceInfoRow("内核版本", manifest?.kernelVersion ?: "探测中...")
            AppleHairlineDivider()
            DeviceInfoRow("Shizuku 状态", manifest?.shizukuState ?: "探测中...")
            AppleHairlineDivider()
            DeviceInfoRow("传感器总数", "${manifest?.sensors?.size ?: 0} 个（零气压/UWB/卫星）")
            AppleHairlineDivider()
            DeviceInfoRow("OTA 回归结果", otaDiff.summary)
            otaDiff.details.forEach { d ->
                AppleHairlineDivider()
                Text(d, style = AppleTypography.caption2, color = c.systemOrange, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }

        if (snapshots.isNotEmpty()) {
            val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
            AppleGroupedSection(title = "历史能力快照") {
                snapshots.take(4).forEachIndexed { i, snap ->
                    if (i > 0) AppleHairlineDivider()
                    DeviceInfoRow(fmt.format(Date(snap.capturedUtcMs)), snap.buildDisplay)
                }
            }
        }
    }
}

@Composable
private fun DeviceInfoRow(label: String, value: String) {
    val c = AppleTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = AppleTypography.footnote, color = c.labelSecondary)
        Spacer(Modifier.width(12.dp))
        Text(value, style = AppleTypography.footnote.copy(fontWeight = FontWeight.SemiBold), color = c.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
