package com.jerryteam.sensorlab.engine

import androidx.annotation.StringRes
import com.jerryteam.sensorlab.R

enum class GnssStatusState(@get:StringRes val labelRes: Int) {
    IDLE(R.string.gnss_status_idle),
    SEARCHING(R.string.gnss_status_searching),
    FIXED(R.string.gnss_status_fixed),
    PERMISSION_DENIED(R.string.gnss_status_permission_denied),
    PROVIDER_DISABLED(R.string.gnss_status_provider_disabled),
    HARDWARE_UNAVAILABLE(R.string.gnss_status_hardware_unavailable)
}

data class GnssSnapshot(
    val isTracking: Boolean = false,
    val status: GnssStatusState = GnssStatusState.IDLE,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMps: Float? = null,
    val provider: String? = null,
    val ttffSeconds: Float? = null,
    val satellitesVisible: Int = 0,
    val satellitesUsedInFix: Int = 0
)
