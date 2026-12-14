package com.findx9pro.telemetry

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.findx9pro.telemetry.core.designsystem.FindX9ProAppleTheme
import com.findx9pro.telemetry.core.privilege.ShizukuBridge
import com.findx9pro.telemetry.feature.AppRootScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.io.File

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        viewModel.runCapabilityProbe(saveToDb = true)
    }

    private val runtimePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshRuntimePermissionCollectors()
        Toast.makeText(this, "硬件采集权限状态已刷新", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        try {
            Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        } catch (_: Throwable) { }

        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.OLED_DARK -> true
            }

            FindX9ProAppleTheme(darkTheme = darkTheme) {
                val metrics by viewModel.allMetrics.collectAsStateWithLifecycle()
                val resolvedMetrics by viewModel.resolvedMetrics.collectAsStateWithLifecycle()
                val manifest by viewModel.manifest.collectAsStateWithLifecycle()
                val liveBattery by viewModel.liveBattery.collectAsStateWithLifecycle()
                val liveImu by viewModel.liveImu.collectAsStateWithLifecycle()
                val liveLight by viewModel.liveLight.collectAsStateWithLifecycle()
                val liveRadio by viewModel.liveRadio.collectAsStateWithLifecycle()
                val liveGnss by viewModel.liveGnss.collectAsStateWithLifecycle()
                val liveAcoustic by viewModel.liveAcoustic.collectAsStateWithLifecycle()
                val displayUsage by viewModel.displayUsage.collectAsStateWithLifecycle()
                val shizukuSoc by viewModel.shizukuSoc.collectAsStateWithLifecycle()
                val ufsBench by viewModel.ufsBench.collectAsStateWithLifecycle()
                val isBenchmarking by viewModel.isBenchmarking.collectAsStateWithLifecycle()
                val ruleAlerts by viewModel.ruleAlerts.collectAsStateWithLifecycle()
                val pearsonMatrix by viewModel.pearsonMatrix.collectAsStateWithLifecycle()
                val otaDiff by viewModel.otaDiffReport.collectAsStateWithLifecycle()
                val lanServerUrl by viewModel.lanServerUrl.collectAsStateWithLifecycle()
                val calibration by viewModel.calibration.collectAsStateWithLifecycle()
                val hideUnavailable by viewModel.hideUnavailable.collectAsStateWithLifecycle()
                val sampleCount by viewModel.sampleCount.collectAsStateWithLifecycle()
                val snapshots by viewModel.capabilitySnapshots.collectAsStateWithLifecycle()
                val isProbing by viewModel.isProbing.collectAsStateWithLifecycle()

                AppRootScreen(
                    metrics = metrics,
                    resolvedMetrics = resolvedMetrics,
                    manifest = manifest,
                    liveBattery = liveBattery,
                    liveImu = liveImu,
                    liveLight = liveLight,
                    liveRadio = liveRadio,
                    liveGnss = liveGnss,
                    liveAcoustic = liveAcoustic,
                    displayUsage = displayUsage,
                    shizukuSoc = shizukuSoc,
                    ufsBench = ufsBench,
                    isBenchmarking = isBenchmarking,
                    ruleAlerts = ruleAlerts,
                    pearsonMatrix = pearsonMatrix,
                    otaDiff = otaDiff,
                    lanServerUrl = lanServerUrl,
                    calibration = calibration,
                    themeMode = themeMode,
                    hideUnavailable = hideUnavailable,
                    sampleCount = sampleCount,
                    snapshots = snapshots,
                    isProbing = isProbing,
                    onRescan = { viewModel.runCapabilityProbe(saveToDb = true) },
                    onExportManifest = { shareFile(viewModel.exportManifestFile(), "application/json", "导出 device_capability_manifest.json") },
                    onExportCsv = {
                        lifecycleScope.launch {
                            val csv = viewModel.exportSamplesCsvFile()
                            shareFile(csv, "text/csv", "导出历史遥测 CSV")
                        }
                    },
                    onRequestRuntimePermissions = {
                        runtimePermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.READ_PHONE_STATE,
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.ACTIVITY_RECOGNITION
                            )
                        )
                    },
                    onRequestShizuku = { ShizukuBridge.requestPermission() },
                    onRunUfsBenchmark = { viewModel.runUfsDirectIoBenchmark() },
                    onToggleLanServer = { viewModel.toggleLanServer() },
                    onTriggerIrTest = {
                        val ok = viewModel.triggerIrDiagnosticPulse()
                        Toast.makeText(this, if (ok) "已发射 38kHz 红外诊断脉冲" else "红外发射器未就绪", Toast.LENGTH_SHORT).show()
                    },
                    onRecordMetricSnapshot = { metric, reading ->
                        viewModel.recordMetricSnapshot(metric, reading)
                        Toast.makeText(this, "已将 ${metric.metricId} 真值写入 Room 数据库", Toast.LENGTH_SHORT).show()
                    },
                    onTogglePin = { id, p -> viewModel.togglePin(id, p) },
                    onToggleHide = { id, h -> viewModel.toggleHide(id, h) },
                    onThemeModeChange = { viewModel.setThemeMode(it) },
                    onHideUnavailableChange = { viewModel.setHideUnavailable(it) },
                    onCalibrationChange = { viewModel.updateCalibration(it) }
                )
            }
        }
    }

    override fun onDestroy() {
        try {
            Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        } catch (_: Throwable) { }
        super.onDestroy()
    }

    private fun shareFile(file: File?, mimeType: String, title: String) {
        if (file == null || !file.exists()) {
            Toast.makeText(this, "文件尚未生成，请稍后重试", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, title))
        } catch (e: Throwable) {
            Toast.makeText(this, "导出失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
