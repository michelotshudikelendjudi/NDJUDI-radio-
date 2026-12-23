package com.example.sensor

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.util.Log
import android.util.Xml
import com.example.data.model.AlertSeverity
import com.example.data.model.DrcGeofence
import com.example.data.model.GeoMath
import com.example.data.model.MonitoredZone
import com.example.data.model.RadioStation
import com.example.data.model.ZoneEventItem
import com.example.data.model.ZoneEventKind
import com.example.data.model.ZoneWeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val TAG = "LongRangeIntel"
private const val NEWS_CACHE_TTL_MS = 15 * 60 * 1000L
private const val DEFAULT_429_COOLDOWN_MS = 10 * 60 * 1000L

private class HttpStatusException(
    val code: Int,
    val retryAfterMs: Long? = null
) : IllegalStateException("HTTP $code")

private data class CachedNews(
    val items: List<ZoneEventItem>,
    val fetchedAtMs: Long
)

data class LongRangeScanResult(
    val stations: List<RadioStation>,
    val events: List<ZoneEventItem>,
    val weather: ZoneWeatherSnapshot?,
    val notes: String
)

class LongRangeIntelService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val newsCache = ConcurrentHashMap<String, CachedNews>()

    @Volatile
    private var googleNewsCooldownUntilMs: Long = 0L

    @SuppressLint("MissingPermission")
    fun readLastKnownGpsZone(): MonitoredZone? {
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var best: Location? = null
            for (p in providers) {
                val loc = try {
                    lm.getLastKnownLocation(p)
                } catch (_: SecurityException) {
                    null
                }
                if (loc != null && (best == null || loc.time > best.time)) {
                    best = loc
                }
            }
            best?.let {
                if (!DrcGeofence.isInsideBounds(it.latitude, it.longitude)) return null
                val nearest = DrcGeofence.findNearestProvince(it.latitude, it.longitude)
                MonitoredZone(
                    id = "gps_live",
                    name = "${nearest.provinceName} (GPS)",
                    countryCode = "CD",
                    latitude = it.latitude,
                    longitude = it.longitude,
                    isGpsDerived = true,
                    provinceName = nearest.provinceName,
                    capitalCity = nearest.capitalCity
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Lecture GPS impossible", e)
            null
        }
    }

    suspend fun scanZone(zone: MonitoredZone, radiusKm: Int): LongRangeScanResult =
        withContext(Dispatchers.IO) {
            val warnings = mutableListOf<String>()
            val stations = try {
                fetchRadioStations(zone, radiusKm)
            } catch (e: Exception) {
                Log.e(TAG, "Erreur API Radio Browser", e)
                warnings += "Stations radio indisponibles"
                emptyList()
            }

            val seismicEvents = try {
                fetchUsgsSeismicEvents(zone, radiusKm)
            } catch (e: Exception) {
                Log.e(TAG, "Erreur API USGS", e)
                warnings += "Flux sismique indisponible"
                emptyList()
            }

            val weather = try {
                fetchWeatherSnapshot(zone)
            } catch (e: Exception) {
                Log.e(TAG, "Erreur API Open-Meteo", e)
                warnings += "Météo indisponible"
                null
            }

            val weatherEvent = weather?.let { w ->
                if (w.isStormWarning) {
                    listOf(
                        ZoneEventItem(
                            id = "weather_${zone.id}_${w.timestampMs / 60000}",
                            kind = ZoneEventKind.WEATHER,
                            title = "Alerte météo : ${w.conditionLabel}",
                            detail = String.format(
                                Locale.US,
                                "Rafales à %.0f km/h, vent %.0f km/h, précipitations %.1f mm.",
                                w.windGustsKmh,
                                w.windSpeedKmh,
                                w.precipitationMm
                            ),
                            severity = if (w.windGustsKmh >= 75.0) AlertSeverity.CRITICAL else AlertSeverity.WARNING,
                            distanceKm = 0.0
                        )
                    )
                } else emptyList()
            }.orEmpty()

            val (newsEvents, newsWarning) = try {
                fetchRegionalNewsFr(zone)
            } catch (e: HttpStatusException) {
                if (e.code == 429) {
                    Log.w(TAG, "Flux RSS actualités limité (HTTP 429)")
                    emptyList<ZoneEventItem>() to "Actualités temporairement limitées"
                } else {
                    Log.w(TAG, "Flux RSS actualités indisponible (HTTP ${e.code})")
                    emptyList<ZoneEventItem>() to "Flux d'actualités indisponible"
                }
            } catch (e: Exception) {
                Log.w(TAG, "Erreur RSS actualités : ${e.localizedMessage}")
                emptyList<ZoneEventItem>() to "Flux d'actualités indisponible"
            }
            if (newsWarning != null) warnings += newsWarning

            val allEvents = (seismicEvents + weatherEvent + newsEvents)
                .sortedWith(compareByDescending<ZoneEventItem> { it.severity.rank }.thenByDescending { it.timestampMs })

            val note = when {
                warnings.isEmpty() -> "Scan longue portée (${radiusKm} km) terminé"
                else -> warnings.joinToString(" · ")
            }

            LongRangeScanResult(
                stations = stations,
                events = allEvents,
                weather = weather,
                notes = note
            )
        }

    private fun executeGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) NdjudiRadioSentinel/1.0")
            .header("Accept", "application/rss+xml, application/xml, application/json;q=0.9, */*;q=0.8")
            .header("Accept-Language", "fr-FR,fr;q=0.9,en;q=0.5")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val retryAfterSec = resp.header("Retry-After")?.trim()?.toLongOrNull()
                val retryAfterMs = retryAfterSec?.coerceIn(30L, 3600L)?.times(1000L)
                throw HttpStatusException(resp.code, retryAfterMs)
            }
            return resp.body?.string().orEmpty()
        }
    }

    private fun fetchRadioStations(zone: MonitoredZone, radiusKm: Int): List<RadioStation> {
        val hosts = listOf(
            "https://de1.api.radio-browser.info",
            "https://at1.api.radio-browser.info"
        )
        var rawJson = ""
        for (host in hosts) {
            try {
                // Exclusivement les radios de la République Démocratique du Congo (CD)
                val query = "$host/json/stations/search?countrycode=CD&hidebroken=true&order=votes&reverse=true&limit=100"
                rawJson = executeGet(query)
                if (rawJson.length > 10) break
            } catch (_: Exception) {
                // Essayer le miroir suivant
            }
        }
        if (rawJson.isBlank()) return emptyList()

        val arr = JSONArray(rawJson)
        val geoMatched = mutableListOf<RadioStation>()
        val countryFallback = mutableListOf<RadioStation>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val uuid = obj.optString("stationuuid")
            val name = obj.optString("name").trim()
            val streamUrl = obj.optString("url_resolved").ifBlank { obj.optString("url") }.trim()
            if (uuid.isBlank() || name.isBlank() || streamUrl.isBlank()) continue
            if (!streamUrl.startsWith("http://") && !streamUrl.startsWith("https://")) continue

            val lat = if (obj.has("geo_lat") && !obj.isNull("geo_lat")) obj.optDouble("geo_lat") else null
            val lon = if (obj.has("geo_long") && !obj.isNull("geo_long")) obj.optDouble("geo_long") else null
            val validGeo = lat != null && lon != null && lat.isFinite() && lon.isFinite() && !(lat == 0.0 && lon == 0.0)
            val dist = if (validGeo) GeoMath.distanceKm(zone.latitude, zone.longitude, lat!!, lon!!) else null
            val bearing = if (validGeo) GeoMath.bearingDeg(zone.latitude, zone.longitude, lat!!, lon!!) else null

            val station = RadioStation(
                stationUuid = uuid,
                name = name,
                streamUrl = streamUrl,
                country = obj.optString("country"),
                countryCode = obj.optString("countrycode"),
                state = obj.optString("state"),
                language = obj.optString("language").ifBlank { "—" },
                tags = obj.optString("tags"),
                codec = obj.optString("codec").uppercase(Locale.US).ifBlank { "STREAM" },
                bitrateKbps = obj.optInt("bitrate", 0),
                latitude = if (validGeo) lat else null,
                longitude = if (validGeo) lon else null,
                distanceKm = dist,
                bearingDeg = bearing
            )

            if (dist != null && dist <= radiusKm.toDouble()) {
                geoMatched += station
            } else if (dist == null) {
                countryFallback += station
            }
        }

        val sortedGeo = geoMatched.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
        // Combine precise geo-matched stations first, then country-level stations so remote regions still expose real live broadcasts
        return if (sortedGeo.size >= 8) {
            sortedGeo.take(30)
        } else {
            (sortedGeo + countryFallback.take(15)).take(30)
        }
    }

    private fun fetchUsgsSeismicEvents(zone: MonitoredZone, radiusKm: Int): List<ZoneEventItem> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.add(Calendar.DAY_OF_YEAR, -14)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val startDate = fmt.format(cal.time)
        val clampedRadius = radiusKm.coerceIn(10, 500)
        val url = String.format(
            Locale.US,
            "https://earthquake.usgs.gov/fdsnws/event/1/query?format=geojson&latitude=%.4f&longitude=%.4f&maxradiuskm=%d&starttime=%s&orderby=time&limit=8",
            zone.latitude,
            zone.longitude,
            clampedRadius,
            startDate
        )
        val body = executeGet(url)
        val root = JSONObject(body)
        val features = root.optJSONArray("features") ?: return emptyList()
        val list = mutableListOf<ZoneEventItem>()
        for (i in 0 until features.length()) {
            val f = features.optJSONObject(i) ?: continue
            val props = f.optJSONObject("properties") ?: continue
            val geom = f.optJSONObject("geometry")
            val coords = geom?.optJSONArray("coordinates")
            val lon = coords?.optDouble(0)
            val lat = coords?.optDouble(1)
            val mag = props.optDouble("mag", 0.0)
            val place = props.optString("place", "Zone surveillée")
            val time = props.optLong("time", System.currentTimeMillis())

            val dist = if (lat != null && lon != null && lat.isFinite() && lon.isFinite()) {
                GeoMath.distanceKm(zone.latitude, zone.longitude, lat, lon)
            } else null
            val bearing = if (lat != null && lon != null && lat.isFinite() && lon.isFinite()) {
                GeoMath.bearingDeg(zone.latitude, zone.longitude, lat, lon)
            } else null

            val severity = when {
                mag >= 5.0 -> AlertSeverity.CRITICAL
                mag >= 3.5 -> AlertSeverity.WARNING
                else -> AlertSeverity.INFO
            }
            list += ZoneEventItem(
                id = "usgs_${f.optString("id", i.toString())}",
                kind = ZoneEventKind.SEISMIC,
                title = String.format(Locale.US, "Séisme M%.1f · %s", mag, place),
                detail = if (dist != null) {
                    String.format(Locale.US, "Épicentre détecté à %.0f km de %s.", dist, zone.name)
                } else {
                    "Activité sismique enregistrée dans le rayon de $clampedRadius km."
                },
                severity = severity,
                distanceKm = dist,
                bearingDeg = bearing,
                latitude = lat?.takeIf { it.isFinite() },
                longitude = lon?.takeIf { it.isFinite() },
                timestampMs = time
            )
        }
        return list
    }

    private fun fetchWeatherSnapshot(zone: MonitoredZone): ZoneWeatherSnapshot {
        val url = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,wind_speed_10m,wind_gusts_10m,precipitation,weather_code&timezone=auto",
            zone.latitude,
            zone.longitude
        )
        val body = executeGet(url)
        val current = JSONObject(body).optJSONObject("current")
            ?: throw IllegalStateException("Données météo manquantes")
        val temp = current.optDouble("temperature_2m", 0.0)
        val wind = current.optDouble("wind_speed_10m", 0.0)
        val gusts = current.optDouble("wind_gusts_10m", 0.0)
        val precip = current.optDouble("precipitation", 0.0)
        val code = current.optInt("weather_code", 0)
        val label = wmoCodeToFrench(code)
        val storm = code in listOf(65, 75, 82, 95, 96, 99) || gusts >= 55.0 || precip >= 10.0

        return ZoneWeatherSnapshot(
            temperatureC = temp,
            windSpeedKmh = wind,
            windGustsKmh = gusts,
            precipitationMm = precip,
            conditionLabel = label,
            isStormWarning = storm
        )
    }

    private fun fetchRegionalNewsFr(zone: MonitoredZone): Pair<List<ZoneEventItem>, String?> {
        val now = System.currentTimeMillis()
        val cacheKey = if (zone.isGpsDerived) "gps" else zone.name.lowercase(Locale.FRANCE)
        val cached = newsCache[cacheKey]
        if (cached != null && now - cached.fetchedAtMs < NEWS_CACHE_TTL_MS && cached.items.isNotEmpty()) {
            return cached.items to null
        }

        // 1) Tentative Google News RSS RDC si pas en période de limitation HTTP 429
        if (now >= googleNewsCooldownUntilMs) {
            try {
                val queryText = if (zone.isGpsDerived) {
                    "RDC ${zone.provinceName}"
                } else {
                    "RDC ${zone.provinceName} ${zone.capitalCity}"
                }
                val encoded = URLEncoder.encode(queryText, "UTF-8")
                val url = "https://news.google.com/rss/search?q=$encoded&hl=fr&gl=CD&ceid=CD:fr"
                val xml = executeGet(url)
                val parsed = parseRssItems(xml, defaultSource = "Google Actualités (RDC)")
                if (parsed.isNotEmpty()) {
                    newsCache[cacheKey] = CachedNews(parsed, now)
                    return parsed to null
                }
            } catch (e: HttpStatusException) {
                if (e.code == 429) {
                    googleNewsCooldownUntilMs = now + (e.retryAfterMs ?: DEFAULT_429_COOLDOWN_MS)
                    Log.w(TAG, "Google News RSS HTTP 429 — bascule vers flux RDC/Afrique de secours")
                } else {
                    Log.w(TAG, "Google News RSS HTTP ${e.code} — bascule vers flux RDC/Afrique de secours")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Google News RSS inaccessible — bascule vers flux RDC/Afrique de secours: ${e.localizedMessage}")
            }
        }

        // 2) Sources RSS francophones publiques centrées sur l'Afrique / RDC
        val fallbackFeeds = listOf(
            "https://www.rfi.fr/fr/afrique/rss" to "RFI Afrique",
            "https://www.france24.com/fr/afrique/rss" to "France 24 Afrique",
            "https://www.rfi.fr/fr/monde/rss" to "RFI Monde"
        )

        val provinceKey = zone.provinceName.lowercase(Locale.FRENCH)
        val capitalKey = zone.capitalCity.lowercase(Locale.FRENCH)
        for ((feedUrl, sourceLabel) in fallbackFeeds) {
            try {
                val xml = executeGet(feedUrl)
                val allItems = parseRssItems(xml, defaultSource = sourceLabel, maxItems = 25)
                if (allItems.isNotEmpty()) {
                    val matchedProvince = allItems.filter {
                        val t = it.title.lowercase(Locale.FRENCH)
                        t.contains(provinceKey) || t.contains(capitalKey)
                    }
                    val matchedDrc = allItems.filter {
                        val t = it.title.lowercase(Locale.FRENCH)
                        t.contains("rdc") || t.contains("congo") || t.contains("kinshasa") || t.contains("goma") || t.contains("lubumbashi")
                    }
                    val selected = when {
                        matchedProvince.isNotEmpty() -> matchedProvince
                        matchedDrc.isNotEmpty() -> matchedDrc
                        else -> allItems
                    }.take(8)
                    newsCache[cacheKey] = CachedNews(selected, now)
                    return selected to if (now < googleNewsCooldownUntilMs) {
                        "Actualités RDC : flux de secours ($sourceLabel)"
                    } else null
                }
            } catch (e: Exception) {
                Log.w(TAG, "Flux secours $sourceLabel indisponible: ${e.localizedMessage}")
            }
        }

        // 3) Si tout est indisponible, réutiliser le cache périmé s'il existe
        if (cached != null && cached.items.isNotEmpty()) {
            return cached.items to "Actualités en cache local"
        }

        val note = if (now < googleNewsCooldownUntilMs) {
            "Actualités temporairement limitées (429)"
        } else {
            "Flux d'actualités indisponible"
        }
        return emptyList<ZoneEventItem>() to note
    }

    private fun parseRssItems(
        xml: String,
        defaultSource: String,
        maxItems: Int = 8
    ): List<ZoneEventItem> {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))

        val items = mutableListOf<ZoneEventItem>()
        var inItem = false
        var currentTag = ""
        var title = ""
        var source = ""
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && items.size < maxItems) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty()
                    if (currentTag == "item") {
                        inItem = true
                        title = ""
                        source = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inItem) {
                        val txt = parser.text.orEmpty()
                        if (currentTag == "title") title += txt
                        else if (currentTag == "source") source += txt
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item" && inItem) {
                        val cleanTitle = title.trim()
                        if (cleanTitle.isNotBlank()) {
                            val lower = cleanTitle.lowercase(Locale.FRENCH)
                            val severity = when {
                                listOf("alerte", "urgence", "explosion", "attaque", "séisme", "inondation", "tempête", "incendie", "conflit").any { it in lower } ->
                                    AlertSeverity.WARNING
                                else -> AlertSeverity.INFO
                            }
                            val finalSource = source.trim().ifBlank { defaultSource }
                            items += ZoneEventItem(
                                id = "news_${cleanTitle.hashCode()}",
                                kind = ZoneEventKind.NEWS,
                                title = cleanTitle,
                                detail = "Source : $finalSource",
                                severity = severity,
                                distanceKm = null
                            )
                        }
                        inItem = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun wmoCodeToFrench(code: Int): String = when (code) {
        0 -> "Ciel dégagé"
        1, 2 -> "Partiellement nuageux"
        3 -> "Couvert"
        45, 48 -> "Brouillard"
        51, 53, 55 -> "Bruine"
        61, 63 -> "Pluie modérée"
        65 -> "Pluie forte"
        71, 73, 75 -> "Chutes de neige"
        80, 81, 82 -> "Averses"
        95 -> "Orage"
        96, 99 -> "Orage violent / grêle"
        else -> "Conditions variables"
    }
}
