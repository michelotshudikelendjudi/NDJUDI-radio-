package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.model.EmitterSort
import com.example.data.model.ReferenceRadioBands
import com.example.data.model.RfEmitter
import com.example.data.model.SpectrumFilter
import com.example.ui.components.ChannelOccupancyCanvas
import com.example.ui.components.EmptySensorCard
import com.example.ui.components.PermissionBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignalStrengthBars
import com.example.ui.components.emitterBandColor
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.BandBle
import com.example.ui.theme.BandCell
import com.example.ui.theme.BandWifi24
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.viewmodel.SentinelUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpectrumScreen(
    state: SentinelUiState,
    onRequestPermissions: () -> Unit,
    onFilterChange: (SpectrumFilter) -> Unit,
    onSortChange: (EmitterSort) -> Unit,
    onSearchChange: (String) -> Unit,
    onManualSweep: () -> Unit,
    onRefreshUsb: () -> Unit,
    onInspectEmitter: (RfEmitter?) -> Unit,
    onTrackEmitter: (RfEmitter) -> Unit,
    onLogEmitter: (RfEmitter) -> Unit,
    onToggleTrust: (RfEmitter) -> Unit,
    modifier: Modifier = Modifier
) {
    val emitters = state.filteredEmitters
    var showBandsGuide by remember { mutableStateOf(false) }

    val wifiCount = state.emitters.count { it.kind == EmitterKind.WIFI_24 || it.kind == EmitterKind.WIFI_5 || it.kind == EmitterKind.WIFI_6 }
    val bleCount = state.emitters.count { it.kind == EmitterKind.BLE }
    val cellCount = state.emitters.count { it.kind == EmitterKind.CELLULAR }
    val sdrCount = state.usbDevices.count { it.isKnownSdr }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Analyseur de spectre",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${emitters.size} affiché(s) · ${state.emitters.size} total · ${formatTimeShort(state.lastSweepMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onManualSweep,
                    modifier = Modifier.testTag("spectrum_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_manual_sweep),
                        tint = SignalCyan
                    )
                }
            }
        }

        // Carte de distinction des sources radio (Avec SIM vs Sans SIM vs SDR externe)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CLASSIFICATION DES SOURCES",
                            style = MaterialTheme.typography.titleSmall,
                            color = SignalCyan
                        )
                        TextButton(
                            onClick = { showBandsGuide = true },
                            modifier = Modifier.testTag("open_bands_guide_button")
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.action_bands_guide), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SourcePill("Wi-Fi", "$wifiCount", "Sans SIM", BandWifi24, Modifier.weight(1f))
                        SourcePill("BLE", "$bleCount", "Sans SIM", BandBle, Modifier.weight(1f))
                        SourcePill("Cellulaire", "$cellCount", "Avec SIM", BandCell, Modifier.weight(1f))
                    }

                    // Statut récepteur radio externe VHF/UHF/PMR (USB SDR)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = (if (sdrCount > 0) SignalEmerald else SignalAmber).copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, (if (sdrCount > 0) SignalEmerald else SignalAmber).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (sdrCount > 0) Icons.Rounded.Usb else Icons.Rounded.SettingsInputAntenna,
                                contentDescription = "Statut SDR USB",
                                tint = if (sdrCount > 0) SignalEmerald else SignalAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (sdrCount > 0) {
                                        "$sdrCount récepteur(s) SDR USB détecté(s)"
                                    } else {
                                        "Radios sans SIM (VHF/UHF/PMR) : SDR requis"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (sdrCount > 0) SignalEmerald else SignalAmber
                                )
                                Text(
                                    text = if (sdrCount > 0) {
                                        state.usbDevices.filter { it.isKnownSdr }.joinToString { "${it.sdrTypeLabel} (${it.vidPidHex})" }
                                    } else {
                                        "Un téléphone seul ne capte pas les radios type talkie-walkie/Motorola et ne déchiffre aucun flux police/militaire."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onRefreshUsb,
                                modifier = Modifier.testTag("spectrum_refresh_usb_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh_usb),
                                    tint = if (sdrCount > 0) SignalEmerald else SignalAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!state.permissionStatus.allCoreGranted) {
            item {
                PermissionBanner(onGrantClick = onRequestPermissions)
            }
        }

        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = "Rechercher SSID, BSSID, MAC, sécurité…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }, modifier = Modifier.testTag("clear_search_button")) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SignalCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth().testTag("spectrum_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpectrumFilter.entries.forEach { filter ->
                    val selected = state.spectrumFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = SignalCyan
                        ),
                        modifier = Modifier.testTag("band_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("TRI :", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                EmitterSort.entries.forEach { sort ->
                    FilterChip(
                        selected = state.emitterSort == sort,
                        onClick = { onSortChange(sort) },
                        label = { Text(sort.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("sort_${sort.name.lowercase()}")
                    )
                }
            }
        }

        if (state.channelOccupancy.isNotEmpty() &&
            (state.spectrumFilter == SpectrumFilter.ALL || state.spectrumFilter == SpectrumFilter.WIFI)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = "Occupation des canaux Wi-Fi", trailingText = "${state.channelOccupancy.size} canaux")
                        ChannelOccupancyCanvas(occupancy = state.channelOccupancy)
                    }
                }
            }
        }

        if (state.spectrumFilter == SpectrumFilter.ALL || state.spectrumFilter == SpectrumFilter.CELLULAR) {
            item {
                val cell = state.cellularSummary
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, BandCell.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(BandCell.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.CellTower, contentDescription = "Modem cellulaire", tint = BandCell, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${cell.operatorName} · ${cell.networkType}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "Avec SIM · État : ${cell.dataStateLabel} · Cellules : ${cell.cellCount}" + (if (cell.mccMnc.isNotBlank()) " · PLMN ${cell.mccMnc}" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(cell.servingDbm?.let { "$it dBm" } ?: "—", style = MaterialTheme.typography.labelLarge, color = BandCell)
                    }
                }
            }
        }

        if (emitters.isEmpty()) {
            item {
                EmptySensorCard(
                    icon = Icons.Rounded.WifiFind,
                    title = stringResource(R.string.empty_emitters_title),
                    body = stringResource(R.string.empty_emitters_body)
                )
            }
        } else {
            items(emitters, key = { it.id }) { emitter ->
                EmitterListCard(emitter = emitter, onClick = { onInspectEmitter(emitter) })
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    val selected = state.selectedEmitter
    if (selected != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { onInspectEmitter(null) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            EmitterInspectorSheet(
                emitter = selected,
                onTrack = {
                    onInspectEmitter(null)
                    onTrackEmitter(selected)
                },
                onLog = {
                    onLogEmitter(selected)
                },
                onToggleTrust = { onToggleTrust(selected) },
                onClose = { onInspectEmitter(null) }
            )
        }
    }

    if (showBandsGuide) {
        RadioBandsGuideDialog(onDismiss = { showBandsGuide = false })
    }
}

@Composable
private fun SourcePill(
    title: String,
    count: String,
    simTag: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.1f),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
            Text(count, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(simTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun RadioBandsGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Bandes radio & sources (SIM vs sans SIM)", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ReferenceRadioBands, key = { it.id }) { band ->
                    val accent = when {
                        band.requiresExternalSdr -> SignalAmber
                        band.simBased -> BandCell
                        else -> SignalCyan
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.08f),
                        border = BorderStroke(0.5.dp, accent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(band.name, style = MaterialTheme.typography.labelLarge, color = accent, modifier = Modifier.weight(1f))
                                Text(if (band.simBased) "SIM" else "Sans SIM", style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                            Text(band.frequencyRange, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground)
                            Text(band.usageSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Ce téléphone : ${band.phoneHardwareSupport}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f))
                        }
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
private fun EmitterListCard(emitter: RfEmitter, onClick: () -> Unit) {
    val bandColor = emitterBandColor(emitter.kind)
    val hasRisk = emitter.threatFlags.isNotEmpty() && !emitter.isTrusted
    val borderColor = when {
        hasRisk -> SignalCrimson.copy(alpha = 0.55f)
        emitter.isConnected -> SignalEmerald.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outline
    }
    val simTag = if (emitter.kind == EmitterKind.CELLULAR) "AVEC SIM" else "SANS SIM"

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth().testTag("emitter_card_${emitter.address.take(8).lowercase()}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(bandColor.copy(alpha = 0.14f)),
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
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(emitter.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (emitter.isTrusted) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = "Émetteur de confiance", tint = SignalEmerald, modifier = Modifier.size(16.dp))
                        }
                        if (hasRisk) {
                            Icon(Icons.Rounded.Warning, contentDescription = "Alerte de sécurité", tint = SignalCrimson, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(emitter.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${emitter.rssiDbm} dBm", style = MaterialTheme.typography.labelLarge, color = bandColor)
                    Spacer(modifier = Modifier.height(2.dp))
                    SignalStrengthBars(normalizedStrength = emitter.normalizedStrength, color = bandColor)
                }
            }

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallBadge(emitter.kind.shortLabel, bandColor)
                SmallBadge(simTag, if (emitter.kind == EmitterKind.CELLULAR) BandCell else SignalCyan)
                SmallBadge(emitter.security.label, if (emitter.security.isRisky) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant)
                if (emitter.channel != null) {
                    SmallBadge("CH ${emitter.channel}", MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (emitter.isConnected) {
                    SmallBadge("ACTIF", SignalEmerald)
                }
                emitter.estimatedDistanceMeters?.let { dist ->
                    Text(String.format(Locale.US, "~%.1f m", dist), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun SmallBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.4f))
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
    }
}

@Composable
private fun EmitterInspectorSheet(
    emitter: RfEmitter,
    onTrack: () -> Unit,
    onLog: () -> Unit,
    onToggleTrust: () -> Unit,
    onClose: () -> Unit
) {
    val bandColor = emitterBandColor(emitter.kind)
    val origin = when (emitter.kind) {
        EmitterKind.CELLULAR -> "Réseau opérateur mobile (avec carte SIM)"
        EmitterKind.BLE -> "Balise / objet courte portée (sans SIM)"
        else -> "Point d'accès local IP (sans SIM)"
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(emitter.kind.shortLabel.uppercase(Locale.FRANCE), style = MaterialTheme.typography.labelSmall, color = bandColor)
                Text(emitter.displayName, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text("${emitter.rssiDbm} dBm", style = MaterialTheme.typography.headlineSmall, color = bandColor)
        }

        if (emitter.threatFlags.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SignalCrimson.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Signalements : ${emitter.threatFlags.joinToString(" · ")}", style = MaterialTheme.typography.labelMedium, color = SignalCrimson, modifier = Modifier.padding(12.dp))
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        SpecRow("Type de source", origin)
        SpecRow("Adresse / ID", emitter.address)
        SpecRow("Fréquence", "${emitter.frequencyMhz} MHz")
        SpecRow("Canal", emitter.channel?.toString() ?: "—")
        emitter.channelWidthMhz?.let { SpecRow("Largeur de canal", "$it MHz") }
        SpecRow("Sécurité", emitter.security.label)
        emitter.txPowerDbm?.let { SpecRow("Puissance Tx annoncée", "$it dBm") }
        emitter.estimatedDistanceMeters?.let { SpecRow("Portée estimée (FSPL)", String.format(Locale.US, "~%.1f mètres", it)) }
        SpecRow("Dernière détection", formatTimeShort(emitter.lastSeenMs))
        SpecRow("Capacités", emitter.capabilities)

        Spacer(modifier = Modifier.height(6.dp))
        Button(
            onClick = onTrack,
            colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = Color(0xFF001C22)),
            modifier = Modifier.fillMaxWidth().testTag("track_emitter_button")
        ) {
            Text("Traquer ce signal en direct (RSSI)", style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
            onClick = onLog,
            modifier = Modifier.fillMaxWidth().testTag("log_emitter_button")
        ) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text("Journaliser cet émetteur", style = MaterialTheme.typography.labelLarge)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onToggleTrust,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (emitter.isTrusted) MaterialTheme.colorScheme.surfaceVariant else SignalEmerald,
                    contentColor = if (emitter.isTrusted) MaterialTheme.colorScheme.onBackground else Color(0xFF001F10)
                ),
                modifier = Modifier.weight(1f).testTag("trust_emitter_button")
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(if (emitter.isTrusted) stringResource(R.string.action_untrust) else stringResource(R.string.action_trust), style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(onClick = onClose, modifier = Modifier.testTag("close_inspector_button")) {
                Text("Fermer", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.42f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(0.58f))
    }
}
