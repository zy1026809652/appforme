package com.findx9pro.telemetry.core.analytics

import com.findx9pro.telemetry.core.database.entity.CapabilitySnapshotEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sqrt

data class RuleAlertEvent(
    val id: String,
    val title: String,
    val detail: String,
    val severity: String, // INFO, WARN, CRITICAL
    val timestampMs: Long
)

data class OtaDiffReport(
    val hasEnoughSnapshots: Boolean,
    val summary: String,
    val details: List<String>
)

@Singleton
class HardwareAnalyticsEngine @Inject constructor() {

    /**
     * Real Pearson correlation matrix across N numeric telemetry channels.
     * Returns null when fewer than 30 paired real samples exist (Zero-Fallback).
     */
    fun computePearsonMatrix(seriesList: List<List<Float>>): List<List<Float>>? {
        if (seriesList.isEmpty()) return null
        val minLen = seriesList.minOfOrNull { it.size } ?: 0
        if (minLen < 30) return null

        val k = seriesList.size
        return List(k) { i ->
            List(k) { j ->
                if (i == j) 1.0f else pearson(seriesList[i].takeLast(minLen), seriesList[j].takeLast(minLen))
            }
        }
    }

    private fun pearson(x: List<Float>, y: List<Float>): Float {
        val n = minOf(x.size, y.size)
        if (n < 2) return 0f
        var meanX = 0.0
        var meanY = 0.0
        for (i in 0 until n) {
            meanX += x[i]
            meanY += y[i]
        }
        meanX /= n
        meanY /= n

        var num = 0.0
        var denX = 0.0
        var denY = 0.0
        for (i in 0 until n) {
            val dx = x[i] - meanX
            val dy = y[i] - meanY
            num += dx * dy
            denX += dx * dx
            denY += dy * dy
        }
        val denom = sqrt(denX * denY)
        return if (denom > 1e-9) (num / denom).toFloat().coerceIn(-1f, 1f) else 0f
    }

    /**
     * Real-time hardware threshold rule engine (Phase 3 Module 20/23).
     */
    fun evaluateRules(
        batteryTempC: Double,
        rsrpDbm: Int?,
        acousticDba: Float,
        imuMagnitudeG: Float
    ): List<RuleAlertEvent> {
        val now = System.currentTimeMillis()
        val alerts = ArrayList<RuleAlertEvent>()

        if (batteryTempC >= 40.5) {
            alerts.add(
                RuleAlertEvent(
                    id = "RULE_THERMAL",
                    title = "电芯高温保护触发",
                    detail = String.format("当前电池温度 %.1f°C（≥40.5°C），ColorOS 温控将主动阶梯降流", batteryTempC),
                    severity = "CRITICAL",
                    timestampMs = now
                )
            )
        }
        if (rsrpDbm != null && rsrpDbm <= -108) {
            alerts.add(
                RuleAlertEvent(
                    id = "RULE_WEAK_5G",
                    title = "弱信号高发射功耗区",
                    detail = "当前蜂窝 RSRP ${rsrpDbm} dBm（≤-108 dBm），基带功放功耗显著上升",
                    severity = "WARN",
                    timestampMs = now
                )
            )
        }
        if (acousticDba >= 85f) {
            alerts.add(
                RuleAlertEvent(
                    id = "RULE_NIOSH_SPL",
                    title = "环境噪声超 NIOSH 85dB(A) 阈值",
                    detail = String.format("当前声压 %.1f dB(A)，长期暴露存在听力疲劳风险", acousticDba),
                    severity = "CRITICAL",
                    timestampMs = now
                )
            )
        }
        if (abs(imuMagnitudeG - 1.0f) >= 2.5f) {
            alerts.add(
                RuleAlertEvent(
                    id = "RULE_IMU_IMPACT",
                    title = "检测到显著机械冲击",
                    detail = String.format("瞬时合成加速度 %.2fg（偏差 > 2.5g）", imuMagnitudeG),
                    severity = "WARN",
                    timestampMs = now
                )
            )
        }
        return alerts
    }

    /**
     * OTA Regression Comparator comparing the latest two capability snapshots (Module 24).
     */
    fun compareLatestSnapshots(snapshots: List<CapabilitySnapshotEntity>): OtaDiffReport {
        if (snapshots.size < 2) {
            return OtaDiffReport(
                hasEnoughSnapshots = false,
                summary = "需至少 2 次探测快照方可进行 OTA 回归对比",
                details = emptyList()
            )
        }
        val latest = snapshots[0]
        val prev = snapshots[1]
        val diffs = ArrayList<String>()
        if (latest.buildDisplay != prev.buildDisplay) {
            diffs.add("系统构建号变更：${prev.buildDisplay} → ${latest.buildDisplay}")
        }
        if (latest.kernelVersion != prev.kernelVersion) {
            diffs.add("内核版本变更：${prev.kernelVersion} → ${latest.kernelVersion}")
        }
        if (latest.securityPatch != prev.securityPatch) {
            diffs.add("安全补丁更新：${prev.securityPatch} → ${latest.securityPatch}")
        }
        if (latest.shizukuGranted != prev.shizukuGranted) {
            diffs.add("Shizuku 授权状态变化：${prev.shizukuGranted} → ${latest.shizukuGranted}")
        }
        val summary = if (diffs.isEmpty()) "最近两次探测系统基线与硬件能力完全一致" else "检测到 ${diffs.size} 项系统/能力变更"
        return OtaDiffReport(hasEnoughSnapshots = true, summary = summary, details = diffs)
    }
}
