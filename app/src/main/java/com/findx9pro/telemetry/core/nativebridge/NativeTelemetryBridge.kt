package com.findx9pro.telemetry.core.nativebridge

data class UfsDirectIoResult(
    val seqWriteMBs: Float,
    val seqReadMBs: Float,
    val rand4kReadIops: Float,
    val nativeLoaded: Boolean
)

data class AcousticDspResult(
    val dbfs: Float,
    val dbaProxy: Float,
    val peakHz: Float,
    val yinPitchHz: Float,
    val octaveBandsDb: List<Float>,
    val nativeLoaded: Boolean
)

data class Iso2631Result(
    val weightedRms: Float,
    val vdv: Float,
    val nativeLoaded: Boolean
)

object NativeTelemetryBridge {
    private val isLoaded: Boolean = try {
        System.loadLibrary("findx9pro_telemetry_native")
        true
    } catch (_: Throwable) {
        false
    }

    private external fun nativeRunUfsDirectIoBenchmark(filePath: String, totalMb: Int): FloatArray
    private external fun nativeAnalyzeAudioFrame(pcmArray: ShortArray, sampleRate: Int): FloatArray
    private external fun nativeComputeIso2631Vibration(
        xArr: FloatArray,
        yArr: FloatArray,
        zArr: FloatArray,
        dtSec: Float
    ): FloatArray

    fun runUfsDirectIoBenchmark(filePath: String, totalMb: Int = 16): UfsDirectIoResult {
        if (!isLoaded) return UfsDirectIoResult(0f, 0f, 0f, false)
        val r = nativeRunUfsDirectIoBenchmark(filePath, totalMb)
        return UfsDirectIoResult(
            seqWriteMBs = r.getOrElse(0) { 0f },
            seqReadMBs = r.getOrElse(1) { 0f },
            rand4kReadIops = r.getOrElse(2) { 0f },
            nativeLoaded = true
        )
    }

    fun analyzeAudioFrame(pcm: ShortArray, sampleRate: Int): AcousticDspResult {
        if (!isLoaded) {
            return AcousticDspResult(-100f, 0f, 0f, 0f, emptyList(), false)
        }
        val r = nativeAnalyzeAudioFrame(pcm, sampleRate)
        val bands = (4..14).map { r.getOrElse(it) { 10f } }
        return AcousticDspResult(
            dbfs = r.getOrElse(0) { -100f },
            dbaProxy = r.getOrElse(1) { 0f },
            peakHz = r.getOrElse(2) { 0f },
            yinPitchHz = r.getOrElse(3) { 0f },
            octaveBandsDb = bands,
            nativeLoaded = true
        )
    }

    fun computeIso2631(x: FloatArray, y: FloatArray, z: FloatArray, dtSec: Float): Iso2631Result {
        if (!isLoaded || x.size < 2) return Iso2631Result(0f, 0f, isLoaded)
        val r = nativeComputeIso2631Vibration(x, y, z, dtSec)
        return Iso2631Result(
            weightedRms = r.getOrElse(0) { 0f },
            vdv = r.getOrElse(1) { 0f },
            nativeLoaded = true
        )
    }
}
