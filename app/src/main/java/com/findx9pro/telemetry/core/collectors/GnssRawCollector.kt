package com.findx9pro.telemetry.core.collectors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.findx9pro.telemetry.core.designsystem.components.GnssSatellitePoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class LiveGnssSnapshot(
    val permissionGranted: Boolean = false,
    val active: Boolean = false,
    val satellites: List<GnssSatellitePoint> = emptyList(),
    val usedInFixCount: Int = 0,
    val accuracyMeters: Float? = null,
    val speedMps: Float? = null,
    val altitudeWgs84M: Double? = null
)

@Singleton
class GnssRawCollector @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val _snapshot = MutableStateFlow(LiveGnssSnapshot())
    val snapshot: StateFlow<LiveGnssSnapshot> = _snapshot.asStateFlow()

    private var started = false

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            val list = ArrayList<GnssSatellitePoint>(status.satelliteCount)
            var usedCount = 0
            for (i in 0 until status.satelliteCount) {
                val cType = when (status.getConstellationType(i)) {
                    GnssStatus.CONSTELLATION_BEIDOU -> "BDS"
                    GnssStatus.CONSTELLATION_GPS -> "GPS"
                    GnssStatus.CONSTELLATION_GALILEO -> "GAL"
                    GnssStatus.CONSTELLATION_GLONASS -> "GLO"
                    GnssStatus.CONSTELLATION_QZSS -> "QZSS"
                    else -> "OTHER"
                }
                val used = status.usedInFix(i)
                if (used) usedCount++
                list.add(
                    GnssSatellitePoint(
                        svid = "$cType ${status.getSvid(i)}",
                        constellation = cType,
                        azimuthDeg = status.getAzimuthDegrees(i),
                        elevationDeg = status.getElevationDegrees(i),
                        cn0DbHz = status.getCn0DbHz(i),
                        usedInFix = used
                    )
                )
            }
            _snapshot.value = _snapshot.value.copy(
                permissionGranted = true,
                active = true,
                satellites = list,
                usedInFixCount = usedCount
            )
        }
    }

    private val locationListener = LocationListener { loc: Location ->
        _snapshot.value = _snapshot.value.copy(
            permissionGranted = true,
            active = true,
            accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
            speedMps = if (loc.hasSpeed()) loc.speed else null,
            altitudeWgs84M = if (loc.hasAltitude()) loc.altitude else null
        )
    }

    fun startIfPermitted() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            _snapshot.value = LiveGnssSnapshot(permissionGranted = false, active = false)
            return
        }
        if (started) return
        try {
            locationManager.registerGnssStatusCallback(context.mainExecutor, gnssCallback)
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    2000L,
                    0f,
                    locationListener
                )
            }
            started = true
            _snapshot.value = _snapshot.value.copy(permissionGranted = true, active = true)
        } catch (_: SecurityException) {
            _snapshot.value = LiveGnssSnapshot(permissionGranted = false, active = false)
        } catch (_: Throwable) { }
    }

    fun stop() {
        if (!started) return
        try {
            locationManager.unregisterGnssStatusCallback(gnssCallback)
            locationManager.removeUpdates(locationListener)
        } catch (_: Throwable) { }
        started = false
    }
}
