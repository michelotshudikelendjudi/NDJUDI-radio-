package com.example.data.model

import kotlin.math.abs
import kotlin.math.pow

enum class EmitterKind(val shortLabel: String) {
    WIFI_24("Wi-Fi 2.4"),
    WIFI_5("Wi-Fi 5"),
    WIFI_6("Wi-Fi 6"),
    BLE("BLE"),
    CELLULAR("CELL")
}

enum class SecurityLevel(val label: String, val isRisky: Boolean) {
    OPEN("OUVERT", true),
    WEP("WEP", true),
    WPA("WPA", true),
    WPA2("WPA2", false),
    WPA3("WPA3", false),
    BLE_PUBLIC("ADV", false),
    CELL_NET("SIM/RÉSEAU", false),
    UNKNOWN("INC", false)
}

enum class AlertSeverity(val label: String, val rank: Int) {
    CRITICAL("CRITIQUE", 3),
    WARNING("AVERT.", 2),
    INFO("INFO", 1)
}

enum class ThreatLevel(val label: String) {
    NOMINAL("NOMINAL"),
    ELEVATED("RF ÉLEVÉ"),
    WARNING("PRUDENCE"),
    CRITICAL("ALERTE MENACE")
}

enum class SpectrumFilter(val label: String) {
    ALL("Tous"),
    WIFI("Wi-Fi"),
    CELLULAR("Cellulaire"),
    BLE("BLE")
}

enum class EmitterSort(val label: String) {
    SIGNAL("Signal dBm"),
    FREQUENCY("Fréquence"),
    NAME("Nom A–Z")
}

enum class SentinelTab(val label: String) {
    RADAR("Radar"),
    LONG_RANGE("500 km"),
    SPECTRUM("Spectre"),
    ALERTS("Alertes"),
    SENTINEL("Config")
}

data class RfEmitter(
    val id: String,
    val displayName: String,
    val address: String,
    val kind: EmitterKind,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int?,
    val channelWidthMhz: Int?,
    val security: SecurityLevel,
    val capabilities: String,
    val isConnected: Boolean = false,
    val isTrusted: Boolean = false,
    val threatFlags: List<String> = emptyList(),
    val txPowerDbm: Int? = null,
    val extraDetail: String = "",
    val lastSeenMs: Long = System.currentTimeMillis()
) {
    val estimatedDistanceMeters: Double?
        get() {
            if (frequencyMhz <= 0 || rssiDbm >= 0 || rssiDbm < -130) return null
            val exp = (27.55 - (20.0 * kotlin.math.log10(frequencyMhz.toDouble())) + abs(rssiDbm)) / 20.0
            val meters = 10.0.pow(exp)
            return if (meters.isFinite() && meters in 0.1..5000.0) meters else null
        }

    val normalizedStrength: Float
        get() = ((rssiDbm + 115f) / 80f).coerceIn(0.05f, 1f)

    val radarAngleDegrees: Float
        get() {
            val base = (channel ?: (frequencyMhz % 360)) * 29
            val hashOffset = (address.hashCode() and 0x7FFFFFFF) % 360
            return ((base + hashOffset) % 360).toFloat()
        }
}

data class ChannelOccupancy(
    val bandLabel: String,
    val channel: Int,
    val centerFreqMhz: Int,
    val count: Int,
    val peakRssiDbm: Int
)

data class EmfReading(
    val xMicroTesla: Float = 0f,
    val yMicroTesla: Float = 0f,
    val zMicroTesla: Float = 0f,
    val magnitudeMicroTesla: Float = 0f,
    val baselineMicroTesla: Float = 45f,
    val peakMicroTesla: Float = 0f,
    val isAvailable: Boolean = false,
    val sensorName: String = "Indisponible",
    val timestampMs: Long = 0L
)

data class NetworkTelemetry(
    val isConnected: Boolean = false,
    val transportLabel: String = "Déconnecté",
    val isWifiConnected: Boolean = false,
    val isCellularConnected: Boolean = false,
    val isVpnActive: Boolean = false,
    val isMetered: Boolean = false,
    val isAirplaneMode: Boolean = false,
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
    val wifiSsid: String = "",
    val wifiLinkSpeedMbps: Int = 0,
    val wifiFrequencyMhz: Int = 0,
    val wifiRssiDbm: Int? = null
)

data class CellularSummary(
    val operatorName: String = "Inconnu",
    val simCountryIso: String = "",
    val networkType: String = "Indisponible",
    val dataStateLabel: String = "Inconnu",
    val cellCount: Int = 0,
    val servingDbm: Int? = null,
    val mccMnc: String = "",
    val isAvailable: Boolean = false
)

data class RfTimePoint(
    val timestampMs: Long,
    val peakWifiDbm: Int?,
    val peakCellDbm: Int?,
    val emfMicroTesla: Float,
    val emitterCount: Int
)

data class ThreatAssessment(
    val level: ThreatLevel = ThreatLevel.NOMINAL,
    val headline: String = "Espace aérien nominal",
    val summary: String = "En attente de télémétrie radio.",
    val activeFlagCount: Int = 0
)

data class SentinelThresholdConfig(
    val emfSpikeThresholdUt: Float = 75f,
    val proximityRssiThresholdDbm: Int = -45,
    val scanIntervalSeconds: Int = 5,
    val flagOpenWifi: Boolean = true,
    val flagDuplicateSsid: Boolean = true,
    val hapticAlertsEnabled: Boolean = true
)

data class PermissionStatusState(
    val fineLocationGranted: Boolean = false,
    val coarseLocationGranted: Boolean = false,
    val bluetoothScanGranted: Boolean = true,
    val bluetoothConnectGranted: Boolean = true,
    val readPhoneStateGranted: Boolean = false
) {
    val allCoreGranted: Boolean
        get() = fineLocationGranted && bluetoothScanGranted && readPhoneStateGranted
}

data class HardwareAuditItem(
    val id: String,
    val label: String,
    val statusText: String,
    val isAvailable: Boolean,
    val detail: String
)
