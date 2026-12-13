package com.findx9pro.telemetry.core.collectors

import com.findx9pro.telemetry.core.privilege.ShizukuBridge
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class ShizukuSocSnapshot(
    val shizukuGranted: Boolean = false,
    val cpuFreqsMhz: List<Int> = emptyList(),
    val maxCoreMhz: Int? = null,
    val thermalZonesC: Map<String, Float> = emptyMap(),
    val batteryCycleCount: Int? = null,
    val chargeFullMah: Int? = null
)

@Singleton
class ShizukuSystemCollector @Inject constructor() {

    fun sample(): ShizukuSocSnapshot {
        val granted = ShizukuBridge.hasPermission()
        val freqs = ArrayList<Int>(8)
        for (core in 0..7) {
            val raw = readNode("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq", granted)
            val khz = raw?.trim()?.toIntOrNull()
            if (khz != null && khz > 0) freqs.add(khz / 1000)
        }

        val thermals = LinkedHashMap<String, Float>()
        for (zone in 0..12) {
            val type = readNode("/sys/class/thermal/thermal_zone$zone/type", granted)?.trim()
            val tempRaw = readNode("/sys/class/thermal/thermal_zone$zone/temp", granted)?.trim()?.toFloatOrNull()
            if (!type.isNullOrBlank() && tempRaw != null && tempRaw > 0f) {
                val c = if (tempRaw > 1000f) tempRaw / 1000f else tempRaw
                if (c in 5f..120f) thermals[type] = c
            }
        }

        val cycleCount = readNode("/sys/class/power_supply/battery/cycle_count", granted)?.trim()?.toIntOrNull()
        val chargeFullUah = readNode("/sys/class/power_supply/battery/charge_full", granted)?.trim()?.toIntOrNull()
        val chargeFullMah = chargeFullUah?.let { if (it > 100_000) it / 1000 else it }

        return ShizukuSocSnapshot(
            shizukuGranted = granted,
            cpuFreqsMhz = freqs,
            maxCoreMhz = freqs.maxOrNull(),
            thermalZonesC = thermals,
            batteryCycleCount = cycleCount,
            chargeFullMah = chargeFullMah
        )
    }

    private fun readNode(path: String, useShizukuFallback: Boolean): String? {
        try {
            val f = File(path)
            if (f.canRead()) return f.readText()
        } catch (_: Throwable) { }
        if (!useShizukuFallback) return null
        return try {
            ShizukuBridge.runPrivilegedShell("cat $path 2>/dev/null")
        } catch (_: Throwable) {
            null
        }
    }
}
