package com.example.data.model

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class MonitoredZone(
    val id: String,
    val name: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val isGpsDerived: Boolean = false,
    val provinceName: String = name,
    val capitalCity: String = name
)

/**
 * Les 26 provinces officielles de la République Démocratique du Congo (RDC)
 * avec leurs chefs-lieux et coordonnées GPS réelles.
 */
val PresetMonitoredZones: List<MonitoredZone> = listOf(
    MonitoredZone("kinshasa", "Kinshasa", "CD", -4.3276, 15.3136, provinceName = "Kinshasa", capitalCity = "Kinshasa"),
    MonitoredZone("kongo_central", "Kongo-Central (Matadi)", "CD", -5.8386, 13.4631, provinceName = "Kongo-Central", capitalCity = "Matadi"),
    MonitoredZone("kwango", "Kwango (Kenge)", "CD", -4.8333, 17.0333, provinceName = "Kwango", capitalCity = "Kenge"),
    MonitoredZone("kwilu", "Kwilu (Bandundu)", "CD", -3.3167, 17.3667, provinceName = "Kwilu", capitalCity = "Bandundu"),
    MonitoredZone("mai_ndombe", "Mai-Ndombe (Inongo)", "CD", -1.9500, 18.2667, provinceName = "Mai-Ndombe", capitalCity = "Inongo"),
    MonitoredZone("equateur", "Équateur (Mbandaka)", "CD", 0.0487, 18.2603, provinceName = "Équateur", capitalCity = "Mbandaka"),
    MonitoredZone("mongala", "Mongala (Lisala)", "CD", 2.1500, 21.5167, provinceName = "Mongala", capitalCity = "Lisala"),
    MonitoredZone("nord_ubangi", "Nord-Ubangi (Gbadolite)", "CD", 4.2833, 21.0000, provinceName = "Nord-Ubangi", capitalCity = "Gbadolite"),
    MonitoredZone("sud_ubangi", "Sud-Ubangi (Gemena)", "CD", 3.2500, 19.7667, provinceName = "Sud-Ubangi", capitalCity = "Gemena"),
    MonitoredZone("tshuapa", "Tshuapa (Boende)", "CD", -0.2833, 20.8667, provinceName = "Tshuapa", capitalCity = "Boende"),
    MonitoredZone("tshopo", "Tshopo (Kisangani)", "CD", 0.5153, 25.1910, provinceName = "Tshopo", capitalCity = "Kisangani"),
    MonitoredZone("bas_uele", "Bas-Uele (Buta)", "CD", 2.7833, 24.7333, provinceName = "Bas-Uele", capitalCity = "Buta"),
    MonitoredZone("haut_uele", "Haut-Uele (Isiro)", "CD", 2.7667, 27.6167, provinceName = "Haut-Uele", capitalCity = "Isiro"),
    MonitoredZone("ituri", "Ituri (Bunia)", "CD", 1.5667, 30.2500, provinceName = "Ituri", capitalCity = "Bunia"),
    MonitoredZone("nord_kivu", "Nord-Kivu (Goma)", "CD", -1.6585, 29.2205, provinceName = "Nord-Kivu", capitalCity = "Goma"),
    MonitoredZone("sud_kivu", "Sud-Kivu (Bukavu)", "CD", -2.5083, 28.8608, provinceName = "Sud-Kivu", capitalCity = "Bukavu"),
    MonitoredZone("maniema", "Maniema (Kindu)", "CD", -2.9500, 25.9500, provinceName = "Maniema", capitalCity = "Kindu"),
    MonitoredZone("kasai", "Kasaï (Tshikapa)", "CD", -6.4167, 20.8000, provinceName = "Kasaï", capitalCity = "Tshikapa"),
    MonitoredZone("kasai_central", "Kasaï-Central (Kananga)", "CD", -5.8962, 22.4166, provinceName = "Kasaï-Central", capitalCity = "Kananga"),
    MonitoredZone("kasai_oriental", "Kasaï-Oriental (Mbuji-Mayi)", "CD", -6.1360, 23.5898, provinceName = "Kasaï-Oriental", capitalCity = "Mbuji-Mayi"),
    MonitoredZone("lomami", "Lomami (Kabinda)", "CD", -6.1333, 24.4833, provinceName = "Lomami", capitalCity = "Kabinda"),
    MonitoredZone("sankuru", "Sankuru (Lusambo)", "CD", -4.9667, 23.4500, provinceName = "Sankuru", capitalCity = "Lusambo"),
    MonitoredZone("haut_katanga", "Haut-Katanga (Lubumbashi)", "CD", -11.6609, 27.4794, provinceName = "Haut-Katanga", capitalCity = "Lubumbashi"),
    MonitoredZone("haut_lomami", "Haut-Lomami (Kamina)", "CD", -8.7386, 24.9906, provinceName = "Haut-Lomami", capitalCity = "Kamina"),
    MonitoredZone("lualaba", "Lualaba (Kolwezi)", "CD", -10.7167, 25.4667, provinceName = "Lualaba", capitalCity = "Kolwezi"),
    MonitoredZone("tanganyika", "Tanganyika (Kalemie)", "CD", -5.9475, 29.1947, provinceName = "Tanganyika", capitalCity = "Kalemie")
)

/**
 * Polygone géographique simplifié couvrant les frontières de la RDC (26 provinces).
 */
