package com.findx9pro.telemetry.core.collectors

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Process
import android.provider.Settings
import android.view.Display
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class DisplayUsageSnapshot(
    val refreshRateHz: Float = 0f,
    val brightnessRaw: Int = -1,
    val usageAccessGranted: Boolean = false,
    val todayScreenOnMinutes: Long = 0L,
    val todayUnlockCount: Int = 0,
    val topForegroundApp: String = "N/A（需使用情况访问权限）"
)

@Singleton
class DisplayUsageCollector @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun sample(): DisplayUsageSnapshot {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val hz = display?.mode?.refreshRate ?: 0f
        val brightness = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, -1)
        } catch (_: Throwable) { -1 }

        val granted = hasUsageAccess()
        if (!granted) {
            return DisplayUsageSnapshot(
                refreshRateHz = hz,
                brightnessRaw = brightness,
                usageAccessGranted = false
            )
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val startOfDay = now - 24L * 3600L * 1000L
        val events = usm.queryEvents(startOfDay, now)
        val event = UsageEvents.Event()

        // Exact ACTIVITY_RESUMED <-> ACTIVITY_PAUSED pairing (never inaccurate aggregated buckets)
        val openStart = HashMap<String, Long>()
        val durationMs = HashMap<String, Long>()
        var unlocks = 0

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.KEYGUARD_HIDDEN -> unlocks++
                UsageEvents.Event.ACTIVITY_RESUMED -> openStart[pkg] = event.timeStamp
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = openStart.remove(pkg)
                    if (start != null && event.timeStamp > start) {
                        val delta = (event.timeStamp - start).coerceAtMost(4L * 3600L * 1000L)
                        durationMs[pkg] = (durationMs[pkg] ?: 0L) + delta
                    }
                }
            }
        }

        val totalMs = durationMs.values.sum()
        val topEntry = durationMs.maxByOrNull { it.value }
        val topLabel = if (topEntry != null) {
            "${topEntry.key.substringAfterLast('.')} (${topEntry.value / 60_000L} min)"
        } else {
            "暂无记录"
        }

        return DisplayUsageSnapshot(
            refreshRateHz = hz,
            brightnessRaw = brightness,
            usageAccessGranted = true,
            todayScreenOnMinutes = totalMs / 60_000L,
            todayUnlockCount = unlocks,
            topForegroundApp = topLabel
        )
    }

    private fun hasUsageAccess(): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            false
        }
    }
}
