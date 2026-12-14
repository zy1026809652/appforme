package com.findx9pro.telemetry

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.findx9pro.telemetry.core.analytics.All240MetricResolver
import com.findx9pro.telemetry.core.analytics.HardwareAnalyticsEngine
import com.findx9pro.telemetry.core.analytics.OtaDiffReport
import com.findx9pro.telemetry.core.analytics.ResolvedMetricReading
import com.findx9pro.telemetry.core.analytics.RuleAlertEvent
import com.findx9pro.telemetry.core.analytics.TelemetryWorldState
import com.findx9pro.telemetry.core.capability.CapabilityProbeEngine
import com.findx9pro.telemetry.core.capability.DeviceCapabilityManifest
import com.findx9pro.telemetry.core.capability.MetricCatalogSeed
import com.findx9pro.telemetry.core.collectors.AcousticCollector
import com.findx9pro.telemetry.core.collectors.DisplayUsageCollector
import com.findx9pro.telemetry.core.collectors.DisplayUsageSnapshot
import com.findx9pro.telemetry.core.collectors.ExtendedHardwareCollector
import com.findx9pro.telemetry.core.collectors.GnssRawCollector
import com.findx9pro.telemetry.core.collectors.LiveAcousticSnapshot
import com.findx9pro.telemetry.core.collectors.LiveGnssSnapshot
import com.findx9pro.telemetry.core.collectors.LiveRadioSnapshot
import com.findx9pro.telemetry.core.collectors.NetworkRadioCollector
import com.findx9pro.telemetry.core.collectors.ShizukuSocSnapshot
import com.findx9pro.telemetry.core.collectors.ShizukuSystemCollector
import com.findx9pro.telemetry.core.database.dao.TelemetryDao
import com.findx9pro.telemetry.core.database.entity.CalibrationEntity
import com.findx9pro.telemetry.core.database.entity.CapabilitySnapshotEntity
import com.findx9pro.telemetry.core.database.entity.MetricRegistryEntity
import com.findx9pro.telemetry.core.database.entity.TelemetrySampleEntity
import com.findx9pro.telemetry.core.export.DataExportEngine
import com.findx9pro.telemetry.core.export.LanTelemetryServer
import com.findx9pro.telemetry.core.nativebridge.Iso2631Result
import com.findx9pro.telemetry.core.nativebridge.NativeTelemetryBridge
import com.findx9pro.telemetry.core.nativebridge.UfsDirectIoResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.sqrt

enum class ThemeMode { SYSTEM, LIGHT, OLED_DARK }

data class CalibrationUiState(
    val usbWattFactor: Float = 1.0f,
    val acousticSplOffsetDb: Float = 0.0f,
    val luxFactor: Float = 1.0f
)

data class LiveBatteryT1(
    val isCharging: Boolean = false,
    val watts: Double = 0.0,
    val voltageV: Double = 0.0,
    val currentMa: Double = 0.0,
    val socPct: Int = 0,
    val tempC: Double = 0.0,
    val protocolGuess: String = "未充电",
    val thermalStatusLabel: String = "正常",
    val deepSleepPct: Double = 0.0,
    val coulombMahAccumulated: Double = 0.0,
    val estimatedCapacityMah: Double? = null,
    val wattHistory: List<Float> = emptyList(),
    val tempHistory: List<Float> = emptyList()
)

data class LiveImuT1(
    val available: Boolean = false,
    val channelName: String = "未初始化",
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val magnitudeG: Float = 1f,
    val iso2631: Iso2631Result = Iso2631Result(0f, 0f, false),
    val xHistory: List<Float> = emptyList(),
    val yHistory: List<Float> = emptyList(),
    val zHistory: List<Float> = emptyList()
)