object DrcGeofence {
    // Ordre horaire (latitude, longitude) couvrant Moanda/Matadi -> Nord-Ubangi -> Haut-Uele -> Ituri/Kivus -> Tanganyika -> Haut-Katanga (Sakania) -> Lualaba -> Kasaï -> Kwango
    private val polygon: List<Pair<Double, Double>> = listOf(
        -5.85 to 12.18,
        -4.90 to 12.90,
        -4.40 to 14.35,
        -4.32 to 15.32,
        -3.55 to 15.95,
        -2.20 to 16.25,
        -0.55 to 17.55,
        1.10 to 17.85,
        3.25 to 18.55,
        4.65 to 18.85,
        5.15 to 20.15,
        4.55 to 22.80,
        5.39 to 25.60,
        4.75 to 27.90,
        3.85 to 30.80,
        2.15 to 31.32,
        0.55 to 30.05,
        -1.35 to 29.65,
        -2.45 to 29.15,
        -3.45 to 29.15,
        -5.85 to 29.35,
        -8.45 to 30.75,
        -9.65 to 28.95,
        -11.20 to 29.10,
        -12.50 to 29.80,
        -13.48 to 29.75,
        -12.75 to 28.50,
        -11.75 to 27.05,
        -11.15 to 24.05,
        -10.35 to 22.25,
        -8.45 to 21.85,
        -7.45 to 20.05,
        -7.25 to 18.25,
        -6.05 to 16.50,
        -5.95 to 13.05
    )

    fun isInsideBounds(lat: Double, lon: Double): Boolean {
        if (lat !in -13.55..5.45 || lon !in 12.10..31.40) return false
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val yi = polygon[i].first
            val xi = polygon[i].second
            val yj = polygon[j].first
            val xj = polygon[j].second
            val intersects = ((yi > lat) != (yj > lat)) &&
                (lon < (xj - xi) * (lat - yi) / ((yj - yi).takeIf { it != 0.0 } ?: 1e-9) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun findNearestProvince(lat: Double, lon: Double): MonitoredZone {
        return PresetMonitoredZones.minByOrNull {
            GeoMath.distanceKm(lat, lon, it.latitude, it.longitude)
        } ?: PresetMonitoredZones.first()
    }
}

data class RadioStation(
    val stationUuid: String,
    val name: String,
    val streamUrl: String,
    val country: String,
    val countryCode: String,
    val state: String,
    val language: String,
    val tags: String,
    val codec: String,
    val bitrateKbps: Int,
    val latitude: Double?,
    val longitude: Double?,
    val distanceKm: Double?,
    val bearingDeg: Double?
) {
    val bearingLabel: String
        get() {
            val deg = bearingDeg ?: return "—"
            val dirs = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
            val idx = (((deg + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
            return "${dirs[idx]} ${deg.toInt()}°"
        }
}

enum class ZoneEventKind(val label: String) {
    SEISMIC("Séisme"),
    WEATHER("Météo"),
    NEWS("Actualité")
}

data class ZoneEventItem(
    val id: String,
    val kind: ZoneEventKind,
    val title: String,
    val detail: String,
    val severity: AlertSeverity,
    val distanceKm: Double?,
    val bearingDeg: Double? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ZoneWeatherSnapshot(
    val temperatureC: Double,
    val windSpeedKmh: Double,
    val windGustsKmh: Double,
    val precipitationMm: Double,
    val conditionLabel: String,
    val isStormWarning: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ZoneBriefingAlert(
    val severity: AlertSeverity,
    val title: String,
    val detail: String
)

data class ZoneBriefing(
    val threatLevel: ThreatLevel,
    val headline: String,
    val situationSummary: String,
    val radioContext: String,
    val recommendedAction: String,
    val alerts: List<ZoneBriefingAlert>,
    val generatedAtMs: Long = System.currentTimeMillis()
)

sealed interface ZoneAiState {
    data object Idle : ZoneAiState
    data object Analyzing : ZoneAiState
    data class Success(val briefing: ZoneBriefing) : ZoneAiState
    data class Error(val message: String) : ZoneAiState
}

sealed interface RadioPlaybackState {
    data object Idle : RadioPlaybackState
    data class Buffering(val station: RadioStation) : RadioPlaybackState
    data class Playing(val station: RadioStation) : RadioPlaybackState
    data class Error(val stationName: String, val message: String) : RadioPlaybackState
}

object GeoMath {
    private const val EARTH_RADIUS_KM = 6371.0

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val y = sin(dLon) * cos(rLat2)
        val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLon)
        return ((atan2(y, x) * 180.0 / PI) + 360.0) % 360.0
    }

    fun destinationPoint(
        lat: Double,
        lon: Double,
        bearingDeg: Double,
        distanceKm: Double
    ): Pair<Double, Double> {
        val angularDist = distanceKm / EARTH_RADIUS_KM
        val brng = Math.toRadians(bearingDeg)
        val rLat1 = Math.toRadians(lat)
        val rLon1 = Math.toRadians(lon)
        val sinLat2 = sin(rLat1) * cos(angularDist) +
            cos(rLat1) * sin(angularDist) * cos(brng)
        val rLat2 = kotlin.math.asin(sinLat2.coerceIn(-1.0, 1.0))
        val y = sin(brng) * sin(angularDist) * cos(rLat1)
        val x = cos(angularDist) - sin(rLat1) * sin(rLat2)
        val rLon2 = rLon1 + atan2(y, x)
        val normLon = ((Math.toDegrees(rLon2) + 540.0) % 360.0) - 180.0
        return Math.toDegrees(rLat2) to normLon
    }

    fun formatCardinal(deg: Double): String {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
        val normalized = ((deg % 360.0) + 360.0) % 360.0
        val idx = (((normalized + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
        return "${dirs[idx]} ${normalized.toInt()}°"
    }
}
