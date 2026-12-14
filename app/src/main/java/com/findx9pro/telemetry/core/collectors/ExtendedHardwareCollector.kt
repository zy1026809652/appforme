package com.findx9pro.telemetry.core.collectors

import android.app.ActivityManager
import android.content.Context
import android.hardware.ConsumerIrManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.usb.UsbManager
import android.media.AudioManager
import android.nfc.NfcAdapter
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.sqrt

data class ExtendedHardwareSnapshot(
    val ramTotalMb: Long = 0L,
    val ramAvailMb: Long = 0L,
    val ramUsedPct: Float = 0f,
    val lowMemory: Boolean = false,
    val storageTotalGb: Double = 0.0,
    val storageFreeGb: Double = 0.0,
    val storageUsedPct: Float = 0f,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val uptimeHours: Double = 0.0,
    val gyroAvailable: Boolean = false,
    val gyroX: Float = 0f,
    val gyroY: Float = 0f,
    val gyroZ: Float = 0f,
    val gyroMagRadS: Float = 0f,
    val magAvailable: Boolean = false,
    val magX: Float = 0f,
    val magY: Float = 0f,
    val magZ: Float = 0f,
    val magFluxUt: Float = 0f,
    val compassAzimuthDeg: Float = 0f,
    val proximityAvailable: Boolean = false,
    val proximityCm: Float = 0f,
    val stepCounterAvailable: Boolean = false,
    val stepsSinceBoot: Long = 0L,
    val hallAvailable: Boolean = false,
    val hallRawValue: Float = 0f,
    val nfcSupported: Boolean = false,
    val nfcEnabled: Boolean = false,
    val irSupported: Boolean = false,
    val irCarrierSummary: String = "N/A",
    val usbOtgDeviceCount: Int = 0,
    val mediaVolumePct: Int = 0,
    val audioModeLabel: String = "正常"
)

