package com.findx9pro.telemetry.core.capability

import android.content.Context
import android.hardware.ConsumerIrManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.VibrationEffect
import android.os.VibratorManager
import android.system.Os
import android.system.OsConstants
import android.view.Display
import com.findx9pro.telemetry.core.privilege.ShizukuBridge
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CapabilityProbeEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { prettyPrint = true }

    @Suppress("DEPRECATION")
    fun runFullProbe(): DeviceCapabilityManifest {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rawSensors = sm.getSensorList(Sensor.TYPE_ALL)
        val sensorItems = rawSensors.map { s ->
            val maxHz = if (s.minDelay > 0) 1_000_000.0 / s.minDelay else 0.0
            SensorProbeItem(
                type = s.type,
                stringType = s.stringType ?: "",
                name = s.name,
                vendor = s.vendor,
                maxRange = s.maximumRange,
                resolution = s.resolution,
                minDelayUs = s.minDelay,
                maxFreqHz = maxHz,
                fifoMaxEventCount = s.fifoMaxEventCount,
                powerMa = s.power,
                isVendorPrivate = s.type >= Sensor.TYPE_DEVICE_PRIVATE_BASE
            )
        }

        val hasSpectral = sensorItems.any {
            it.name.contains("spectr", true) || it.stringType.contains("spectr", true) || it.name.contains("flicker", true)
        }
        val hasColorTemp = sensorItems.any {
            it.name.contains("cct", true) || it.name.contains("color", true) || it.stringType.contains("color", true)
        }
        val hasHall = sensorItems.any {
            it.name.contains("hall", true) || it.stringType.contains("hall", true)
        }
        val hasStep = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
        val hasBarometer = sm.getDefaultSensor(Sensor.TYPE_PRESSURE) != null

        val cameras = probeCameras()
        val displayInfo = probeDisplay()

        val irMgr = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        val hasIr = try { irMgr?.hasIrEmitter() == true } catch (_: Throwable) { false }
        val irRanges = try {
            irMgr?.carrierFrequencies?.map { "${it.minFrequency / 1000}-${it.maxFrequency / 1000}kHz" } ?: emptyList()
        } catch (_: Throwable) { emptyList() }

        val hasNfc = try { NfcAdapter.getDefaultAdapter(context) != null } catch (_: Throwable) { false }
        val supportsHaptics = try {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_TICK,
                VibrationEffect.Composition.PRIMITIVE_CLICK
            )
        } catch (_: Throwable) { false }

        val pageSize = try { Os.sysconf(OsConstants._SC_PAGESIZE) } catch (_: Throwable) { 4096L }

        return DeviceCapabilityManifest(
            capturedUtcMs = System.currentTimeMillis(),
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            device = Build.DEVICE,
            buildDisplay = Build.DISPLAY,
            androidRelease = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH,
            kernelVersion = System.getProperty("os.version") ?: "unknown",
            pageSizeBytes = pageSize,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            shizukuState = ShizukuBridge.currentState().label,
            hardwareFlags = HardwareFlags(
                hasSpectralPrivateSensor = hasSpectral,
                hasColorTempPrivateSensor = hasColorTemp,
                hasHallPrivateSensor = hasHall,
                hasStepCounter = hasStep,
                hasNfc = hasNfc,
                hasIrBlaster = hasIr,
                irCarrierRanges = irRanges,
                supportsHapticPrimitives = supportsHaptics,
                confirmedNoBarometer = !hasBarometer,
                confirmedNoUwb = true,
                confirmedNoSatellite = true
            ),
            display = displayInfo,
            sensorCount = sensorItems.size,
            sensors = sensorItems,
            cameras = cameras,
            sysfsProbe = ShizukuBridge.probeKeySysfsNodes()
        )
    }

    fun toJson(manifest: DeviceCapabilityManifest): String = json.encodeToString(manifest)

    fun exportManifestFile(manifest: DeviceCapabilityManifest): File {
        val dir = File(context.cacheDir, "manifests").apply { mkdirs() }
        val file = File(dir, "device_capability_manifest.json")
        file.writeText(toJson(manifest), Charsets.UTF_8)
        return file
    }

    private fun probeCameras(): List<CameraProbeItem> {
        val list = mutableListOf<CameraProbeItem>()
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            for (id in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(id)
                val facing = when (chars.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_BACK -> "BACK"
                    CameraCharacteristics.LENS_FACING_FRONT -> "FRONT"
                    else -> "EXTERNAL"
                }
                val level = when (chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                    else -> "OTHER"
                }
                val focals = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.toList() ?: emptyList()
                val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.toList() ?: emptyList()
                val size = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                val cal = when (chars.get(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION)) {
                    CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_CALIBRATED -> "CALIBRATED"
                    CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_APPROXIMATE -> "APPROXIMATE"
                    else -> "UNCALIBRATED"
                }
                list.add(
                    CameraProbeItem(
                        cameraId = id,
                        facing = facing,
                        hardwareLevel = level,
                        focalLengthsMm = focals,
                        apertures = apertures,
                        pixelArray = if (size != null) "${size.width}x${size.height}" else "unknown",
                        physicalIds = chars.physicalCameraIds.toList(),
                        focusDistanceCalibration = cal
                    )
                )
            }
            list
        } catch (_: Throwable) {
            list
        }
    }

    @Suppress("DEPRECATION")
    private fun probeDisplay(): DisplayProbeInfo {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = context.resources.displayMetrics
        val modes = display?.supportedModes?.map {
            "${it.physicalWidth}x${it.physicalHeight}@${it.refreshRate.toInt()}Hz"
        }?.distinct() ?: emptyList()
        val hdr = display?.hdrCapabilities?.supportedHdrTypes?.map {
            when (it) {
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                else -> "HDR($it)"
            }
        }?.distinct() ?: emptyList()
        return DisplayProbeInfo(
            physicalResolution = "${display?.mode?.physicalWidth ?: metrics.widthPixels}x${display?.mode?.physicalHeight ?: metrics.heightPixels}",
            densityDpi = metrics.densityDpi,
            currentRefreshRateHz = display?.refreshRate ?: 60f,
            supportedModes = modes,
            hdrTypes = hdr,
            wideColorGamut = display?.isWideColorGamut == true
        )
    }
}
