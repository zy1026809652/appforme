package com.findx9pro.telemetry.core.collectors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.findx9pro.telemetry.core.nativebridge.NativeTelemetryBridge
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.pow

data class LiveAcousticSnapshot(
    val permissionGranted: Boolean = false,
    val running: Boolean = false,
    val dbfs: Float = -100f,
    val dbaCalibrated: Float = 0f,
    val peakHz: Float = 0f,
    val yinPitchHz: Float = 0f,
    val octaveBandsDb: List<Float> = emptyList(),
    val nioshDosePct: Double = 0.0
)

@Singleton
class AcousticCollector @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _snapshot = MutableStateFlow(LiveAcousticSnapshot())
    val snapshot: StateFlow<LiveAcousticSnapshot> = _snapshot.asStateFlow()

    private var job: Job? = null
    private var accumulatedNioshPct = 0.0

    @Volatile
    var splOffsetDb: Float = 0.0f

    fun startIfPermitted(scope: CoroutineScope) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            _snapshot.value = LiveAcousticSnapshot(permissionGranted = false, running = false)
            return
        }
        if (job?.isActive == true) return

        job = scope.launch(Dispatchers.IO) {
            val sampleRate = 48000
            val frameSize = 4096
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(frameSize * 2)

            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.UNPROCESSED,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    recorder.release()
                    recorder = AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf
                    )
                }
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    _snapshot.value = LiveAcousticSnapshot(permissionGranted = true, running = false)
                    return@launch
                }

                val pcm = ShortArray(frameSize)
                recorder.startRecording()
                val frameSec = frameSize.toDouble() / sampleRate.toDouble()

                while (isActive) {
                    val read = recorder.read(pcm, 0, frameSize)
                    if (read >= 1024) {
                        val dsp = NativeTelemetryBridge.analyzeAudioFrame(pcm, sampleRate)
                        val calDba = (dsp.dbaProxy + splOffsetDb).coerceIn(15f, 125f)
                        // NIOSH 8-hour criterion: 85 dBA = 100%, 3 dB exchange rate
                        if (calDba >= 70f) {
                            val allowedSec = 28800.0 / 2.0.pow((calDba - 85.0) / 3.0)
                            accumulatedNioshPct += (frameSec / allowedSec) * 100.0
                        }
                        _snapshot.value = LiveAcousticSnapshot(
                            permissionGranted = true,
                            running = true,
                            dbfs = dsp.dbfs,
                            dbaCalibrated = calDba,
                            peakHz = dsp.peakHz,
                            yinPitchHz = dsp.yinPitchHz,
                            octaveBandsDb = dsp.octaveBandsDb.map { (it + splOffsetDb).coerceIn(10f, 110f) },
                            nioshDosePct = accumulatedNioshPct
                        )
                    }
                }
            } catch (_: Throwable) {
                _snapshot.value = _snapshot.value.copy(running = false)
            } finally {
                try {
                    recorder?.stop()
                    recorder?.release()
                } catch (_: Throwable) { }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _snapshot.value = _snapshot.value.copy(running = false)
    }
}
