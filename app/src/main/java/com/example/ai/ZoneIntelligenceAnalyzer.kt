package com.example.ai

import android.util.Log
import com.example.data.model.AlertSeverity
import com.example.data.model.MonitoredZone
import com.example.data.model.RadioStation
import com.example.data.model.ThreatLevel
import com.example.data.model.ZoneBriefing
import com.example.data.model.ZoneBriefingAlert
import com.example.data.model.ZoneEventItem
import com.example.data.model.ZoneWeatherSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "ZoneIntelAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ZoneIntelligenceAnalyzer {

    private val briefingSchema = Schema.obj(
        properties = mapOf(
            "threatLevel" to Schema.enumeration(
                values = listOf("NOMINAL", "ELEVATED", "WARNING", "CRITICAL"),
                description = "Niveau de vigilance global de la zone"
            ),
            "headline" to Schema.string(description = "Titre court en français (max 8 mots)"),
            "situationSummary" to Schema.string(
                description = "Synthèse claire et factuelle en français de ce qui se passe dans la zone surveillée"
            ),
            "radioContext" to Schema.string(
                description = "Analyse en français des stations radio captées, langues, thèmes et couverture géographique"
            ),
            "recommendedAction" to Schema.string(
                description = "Recommandation concrète en français pour l'opérateur"
            ),
            "alerts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "severity" to Schema.enumeration(values = listOf("CRITICAL", "WARNING", "INFO")),
                        "title" to Schema.string(description = "Titre bref d'alerte en français"),
                        "detail" to Schema.string(description = "Détail actionnable en français basé uniquement sur les données fournies")
                    )
                ),
                description = "Liste de 0 à 4 alertes concrètes issues des données réelles de la zone"
            )
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Tu es l'analyste de veille territoriale et radio de Ndjudi Radio Sentinel, " +
                        "application dédiée EXCLUSIVEMENT aux 26 provinces de la République Démocratique du Congo (RDC). " +
                        "Tu réponds EXCLUSIVEMENT en français, de manière factuelle, concise et rigoureuse. " +
                        "N'invente jamais d'événements absents des données transmises. " +
                        "Distingue clairement les faits mesurés (météo, séismes, actualités RDC, stations radio congolaises captées)."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = briefingSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Modèle principal expiré après ${PRIMARY_TIMEOUT_MS}ms; bascule fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Erreur transitoire sur le modèle principal; bascule fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeZoneSituation(
        zone: MonitoredZone,
        radiusKm: Int,
        stations: List<RadioStation>,
        events: List<ZoneEventItem>,
        weather: ZoneWeatherSnapshot?,
        localEmitterCount: Int,
        localEmfUt: Float
    ): ZoneBriefing {
        val prompt = buildString {
            appendLine("Analyse la situation en direct dans la zone suivante :")
            appendLine("- Zone : ${zone.name} (${zone.countryCode}) [lat=${zone.latitude}, lon=${zone.longitude}]")
            appendLine("- Rayon de surveillance : $radiusKm km")
            appendLine("- Capteurs locaux du téléphone : $localEmitterCount émetteur(s) RF proche(s), flux EMF ${String.format(Locale.US, "%.1f", localEmfUt)} µT")
            appendLine()
            appendLine("MÉTÉO ACTUELLE :")
            if (weather != null) {
                appendLine(
                    String.format(
                        Locale.US,
                        "- %.1f°C, %s, vent %.0f km/h, rafales %.0f km/h, précipitations %.1f mm, alerte tempête=%s",
                        weather.temperatureC,
                        weather.conditionLabel,
                        weather.windSpeedKmh,
                        weather.windGustsKmh,
                        weather.precipitationMm,
                        weather.isStormWarning
                    )
                )
            } else {
                appendLine("- Données météo indisponibles")
            }
            appendLine()
            appendLine("STATIONS RADIO CAPTÉES (${stations.size}) :")
            stations.take(15).forEach { s ->
                val dist = s.distanceKm?.let { "${it.toInt()} km (${s.bearingLabel})" } ?: "distance non géolocalisée"
                appendLine("- ${s.name} | ${s.country} ${s.state} | $dist | langue=${s.language} | tags=${s.tags}")
            }
            appendLine()
            appendLine("ÉVÉNEMENTS & ACTUALITÉS (${events.size}) :")
            events.take(15).forEach { ev ->
                appendLine("- [${ev.kind.label} / ${ev.severity.label}] ${ev.title} — ${ev.detail}")
            }
            appendLine()
            appendLine("Produis le briefing structuré JSON en français en te basant strictement sur ces éléments.")
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Réponse vide du modèle d'analyse.")
        }

        val obj = JSONObject(jsonText)
        val threat = runCatching {
            ThreatLevel.valueOf(obj.optString("threatLevel", "NOMINAL"))
        }.getOrDefault(ThreatLevel.NOMINAL)

        val alertsArray = obj.optJSONArray("alerts")
        val parsedAlerts = mutableListOf<ZoneBriefingAlert>()
        if (alertsArray != null) {
            for (i in 0 until alertsArray.length()) {
                val item = alertsArray.optJSONObject(i) ?: continue
                val sev = runCatching {
                    AlertSeverity.valueOf(item.optString("severity", "INFO"))
                }.getOrDefault(AlertSeverity.INFO)
                val title = item.optString("title").trim()
                val detail = item.optString("detail").trim()
                if (title.isNotBlank() && detail.isNotBlank()) {
                    parsedAlerts += ZoneBriefingAlert(sev, title, detail)
                }
            }
        }

        return ZoneBriefing(
            threatLevel = threat,
            headline = obj.optString("headline", "Analyse de zone prête"),
            situationSummary = obj.optString("situationSummary"),
            radioContext = obj.optString("radioContext"),
            recommendedAction = obj.optString("recommendedAction"),
            alerts = parsedAlerts
        )
    }
}