@Singleton
class ExtendedHardwareCollector @Inject constructor(
    @ApplicationContext private val context: Context
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val _snapshot = MutableStateFlow(ExtendedHardwareSnapshot())
    val snapshot: StateFlow<ExtendedHardwareSnapshot> = _snapshot.asStateFlow()

    private var hallVendorType = -1
    private var lastGyroEmitNs = 0L
    private var lastMagEmitNs = 0L
    private var started = false

    fun start() {
        if (started) return
        started = true

        val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE_UNCALIBRATED)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (gyro != null) {
            sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_UI)
            _snapshot.value = _snapshot.value.copy(gyroAvailable = true)
        }

        val mag = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (mag != null) {
            sensorManager.registerListener(this, mag, SensorManager.SENSOR_DELAY_UI)
            _snapshot.value = _snapshot.value.copy(magAvailable = true)
        }

        val prox = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        if (prox != null) {
            sensorManager.registerListener(this, prox, SensorManager.SENSOR_DELAY_NORMAL)
            _snapshot.value = _snapshot.value.copy(proximityAvailable = true)
        }

        val step = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (step != null) {
            sensorManager.registerListener(this, step, SensorManager.SENSOR_DELAY_NORMAL)
            _snapshot.value = _snapshot.value.copy(stepCounterAvailable = true)
        }

        val hall = sensorManager.getSensorList(Sensor.TYPE_ALL).firstOrNull { s ->
            s.type >= 65536 && (s.name.contains("hall", ignoreCase = true) || s.stringType.contains("hall", ignoreCase = true))
        }
        if (hall != null) {
            hallVendorType = hall.type
            try {
                sensorManager.registerListener(this, hall, SensorManager.SENSOR_DELAY_NORMAL)
                _snapshot.value = _snapshot.value.copy(hallAvailable = true)
            } catch (_: Throwable) { }
        }

        pollSystemMetrics()
    }

    fun pollSystemMetrics() {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalMb = mi.totalMem / (1024L * 1024L)
        val availMb = mi.availMem / (1024L * 1024L)
        val ramPct = if (totalMb > 0L) ((totalMb - availMb).toFloat() / totalMb.toFloat()) * 100f else 0f

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalGb = stat.totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        val freeGb = stat.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        val usedStoragePct = if (totalGb > 0.0) (((totalGb - freeGb) / totalGb) * 100.0).toFloat() else 0f

        val nfc = try { NfcAdapter.getDefaultAdapter(context) } catch (_: Throwable) { null }
        val ir = try { context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager } catch (_: Throwable) { null }
        val hasIr = try { ir?.hasIrEmitter() == true } catch (_: Throwable) { false }
        val irRanges = if (hasIr) {
            try {
                ir?.carrierFrequencies?.joinToString(", ") { "${it.minFrequency / 1000}-${it.maxFrequency / 1000}kHz" } ?: "38kHz"
            } catch (_: Throwable) { "38kHz" }
        } else "N/A"

        val usbCount = try {
            val um = context.getSystemService(Context.USB_SERVICE) as UsbManager
            um.deviceList.size
        } catch (_: Throwable) { 0 }

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val curVol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val volPct = (curVol * 100) / maxVol
        val modeLabel = when (audio.mode) {
            AudioManager.MODE_IN_CALL -> "通话中"
            AudioManager.MODE_IN_COMMUNICATION -> "VoIP 通话"
            AudioManager.MODE_RINGTONE -> "响铃"
            else -> "常规媒体"
        }

        _snapshot.value = _snapshot.value.copy(
            ramTotalMb = totalMb,
            ramAvailMb = availMb,
            ramUsedPct = ramPct,
            lowMemory = mi.lowMemory,
            storageTotalGb = totalGb,
            storageFreeGb = freeGb,
            storageUsedPct = usedStoragePct,
            uptimeHours = SystemClock.elapsedRealtime() / 3_600_000.0,
            nfcSupported = nfc != null,
            nfcEnabled = nfc?.isEnabled == true,
            irSupported = hasIr,
            irCarrierSummary = irRanges,
            usbOtgDeviceCount = usbCount,
            mediaVolumePct = volPct,
            audioModeLabel = modeLabel
        )
    }

    /**
     * Emits a real, harmless 38kHz short IR test carrier burst on Find X9 Pro's IR blaster.
     */
    fun transmitIrTestPulse(): Boolean {
        return try {
            val ir = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager ?: return false
            if (!ir.hasIrEmitter()) return false
            // Short 38kHz diagnostic pulse (microseconds on/off)
            ir.transmit(38000, intArrayOf(9000, 4500, 560, 560, 560, 1690, 560, 560))
            true
        } catch (_: Throwable) {
            false
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE_UNCALIBRATED, Sensor.TYPE_GYROSCOPE -> {
                if (event.timestamp - lastGyroEmitNs < 120_000_000L) return
                lastGyroEmitNs = event.timestamp
                val x = event.values.getOrElse(0) { 0f }
                val y = event.values.getOrElse(1) { 0f }
                val z = event.values.getOrElse(2) { 0f }
                val mag = sqrt(x * x + y * y + z * z)
                _snapshot.value = _snapshot.value.copy(gyroX = x, gyroY = y, gyroZ = z, gyroMagRadS = mag)
            }
            Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED, Sensor.TYPE_MAGNETIC_FIELD -> {
                if (event.timestamp - lastMagEmitNs < 150_000_000L) return
                lastMagEmitNs = event.timestamp
                val x = event.values.getOrElse(0) { 0f }
                val y = event.values.getOrElse(1) { 0f }
                val z = event.values.getOrElse(2) { 0f }
                val flux = sqrt(x * x + y * y + z * z)
                val deg = ((Math.toDegrees(atan2(y.toDouble(), x.toDouble())) + 360.0) % 360.0).toFloat()
                _snapshot.value = _snapshot.value.copy(
                    magX = x, magY = y, magZ = z, magFluxUt = flux, compassAzimuthDeg = deg
                )
            }
            Sensor.TYPE_PROXIMITY -> {
                _snapshot.value = _snapshot.value.copy(proximityCm = event.values.getOrElse(0) { 0f })
            }
            Sensor.TYPE_STEP_COUNTER -> {
                _snapshot.value = _snapshot.value.copy(stepsSinceBoot = event.values.getOrElse(0) { 0f }.toLong())
            }
            hallVendorType -> {
                _snapshot.value = _snapshot.value.copy(hallRawValue = event.values.getOrElse(0) { 0f })
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun stop() {
        if (!started) return
        try { sensorManager.unregisterListener(this) } catch (_: Throwable) { }
        started = false
    }
}
