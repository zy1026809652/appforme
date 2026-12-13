package com.findx9pro.telemetry.core.collectors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.TrafficStats
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class LiveRadioSnapshot(
    val cellularAvailable: Boolean = false,
    val networkTypeLabel: String = "N/A（需定位/电话权限）",
    val rsrpDbm: Int? = null,
    val rsrqDb: Int? = null,
    val sinrDb: Int? = null,
    val pci: Int? = null,
    val wifiConnected: Boolean = false,
    val wifiStandard: String = "未连接",
    val wifiRssiDbm: Int? = null,
    val wifiLinkMbps: Int? = null,
    val wifiFreqMhz: Int? = null,
    val rxKbps: Double = 0.0,
    val txKbps: Double = 0.0
)

@Singleton
class NetworkRadioCollector @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var lastRxBytes = TrafficStats.getTotalRxBytes()
    private var lastTxBytes = TrafficStats.getTotalTxBytes()
    private var lastMonoMs = SystemClock.elapsedRealtime()

    fun sample(): LiveRadioSnapshot {
        val nowMs = SystemClock.elapsedRealtime()
        val dtSec = ((nowMs - lastMonoMs).coerceAtLeast(100L)) / 1000.0
        val curRx = TrafficStats.getTotalRxBytes()
        val curTx = TrafficStats.getTotalTxBytes()
        val rxKbps = if (curRx >= lastRxBytes && lastRxBytes >= 0) (curRx - lastRxBytes) / 1024.0 / dtSec else 0.0
        val txKbps = if (curTx >= lastTxBytes && lastTxBytes >= 0) (curTx - lastTxBytes) / 1024.0 / dtSec else 0.0
        lastRxBytes = curRx
        lastTxBytes = curTx
        lastMonoMs = nowMs

        // Cellular 5G NR / LTE (strictly permission-gated, zero fallback)
        var cellAvail = false
        var netLabel = "N/A（需定位与电话权限）"
        var rsrp: Int? = null
        var rsrq: Int? = null
        var sinr: Int? = null
        var pci: Int? = null

        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasPhone = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        if (hasFine && hasPhone) {
            try {
                val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
                val cells = tm.allCellInfo.orEmpty()
                val registeredNr = cells.filterIsInstance<CellInfoNr>().firstOrNull { it.isRegistered }
                val registeredLte = cells.filterIsInstance<CellInfoLte>().firstOrNull { it.isRegistered }
                if (registeredNr != null) {
                    val ss = registeredNr.cellSignalStrength as? CellSignalStrengthNr
                    cellAvail = true
                    netLabel = "5G NR"
                    rsrp = ss?.ssRsrp?.takeIf { it in -150..-30 }
                    rsrq = ss?.ssRsrq?.takeIf { it in -40..10 }
                    sinr = ss?.ssSinr?.takeIf { it in -30..50 }
                    pci = (registeredNr.cellIdentity as? android.telephony.CellIdentityNr)?.pci?.takeIf { it >= 0 }
                } else if (registeredLte != null) {
                    val ss: CellSignalStrengthLte = registeredLte.cellSignalStrength
                    cellAvail = true
                    netLabel = "4G LTE"
                    rsrp = ss.rsrp.takeIf { it in -150..-30 }
                    rsrq = ss.rsrq.takeIf { it in -40..10 }
                    sinr = ss.rssnr.takeIf { it in -30..50 }
                    pci = registeredLte.cellIdentity.pci.takeIf { it >= 0 }
                } else {
                    netLabel = "无已注册蜂窝小区"
                }
            } catch (_: Throwable) {
                netLabel = "基带读取受限"
            }
        }

        // Wi-Fi 7 (802.11be) / 6 / 5 telemetry
        var wifiConn = false
        var wifiStd = "未连接"
        var wifiRssi: Int? = null
        var wifiLink: Int? = null
        var wifiFreq: Int? = null

        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            val info: WifiInfo? = wm.connectionInfo
            if (info != null && info.networkId != -1 && info.rssi > -120) {
                wifiConn = true
                wifiRssi = info.rssi
                wifiLink = info.linkSpeed.takeIf { it > 0 }
                wifiFreq = info.frequency.takeIf { it > 0 }
                wifiStd = when (info.wifiStandard) {
                    ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (802.11be)"
                    ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6/6E (802.11ax)"
                    ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
                    ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
                    else -> "Wi-Fi"
                }
            }
        } catch (_: Throwable) { }

        return LiveRadioSnapshot(
            cellularAvailable = cellAvail,
            networkTypeLabel = netLabel,
            rsrpDbm = rsrp,
            rsrqDb = rsrq,
            sinrDb = sinr,
            pci = pci,
            wifiConnected = wifiConn,
            wifiStandard = wifiStd,
            wifiRssiDbm = wifiRssi,
            wifiLinkMbps = wifiLink,
            wifiFreqMhz = wifiFreq,
            rxKbps = rxKbps,
            txKbps = txKbps
        )
    }
}
