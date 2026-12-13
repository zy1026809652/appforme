package com.findx9pro.telemetry.core.capability

import kotlinx.serialization.Serializable

@Serializable
data class SensorProbeItem(
    val type: Int,
    val stringType: String,
    val name: String,
    val vendor: String,
    val maxRange: Float,
    val resolution: Float,
    val minDelayUs: Int,
    val maxFreqHz: Double,
    val fifoMaxEventCount: Int,
    val powerMa: Float,
    val isVendorPrivate: Boolean
)

@Serializable
data class CameraProbeItem(
    val cameraId: String,
    val facing: String,
    val hardwareLevel: String,
    val focalLengthsMm: List<Float>,
    val apertures: List<Float>,
    val pixelArray: String,
    val physicalIds: List<String>,
    val focusDistanceCalibration: String
)

@Serializable
data class DisplayProbeInfo(
    val physicalResolution: String,
    val densityDpi: Int,
    val currentRefreshRateHz: Float,
    val supportedModes: List<String>,
    val hdrTypes: List<String>,
    val wideColorGamut: Boolean
)

@Serializable
data class HardwareFlags(
    val hasSpectralPrivateSensor: Boolean,
    val hasColorTempPrivateSensor: Boolean,
    val hasHallPrivateSensor: Boolean,
    val hasStepCounter: Boolean,
    val hasNfc: Boolean,
    val hasIrBlaster: Boolean,
    val irCarrierRanges: List<String>,
    val supportsHapticPrimitives: Boolean,
    val confirmedNoBarometer: Boolean,
    val confirmedNoUwb: Boolean,
    val confirmedNoSatellite: Boolean
)

@Serializable
data class DeviceCapabilityManifest(
    val schemaVersion: String = "1.0-Phase0",
    val capturedUtcMs: Long,
    val manufacturer: String,
    val model: String,
    val device: String,
    val buildDisplay: String,
    val androidRelease: String,
    val sdkInt: Int,
    val securityPatch: String,
    val kernelVersion: String,
    val pageSizeBytes: Long,
    val cpuCores: Int,
    val shizukuState: String,
    val hardwareFlags: HardwareFlags,
    val display: DisplayProbeInfo,
    val sensorCount: Int,
    val sensors: List<SensorProbeItem>,
    val cameras: List<CameraProbeItem>,
    val sysfsProbe: Map<String, String>
)
