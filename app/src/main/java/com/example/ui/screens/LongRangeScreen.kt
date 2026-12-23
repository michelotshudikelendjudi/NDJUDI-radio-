package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DrcGeofence
import com.example.data.model.MonitoredZone
import com.example.data.model.PresetMonitoredZones
import com.example.data.model.RadioPlaybackState
import com.example.data.model.RadioStation
import com.example.data.model.ZoneAiState
import com.example.data.model.ZoneEventItem
import com.example.data.model.ZoneEventKind
import com.example.ui.components.EmptySensorCard
import com.example.ui.components.GeoBearingCalculatorCard
import com.example.ui.components.LongRangeRadarCanvas
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatTimeShort
import com.example.ui.components.severityColor
import com.example.ui.components.threatColor
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.viewmodel.SentinelUiState
import java.util.Locale

@Composable
fun LongRangeScreen(
    state: SentinelUiState,
    onSelectRadius: (Int) -> Unit,
    onSelectZone: (MonitoredZone) -> Unit,
    onUseGpsZone: () -> Unit,
    onScanZone: () -> Unit,
    onAnalyzeWithAi: () -> Unit,
    onShareAiBriefing: () -> Unit,
    onSaveFieldNote: (String, String) -> Unit,
    onTogglePlayStation: (RadioStation) -> Unit,
    onStopRadio: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showZoneDialog by remember { mutableStateOf(false) }
    var selectedMapTarget by remember(state.monitoredZone.id) { mutableStateOf<MapTargetHighlight?>(null) }
    val quickZones = remember {
        val ids = listOf(
            "kinshasa",
            "nord_kivu",
            "sud_kivu",
            "haut_katanga",
            "tshopo",
            "kongo_central",
            "kasai_oriental",
            "lualaba"
        )
        ids.mapNotNull { id -> PresetMonitoredZones.firstOrNull { it.id == id } }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // En-tête Zone longue portée 500 km
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Longue Portée",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.monitoredZone.name} · Rayon ${state.rangeRadiusKm} km · ${formatTimeShort(state.lastLongRangeScanMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SignalEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { showZoneDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("change_zone_button")
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Zone", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Raccourcis de zones tactiques (GPS + secteurs clés)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = state.monitoredZone.isGpsDerived,
                    onClick = { onUseGpsZone() },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("GPS", style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                        selectedLabelColor = SignalCyan,
                        selectedLeadingIconColor = SignalCyan
                    ),
                    modifier = Modifier.testTag("quick_zone_gps")
                )
                quickZones.forEach { zone ->
                    val selected = !state.monitoredZone.isGpsDerived && state.monitoredZone.id == zone.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectZone(zone) },
                        label = { Text(zone.capitalCity, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalCyan.copy(alpha = 0.18f),
                            selectedLabelColor = SignalCyan
                        ),
                        modifier = Modifier.testTag("quick_zone_${zone.id}")
                    )
                }
            }
        }

        // Sélection du rayon (25 / 100 / 250 / 500 km)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PORTÉE :",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(25, 100, 250, 500).forEach { km ->
                    val selected = state.rangeRadiusKm == km
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRadius(km) },
                        label = {
                            Text(
                                text = "$km km",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalEmerald.copy(alpha = 0.18f),
                            selectedLabelColor = SignalEmerald
                        ),
                        modifier = Modifier.testTag("radius_${km}km")
                    )
                }
            }
        }

        // Boutons principaux : Scanner la zone + Analyser avec l'IA
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onScanZone,
                    enabled = !state.isScanningLongRange,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalEmerald,
                        contentColor = Color(0xFF001F10)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scan_zone_button")
                ) {
                    if (state.isScanningLongRange) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF001F10)
                        )
                    } else {
                        Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.action_scan_zone),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onAnalyzeWithAi,
                    enabled = state.zoneAiState !is ZoneAiState.Analyzing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = SignalCyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("analyze_ai_button")
                ) {
                    if (state.zoneAiState is ZoneAiState.Analyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = SignalCyan
                        )
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Analyse IA",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }

        // Lecteur radio actif (mini-barre)
        when (val pb = state.radioPlaybackState) {
            is RadioPlaybackState.Buffering, is RadioPlaybackState.Playing -> {
                val st = if (pb is RadioPlaybackState.Playing) pb.station else (pb as RadioPlaybackState.Buffering).station
                val buffering = pb is RadioPlaybackState.Buffering
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SignalCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (buffering) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SignalCyan)
                            } else {
                                Icon(Icons.Rounded.Radio, contentDescription = "En écoute", tint = SignalCyan, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (buffering) "CONNEXION FLUX…" else "EN DIRECT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCyan
                                )
                                Text(
                                    text = st.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onStopRadio,
                                modifier = Modifier.testTag("stop_radio_banner_button")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.cd_stop_radio), tint = SignalCrimson)
                            }
                        }
                    }
                }
            }
            is RadioPlaybackState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SignalCrimson.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${pb.stationName} : ${pb.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalCrimson,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            RadioPlaybackState.Idle -> Unit
        }

        // Radar longue portée 500 km
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RADAR DE ZONE (${state.rangeRadiusKm} KM)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${state.radioStations.size} radios · ${state.zoneEvents.size} évts",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalEmerald
                        )
                    }
                    LongRangeRadarCanvas(
                        stations = state.radioStations,
                        events = state.zoneEvents,
                        radiusKm = state.rangeRadiusKm,
                        isScanning = state.isScanningLongRange,
                        highlightedBearingDeg = selectedMapTarget?.bearingDeg,
                        highlightedDistanceKm = selectedMapTarget?.distanceKm,
                        highlightedLabel = selectedMapTarget?.let {
                            String.format(Locale.US, "CIBLE · %.0f km · %s", it.distanceKm, formatBearing(it.bearingDeg))
                        },
                        onStationTap = { st ->
                            val brng = st.bearingDeg ?: return@LongRangeRadarCanvas
                            val dist = st.distanceKm ?: return@LongRangeRadarCanvas
                            val coords = if (st.latitude != null && st.longitude != null) {
                                String.format(Locale.US, "%.4f, %.4f", st.latitude, st.longitude)
                            } else null
                            selectedMapTarget = MapTargetHighlight(
                                id = "st_${st.stationUuid}",
                                label = st.name,
                                bearingDeg = brng,
                                distanceKm = dist,
                                coordText = coords
                            )
                        },
                        onEventTap = { ev ->
                            val brng = ev.bearingDeg ?: return@LongRangeRadarCanvas
                            val dist = ev.distanceKm ?: return@LongRangeRadarCanvas
                            val coords = if (ev.latitude != null && ev.longitude != null) {
                                String.format(Locale.US, "%.4f, %.4f", ev.latitude, ev.longitude)
                            } else null
                            selectedMapTarget = MapTargetHighlight(
                                id = "ev_${ev.id}",
                                label = ev.title,
                                bearingDeg = brng,
                                distanceKm = dist,
                                coordText = coords
                            )
                        }
                    )
                    selectedMapTarget?.let { target ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SignalAmber.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("locked_target_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GpsFixed,
                                    contentDescription = "Cible verrouillée",
                                    tint = SignalAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Cible verrouillée · ${target.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SignalAmber,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = buildString {
                                        append(String.format(Locale.US, "%.0f km · %s", target.distanceKm, formatBearing(target.bearingDeg)))
                                        if (!target.coordText.isNullOrBlank()) {
                                            append(" · ${target.coordText}")
                                        }
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val coordPart = target.coordText?.let { " ($it)" }.orEmpty()
                                        onSaveFieldNote(
                                            "Cible radar · ${target.label}",
                                            "Relevé depuis ${state.monitoredZone.name}$coordPart : distance ${String.format(Locale.US, "%.1f", target.distanceKm)} km, azimut ${formatBearing(target.bearingDeg)}."
                                        )
                                    },
                                    modifier = Modifier.testTag("log_locked_target_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BookmarkAdd,
                                        contentDescription = "Journaliser cette cible",
                                        tint = SignalEmerald
                                    )
                                }
                                IconButton(
                                    onClick = { selectedMapTarget = null },
                                    modifier = Modifier.testTag("clear_locked_target_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Effacer la cible verrouillée",
                                        tint = SignalAmber
                                    )
                                }
                            }
                        }
                    }
                    if (state.longRangeStatusNote.isNotBlank()) {
                        Text(
                            text = state.longRangeStatusNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Note : les radios jusqu'à 500 km utilisent les flux IP géolocalisés (Radio Browser), la météo Open-Meteo, les séismes USGS et les actualités régionales en direct.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                }
            }
        }

        // Outil de relèvement, distance & projection de coordonnées
        item {
            GeoBearingCalculatorCard(
                currentZone = state.monitoredZone,
                onPlotTargetOnRadar = { label, bearing, distKm, coordStr ->
                    selectedMapTarget = MapTargetHighlight(
                        id = "calc_${System.currentTimeMillis()}",
                        label = label,
                        bearingDeg = bearing,
                        distanceKm = distKm,
                        coordText = coordStr
                    )
                },
                onSaveNote = onSaveFieldNote
            )
        }

        // Carte Briefing IA (Firebase AI Logic Gemini)
        item {
            ZoneAiBriefingCard(
                aiState = state.zoneAiState,
                onShare = onShareAiBriefing
            )
        }

        // Météo actuelle de la zone
        state.zoneWeather?.let { w ->
            item {
                val accent = if (w.isStormWarning) SignalAmber else SignalCyan
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Cloud, contentDescription = "Météo zone", tint = accent)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Météo · ${w.conditionLabel}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Vent %.0f km/h (rafales %.0f km/h) · Pluie %.1f mm",
                                    w.windSpeedKmh,
                                    w.windGustsKmh,
                                    w.precipitationMm
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (w.isStormWarning) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%.0f°C", w.temperatureC),
                            style = MaterialTheme.typography.headlineSmall,
                            color = accent
                        )
                    }
                }
            }
        }

        // Événements & actualités de la zone
        if (state.zoneEvents.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Événements & Actualités en cours",
                    trailingText = "${state.zoneEvents.size} signalés"
                )
            }
            items(state.zoneEvents.take(10), key = { it.id }) { ev ->
                val targetId = "ev_${ev.id}"
                val canTarget = ev.distanceKm != null && ev.bearingDeg != null
                ZoneEventCard(
                    event = ev,
                    isTargeted = selectedMapTarget?.id == targetId,
                    onClick = if (canTarget) {
                        {
                            selectedMapTarget = if (selectedMapTarget?.id == targetId) {
                                null
                            } else {
                                val coords = if (ev.latitude != null && ev.longitude != null) {
                                    String.format(Locale.US, "%.4f, %.4f", ev.latitude, ev.longitude)
                                } else null
                                MapTargetHighlight(
                                    id = targetId,
                                    label = ev.title,
                                    bearingDeg = ev.bearingDeg!!,
                                    distanceKm = ev.distanceKm!!,
                                    coordText = coords
                                )
                            }
                        }
                    } else null
                )
            }
        }

        // Stations radio captées
        item {
            SectionHeader(
                title = "Stations radio dans le secteur",
                trailingText = "${state.radioStations.size} flux"
            )
        }

        if (state.radioStations.isEmpty()) {
            item {
                EmptySensorCard(
                    icon = Icons.Rounded.Public,
                    title = stringResource(R.string.empty_radio_title),
                    body = stringResource(R.string.empty_radio_body)
                )
            }
        } else {
            items(state.radioStations, key = { it.stationUuid }) { station ->
                val isPlaying = (state.radioPlaybackState as? RadioPlaybackState.Playing)?.station?.stationUuid == station.stationUuid
                val isBuffering = (state.radioPlaybackState as? RadioPlaybackState.Buffering)?.station?.stationUuid == station.stationUuid
                val targetId = "st_${station.stationUuid}"
                val canTarget = station.distanceKm != null && station.bearingDeg != null
                RadioStationCard(
                    station = station,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    isTargeted = selectedMapTarget?.id == targetId,
                    onSelectTarget = if (canTarget) {
                        {
                            selectedMapTarget = if (selectedMapTarget?.id == targetId) {
                                null
                            } else {
                                val coords = if (station.latitude != null && station.longitude != null) {
                                    String.format(Locale.US, "%.2f, %.2f", station.latitude, station.longitude)
                                } else null
                                MapTargetHighlight(
                                    id = targetId,
                                    label = station.name,
                                    bearingDeg = station.bearingDeg!!,
                                    distanceKm = station.distanceKm!!,
                                    coordText = coords
                                )
                            }
                        }
                    } else null,
                    onTogglePlay = { onTogglePlayStation(station) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showZoneDialog) {
        ZonePickerDialog(
            currentZone = state.monitoredZone,
            onDismiss = { showZoneDialog = false },
            onUseGps = {
                showZoneDialog = false
                onUseGpsZone()
            },
            onSelectZone = { zone ->
                showZoneDialog = false
                onSelectZone(zone)
            }
        )
    }
}

@Composable
private fun ZoneAiBriefingCard(
    aiState: ZoneAiState,
    onShare: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = when (aiState) {
                is ZoneAiState.Success -> threatColor(aiState.briefing.threatLevel).copy(alpha = 0.55f)
                is ZoneAiState.Error -> SignalCrimson.copy(alpha = 0.5f)
                else -> SignalCyan.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_briefing_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "Analyse IA", tint = SignalCyan, modifier = Modifier.size(18.dp))
                    Text(
                        text = "ANALYSE IA DE LA ZONE",
                        style = MaterialTheme.typography.titleSmall,
                        color = SignalCyan
                    )
                }
                if (aiState is ZoneAiState.Success) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("share_ai_briefing_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Partager le briefing IA",
                            tint = SignalCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            when (aiState) {
                ZoneAiState.Idle -> {
                    Text(
                        text = "Scannez une zone jusqu'à 500 km puis appuyez sur Analyse IA pour obtenir un briefing en français sur les stations radio, la météo, les séismes et l'actualité.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ZoneAiState.Analyzing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SignalCyan)
                        Text(
                            text = "Analyse des signaux radio et événements en cours…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                is ZoneAiState.Error -> {
                    Text(
                        text = "Erreur d'analyse IA : ${aiState.message}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SignalCrimson
                    )
                }
                is ZoneAiState.Success -> {
                    val b = aiState.briefing
                    val accent = threatColor(b.threatLevel)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
                        Text(
                            text = "${b.threatLevel.label} · ${b.headline}",
                            style = MaterialTheme.typography.titleMedium,
                            color = accent
                        )
                    }
                    Text(
                        text = b.situationSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (b.radioContext.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Text(
                            text = "Contexte radio : ${b.radioContext}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (b.recommendedAction.isNotBlank()) {
                        Text(
                            text = "Action recommandée : ${b.recommendedAction}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalEmerald
                        )
                    }
                    if (b.alerts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            b.alerts.forEach { a ->
                                val sc = severityColor(a.severity.name)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = sc.copy(alpha = 0.12f),
                                    border = BorderStroke(0.5.dp, sc.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${a.severity.label} · ${a.title} — ${a.detail}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sc,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoneEventCard(
    event: ZoneEventItem,
    isTargeted: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val accent = severityColor(event.severity.name)
    val borderColor = when {
        isTargeted -> SignalAmber
        event.severity.rank >= 2 -> accent.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outline
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isTargeted) SignalAmber.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isTargeted) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .testTag("zone_event_${event.id.take(8)}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = when (event.kind) {
                    ZoneEventKind.SEISMIC -> Icons.Rounded.Warning
                    ZoneEventKind.WEATHER -> Icons.Rounded.Cloud
                    ZoneEventKind.NEWS -> Icons.Rounded.Newspaper
                },
                contentDescription = event.kind.label,
                tint = accent,
                modifier = Modifier.size(18.dp).padding(top = 2.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(event.kind.label.uppercase(Locale.FRANCE), style = MaterialTheme.typography.labelSmall, color = accent)
                    event.distanceKm?.let {
                        Text(String.format(Locale.US, "%.0f km", it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RadioStationCard(
    station: RadioStation,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isTargeted: Boolean = false,
    onSelectTarget: (() -> Unit)? = null,
    onTogglePlay: () -> Unit
) {
    val borderColor = when {
        isTargeted -> SignalAmber
        isPlaying -> SignalCyan.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outline
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isTargeted) SignalAmber.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isTargeted) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onSelectTarget != null) Modifier.clickable { onSelectTarget() } else Modifier)
            .testTag("radio_station_card_${station.stationUuid.take(6)}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background((if (isPlaying) SignalCyan else SignalEmerald).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radio,
                    contentDescription = station.name,
                    tint = if (isPlaying) SignalCyan else SignalEmerald,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val distText = station.distanceKm?.let { "${it.toInt()} km · ${station.bearingLabel}" }
                    ?: station.state.ifBlank { station.country }
                Text(
                    text = "$distText · ${station.language} · ${station.codec} ${if (station.bitrateKbps > 0) "${station.bitrateKbps}k" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.testTag("play_radio_${station.stationUuid.take(6)}")
            ) {
                when {
                    isBuffering -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SignalCyan)
                    isPlaying -> Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.cd_stop_radio), tint = SignalCrimson)
                    else -> Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.cd_play_radio), tint = SignalCyan)
                }
            }
        }
    }
}

@Composable
private fun ZonePickerDialog(
    currentZone: MonitoredZone,
    onDismiss: () -> Unit,
    onUseGps: () -> Unit,
    onSelectZone: (MonitoredZone) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }
    var customLat by remember { mutableStateOf("") }
    var customLon by remember { mutableStateOf("") }

    val filteredProvinces = remember(search) {
        val q = search.trim().lowercase(Locale.FRENCH)
        if (q.isEmpty()) PresetMonitoredZones
        else PresetMonitoredZones.filter {
            it.provinceName.lowercase(Locale.FRENCH).contains(q) ||
                it.capitalCity.lowercase(Locale.FRENCH).contains(q)
        }
    }

    val lat = customLat.replace(',', '.').toDoubleOrNull()
    val lon = customLon.replace(',', '.').toDoubleOrNull()
    val hasCustomInput = customLat.isNotBlank() || customLon.isNotBlank()
    val customInsideDrc = lat != null && lon != null && DrcGeofence.isInsideBounds(lat, lon)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "26 provinces de la RDC",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onUseGps,
                    modifier = Modifier.fillMaxWidth().testTag("use_gps_zone_button")
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.action_use_gps), style = MaterialTheme.typography.labelMedium)
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Rechercher une province ou ville") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("province_search_input")
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filteredProvinces, key = { it.id }) { z ->
                        val selected = z.id == currentZone.id
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectZone(z) }
                                .testTag("province_item_${z.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = z.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) SignalCyan else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "RDC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text(
                    text = "Coordonnées personnalisées (RDC uniquement) :",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Nom du secteur en RDC") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = customLat,
                        onValueChange = { customLat = it },
                        label = { Text("Latitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customLon,
                        onValueChange = { customLon = it },
                        label = { Text("Longitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (hasCustomInput && !customInsideDrc) {
                    Text(
                        text = "Coordonnées refusées : la position doit être située en République Démocratique du Congo.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCrimson
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = customInsideDrc,
                onClick = {
                    if (lat != null && lon != null && customInsideDrc) {
                        val nearest = DrcGeofence.findNearestProvince(lat, lon)
                        onSelectZone(
                            MonitoredZone(
                                id = "custom_${lat}_${lon}",
                                name = customName.trim().ifBlank { "${nearest.provinceName} (${String.format(Locale.US, "%.2f, %.2f", lat, lon)})" },
                                countryCode = "CD",
                                latitude = lat,
                                longitude = lon,
                                provinceName = nearest.provinceName,
                                capitalCity = nearest.capitalCity
                            )
                        )
                    }
                }
            ) {
                Text("Valider")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private data class MapTargetHighlight(
    val id: String,
    val label: String,
    val bearingDeg: Double,
    val distanceKm: Double,
    val coordText: String?
)

private fun formatBearing(deg: Double): String {
    val dirs = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
    val idx = (((deg + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
    return "${dirs[idx]} ${deg.toInt()}°"
}
