#include <jni.h>
#include <fcntl.h>
#include <unistd.h>
#include <stdlib.h>
#include <string.h>
#include <math.h>
#include <time.h>
#include <vector>
#include <algorithm>
#include <string>

static double now_sec_monotonic() {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (double)ts.tv_sec + (double)ts.tv_nsec * 1e-9;
}

// In-place Radix-2 Cooley-Tukey FFT (n must be power of 2)
static void fft_radix2(std::vector<double>& re, std::vector<double>& im) {
    const size_t n = re.size();
    for (size_t i = 1, j = 0; i < n; ++i) {
        size_t bit = n >> 1;
        for (; j & bit; bit >>= 1) j ^= bit;
        j ^= bit;
        if (i < j) {
            std::swap(re[i], re[j]);
            std::swap(im[i], im[j]);
        }
    }
    for (size_t len = 2; len <= n; len <<= 1) {
        double ang = -2.0 * M_PI / (double)len;
        double wlenRe = cos(ang);
        double wlenIm = sin(ang);
        for (size_t i = 0; i < n; i += len) {
            double wRe = 1.0, wIm = 0.0;
            for (size_t j = 0; j < len / 2; ++j) {
                double uRe = re[i + j], uIm = im[i + j];
                double vRe = re[i + j + len / 2] * wRe - im[i + j + len / 2] * wIm;
                double vIm = re[i + j + len / 2] * wIm + im[i + j + len / 2] * wRe;
                re[i + j] = uRe + vRe;
                im[i + j] = uIm + vIm;
                re[i + j + len / 2] = uRe - vRe;
                im[i + j + len / 2] = uIm - vIm;
                double nextRe = wRe * wlenRe - wIm * wlenIm;
                wIm = wRe * wlenIm + wIm * wlenRe;
                wRe = nextRe;
            }
        }
    }
}

// IEC 61672-1 A-weighting gain (dB) at frequency f (Hz)
static double iec_a_weight_db(double f) {
    if (f < 10.0) return -70.0;
    double f2 = f * f;
    double ra = (12194.0 * 12194.0 * f2 * f2) /
                ((f2 + 20.6 * 20.6) *
                 sqrt((f2 + 107.7 * 107.7) * (f2 + 737.9 * 737.9)) *
                 (f2 + 12194.0 * 12194.0));
    if (ra <= 1e-12) return -70.0;
    return 20.0 * log10(ra) + 2.0;
}

// Simplified YIN fundamental pitch estimator (Hz), returns 0 if unvoiced/quiet
static double yin_pitch_hz(const std::vector<double>& x, int sampleRate) {
    const int W = std::min((int)x.size() / 2, 1024);
    const int minLag = std::max(2, sampleRate / 1000); // up to 1000 Hz
    const int maxLag = std::min(W - 1, sampleRate / 60); // down to 60 Hz
    if (maxLag <= minLag) return 0.0;

    std::vector<double> diff(maxLag + 1, 0.0);
    for (int tau = 1; tau <= maxLag; ++tau) {
        double sum = 0.0;
        for (int j = 0; j < W; ++j) {
            double d = x[j] - x[j + tau];
            sum += d * d;
        }
        diff[tau] = sum;
    }

    std::vector<double> cmnd(maxLag + 1, 1.0);
    double running = 0.0;
    for (int tau = 1; tau <= maxLag; ++tau) {
        running += diff[tau];
        cmnd[tau] = (running > 1e-12) ? (diff[tau] * tau / running) : 1.0;
    }

    int bestTau = -1;
    double bestVal = 0.22; // YIN aperiodicity threshold
    for (int tau = minLag; tau <= maxLag; ++tau) {
        if (cmnd[tau] < bestVal) {
            bestVal = cmnd[tau];
            bestTau = tau;
            while (tau + 1 <= maxLag && cmnd[tau + 1] < cmnd[tau]) {
                tau++;
                bestTau = tau;
                bestVal = cmnd[tau];
            }
            break;
        }
    }
    return (bestTau > 0) ? ((double)sampleRate / (double)bestTau) : 0.0;
}

