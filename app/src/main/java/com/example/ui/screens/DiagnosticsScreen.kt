package com.example.ui.screens

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompassCalibration
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SentinelThresholdConfig
import com.example.ui.components.RfFieldToolkitCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BandEmf
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.viewmodel.SentinelUiState
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    state: SentinelUiState,
    onRequestPermissions: () -> Unit,
    onUpdateConfig: ((SentinelThresholdConfig) -> SentinelThresholdConfig) -> Unit,
    onSelectRadiusKm: (Int) -> Unit,
    onRefreshUsb: () -> Unit,
    onResetEmfPeak: () -> Unit,
    onExportReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cfg = state.config
    val emf = state.emfReading
    val hasUsbHost = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
    }
    var showSdrGuide by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Configuration Sentinelle",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Audit matériel, magnétomètre EMF, protection RDC/anti-VPN et seuils",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Statut de sécurité territoriale RDC & anti-VPN
        item {
            val allowed = state.drcAccessState as? com.example.sensor.DrcAccessState.Allowed
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SignalEmerald.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ACCÈS RDC VÉRIFIÉ · 26 PROVINCES",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalEmerald
                    )
                    Text(
                        text = allowed?.let {
                            "Province détectée : ${it.provinceName} (${String.format(Locale.US, "%.3f, %.3f", it.latitude, it.longitude)})"
                        } ?: "République Démocratique du Congo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Protection anti-VPN active : toute connexion VPN ou hors frontières de la RDC bloque automatiquement l'application.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Magnétomètre EMF
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BandEmf.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CompassCalibration, contentDescription = "Magnétomètre EMF", tint = BandEmf, modifier = Modifier.size(20.dp))
                            Text("MAGNÉTOMÈTRE (EMF)", style = MaterialTheme.typography.titleSmall, color = BandEmf)
                        }
                        OutlinedButton(
                            onClick = onResetEmfPeak,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("reset_emf_button")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Calibrer", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Text(
                        text = if (emf.isAvailable) String.format(Locale.US, "%.2f µT", emf.magnitudeMicroTesla) else "Capteur indisponible",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        AxisStat("AXE X", emf.xMicroTesla)
                        AxisStat("AXE Y", emf.yMicroTesla)
                        AxisStat("AXE Z", emf.zMicroTesla)
                    }
                    Text(
                        text = "Capteur : ${emf.sensorName} · Réf. ${String.format(Locale.US, "%.1f", emf.baselineMicroTesla)} µT · Pic ${String.format(Locale.US, "%.1f", emf.peakMicroTesla)} µT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Seuils & options en français
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Seuils et options de détection")

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Rayon de veille longue portée", style = MaterialTheme.typography.bodyMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(25, 100, 250, 500).forEach { km ->
                                FilterChip(
                                    selected = state.rangeRadiusKm == km,
                                    onClick = { onSelectRadiusKm(km) },
                                    label = { Text("$km km", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("cfg_radius_${km}km")
                                )
                            }
                        }
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Seuil de pic EMF", style = MaterialTheme.typography.bodyMedium)
                            Text("${cfg.emfSpikeThresholdUt.toInt()} µT", style = MaterialTheme.typography.labelLarge, color = BandEmf)
                        }
                        Slider(
                            value = cfg.emfSpikeThresholdUt,
                            onValueChange = { v -> onUpdateConfig { it.copy(emfSpikeThresholdUt = v) } },
                            valueRange = 45f..150f,
                            colors = SliderDefaults.colors(thumbColor = BandEmf, activeTrackColor = BandEmf),
                            modifier = Modifier.testTag("emf_threshold_slider")
                        )
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Seuil RSSI de proximité", style = MaterialTheme.typography.bodyMedium)
                            Text("${cfg.proximityRssiThresholdDbm} dBm", style = MaterialTheme.typography.labelLarge, color = SignalCyan)
                        }
                        Slider(
                            value = cfg.proximityRssiThresholdDbm.toFloat(),
                            onValueChange = { v -> onUpdateConfig { it.copy(proximityRssiThresholdDbm = v.toInt()) } },
                            valueRange = -70f..-25f,
                            modifier = Modifier.testTag("rssi_threshold_slider")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Intervalle de balayage automatique", style = MaterialTheme.typography.bodyMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 5, 10, 30).forEach { sec ->
                                FilterChip(
                                    selected = cfg.scanIntervalSeconds == sec,
                                    onClick = { onUpdateConfig { it.copy(scanIntervalSeconds = sec) } },
                                    label = { Text("${sec}s", style = MaterialTheme.typography.labelMedium) },
                                    modifier = Modifier.testTag("interval_${sec}s")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    ToggleRow(
                        title = "Signaler les Wi-Fi ouverts / WEP",
                        subtitle = "Enregistre une alerte lorsqu'un réseau non chiffré apparaît",
                        checked = cfg.flagOpenWifi,
                        testTag = "toggle_flag_open_wifi",
                        onCheckedChange = { c -> onUpdateConfig { it.copy(flagOpenWifi = c) } }
                    )
                    ToggleRow(
                        title = "Contrôle de sécurité mixte (SSID)",
                        subtitle = "Alerte si le même nom de réseau utilise deux chiffrements",
                        checked = cfg.flagDuplicateSsid,
                        testTag = "toggle_flag_dup_ssid",
                        onCheckedChange = { c -> onUpdateConfig { it.copy(flagDuplicateSsid = c) } }
                    )
                    ToggleRow(
                        title = "Vibration sur alerte critique",
                        subtitle = "Vibre brièvement lors d'une alerte locale ou zone critique",
                        checked = cfg.hapticAlertsEnabled,
                        testTag = "toggle_haptic_alerts",
                        onCheckedChange = { c -> onUpdateConfig { it.copy(hapticAlertsEnabled = c) } }
                    )
                }
            }
        }

        // Boîte à outils RF (Longueur d'onde & portée FSPL)
        item {
            RfFieldToolkitCard()
        }

        // Audit matériel
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Audit matériel et capteurs")
                    state.hardwareAudit.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(9.dp).clip(CircleShape).background(if (item.isAvailable) SignalEmerald else SignalAmber)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Text(item.statusText, style = MaterialTheme.typography.labelSmall, color = if (item.isAvailable) SignalEmerald else SignalAmber)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!state.permissionStatus.allCoreGranted) {
                            Button(onClick = onRequestPermissions, modifier = Modifier.weight(1f).testTag("diag_grant_perms_button")) {
                                Text(stringResource(R.string.action_grant_permissions), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                context.startActivity(intent)
                            },
                            modifier = Modifier.weight(1f).testTag("open_app_settings_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.action_open_settings), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Détection USB OTG / Récepteur SDR externe (bandes VHF/UHF/PMR sans SIM)
        item {
            val sdrDevices = state.usbDevices.filter { it.isKnownSdr }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, (if (sdrDevices.isNotEmpty()) SignalEmerald else SignalAmber).copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(title = "Récepteur externe USB SDR", modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = onRefreshUsb,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("diag_refresh_usb_button")
                        ) {
                            Text(stringResource(R.string.action_refresh_usb), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                        Text(
                            text = if (hasUsbHost) {
                                "Port USB Host / OTG : pris en charge par ce téléphone"
                            } else {
                                "Port USB Host / OTG : non déclaré sur ce modèle"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasUsbHost) SignalEmerald else SignalAmber
                        )

                    if (state.usbDevices.isEmpty()) {
                        Text(
                            text = stringResource(R.string.sdr_none_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = SignalAmber
                        )
                        Text(
                            text = stringResource(R.string.sdr_none_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.usbDevices.forEach { dev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dev.sdrTypeLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (dev.isKnownSdr) SignalEmerald else MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "${dev.manufacturerName} · ${dev.productName} · VID:PID ${dev.vidPidHex}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (dev.isKnownSdr) "SDR prêt" else "USB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (dev.isKnownSdr) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showSdrGuide = true },
                        modifier = Modifier.fillMaxWidth().testTag("open_sdr_guide_button")
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Guide d'équipement SDR USB OTG", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item {
            Button(onClick = onExportReport, modifier = Modifier.fillMaxWidth().testTag("export_report_button")) {
                Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.cd_export_icon), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.action_export_report), style = MaterialTheme.typography.labelLarge)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showSdrGuide) {
        AlertDialog(
            onDismissRequest = { showSdrGuide = false },
            title = { Text("Équipement SDR USB OTG", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "1. Récepteur SDR : RTL-SDR Blog V3/V4 (24–1700 MHz), Airspy, SDRplay ou HackRF.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "2. Adaptateur USB OTG : USB-A vers USB-C (ou Micro-USB) compatible transfert de données.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "3. Antenne : dipôle télescopique VHF/UHF (utilisez la boîte à outils RF pour ajuster la longueur λ/2 ou λ/4).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "4. Logiciel compagnon : cette application vérifie la présence matérielle du SDR ; pour l'affichage waterfall et l'écoute des bandes publiques non chiffrées (FM, météo, aviation AM, radioamateur), associez SDR++ ou SDR Touch.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Respectez toujours la réglementation radio locale : aucune interception de flux privés ou chiffrés.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalAmber
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSdrGuide = false }) { Text("Fermer") }
            }
        )
    }
}

@Composable
private fun AxisStat(label: String, valueUt: Float) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(String.format(Locale.US, "%+.1f", valueUt), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
    }
}
