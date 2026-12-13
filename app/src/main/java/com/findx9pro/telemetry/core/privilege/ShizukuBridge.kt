package com.findx9pro.telemetry.core.privilege

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

enum class ShizukuState(val label: String) {
    NOT_RUNNING("未运行 / 未安装 Shizuku"),
    UNAUTHORIZED("已运行 · 等待授权"),
    GRANTED("已授权 (Layer 3 极客模式就绪)")
}

object ShizukuBridge {

    fun currentState(): ShizukuState {
        return try {
            if (!Shizuku.pingBinder()) {
                ShizukuState.NOT_RUNNING
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                ShizukuState.GRANTED
            } else {
                ShizukuState.UNAUTHORIZED
            }
        } catch (_: Throwable) {
            ShizukuState.NOT_RUNNING
        }
    }

    fun hasPermission(): Boolean = currentState() == ShizukuState.GRANTED

    fun requestPermission(requestCode: Int = 9001) {
        try {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(requestCode)
            }
        } catch (_: Throwable) { }
    }

    /**
     * Executes a read-only shell command via Shizuku privileged process when authorized.
     * Uses reflection safely to stay compatible across Shizuku 13.x builds.
     */
    fun runPrivilegedShell(command: String): String? {
        if (!hasPermission()) return null
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as? Process ?: return null
            val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            process.waitFor()
            out.trim().takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Checks direct or Shizuku-privileged readability of key PLG110 / ColorOS 17 sysfs paths.
     */
    fun probeKeySysfsNodes(): Map<String, String> {
        val candidates = listOf(
            "/sys/class/oplus_chg/battery/batt_soh",
            "/sys/class/oplus_chg/battery/batt_fcc",
            "/sys/class/oplus_chg/battery/voocchg_ing",
            "/sys/class/power_supply/battery/charge_full",
            "/sys/class/power_supply/battery/charge_full_design",
            "/sys/class/power_supply/battery/cycle_count",
            "/sys/class/power_supply/usb/voltage_now",
            "/sys/class/power_supply/usb/current_now",
            "/sys/devices/system/cpu/cpu7/cpufreq/scaling_cur_freq",
            "/proc/gpufreqv2/gpufreq_status",
            "/sys/block/zram0/mm_stat"
        )
        val granted = hasPermission()
        val result = LinkedHashMap<String, String>()
        for (path in candidates) {
            result[path] = try {
                val f = File(path)
                when {
                    f.canRead() -> "READABLE: " + (f.readText().trim().lineSequence().firstOrNull() ?: "")
                    granted -> {
                        val viaShizuku = runPrivilegedShell("cat $path 2>/dev/null")
                        if (viaShizuku != null) "SHIZUKU: ${viaShizuku.lineSequence().firstOrNull() ?: ""}"
                        else if (!f.exists()) "NOT_FOUND"
                        else "N/A (SELinux 受限)"
                    }
                    !f.exists() -> "NOT_FOUND"
                    else -> "N/A (SELinux 受限 / 需 Shizuku 授权)"
                }
            } catch (_: Throwable) {
                "N/A (SELinux 受限 / 需 Shizuku 授权)"
            }
        }
        return result
    }
}