/**
 * JNI: UFS 4.1 O_DIRECT | O_SYNC real storage benchmark (bypasses Linux Page Cache).
 * Returns float[3]: [seqWriteMBs, seqReadMBs, rand4kReadIops]
 */
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_findx9pro_telemetry_core_nativebridge_NativeTelemetryBridge_nativeRunUfsDirectIoBenchmark(
        JNIEnv* env, jobject /* thiz */, jstring filePath, jint totalMb) {
    jfloatArray out = env->NewFloatArray(3);
    float res[3] = {0.0f, 0.0f, 0.0f};

    const char* path = env->GetStringUTFChars(filePath, nullptr);
    if (!path) {
        env->SetFloatArrayRegion(out, 0, 3, res);
        return out;
    }

    const size_t align = 4096;
    const size_t block = 256 * 1024; // 256 KB sequential block
    const size_t totalBytes = (size_t)std::max(4, std::min(64, (int)totalMb)) * 1024 * 1024;
    void* buf = nullptr;
    if (posix_memalign(&buf, align, block) != 0 || !buf) {
        env->ReleaseStringUTFChars(filePath, path);
        env->SetFloatArrayRegion(out, 0, 3, res);
        return out;
    }
    memset(buf, 0xA5, block);

    // 1. Sequential O_DIRECT | O_SYNC write
    int fd = open(path, O_CREAT | O_TRUNC | O_WRONLY | O_DIRECT | O_SYNC, 0600);
    if (fd < 0) {
        // Fallback to O_SYNC only if filesystem rejects O_DIRECT
        fd = open(path, O_CREAT | O_TRUNC | O_WRONLY | O_SYNC, 0600);
    }
    if (fd >= 0) {
        double t0 = now_sec_monotonic();
        size_t written = 0;
        while (written < totalBytes) {
            ssize_t n = write(fd, buf, block);
            if (n <= 0) break;
            written += (size_t)n;
        }
        fsync(fd);
        double dt = std::max(1e-6, now_sec_monotonic() - t0);
        res[0] = (float)((double)written / (1024.0 * 1024.0) / dt);
        close(fd);
    }

    // 2. Sequential O_DIRECT read
    fd = open(path, O_RDONLY | O_DIRECT);
    if (fd < 0) fd = open(path, O_RDONLY);
    if (fd >= 0) {
        double t0 = now_sec_monotonic();
        size_t readTotal = 0;
        while (readTotal < totalBytes) {
            ssize_t n = read(fd, buf, block);
            if (n <= 0) break;
            readTotal += (size_t)n;
        }
        double dt = std::max(1e-6, now_sec_monotonic() - t0);
        res[1] = (float)((double)readTotal / (1024.0 * 1024.0) / dt);

        // 3. Random 4KB O_DIRECT read IOPS (512 samples)
        const int randOps = 512;
        const size_t maxPages = totalBytes / align;
        if (maxPages > 1) {
            double rt0 = now_sec_monotonic();
            int done = 0;
            unsigned int seed = 0x5A17C3u;
            for (int i = 0; i < randOps; ++i) {
                seed = seed * 1664525u + 1013904223u;
                off_t off = (off_t)((seed % maxPages) * align);
                if (pread(fd, buf, align, off) == (ssize_t)align) done++;
            }
            double rdt = std::max(1e-6, now_sec_monotonic() - rt0);
            res[2] = (float)((double)done / rdt);
        }
        close(fd);
    }

    unlink(path);
    free(buf);
    env->ReleaseStringUTFChars(filePath, path);
    env->SetFloatArrayRegion(out, 0, 3, res);
    return out;
}

