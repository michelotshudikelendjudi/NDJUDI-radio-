package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.SentinelThresholdConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SentinelPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<SentinelThresholdConfig> = _config.asStateFlow()

    private fun readConfig(): SentinelThresholdConfig {
        return SentinelThresholdConfig(
            emfSpikeThresholdUt = prefs.getFloat(KEY_EMF_THRESHOLD, 75f),
            proximityRssiThresholdDbm = prefs.getInt(KEY_PROXIMITY_RSSI, -45),
            scanIntervalSeconds = prefs.getInt(KEY_SCAN_INTERVAL, 5),
            flagOpenWifi = prefs.getBoolean(KEY_FLAG_OPEN_WIFI, true),
            flagDuplicateSsid = prefs.getBoolean(KEY_FLAG_DUP_SSID, true),
            hapticAlertsEnabled = prefs.getBoolean(KEY_HAPTIC_ALERTS, true)
        )
    }

    fun updateConfig(transform: (SentinelThresholdConfig) -> SentinelThresholdConfig) {
        val updated = transform(_config.value)
        prefs.edit()
            .putFloat(KEY_EMF_THRESHOLD, updated.emfSpikeThresholdUt)
            .putInt(KEY_PROXIMITY_RSSI, updated.proximityRssiThresholdDbm)
            .putInt(KEY_SCAN_INTERVAL, updated.scanIntervalSeconds)
            .putBoolean(KEY_FLAG_OPEN_WIFI, updated.flagOpenWifi)
            .putBoolean(KEY_FLAG_DUP_SSID, updated.flagDuplicateSsid)
            .putBoolean(KEY_HAPTIC_ALERTS, updated.hapticAlertsEnabled)
            .apply()
        _config.value = updated
    }

    companion object {
        private const val PREFS_NAME = "ndjudi_sentinel_prefs"
        private const val KEY_EMF_THRESHOLD = "emf_threshold_ut"
        private const val KEY_PROXIMITY_RSSI = "proximity_rssi_dbm"
        private const val KEY_SCAN_INTERVAL = "scan_interval_sec"
        private const val KEY_FLAG_OPEN_WIFI = "flag_open_wifi"
        private const val KEY_FLAG_DUP_SSID = "flag_dup_ssid"
        private const val KEY_HAPTIC_ALERTS = "haptic_alerts"
    }
}
