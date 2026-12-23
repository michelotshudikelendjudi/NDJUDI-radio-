package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ZoneIntelligenceAnalyzer
import com.example.data.local.AlertLogEntity
import com.example.data.local.FieldNoteEntity
import com.example.data.local.ScanSnapshotEntity
import com.example.data.local.SentinelDatabase
import com.example.data.local.SentinelPreferences
import com.example.data.local.SentinelRepository
import com.example.data.local.WatchlistEntity
import com.example.data.model.AlertSeverity
import com.example.data.model.CellularSummary
import com.example.data.model.ChannelOccupancy
import com.example.data.model.DrcGeofence
import com.example.data.model.EmfReading
import com.example.data.model.EmitterKind
import com.example.data.model.EmitterSort
import com.example.data.model.HardwareAuditItem
import com.example.data.model.MonitoredZone
import com.example.data.model.NetworkTelemetry
import com.example.data.model.PermissionStatusState
import com.example.data.model.PresetMonitoredZones
import com.example.data.model.RadioPlaybackState
import com.example.data.model.RadioStation
import com.example.data.model.RfEmitter
import com.example.data.model.RfTimePoint
import com.example.data.model.SentinelThresholdConfig
import com.example.data.model.SpectrumFilter
import com.example.data.model.ThreatAssessment
import com.example.data.model.UsbSdrDeviceInfo
import com.example.data.model.ZoneAiState
import com.example.data.model.ZoneEventItem
import com.example.data.model.ZoneWeatherSnapshot
import com.example.sensor.DrcAccessGuard
import com.example.sensor.DrcAccessState
import com.example.sensor.LiveRadioPlayer
import com.example.sensor.LongRangeIntelService
import com.example.sensor.RfTelemetryEngine
import com.example.sensor.UsbSdrMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "SentinelViewModel"

data class SentinelUiState(
    val drcAccessState: DrcAccessState = DrcAccessState.Checking,
    val isMonitoringActive: Boolean = true,
    val isSweeping: Boolean = false,
    val lastSweepMs: Long = 0L,
    val sweepCount: Int = 0,
    val emitters: List<RfEmitter> = emptyList(),
    val channelOccupancy: List<ChannelOccupancy> = emptyList(),
    val emfReading: EmfReading = EmfReading(),
    val networkTelemetry: NetworkTelemetry = NetworkTelemetry(),
    val cellularSummary: CellularSummary = CellularSummary(),
    val threatAssessment: ThreatAssessment = ThreatAssessment(),
    val waveformHistory: List<RfTimePoint> = emptyList(),
    val permissionStatus: PermissionStatusState = PermissionStatusState(),
    val hardwareAudit: List<HardwareAuditItem> = emptyList(),
    val alerts: List<AlertLogEntity> = emptyList(),
    val watchlist: List<WatchlistEntity> = emptyList(),
    val fieldNotes: List<FieldNoteEntity> = emptyList(),
    val config: SentinelThresholdConfig = SentinelThresholdConfig(),
    val spectrumFilter: SpectrumFilter = SpectrumFilter.ALL,
    val emitterSort: EmitterSort = EmitterSort.SIGNAL,
    val searchQuery: String = "",
    val selectedEmitter: RfEmitter? = null,
    // Longue portée 500 km
    val monitoredZone: MonitoredZone = PresetMonitoredZones.first(),
    val rangeRadiusKm: Int = 500,
    val isScanningLongRange: Boolean = false,
    val lastLongRangeScanMs: Long = 0L,
    val longRangeStatusNote: String = "",
    val radioStations: List<RadioStation> = emptyList(),
    val zoneEvents: List<ZoneEventItem> = emptyList(),
    val zoneWeather: ZoneWeatherSnapshot? = null,
    val zoneAiState: ZoneAiState = ZoneAiState.Idle,
    val radioPlaybackState: RadioPlaybackState = RadioPlaybackState.Idle,
    val usbDevices: List<UsbSdrDeviceInfo> = emptyList(),
    val userMessage: String? = null
) {
    val unresolvedAlertCount: Int
        get() = alerts.count { !it.isResolved }

    val peakRssiDbm: Int?
        get() = emitters.maxByOrNull { it.rssiDbm }?.rssiDbm

    val filteredEmitters: List<RfEmitter>
        get() {
            val q = searchQuery.trim().lowercase()
            return emitters
                .filter { em ->
                    val matchesBand = when (spectrumFilter) {
                        SpectrumFilter.ALL -> true
                        SpectrumFilter.WIFI -> em.kind == EmitterKind.WIFI_24 ||
                            em.kind == EmitterKind.WIFI_5 || em.kind == EmitterKind.WIFI_6
                        SpectrumFilter.CELLULAR -> em.kind == EmitterKind.CELLULAR
                        SpectrumFilter.BLE -> em.kind == EmitterKind.BLE
                    }
                    val matchesQuery = q.isEmpty() ||
                        em.displayName.lowercase().contains(q) ||
                        em.address.lowercase().contains(q) ||
                        em.capabilities.lowercase().contains(q)
                    matchesBand && matchesQuery
                }
                .let { list ->
                    when (emitterSort) {
                        EmitterSort.SIGNAL -> list.sortedByDescending { it.rssiDbm }
                        EmitterSort.FREQUENCY -> list.sortedBy { it.frequencyMhz }
                        EmitterSort.NAME -> list.sortedBy { it.displayName.lowercase() }
                    }
                }
        }
}

class SentinelViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = RfTelemetryEngine(application)
    private val accessGuard = DrcAccessGuard(application)
    private val longRangeService = LongRangeIntelService(application)
    private val usbSdrMonitor = UsbSdrMonitor(application)
    private val radioPlayer = LiveRadioPlayer()
    private val aiAnalyzer by lazy { ZoneIntelligenceAnalyzer() }
    private val repository: SentinelRepository = SentinelRepository(
        dao = SentinelDatabase.getInstance(application).sentinelDao(),
        preferences = SentinelPreferences(application)
    )

    private val _liveState = MutableStateFlow(SentinelUiState())
    private val _alerts = repository.alerts.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )
    private val _watchlist = repository.watchlist.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )
    private val _fieldNotes = repository.fieldNotes.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val uiState: StateFlow<SentinelUiState> = combine(
        combine(_liveState, engine.emfReading, radioPlayer.state) { live, emf, playback ->
            live.copy(emfReading = emf, radioPlaybackState = playback)
        },
        combine(_alerts, _watchlist, _fieldNotes) { alerts, watchlist, notes ->
            Triple(alerts, watchlist, notes)
        },
        repository.config
    ) { live, (alerts, watchlist, notes), cfg ->
        val trustedSet = watchlist.map { it.address }.toSet()
        val updatedEmitters = live.emitters.map { it.copy(isTrusted = trustedSet.contains(it.address)) }
        val updatedSelected = live.selectedEmitter?.let { sel ->
            updatedEmitters.firstOrNull { it.id == sel.id } ?: sel.copy(isTrusted = trustedSet.contains(sel.address))
        }
        live.copy(
            emitters = updatedEmitters,
            selectedEmitter = updatedSelected,
            alerts = alerts,
            watchlist = watchlist,
            fieldNotes = notes,
            config = cfg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SentinelUiState()
    )

    private val recentAlertSignatures = mutableMapOf<String, Long>()
    private var monitorJob: Job? = null
    private var accessCheckJob: Job? = null
    private var snapshotTick = 0

    init {
        refreshPermissionsAndAudit()
        accessGuard.registerVpnMonitor {
            verifyDrcAccess()
        }
        verifyDrcAccess()
    }

    private fun isAccessAllowed(): Boolean =
        _liveState.value.drcAccessState is DrcAccessState.Allowed

    fun verifyDrcAccess() {
        accessCheckJob?.cancel()
        accessCheckJob = viewModelScope.launch {
            val prev = _liveState.value.drcAccessState
            if (prev !is DrcAccessState.Allowed) {
                _liveState.update { it.copy(drcAccessState = DrcAccessState.Checking) }
            }
            val result = accessGuard.evaluateAccess()
            _liveState.update { cur ->
                if (result is DrcAccessState.Allowed && prev !is DrcAccessState.Allowed) {
                    val nearest = DrcGeofence.findNearestProvince(result.latitude, result.longitude)
                    cur.copy(
                        drcAccessState = result,
                        monitoredZone = if (cur.monitoredZone.id == "kinshasa" || cur.monitoredZone.isGpsDerived) {
                            nearest
                        } else cur.monitoredZone
                    )
                } else {
                    cur.copy(drcAccessState = result)
                }
            }

            if (result is DrcAccessState.Allowed) {
                if (prev !is DrcAccessState.Allowed) {
                    refreshPermissionsAndAudit()
                    if (_liveState.value.isMonitoringActive) {
                        engine.startMagnetometer()
                        engine.startBleScan()
                        startMonitorLoop()
                    }
                }
            } else {
                // Verrouillage strict : arrêter immédiatement toute activité en arrière-plan
                monitorJob?.cancel()
                monitorJob = null
                radioPlayer.stop()
                engine.stopBleScan()
                engine.stopMagnetometer()
            }
        }
    }

    fun requiredRuntimePermissions(): Array<String> = engine.requiredRuntimePermissions()

    fun refreshPermissionsAndAudit() {
        val perms = engine.readPermissionStatus()
        val audit = engine.buildHardwareAudit(perms)
        val usb = usbSdrMonitor.scanConnectedUsbDevices()
        _liveState.update { it.copy(permissionStatus = perms, hardwareAudit = audit, usbDevices = usb) }
        if (perms.bluetoothScanGranted && _liveState.value.isMonitoringActive) {
            engine.startBleScan()
        }
    }

    fun refreshUsbDevices() {
        val usb = usbSdrMonitor.scanConnectedUsbDevices()
        val sdrCount = usb.count { it.isKnownSdr }
        _liveState.update {
            it.copy(
                usbDevices = usb,
                userMessage = if (sdrCount > 0) {
                    "$sdrCount récepteur(s) SDR USB détecté(s)"
                } else {
                    "Aucun récepteur SDR USB branché (${usb.size} périph. USB)"
                }
            )
        }
    }

    fun onPermissionsResult() {
        refreshPermissionsAndAudit()
        verifyDrcAccess()
    }

    fun toggleMonitoring() {
        if (!isAccessAllowed()) {
            verifyDrcAccess()
            return
        }
        val next = !_liveState.value.isMonitoringActive
        _liveState.update { it.copy(isMonitoringActive = next) }
        if (next) {
            engine.startMagnetometer()
            engine.startBleScan()
            startMonitorLoop()
        } else {
            monitorJob?.cancel()
            engine.stopBleScan()
        }
    }

    fun triggerManualSweep() {
        refreshPermissionsAndAudit()
        if (_liveState.value.permissionStatus.bluetoothScanGranted) {
            engine.startBleScan()
        }
        performSweep(triggerWifiScan = true)
        _liveState.update { it.copy(userMessage = "Balayage radio local terminé") }
    }

    fun triggerHapticPulse() {
        engine.triggerCriticalHaptic()
    }

    // ---- Longue portée 500 km ----

    fun setRangeRadiusKm(radiusKm: Int) {
        val clamped = radiusKm.coerceIn(10, 500)
        _liveState.update { it.copy(rangeRadiusKm = clamped) }
    }

    fun selectZone(zone: MonitoredZone) {
        if (zone.countryCode.uppercase(java.util.Locale.US) != "CD" ||
            !DrcGeofence.isInsideBounds(zone.latitude, zone.longitude)
        ) {
            _liveState.update {
                it.copy(userMessage = "Zone refusée : seules les 26 provinces de la RDC sont autorisées.")
            }
            return
        }
        _liveState.update {
            it.copy(
                monitoredZone = zone,
                zoneAiState = ZoneAiState.Idle,
                userMessage = "Province sélectionnée : ${zone.name}"
            )
        }
        scanLongRangeZone()
    }

    fun useGpsAsMonitoredZone() {
        if (accessGuard.isVpnActive()) {
            verifyDrcAccess()
            return
        }
        val gps = longRangeService.readLastKnownGpsZone()
        if (gps == null) {
            _liveState.update {
                it.copy(userMessage = "Position GPS RDC indisponible. Vérifiez la localisation ou choisissez l'une des 26 provinces.")
            }
            return
        }
        selectZone(gps)
    }

    fun scanLongRangeZone() {
        if (accessGuard.isVpnActive() || !isAccessAllowed()) {
            verifyDrcAccess()
            return
        }
        val zone = _liveState.value.monitoredZone
        val radius = _liveState.value.rangeRadiusKm
        viewModelScope.launch {
            _liveState.update { it.copy(isScanningLongRange = true) }
            try {
                val res = longRangeService.scanZone(zone, radius)
                val now = System.currentTimeMillis()
                _liveState.update {
                    it.copy(
                        isScanningLongRange = false,
                        lastLongRangeScanMs = now,
                        radioStations = res.stations,
                        zoneEvents = res.events,
                        zoneWeather = res.weather,
                        longRangeStatusNote = res.notes,
                        userMessage = "${res.stations.size} radio(s) · ${res.events.size} événement(s) dans $radius km"
                    )
                }

                // Log significant real zone events (seismic/storm/critical news) into Room Alerts
                var triggeredCritical = false
                res.events.filter { it.severity != AlertSeverity.INFO }.forEach { ev ->
                    val sig = "zone_${ev.id}"
                    val last = recentAlertSignatures[sig] ?: 0L
                    if (now - last > 300_000L) {
                        recentAlertSignatures[sig] = now
                        repository.recordAlert(
                            AlertLogEntity(
                                signatureKey = sig,
                                severity = ev.severity.name,
                                category = "ZONE_500KM",
                                title = ev.title,
                                detail = "${ev.detail} (Zone : ${zone.name}, rayon $radius km)",
                                emitterAddress = zone.name,
                                signalMetric = ev.distanceKm?.let { "${it.toInt()} km" } ?: "$radius km"
                            )
                        )
                        if (ev.severity == AlertSeverity.CRITICAL) triggeredCritical = true
                    }
                }
                if (triggeredCritical && repository.config.value.hapticAlertsEnabled) {
                    engine.triggerCriticalHaptic()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Erreur scan longue portée", e)
                _liveState.update {
                    it.copy(
                        isScanningLongRange = false,
                        longRangeStatusNote = "Erreur réseau : ${e.localizedMessage ?: "inconnue"}",
                        userMessage = "Échec du scan longue portée."
                    )
                }
            }
        }
    }

    fun analyzeZoneWithAi() {
        if (accessGuard.isVpnActive() || !isAccessAllowed()) {
            verifyDrcAccess()
            return
        }
        val snap = uiState.value
        viewModelScope.launch {
            _liveState.update { it.copy(zoneAiState = ZoneAiState.Analyzing) }
            try {
                val briefing = aiAnalyzer.analyzeZoneSituation(
                    zone = snap.monitoredZone,
                    radiusKm = snap.rangeRadiusKm,
                    stations = snap.radioStations,
                    events = snap.zoneEvents,
                    weather = snap.zoneWeather,
                    localEmitterCount = snap.emitters.size,
                    localEmfUt = snap.emfReading.magnitudeMicroTesla
                )
                _liveState.update {
                    it.copy(
                        zoneAiState = ZoneAiState.Success(briefing),
                        userMessage = "Analyse IA de ${snap.monitoredZone.name} terminée"
                    )
                }

                // Automatically insert AI-identified WARNING / CRITICAL zone alerts into Room logbook
                val now = System.currentTimeMillis()
                var critical = false
                briefing.alerts.filter { it.severity != AlertSeverity.INFO }.forEachIndexed { idx, alert ->
                    val sig = "ai_${snap.monitoredZone.id}_${alert.title.hashCode()}_$idx"
                    val last = recentAlertSignatures[sig] ?: 0L
                    if (now - last > 180_000L) {
                        recentAlertSignatures[sig] = now
                        repository.recordAlert(
                            AlertLogEntity(
                                signatureKey = sig,
                                severity = alert.severity.name,
                                category = "ANALYSE_IA",
                                title = alert.title,
                                detail = "${alert.detail} (${snap.monitoredZone.name}, ${snap.rangeRadiusKm} km)",
                                emitterAddress = snap.monitoredZone.name,
                                signalMetric = "IA · ${snap.rangeRadiusKm} km"
                            )
                        )
                        if (alert.severity == AlertSeverity.CRITICAL) critical = true
                    }
                }
                if (critical && repository.config.value.hapticAlertsEnabled) {
                    engine.triggerCriticalHaptic()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Délai dépassé lors de l'analyse IA", e)
                _liveState.update {
                    it.copy(zoneAiState = ZoneAiState.Error("Délai d'analyse IA dépassé. Réessayez."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Échec de l'analyse IA Firebase", e)
                _liveState.update {
                    it.copy(
                        zoneAiState = ZoneAiState.Error(
                            e.localizedMessage ?: "Impossible d'exécuter l'analyse IA."
                        )
                    )
                }
            }
        }
    }

    fun togglePlayStation(station: RadioStation) {
        if (accessGuard.isVpnActive() || !isAccessAllowed()) {
            verifyDrcAccess()
            return
        }
        radioPlayer.togglePlay(station)
    }

    fun stopRadioPlayback() {
        radioPlayer.stop()
    }

    // ---- Spectre, Alertes & Config ----

    fun setSpectrumFilter(filter: SpectrumFilter) {
        _liveState.update { it.copy(spectrumFilter = filter) }
    }

    fun setEmitterSort(sort: EmitterSort) {
        _liveState.update { it.copy(emitterSort = sort) }
    }

    fun setSearchQuery(query: String) {
        _liveState.update { it.copy(searchQuery = query) }
    }

    fun selectEmitter(emitter: RfEmitter?) {
        _liveState.update { it.copy(selectedEmitter = emitter) }
    }

    fun toggleTrustEmitter(emitter: RfEmitter) {
        viewModelScope.launch {
            val currentlyTrusted = _watchlist.value.any { it.address == emitter.address }
            if (currentlyTrusted) {
                repository.removeFromWatchlist(emitter.address)
                _liveState.update { it.copy(userMessage = "${emitter.displayName} retiré de la référence") }
            } else {
                repository.addToWatchlist(
                    WatchlistEntity(
                        address = emitter.address,
                        displayName = emitter.displayName,
                        kindLabel = emitter.kind.shortLabel,
                        note = "Marqué de confiance depuis l'inspecteur"
                    )
                )
                _liveState.update { it.copy(userMessage = "${emitter.displayName} ajouté en confiance") }
            }
        }
    }

    fun removeWatchlistAddress(address: String) {
        viewModelScope.launch {
            repository.removeFromWatchlist(address)
        }
    }

    fun toggleAlertResolved(alert: AlertLogEntity) {
        viewModelScope.launch {
            repository.setAlertResolved(alert.id, !alert.isResolved)
        }
    }

    fun deleteAlert(id: Long) {
        viewModelScope.launch {
            repository.deleteAlert(id)
        }
    }

    fun clearResolvedAlerts() {
        viewModelScope.launch {
            repository.clearResolvedAlerts()
            _liveState.update { it.copy(userMessage = "Alertes résolues effacées") }
        }
    }

    fun addFieldNote(title: String, body: String) {
        val cleanTitle = title.trim().ifBlank { "Observation de terrain" }
        val cleanBody = body.trim()
        if (cleanBody.isBlank()) return
        val snap = uiState.value
        viewModelScope.launch {
            repository.addFieldNote(
                FieldNoteEntity(
                    title = cleanTitle,
                    body = cleanBody,
                    emfSnapshotUt = snap.emfReading.magnitudeMicroTesla,
                    emitterCountSnapshot = snap.emitters.size,
                    transportSnapshot = snap.networkTelemetry.transportLabel
                )
            )
            _liveState.update { it.copy(userMessage = "Note de terrain enregistrée") }
        }
    }

    fun deleteFieldNote(id: Long) {
        viewModelScope.launch {
            repository.deleteFieldNote(id)
        }
    }

    fun updateThresholdConfig(transform: (SentinelThresholdConfig) -> SentinelThresholdConfig) {
        repository.updateConfig(transform)
    }

    fun resetEmfPeak() {
        engine.resetEmfPeak()
        _liveState.update { it.copy(userMessage = "Référence EMF recalibrée") }
    }

    fun exportTelemetryReport() {
        val snap = uiState.value
        val briefing = (snap.zoneAiState as? ZoneAiState.Success)?.briefing
        val report = engine.buildExportReport(
            emitters = snap.emitters,
            emf = snap.emfReading,
            network = snap.networkTelemetry,
            cellular = snap.cellularSummary,
            alerts = snap.alerts,
            notes = snap.fieldNotes,
            zone = snap.monitoredZone,
            radiusKm = snap.rangeRadiusKm,
            stations = snap.radioStations,
            zoneEvents = snap.zoneEvents,
            weather = snap.zoneWeather,
            aiBriefing = briefing,
            usbDevices = snap.usbDevices
        )
        engine.shareReport(report)
    }

    fun shareFieldNote(note: FieldNoteEntity) {
        val text = buildString {
            appendLine("NOTE DE TERRAIN — NDJUDI RADIO SENTINEL")
            appendLine("Titre : ${note.title}")
            appendLine("Observation : ${note.body}")
            appendLine("Télémétrie : ${String.format(java.util.Locale.US, "%.1f", note.emfSnapshotUt)} µT · ${note.emitterCountSnapshot} émetteur(s) · ${note.transportSnapshot}")
        }
        engine.shareText("Note : ${note.title}", text)
    }

    fun shareAlert(alert: AlertLogEntity) {
        val text = buildString {
            appendLine("ALERTE — NDJUDI RADIO SENTINEL [${alert.severity}]")
            appendLine(alert.title)
            appendLine(alert.detail)
            if (alert.signalMetric.isNotBlank()) appendLine("Mesure : ${alert.signalMetric}")
            if (alert.emitterAddress.isNotBlank()) appendLine("Cible/Zone : ${alert.emitterAddress}")
        }
        engine.shareText("Alerte Sentinel : ${alert.title}", text)
    }

    fun shareAiBriefing() {
        val snap = uiState.value
        val b = (snap.zoneAiState as? ZoneAiState.Success)?.briefing ?: return
        val text = buildString {
            appendLine("BRIEFING IA — ${snap.monitoredZone.name} (${snap.rangeRadiusKm} km)")
            appendLine("Niveau : ${b.threatLevel.label} · ${b.headline}")
            appendLine(b.situationSummary)
            if (b.radioContext.isNotBlank()) appendLine("\nContexte radio : ${b.radioContext}")
            if (b.recommendedAction.isNotBlank()) appendLine("\nAction recommandée : ${b.recommendedAction}")
        }
        engine.shareText("Briefing IA — ${snap.monitoredZone.name}", text)
    }

    fun clearUserMessage() {
        _liveState.update { it.copy(userMessage = null) }
    }

    private fun startMonitorLoop() {
        monitorJob?.cancel()
        if (!isAccessAllowed()) return
        monitorJob = viewModelScope.launch {
            var tick = 0
            while (isActive && _liveState.value.isMonitoringActive) {
                if (accessGuard.isVpnActive()) {
                    verifyDrcAccess()
                    break
                }
                performSweep(triggerWifiScan = (tick % 3 == 0))
                tick++
                val delayMs = (repository.config.value.scanIntervalSeconds.coerceIn(3, 30)) * 1000L
                delay(delayMs)
            }
        }
    }

    private fun performSweep(triggerWifiScan: Boolean) {
        if (!isAccessAllowed()) return
        viewModelScope.launch {
            _liveState.update { it.copy(isSweeping = true) }
            val perms = engine.readPermissionStatus()
            val trustedSet = _watchlist.value.map { it.address }.toSet()
            val cfg = repository.config.value

            val network = engine.readNetworkTelemetry()
            val wifiEmitters = engine.triggerWifiScanAndRead(trustedSet, triggerWifiScan)
            val bleEmitters = engine.snapshotBleEmitters(trustedSet)
            val (cellSummary, cellEmitters) = engine.readCellularTelemetry(trustedSet)
            val emf = engine.emfReading.value

            val combined = wifiEmitters + bleEmitters + cellEmitters
            val occupancy = engine.computeChannelOccupancy(wifiEmitters)
            val (annotated, analysis) = engine.analyzeAnomalies(
                emitters = combined,
                emf = emf,
                network = network,
                config = cfg,
                trustedAddresses = trustedSet
            )
            val (threatAssessment, candidateAlerts) = analysis

            val now = System.currentTimeMillis()
            var triggeredCritical = false
            candidateAlerts.forEach { alert ->
                val last = recentAlertSignatures[alert.signatureKey] ?: 0L
                if (now - last > 120_000L) {
                    recentAlertSignatures[alert.signatureKey] = now
                    repository.recordAlert(alert)
                    if (alert.severity == "CRITICAL") triggeredCritical = true
                }
            }
            if (triggeredCritical && cfg.hapticAlertsEnabled) {
                engine.triggerCriticalHaptic()
            }

            snapshotTick++
            if (snapshotTick % 4 == 1) {
                repository.recordSnapshot(
                    ScanSnapshotEntity(
                        emitterCount = annotated.size,
                        wifiCount = wifiEmitters.size,
                        bleCount = bleEmitters.size,
                        cellCount = cellEmitters.size,
                        peakRssiDbm = annotated.maxByOrNull { it.rssiDbm }?.rssiDbm,
                        emfMicroTesla = emf.magnitudeMicroTesla,
                        threatLevel = threatAssessment.level.name
                    )
                )
            }

            val point = RfTimePoint(
                timestampMs = now,
                peakWifiDbm = wifiEmitters.maxByOrNull { it.rssiDbm }?.rssiDbm ?: network.wifiRssiDbm,
                peakCellDbm = cellSummary.servingDbm,
                emfMicroTesla = emf.magnitudeMicroTesla,
                emitterCount = annotated.size
            )

            _liveState.update { cur ->
                val nextHistory = (cur.waveformHistory + point).takeLast(36)
                cur.copy(
                    isSweeping = false,
                    lastSweepMs = now,
                    sweepCount = cur.sweepCount + 1,
                    emitters = annotated,
                    channelOccupancy = occupancy,
                    networkTelemetry = network,
                    cellularSummary = cellSummary,
                    threatAssessment = threatAssessment,
                    waveformHistory = nextHistory,
                    permissionStatus = perms,
                    hardwareAudit = engine.buildHardwareAudit(perms)
                )
            }
        }
    }

    override fun onCleared() {
        accessCheckJob?.cancel()
        monitorJob?.cancel()
        accessGuard.unregisterVpnMonitor()
        radioPlayer.stop()
        engine.stopBleScan()
        engine.stopMagnetometer()
        super.onCleared()
    }
}