data class LiveLightT1(
    val available: Boolean = false,
    val lux: Float = 0f,
    val luxHistory: List<Float> = emptyList(),
    val spectralChannels: List<Float>? = null
)

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: TelemetryDao,
    private val probeEngine: CapabilityProbeEngine,
    private val radioCollector: NetworkRadioCollector,
    private val gnssCollector: GnssRawCollector,
    private val acousticCollector: AcousticCollector,
    private val displayUsageCollector: DisplayUsageCollector,
    private val shizukuCollector: ShizukuSystemCollector,
    private val extendedCollector: ExtendedHardwareCollector,
    private val analyticsEngine: HardwareAnalyticsEngine,
    private val all240Resolver: All240MetricResolver,
    private val exportEngine: DataExportEngine,
    private val lanServer: LanTelemetryServer
) : ViewModel(), SensorEventListener {

    val allMetrics: StateFlow<List<MetricRegistryEntity>> = dao.observeAllMetrics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sampleCount: StateFlow<Long> = dao.observeSampleCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val capabilitySnapshots: StateFlow<List<CapabilitySnapshotEntity>> = dao.observeCapabilitySnapshots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val otaDiffReport: StateFlow<OtaDiffReport> = capabilitySnapshots
        .map { analyticsEngine.compareLatestSnapshots(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            OtaDiffReport(false, "需至少 2 次探测快照方可进行 OTA 回归对比", emptyList())
        )

    val liveGnss: StateFlow<LiveGnssSnapshot> = gnssCollector.snapshot
    val liveAcoustic: StateFlow<LiveAcousticSnapshot> = acousticCollector.snapshot

    private val _resolvedMetrics = MutableStateFlow<Map<String, ResolvedMetricReading>>(emptyMap())
    val resolvedMetrics: StateFlow<Map<String, ResolvedMetricReading>> = _resolvedMetrics.asStateFlow()

    private val _manifest = MutableStateFlow<DeviceCapabilityManifest?>(null)
    val manifest: StateFlow<DeviceCapabilityManifest?> = _manifest.asStateFlow()

    private val _liveBattery = MutableStateFlow(LiveBatteryT1())
    val liveBattery: StateFlow<LiveBatteryT1> = _liveBattery.asStateFlow()

    private val _liveImu = MutableStateFlow(LiveImuT1())
    val liveImu: StateFlow<LiveImuT1> = _liveImu.asStateFlow()

    private val _liveLight = MutableStateFlow(LiveLightT1())
    val liveLight: StateFlow<LiveLightT1> = _liveLight.asStateFlow()

    private val _liveRadio = MutableStateFlow(LiveRadioSnapshot())
    val liveRadio: StateFlow<LiveRadioSnapshot> = _liveRadio.asStateFlow()

    private val _displayUsage = MutableStateFlow(DisplayUsageSnapshot())
    val displayUsage: StateFlow<DisplayUsageSnapshot> = _displayUsage.asStateFlow()

    private val _shizukuSoc = MutableStateFlow(ShizukuSocSnapshot())
    val shizukuSoc: StateFlow<ShizukuSocSnapshot> = _shizukuSoc.asStateFlow()

    private val _ufsBench = MutableStateFlow<UfsDirectIoResult?>(null)
    val ufsBench: StateFlow<UfsDirectIoResult?> = _ufsBench.asStateFlow()

    private val _isBenchmarking = MutableStateFlow(false)
    val isBenchmarking: StateFlow<Boolean> = _isBenchmarking.asStateFlow()

    private val _ruleAlerts = MutableStateFlow<List<RuleAlertEvent>>(emptyList())
    val ruleAlerts: StateFlow<List<RuleAlertEvent>> = _ruleAlerts.asStateFlow()

    private val _pearsonMatrix = MutableStateFlow<List<List<Float>>?>(null)
    val pearsonMatrix: StateFlow<List<List<Float>>?> = _pearsonMatrix.asStateFlow()

    private val _lanServerUrl = MutableStateFlow<String?>(null)
    val lanServerUrl: StateFlow<String?> = _lanServerUrl.asStateFlow()

    private val _calibration = MutableStateFlow(CalibrationUiState())
    val calibration: StateFlow<CalibrationUiState> = _calibration.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _hideUnavailable = MutableStateFlow(false)
    val hideUnavailable: StateFlow<Boolean> = _hideUnavailable.asStateFlow()

    private val _isProbing = MutableStateFlow(false)
    val isProbing: StateFlow<Boolean> = _isProbing.asStateFlow()

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var spectralVendorSensorType: Int = -1

    private val wattBuffer = ArrayDeque<Float>(60)
    private val tempBuffer = ArrayDeque<Float>(60)
    private val imuXBuf = ArrayDeque<Float>(48)
    private val imuYBuf = ArrayDeque<Float>(48)
    private val imuZBuf = ArrayDeque<Float>(48)
    private val luxBuf = ArrayDeque<Float>(32)

    private val corrPower = ArrayDeque<Float>(120)
    private val corrTemp = ArrayDeque<Float>(120)
    private val corrRsrp = ArrayDeque<Float>(120)
    private val corrLux = ArrayDeque<Float>(120)
    private val corrCpu = ArrayDeque<Float>(120)
    private val corrSoc = ArrayDeque<Float>(120)

    private var lastImuEmitNs = 0L
    private var coulombStartSoc: Int? = null
    private var coulombAccumMah: Double = 0.0
    private var lastChargeTickMs: Long = 0L

    init {
        runCapabilityProbe(saveToDb = true)
        registerLiveHardwareSensors()
        extendedCollector.start()
        refreshRuntimePermissionCollectors()
        startMasterTelemetryLoop()
    }

    fun refreshRuntimePermissionCollectors() {
        gnssCollector.startIfPermitted()
        acousticCollector.splOffsetDb = _calibration.value.acousticSplOffsetDb
        acousticCollector.startIfPermitted(viewModelScope)
    }

    fun triggerIrDiagnosticPulse(): Boolean = extendedCollector.transmitIrTestPulse()

    fun recordMetricSnapshot(metric: MetricRegistryEntity, reading: ResolvedMetricReading) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertSample(
                TelemetrySampleEntity(
                    metricId = metric.metricId,
                    timestampMonoNs = SystemClock.elapsedRealtimeNanos(),
                    timestampUtcMs = System.currentTimeMillis(),
                    valueJson = "{\"value\":\"${reading.valueText}\",\"unit\":\"${reading.unit}\",\"status\":\"${reading.status.name}\"}",
                    tierTag = metric.defaultTier,
                    sourceApi = metric.sourceApi,
                    accuracyLevel = if (reading.status.name == "LIVE") 3 else 0,
                    calibrationApplied = abs(_calibration.value.usbWattFactor - 1f) > 0.001f || abs(_calibration.value.luxFactor - 1f) > 0.001f
                )
            )
        }
    }

    private fun registerLiveHardwareSensors() {
        val accelUncal = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER_UNCALIBRATED)
        val accelFallback = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val chosenAccel = accelUncal ?: accelFallback
        if (chosenAccel != null) {
            sensorManager.registerListener(this, chosenAccel, SensorManager.SENSOR_DELAY_UI)
            _liveImu.value = _liveImu.value.copy(
                available = true,
                channelName = if (accelUncal != null) "TYPE_ACCELEROMETER_UNCALIBRATED" else "TYPE_ACCELEROMETER"
            )
        }
        val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (lightSensor != null) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_UI)
            _liveLight.value = _liveLight.value.copy(available = true)
        }

        val spectralSensor = sensorManager.getSensorList(Sensor.TYPE_ALL).firstOrNull { s ->
            s.type >= 65536 && (
                s.name.contains("spectr", ignoreCase = true) ||
                    s.name.contains("color", ignoreCase = true) ||
                    s.stringType.contains("spectr", ignoreCase = true) ||
                    s.stringType.contains("color", ignoreCase = true)
                )
        }
        if (spectralSensor != null) {
            spectralVendorSensorType = spectralSensor.type
            try {
                sensorManager.registerListener(this, spectralSensor, SensorManager.SENSOR_DELAY_NORMAL)
            } catch (_: Throwable) { }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER_UNCALIBRATED, Sensor.TYPE_ACCELEROMETER -> {
                if (event.timestamp - lastImuEmitNs < 80_000_000L) return
                lastImuEmitNs = event.timestamp
                val x = event.values.getOrElse(0) { 0f }
                val y = event.values.getOrElse(1) { 0f }
                val z = event.values.getOrElse(2) { 0f }
                val magG = sqrt(x * x + y * y + z * z) / 9.80665f
                synchronized(imuXBuf) {
                    imuXBuf.addLast(x); while (imuXBuf.size > 48) imuXBuf.removeFirst()
                    imuYBuf.addLast(y); while (imuYBuf.size > 48) imuYBuf.removeFirst()
                    imuZBuf.addLast(z); while (imuZBuf.size > 48) imuZBuf.removeFirst()
                    val iso = if (imuXBuf.size >= 8) {
                        NativeTelemetryBridge.computeIso2631(
                            imuXBuf.toFloatArray(),
                            imuYBuf.toFloatArray(),
                            imuZBuf.toFloatArray(),
                            0.08f
                        )
                    } else {
                        _liveImu.value.iso2631
                    }
                    _liveImu.value = _liveImu.value.copy(
                        available = true,
                        x = x,
                        y = y,
                        z = z,
                        magnitudeG = magG,
                        iso2631 = iso,
                        xHistory = imuXBuf.toList(),
                        yHistory = imuYBuf.toList(),
                        zHistory = imuZBuf.toList()
                    )
                }
            }
            Sensor.TYPE_LIGHT -> {
                val rawLux = event.values.getOrElse(0) { 0f }
                synchronized(luxBuf) {
                    luxBuf.addLast(rawLux)
                    while (luxBuf.size > 32) luxBuf.removeFirst()
                    _liveLight.value = _liveLight.value.copy(
                        available = true,
                        lux = rawLux,
                        luxHistory = luxBuf.toList()
                    )
                }
            }
            spectralVendorSensorType -> {
                if (event.values.size >= 9) {
                    _liveLight.value = _liveLight.value.copy(spectralChannels = event.values.take(9))
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onCleared() {
        try { sensorManager.unregisterListener(this) } catch (_: Throwable) { }
        extendedCollector.stop()
        gnssCollector.stop()
        acousticCollector.stop()
        lanServer.stop()
        super.onCleared()
    }

    fun setThemeMode(mode: ThemeMode) { _themeMode.value = mode }
    fun setHideUnavailable(hide: Boolean) { _hideUnavailable.value = hide }

    fun updateCalibration(newState: CalibrationUiState) {
        _calibration.value = newState
        acousticCollector.splOffsetDb = newState.acousticSplOffsetDb
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertCalibration(
                CalibrationEntity(
                    profileKey = "user_reference_calibration",
                    paramsJson = "{\"usb_watt_factor\":${newState.usbWattFactor},\"spl_offset_db\":${newState.acousticSplOffsetDb},\"lux_factor\":${newState.luxFactor}}",
                    referenceDevice = "User External Reference Calibration",
                    updatedUtcMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun runUfsDirectIoBenchmark() {
        if (_isBenchmarking.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isBenchmarking.value = true
            try {
                val testFile = File(context.cacheDir, "ufs_odirect_bench.tmp").absolutePath
                val res = NativeTelemetryBridge.runUfsDirectIoBenchmark(testFile, 16)
                _ufsBench.value = res
                if (res.nativeLoaded && res.seqWriteMBs > 0f) {
                    dao.insertSample(
                        TelemetrySampleEntity(
                            metricId = "M016",
                            timestampMonoNs = SystemClock.elapsedRealtimeNanos(),
                            timestampUtcMs = System.currentTimeMillis(),
                            valueJson = "{\"seq_write_mbs\":${res.seqWriteMBs},\"seq_read_mbs\":${res.seqReadMBs},\"rand4k_iops\":${res.rand4kReadIops}}",
                            tierTag = "T2",
                            sourceApi = "NDK C++ O_DIRECT | O_SYNC",
                            accuracyLevel = 3,
                            calibrationApplied = false
                        )
                    )
                }
            } finally {
                _isBenchmarking.value = false
            }
        }
    }

    fun toggleLanServer() {
        if (_lanServerUrl.value != null) {
            lanServer.stop()
            _lanServerUrl.value = null
        } else {
            _lanServerUrl.value = lanServer.start(viewModelScope, 8765)
        }
    }

    suspend fun exportSamplesCsvFile(): File = withContext(Dispatchers.IO) {
        exportEngine.exportSamplesCsv(5000)
    }

    fun runCapabilityProbe(saveToDb: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            _isProbing.value = true
            try {
                val result = probeEngine.runFullProbe()
                _manifest.value = result
                val jsonText = probeEngine.toJson(result)
                val seeded = MetricCatalogSeed.buildSeed(result)
                dao.upsertMetrics(seeded)

                dao.upsertCalibration(
                    CalibrationEntity(
                        profileKey = "battery_design_mah",
                        paramsJson = "{\"typical_mah\":7500.0,\"rated_mah\":7290.0,\"energy_wh\":28.13,\"cells\":1}",
                        referenceDevice = "OPPO Find X9 Pro (PLG110) Official Spec",
                        updatedUtcMs = System.currentTimeMillis()
                    )
                )

                if (saveToDb) {
                    dao.insertCapabilitySnapshot(
                        CapabilitySnapshotEntity(
                            capturedUtcMs = result.capturedUtcMs,
                            buildDisplay = result.buildDisplay,
                            securityPatch = result.securityPatch,
                            kernelVersion = result.kernelVersion,
                            shizukuGranted = result.shizukuState.contains("已授权"),
                            manifestJson = jsonText
                        )
                    )
                }
            } finally {
                _isProbing.value = false
            }
        }
    }

    fun togglePin(metricId: String, pinned: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { dao.setPinned(metricId, pinned) }
    }

    fun toggleHide(metricId: String, hidden: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { dao.setHidden(metricId, hidden) }
    }

    fun exportManifestFile(): File? {
        val current = _manifest.value ?: return null
        return probeEngine.exportManifestFile(current)
    }

    private fun startMasterTelemetryLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            var tick = 0
            while (isActive) {
                val nowMs = SystemClock.elapsedRealtime()
                val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || plugged != 0
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                val soc = if (scale > 0) (level * 100) / scale else 0
                val rawMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
                val voltV = if (rawMv > 100_000) rawMv / 1_000_000.0 else rawMv / 1000.0
                val tempC = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0

                val rawCur = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                val maRaw = if (abs(rawCur) >= 15_000L) rawCur / 1000.0 else rawCur.toDouble()
                val currentMa = if (isCharging) abs(maRaw) else -abs(maRaw)
                val calibFactor = _calibration.value.usbWattFactor.toDouble()
                val watts = voltV * (currentMa / 1000.0) * calibFactor

                val protocolGuess = when {
                    !isCharging -> "电池放电中"
                    plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "AIRVOOC 无线快充"
                    abs(watts) >= 58.0 -> "80W SUPERVOOC / UFCS"
                    abs(watts) >= 32.0 -> "55W PPS / 快充"
                    abs(watts) >= 10.0 -> "PD / 标准有线"
                    else -> "恒压涓流 / USB"
                }

                if (isCharging && currentMa > 0) {
                    if (coulombStartSoc == null) {
                        coulombStartSoc = soc
                        coulombAccumMah = 0.0
                    } else if (lastChargeTickMs > 0L) {
                        val dtHours = (nowMs - lastChargeTickMs) / 3_600_000.0
                        coulombAccumMah += currentMa * dtHours
                    }
                    lastChargeTickMs = nowMs
                } else {
                    coulombStartSoc = null
                    lastChargeTickMs = 0L
                }
                val deltaSoc = coulombStartSoc?.let { soc - it } ?: 0
                val estCap = if (deltaSoc >= 15 && coulombAccumMah > 100.0) {
                    (coulombAccumMah / (deltaSoc / 100.0)).coerceIn(4000.0, 8200.0)
                } else {
                    null
                }

                val thermalLabel = when (pm.currentThermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE -> "正常"
                    PowerManager.THERMAL_STATUS_LIGHT -> "轻度温升"
                    PowerManager.THERMAL_STATUS_MODERATE -> "中度限频"
                    PowerManager.THERMAL_STATUS_SEVERE -> "严重限频"
                    else -> "高温告警"
                }

                val elapsed = SystemClock.elapsedRealtime().coerceAtLeast(1L)
                val uptime = SystemClock.uptimeMillis()
                val deepSleep = ((elapsed - uptime).coerceAtLeast(0L) * 100.0) / elapsed

                wattBuffer.addLast(abs(watts).toFloat()); while (wattBuffer.size > 48) wattBuffer.removeFirst()
                tempBuffer.addLast(tempC.toFloat()); while (tempBuffer.size > 48) tempBuffer.removeFirst()

                val batSnapshot = LiveBatteryT1(
                    isCharging = isCharging,
                    watts = watts,
                    voltageV = voltV,
                    currentMa = currentMa,
                    socPct = soc,
                    tempC = tempC,
                    protocolGuess = protocolGuess,
                    thermalStatusLabel = thermalLabel,
                    deepSleepPct = deepSleep,
                    coulombMahAccumulated = coulombAccumMah,
                    estimatedCapacityMah = estCap,
                    wattHistory = wattBuffer.toList(),
                    tempHistory = tempBuffer.toList()
                )
                _liveBattery.value = batSnapshot

                if (tick % 2 == 0) {
                    _liveRadio.value = radioCollector.sample()
                    _shizukuSoc.value = shizukuCollector.sample()
                    extendedCollector.pollSystemMetrics()
                }
                if (tick % 5 == 0) {
                    _displayUsage.value = displayUsageCollector.sample()
                }

                val radio = _liveRadio.value
                val acoustic = liveAcoustic.value
                val imu = _liveImu.value
                val alerts = analyticsEngine.evaluateRules(
                    batteryTempC = tempC,
                    rsrpDbm = radio.rsrpDbm,
                    acousticDba = if (acoustic.running) acoustic.dbaCalibrated else 0f,
                    imuMagnitudeG = imu.magnitudeG
                )
                _ruleAlerts.value = alerts

                corrPower.addLast(abs(watts).toFloat()); while (corrPower.size > 120) corrPower.removeFirst()
                corrTemp.addLast(tempC.toFloat()); while (corrTemp.size > 120) corrTemp.removeFirst()
                corrRsrp.addLast((radio.rsrpDbm ?: radio.wifiRssiDbm ?: -80).toFloat()); while (corrRsrp.size > 120) corrRsrp.removeFirst()
                corrLux.addLast(_liveLight.value.lux); while (corrLux.size > 120) corrLux.removeFirst()
                corrCpu.addLast((_shizukuSoc.value.maxCoreMhz ?: 0).toFloat()); while (corrCpu.size > 120) corrCpu.removeFirst()
                corrSoc.addLast(soc.toFloat()); while (corrSoc.size > 120) corrSoc.removeFirst()

                if (tick % 5 == 0) {
                    _pearsonMatrix.value = analyticsEngine.computePearsonMatrix(
                        listOf(
                            corrPower.toList(),
                            corrTemp.toList(),
                            corrRsrp.toList(),
                            corrLux.toList(),
                            corrCpu.toList(),
                            corrSoc.toList()
                        )
                    )
                }

                // Resolve live values for ALL 240 Lab metrics every second
                val metricList = allMetrics.value
                if (metricList.isNotEmpty()) {
                    val world = TelemetryWorldState(
                        battery = batSnapshot,
                        imu = imu,
                        light = _liveLight.value,
                        radio = radio,
                        gnss = liveGnss.value,
                        acoustic = acoustic,
                        display = _displayUsage.value,
                        shizuku = _shizukuSoc.value,
                        ext = extendedCollector.snapshot.value,
                        ufs = _ufsBench.value,
                        manifest = _manifest.value,
                        calibration = _calibration.value,
                        sampleCount = sampleCount.value,
                        snapshotCount = capabilitySnapshots.value.size,
                        alertCount = alerts.size,
                        pearsonReady = _pearsonMatrix.value != null,
                        lanUrl = _lanServerUrl.value
                    )
                    _resolvedMetrics.value = all240Resolver.resolveAll(metricList, world)
                }

                if (_lanServerUrl.value != null) {
                    lanServer.latestJsonPayload = """{"device":"PLG110","watts":${String.format("%.2f", watts)},"tempC":${String.format("%.1f", tempC)},"soc":$soc,"voltageV":${String.format("%.2f", voltV)},"radio":"${radio.networkTypeLabel}","rsrp":${radio.rsrpDbm ?: "null"},"wifi":"${radio.wifiStandard}","gnssSats":${liveGnss.value.satellites.size},"acousticDba":${String.format("%.1f", acoustic.dbaCalibrated)},"maxCoreMhz":${_shizukuSoc.value.maxCoreMhz ?: "null"},"activeLabMetrics":${_resolvedMetrics.value.size}}"""
                }

                if (tick % 10 == 0) {
                    dao.insertSample(
                        TelemetrySampleEntity(
                            metricId = "M001",
                            timestampMonoNs = SystemClock.elapsedRealtimeNanos(),
                            timestampUtcMs = System.currentTimeMillis(),
                            valueJson = "{\"watts\":$watts,\"volt_v\":$voltV,\"current_ma\":$currentMa,\"temp_c\":$tempC,\"soc\":$soc}",
                            tierTag = "T1",
                            sourceApi = "BatteryManager.CURRENT_NOW + EXTRA_VOLTAGE",
                            accuracyLevel = 3,
                            calibrationApplied = abs(calibFactor - 1.0) > 0.0001
                        )
                    )
                }
                tick++
                delay(1000L)
            }
        }
    }
}