/**
 * JNI: 4096-pt Radix-2 FFT + Hann Window + IEC A-Weighting + YIN Pitch.
 * Input: 16-bit PCM short array (AudioSource.UNPROCESSED).
 * Returns float[15]:
 *   [0] = dBFS_unweighted, [1] = dBA_proxy (uncalibrated +94dB ref), [2] = peakHz, [3] = yinPitchHz,
 *   [4..14] = 11 1/3-octave band levels (63Hz, 125Hz, 250Hz, 500Hz, 1k, 2k, 4k, 6.3k, 8k, 12.5k, 16k)
 */
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_findx9pro_telemetry_core_nativebridge_NativeTelemetryBridge_nativeAnalyzeAudioFrame(
        JNIEnv* env, jobject /* thiz */, jshortArray pcmArray, jint sampleRate) {
    jfloatArray out = env->NewFloatArray(15);
    float res[15] = {0};

    jsize len = env->GetArrayLength(pcmArray);
    if (len < 512) {
        env->SetFloatArrayRegion(out, 0, 15, res);
        return out;
    }

    jshort* pcm = env->GetShortArrayElements(pcmArray, nullptr);
    const size_t N = (len >= 4096) ? 4096 : ((len >= 2048) ? 2048 : 1024);
    std::vector<double> norm(N, 0.0);
    std::vector<double> re(N, 0.0);
    std::vector<double> im(N, 0.0);

    double sumSq = 0.0;
    for (size_t i = 0; i < N; ++i) {
        double s = (double)pcm[i] / 32768.0;
        norm[i] = s;
        sumSq += s * s;
        double hann = 0.5 * (1.0 - cos(2.0 * M_PI * (double)i / (double)(N - 1)));
        re[i] = s * hann;
    }
    env->ReleaseShortArrayElements(pcmArray, pcm, JNI_ABORT);

    double rms = sqrt(sumSq / (double)N);
    double dbfs = (rms > 1e-9) ? (20.0 * log10(rms)) : -100.0;

    fft_radix2(re, im);

    double binHz = (double)sampleRate / (double)N;
    double weightedPower = 0.0;
    double peakMag = 0.0;
    double peakHz = 0.0;

    const double centers[11] = {63, 125, 250, 500, 1000, 2000, 4000, 6300, 8000, 12500, 16000};
    double bandPower[11] = {0};

    for (size_t k = 1; k < N / 2; ++k) {
        double f = k * binHz;
        double mag2 = (re[k] * re[k] + im[k] * im[k]) / ((double)N * (double)N);
        if (mag2 > peakMag && f >= 30.0) {
            peakMag = mag2;
            peakHz = f;
        }
        double aDb = iec_a_weight_db(f);
        double aLin = pow(10.0, aDb / 10.0);
        weightedPower += mag2 * aLin;

        for (int b = 0; b < 11; ++b) {
            double low = centers[b] / 1.189;
            double high = centers[b] * 1.189;
            if (f >= low && f <= high) {
                bandPower[b] += mag2;
                break;
            }
        }
    }

    double dbaProxy = (weightedPower > 1e-14) ? (10.0 * log10(weightedPower) + 94.0) : 18.0;
    double pitch = (rms > 0.004) ? yin_pitch_hz(norm, sampleRate) : 0.0;

    res[0] = (float)dbfs;
    res[1] = (float)std::max(15.0, std::min(120.0, dbaProxy));
    res[2] = (float)peakHz;
    res[3] = (float)pitch;
    for (int b = 0; b < 11; ++b) {
        double db = (bandPower[b] > 1e-14) ? (10.0 * log10(bandPower[b]) + 94.0) : 12.0;
        res[4 + b] = (float)std::max(10.0, std::min(100.0, db));
    }

    env->SetFloatArrayRegion(out, 0, 15, res);
    return out;
}

/**
 * JNI: ISO 2631 triaxial vibration RMS & VDV (m/s^2) from real IMU arrays.
 * Returns float[2]: [weightedRms, vdv]
 */
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_findx9pro_telemetry_core_nativebridge_NativeTelemetryBridge_nativeComputeIso2631Vibration(
        JNIEnv* env, jobject /* thiz */, jfloatArray xArr, jfloatArray yArr, jfloatArray zArr, jfloat dtSec) {
    jfloatArray out = env->NewFloatArray(2);
    float res[2] = {0.0f, 0.0f};

    jsize n = env->GetArrayLength(xArr);
    if (n < 2) {
        env->SetFloatArrayRegion(out, 0, 2, res);
        return out;
    }

    jfloat* x = env->GetFloatArrayElements(xArr, nullptr);
    jfloat* y = env->GetFloatArrayElements(yArr, nullptr);
    jfloat* z = env->GetFloatArrayElements(zArr, nullptr);

    double meanX = 0, meanY = 0, meanZ = 0;
    for (jsize i = 0; i < n; ++i) {
        meanX += x[i]; meanY += y[i]; meanZ += z[i];
    }
    meanX /= n; meanY /= n; meanZ /= n;

    double sumSq = 0.0;
    double sumQuad = 0.0;
    for (jsize i = 0; i < n; ++i) {
        double dx = (x[i] - meanX) * 1.4; // ISO 2631 horizontal k=1.4
        double dy = (y[i] - meanY) * 1.4;
        double dz = (z[i] - meanZ) * 1.0; // ISO 2631 vertical k=1.0
        double a2 = dx * dx + dy * dy + dz * dz;
        sumSq += a2;
        sumQuad += a2 * a2 * (double)dtSec;
    }

    res[0] = (float)sqrt(sumSq / (double)n);
    res[1] = (float)pow(sumQuad, 0.25);

    env->ReleaseFloatArrayElements(xArr, x, JNI_ABORT);
    env->ReleaseFloatArrayElements(yArr, y, JNI_ABORT);
    env->ReleaseFloatArrayElements(zArr, z, JNI_ABORT);
    env->SetFloatArrayRegion(out, 0, 2, res);
    return out;
}
