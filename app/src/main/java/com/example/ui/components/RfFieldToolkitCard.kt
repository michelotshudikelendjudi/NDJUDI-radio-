package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import java.util.Locale
import kotlin.math.log10
import kotlin.math.sqrt

private data class FreqPreset(val label: String, val mhz: String, val defaultTxDbm: String)

private val RfPresets = listOf(
    FreqPreset("PMR446", "446.0", "27"),
    FreqPreset("Aviation", "121.5", "37"),
    FreqPreset("Marine", "156.8", "44"),
    FreqPreset("VHF Pro", "160.0", "37"),
    FreqPreset("UHF 433", "433.9", "14"),
    FreqPreset("GSM 900", "900.0", "33"),
    FreqPreset("Wi-Fi 2.4", "2437", "20")
)

@Composable
fun RfFieldToolkitCard(modifier: Modifier = Modifier) {
    var freqInput by remember { mutableStateOf("446.0") }
    var txPowerInput by remember { mutableStateOf("27") }
    var distanceKmInput by remember { mutableStateOf("10") }
    var antennaGainInput by remember { mutableStateOf("4") }
    var heightTxInput by remember { mutableStateOf("2") }
    var heightRxInput by remember { mutableStateOf("15") }

    val freqMhz = freqInput.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.1 }
    val txDbm = txPowerInput.replace(',', '.').toDoubleOrNull()
    val distKm = distanceKmInput.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.001 }
    val totalGainDbi = antennaGainInput.replace(',', '.').toDoubleOrNull() ?: 0.0
    val hTxM = heightTxInput.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0.0 }
    val hRxM = heightRxInput.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0.0 }

    // Longueur d'onde réelle : λ (m) = 299.792458 / f (MHz)
    val wavelengthM = freqMhz?.let { 299.792458 / it }
    val halfWaveCm = wavelengthM?.let { it * 50.0 }
    val quarterWaveCm = wavelengthM?.let { it * 25.0 }

    // Affaiblissement en espace libre FSPL (dB) = 20log10(d_km) + 20log10(f_MHz) + 32.44
    val fsplDb = if (freqMhz != null && distKm != null) {
        20.0 * log10(distKm) + 20.0 * log10(freqMhz) + 32.44
    } else null
    val rxEstDbm = if (txDbm != null && fsplDb != null) txDbm + totalGainDbi - fsplDb else null

    // Horizon radio (réfraction atmosphérique standard k = 4/3) : d = 4.12 * (sqrt(h1) + sqrt(h2))
    val radioHorizonKm = if (hTxM != null && hRxM != null) {
        4.12 * (sqrt(hTxM) + sqrt(hRxM))
    } else null

    val linkVerdict = when {
        rxEstDbm == null -> null
        rxEstDbm >= -85.0 -> "Liaison forte" to SignalEmerald
        rxEstDbm >= -105.0 -> "Réception exploitable" to SignalCyan
        rxEstDbm >= -118.0 -> "Signal limite / bruité" to SignalAmber
        else -> "Hors portée théorique" to SignalCrimson
    }

    val bandClass = freqMhz?.let { f ->
        when {
            f < 30.0 -> "HF / Ondes courtes"
            f in 108.0..137.0 -> "VHF Aviation (AM)"
            f in 156.0..162.5 -> "VHF Marine"
            f < 300.0 -> "VHF (Pro / Secours / Radio)"
            f in 446.0..446.2 -> "UHF PMR446 (libre)"
            f < 1000.0 -> "UHF (Pro / ISM / Cellulaire bas)"
            f in 2400.0..2500.0 -> "ISM 2,4 GHz (Wi-Fi / BLE)"
            f in 5150.0..7125.0 -> "SHF 5/6 GHz (Wi-Fi)"
            else -> "Bande micro-ondes / Cellulaire"
        }
    } ?: "Fréquence invalide"

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(title = "Boîte à outils RF (Antenne, FSPL & Horizon)")
            Text(
                text = "Calculs physiques réels pour dimensionner une antenne, estimer l'affaiblissement en espace libre et la portée à vue (k=4/3).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RfPresets.forEach { preset ->
                    val selected = freqInput == preset.mhz
                    FilterChip(
                        selected = selected,
                        onClick = {
                            freqInput = preset.mhz
                            txPowerInput = preset.defaultTxDbm
                        },
                        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalCyan.copy(alpha = 0.18f),
                            selectedLabelColor = SignalCyan
                        ),
                        modifier = Modifier.testTag("rf_preset_${preset.label.lowercase().replace(' ', '_')}")
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = freqInput,
                    onValueChange = { freqInput = it },
                    label = { Text("Fréq. (MHz)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("tool_freq_input")
                )
                OutlinedTextField(
                    value = txPowerInput,
                    onValueChange = { txPowerInput = it },
                    label = { Text("Tx (dBm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f).testTag("tool_tx_input")
                )
                OutlinedTextField(
                    value = distanceKmInput,
                    onValueChange = { distanceKmInput = it },
                    label = { Text("Dist. (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.85f).testTag("tool_dist_input")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = antennaGainInput,
                    onValueChange = { antennaGainInput = it },
                    label = { Text("Gain Tx+Rx (dBi)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("tool_gain_input")
                )
                OutlinedTextField(
                    value = heightTxInput,
                    onValueChange = { heightTxInput = it },
                    label = { Text("Haut. Tx (m)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.85f).testTag("tool_htx_input")
                )
                OutlinedTextField(
                    value = heightRxInput,
                    onValueChange = { heightRxInput = it },
                    label = { Text("Haut. Rx (m)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.85f).testTag("tool_hrx_input")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bande : $bandClass",
                    style = MaterialTheme.typography.labelMedium,
                    color = SignalCyan,
                    modifier = Modifier.weight(1f)
                )
                linkVerdict?.let { (label, color) ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = color.copy(alpha = 0.14f),
                        border = BorderStroke(0.5.dp, color.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = color,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ToolMetric("λ complète", wavelengthM?.let { String.format(Locale.US, "%.2f m", it) } ?: "—", SignalCyan)
                ToolMetric("Dipôle λ/2", halfWaveCm?.let { String.format(Locale.US, "%.1f cm", it) } ?: "—", SignalEmerald)
                ToolMetric("Quart λ/4", quarterWaveCm?.let { String.format(Locale.US, "%.1f cm", it) } ?: "—", SignalEmerald)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ToolMetric("Perte FSPL", fsplDb?.let { String.format(Locale.US, "%.1f dB", it) } ?: "—", SignalAmber)
                ToolMetric("Rx théorique", rxEstDbm?.let { String.format(Locale.US, "%.1f dBm", it) } ?: "—", linkVerdict?.second ?: SignalCyan)
                ToolMetric("Horizon RF", radioHorizonKm?.let { String.format(Locale.US, "%.1f km", it) } ?: "—", SignalCyan)
            }

            if (radioHorizonKm != null && distKm != null && distKm > radioHorizonKm) {
                Text(
                    text = "Remarque : ${String.format(Locale.US, "%.1f", distKm)} km dépasse l'horizon radio estimé (${String.format(Locale.US, "%.1f", radioHorizonKm)} km) sans relais ou relief surélevé.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalAmber
                )
            }
        }
    }
}

@Composable
private fun ToolMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
}
