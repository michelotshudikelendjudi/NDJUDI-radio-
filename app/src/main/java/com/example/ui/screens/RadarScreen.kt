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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CompassCalibration
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EmitterKind
import com.example.data.model.RfEmitter
import com.example.sensor.DrcAccessState
import com.example.ui.components.LiveWaveformCanvas
import com.example.ui.components.MetricTile
import com.example.ui.components.PermissionBanner
import com.example.ui.components.RfRadarCanvas
import com.example.ui.components.SectionHeader
import com.example.ui.components.SentinelBrandingHeader
import com.example.ui.components.SentinelStatusPill
import com.example.ui.components.SignalStrengthBars
import com.example.ui.components.emitterBandColor
import com.example.ui.components.formatBandwidth
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.BandEmf
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.viewmodel.SentinelUiState
import java.util.Locale

@Composable
fun RadarScreen(
    state: SentinelUiState,
    onRequestPermissions: () -> Unit,
    onToggleMonitoring: () -> Unit,
    onManualSweep: () -> Unit,
    onInspectEmitter: (RfEmitter) -> Unit,
    onTrackEmitter: (RfEmitter) -> Unit,
    onLogEmitter: (RfEmitter) -> Unit,
    onNavigateToLongRange: () -> Unit,
    onNavigateToSpectrum: () -> Unit,
    onNavigateToAlerts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val topEmitters = state.emitters.sortedByDescending { it.rssiDbm }.take(4)
    val freqSignals = state.emitters.sortedByDescending { it.rssiDbm }.take(12)
    var selectedRadarEmitter by remember { mutableStateOf<RfEmitter?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SentinelBrandingHeader(
                subtitle = "Balayage #${state.sweepCount} · Dernier ${formatTimeShort(state.lastSweepMs)}",
                isLive = state.isMonitoringActive,
                threatLevel = state.threatAssessment.level,
                trailing = {
                    FilledTonalIconButton(
                        onClick = onToggleMonitoring,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (state.isMonitoringActive) SignalCyan else SignalAmber
                        ),
                        modifier = Modifier.testTag("toggle_monitor_button")
                    ) {
                        Icon(
                            imageVector = if (state.isMonitoringActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_sweep_toggle),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            )
        }

        // Accès rapide Longue Portée 500 km
        item {
            Surface(
                onClick = onNavigateToLongRange,
                shape = RoundedCornerShape(14.dp),
                color = SignalEmerald.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_500km_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = "Suivi 500 km",
                        tint = SignalEmerald,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RDC · 26 provinces (${state.rangeRadiusKm} km)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${state.monitoredZone.name} · ${state.radioStations.size} radios · ${state.zoneEvents.size} événements",
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Ouvrir →",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalEmerald
                    )
                }
            }
        }

        if (!state.permissionStatus.allCoreGranted) {
            item {
                PermissionBanner(onGrantClick = onRequestPermissions)
            }
        }

        item {
            SentinelStatusPill(
                level = state.threatAssessment.level,
                headline = state.threatAssessment.headline,
                summary = state.threatAssessment.summary,
                flagCount = state.threatAssessment.activeFlagCount
            )
        }

        // Radar polaire RF local
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "RADAR RF LOCAL",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${state.emitters.size} émetteur${if (state.emitters.size == 1) "" else "s"} à proximité",
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalCyan
                            )
                        }
                        Button(
                            onClick = onManualSweep,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("sweep_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_manual_sweep),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.action_scan_now),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    RfRadarCanvas(
                        emitters = state.emitters,
                        isActive = state.isMonitoringActive,
                        onEmitterTap = { em -> selectedRadarEmitter = em }
                    )

                    if (freqSignals.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Signaux détectés — appuyez sur une fréquence :",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                freqSignals.forEach { em ->
                                    val dotColor = if (em.threatFlags.isNotEmpty() && !em.isTrusted) {
                                        SignalCrimson
                                    } else emitterBandColor(em.kind)
                                    FilterChip(
                                        selected = selectedRadarEmitter?.id == em.id,
                                        onClick = { selectedRadarEmitter = em },
                                        label = {
                                            Text(
                                                text = "${em.frequencyMhz} MHz · ${em.rssiDbm} dBm",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = dotColor.copy(alpha = 0.2f),
                                            selectedLabelColor = dotColor
                                        ),
                                        modifier = Modifier.testTag("radar_freq_${em.address.replace(":", "").take(6).lowercase(Locale.US)}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Grille KPI 2 x 2
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "Émetteurs actifs",
                    value = state.emitters.size.toString(),
                    sublabel = "${state.emitters.count { it.kind == EmitterKind.BLE }} BLE · ${state.emitters.count { it.kind.name.startsWith("WIFI") }} Wi-Fi",
                    accent = SignalCyan,
                    icon = Icons.Rounded.Radar,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Signal max",
                    value = state.peakRssiDbm?.let { "$it dBm" } ?: "—",
                    sublabel = state.cellularSummary.networkType,
                    accent = SignalEmerald,
                    icon = Icons.Rounded.SignalCellularAlt,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "Flux EMF",
                    value = if (state.emfReading.isAvailable) {
                        String.format(Locale.US, "%.1f µT", state.emfReading.magnitudeMicroTesla)
                    } else "N/D",
                    sublabel = if (state.emfReading.isAvailable) {
                        String.format(Locale.US, "Pic %.1f µT", state.emfReading.peakMicroTesla)
                    } else "Sans magnétomètre",
                    accent = BandEmf,
                    icon = Icons.Rounded.CompassCalibration,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Alertes ouvertes",
                    value = state.unresolvedAlertCount.toString(),
                    sublabel = "${state.watchlist.size} de confiance",
                    accent = if (state.unresolvedAlertCount > 0) SignalCrimson else SignalEmerald,
                    icon = Icons.Rounded.Warning,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onNavigateToAlerts)
                )
            }
        }

        // Liaison réseau active
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LIAISON ACTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = buildString {
                                append(state.networkTelemetry.transportLabel)
                                if (state.networkTelemetry.wifiSsid.isNotBlank()) {
                                    append(" · ${state.networkTelemetry.wifiSsid}")
                                }
                                if (state.networkTelemetry.isVpnActive) append(" · VPN")
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "↓ ${formatBandwidth(state.networkTelemetry.downstreamKbps)} · ↑ ${formatBandwidth(state.networkTelemetry.upstreamKbps)}" +
                                if (state.networkTelemetry.wifiLinkSpeedMbps > 0) " · ${state.networkTelemetry.wifiLinkSpeedMbps} Mbps PHY" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = when {
                            state.networkTelemetry.isWifiConnected -> Icons.Rounded.Wifi
                            state.networkTelemetry.isCellularConnected -> Icons.Rounded.CellTower
                            else -> Icons.Rounded.Bluetooth
                        },
                        contentDescription = state.networkTelemetry.transportLabel,
                        tint = SignalEmerald,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Courbe signal & EMF en direct
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "Courbe Signal & EMF",
                        trailingText = "${state.waveformHistory.size} mesures"
                    )
                    LiveWaveformCanvas(
                        history = state.waveformHistory,
                        emfThresholdUt = state.config.emfSpikeThresholdUt
                    )
                }
            }
        }

        if (topEmitters.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Émetteurs les plus forts",
                    trailingText = "Voir tout →"
                )
            }
            items(topEmitters, key = { it.id }) { emitter ->
                CompactEmitterRow(
                    emitter = emitter,
                    onClick = { onInspectEmitter(emitter) }
                )
            }
            item {
                OutlinedButton(
                    onClick = onNavigateToSpectrum,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_spectrum_button")
                ) {
                    Text(
                        text = "Inspecter tout le spectre (${state.emitters.size})",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    selectedRadarEmitter?.let { em ->
        val fresh = state.emitters.firstOrNull { it.id == em.id } ?: em
        SignalCoordinatesDialog(
            emitter = fresh,
            accessState = state.drcAccessState,
            onDismiss = { selectedRadarEmitter = null },
            onTrack = {
                selectedRadarEmitter = null
                onTrackEmitter(fresh)
            },
            onLog = {
                selectedRadarEmitter = null
                onLogEmitter(fresh)
            },
            onInspectSpectrum = {
                selectedRadarEmitter = null
                onInspectEmitter(fresh)
            }
        )
    }
}

@Composable
private fun SignalCoordinatesDialog(
    emitter: RfEmitter,
    accessState: DrcAccessState,
    onDismiss: () -> Unit,
    onTrack: () -> Unit,
    onLog: () -> Unit,
    onInspectSpectrum: () -> Unit
) {
    val bandColor = emitterBandColor(emitter.kind)
    val allowed = accessState as? DrcAccessState.Allowed
    val simTag = if (emitter.kind == EmitterKind.CELLULAR) "Avec SIM (Cellulaire)" else "Sans SIM (${emitter.kind.shortLabel})"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${emitter.frequencyMhz} MHz · ${emitter.rssiDbm} dBm",
                    style = MaterialTheme.typography.titleLarge,
                    color = bandColor
                )
                Text(
                    text = emitter.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogSpecRow("Type de source", simTag)
                DialogSpecRow("Identifiant / Adresse", emitter.address)
                DialogSpecRow("Fréquence exacte", "${emitter.frequencyMhz} MHz${emitter.channel?.let { " (Canal $it)" }.orEmpty()}")
                DialogSpecRow("Sécurité", emitter.security.label)
                DialogSpecRow(
                    "Distance estimée (FSPL)",
                    emitter.estimatedDistanceMeters?.let { String.format(Locale.US, "~%.1f m de vous", it) } ?: "Indisponible"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = SignalEmerald, modifier = Modifier.size(16.dp))
                    Text("Coordonnées de relevé (RDC)", style = MaterialTheme.typography.labelMedium, color = SignalEmerald)
                }
                if (allowed != null) {
                    DialogSpecRow("Province", allowed.provinceName)
                    DialogSpecRow(
                        "GPS de capture",
                        String.format(Locale.US, "%.5f, %.5f", allowed.latitude, allowed.longitude)
                    )
                } else {
                    DialogSpecRow("GPS de capture", "Position en cours de vérification")
                }
                Text(
                    text = "Précision : Android indique la position GPS de votre téléphone au moment de la détection ainsi que l'identifiant et la distance estimée. La position GPS exacte d'un émetteur distant ne peut pas être déterminée depuis un seul smartphone.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onTrack,
                    colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = Color(0xFF001C22)),
                    modifier = Modifier.fillMaxWidth().testTag("dialog_track_signal_button")
                ) {
                    Icon(Icons.Rounded.NearMe, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Traquer en direct (RSSI)")
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onLog,
                        modifier = Modifier.weight(1f).testTag("dialog_log_signal_button")
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Journaliser", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onInspectSpectrum,
                        modifier = Modifier.weight(1f).testTag("dialog_inspect_signal_button")
                    ) {
                        Text("Détails", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}

@Composable
private fun DialogSpecRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.45f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(0.55f))
    }
}

@Composable
private fun CompactEmitterRow(
    emitter: RfEmitter,
    onClick: () -> Unit
) {
    val bandColor = emitterBandColor(emitter.kind)
    val isFlagged = emitter.threatFlags.isNotEmpty() && !emitter.isTrusted
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isFlagged) SignalCrimson.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("radar_emitter_row_${emitter.kind.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bandColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (emitter.kind) {
                        EmitterKind.BLE -> Icons.Rounded.Bluetooth
                        EmitterKind.CELLULAR -> Icons.Rounded.CellTower
                        else -> Icons.Rounded.Wifi
                    },
                    contentDescription = stringResource(R.string.cd_emitter_icon),
                    tint = bandColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = emitter.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${emitter.kind.shortLabel} · ${emitter.security.label} · ${emitter.frequencyMhz} MHz",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isFlagged) SignalCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SignalStrengthBars(normalizedStrength = emitter.normalizedStrength, color = bandColor)
            Text(
                text = "${emitter.rssiDbm}",
                style = MaterialTheme.typography.labelLarge,
                color = bandColor
            )
        }
    }
}
