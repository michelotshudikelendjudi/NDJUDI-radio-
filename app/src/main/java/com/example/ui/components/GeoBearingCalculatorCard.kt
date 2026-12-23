package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.GeoMath
import com.example.data.model.MonitoredZone
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import java.util.Locale

@Composable
fun GeoBearingCalculatorCard(
    currentZone: MonitoredZone,
    onPlotTargetOnRadar: (label: String, bearingDeg: Double, distanceKm: Double, coordText: String) -> Unit,
    onSaveNote: (title: String, body: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(0) } // 0 = Point A -> Point B, 1 = Projeter depuis zone

    var targetLatInput by remember { mutableStateOf("") }
    var targetLonInput by remember { mutableStateOf("") }
    var bearingInput by remember { mutableStateOf("45") }
    var distanceInput by remember { mutableStateOf("50") }

    val targetLat = targetLatInput.replace(',', '.').toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
    val targetLon = targetLonInput.replace(',', '.').toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
    val bearingVal = bearingInput.replace(',', '.').toDoubleOrNull()?.let { ((it % 360.0) + 360.0) % 360.0 }
    val distVal = distanceInput.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.1..5000.0 }

    val pointToPointResult = if (targetLat != null && targetLon != null) {
        val d = GeoMath.distanceKm(currentZone.latitude, currentZone.longitude, targetLat, targetLon)
        val b = GeoMath.bearingDeg(currentZone.latitude, currentZone.longitude, targetLat, targetLon)
        d to b
    } else null

    val projectedPoint = if (bearingVal != null && distVal != null) {
        GeoMath.destinationPoint(currentZone.latitude, currentZone.longitude, bearingVal, distVal)
    } else null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("toggle_geo_calculator"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null, tint = SignalAmber, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OUTIL DE RELÈVEMENT & PROJECTION",
                        style = MaterialTheme.typography.titleSmall,
                        color = SignalAmber
                    )
                    Text(
                        text = "Calcul d'azimut/distance depuis ${currentZone.name} (${String.format(Locale.US, "%.2f, %.2f", currentZone.latitude, currentZone.longitude)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Réduire" else "Ouvrir",
                    tint = SignalAmber
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val modes = listOf("Point B → Azimut", "Projeter point")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = mode == idx,
                                onClick = { mode = idx },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                                modifier = Modifier.testTag("geo_mode_$idx")
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }

                    if (mode == 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = targetLatInput,
                                onValueChange = { targetLatInput = it },
                                label = { Text("Latitude B") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("geo_lat_b_input")
                            )
                            OutlinedTextField(
                                value = targetLonInput,
                                onValueChange = { targetLonInput = it },
                                label = { Text("Longitude B") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("geo_lon_b_input")
                            )
                        }
                        if (pointToPointResult != null && targetLat != null && targetLon != null) {
                            val (distKm, brng) = pointToPointResult
                            val coordStr = String.format(Locale.US, "%.4f, %.4f", targetLat, targetLon)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("DISTANCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(String.format(Locale.US, "%.1f km", distKm), style = MaterialTheme.typography.titleMedium, color = SignalCyan)
                                }
                                Column {
                                    Text("AZIMUT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(GeoMath.formatCardinal(brng), style = MaterialTheme.typography.titleMedium, color = SignalAmber)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onPlotTargetOnRadar("Repère B", brng, distKm, coordStr)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalAmber, contentColor = Color(0xFF1F1600)),
                                    modifier = Modifier.weight(1f).testTag("plot_point_b_button")
                                ) {
                                    Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Sur le radar", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSaveNote(
                                            "Relèvement depuis ${currentZone.name}",
                                            "Repère B ($coordStr) : distance ${String.format(Locale.US, "%.1f", distKm)} km, azimut ${GeoMath.formatCardinal(brng)} depuis ${currentZone.name}."
                                        )
                                    },
                                    modifier = Modifier.weight(1f).testTag("save_point_b_note_button")
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Journaliser", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = bearingInput,
                                onValueChange = { bearingInput = it },
                                label = { Text("Azimut (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("geo_bearing_input")
                            )
                            OutlinedTextField(
                                value = distanceInput,
                                onValueChange = { distanceInput = it },
                                label = { Text("Distance (km)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("geo_distance_input")
                            )
                        }
                        if (projectedPoint != null && bearingVal != null && distVal != null) {
                            val (pLat, pLon) = projectedPoint
                            val coordStr = String.format(Locale.US, "%.4f, %.4f", pLat, pLon)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Text(
                                text = "Point projeté : $coordStr (${GeoMath.formatCardinal(bearingVal)} · ${String.format(Locale.US, "%.1f", distVal)} km)",
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalEmerald
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onPlotTargetOnRadar("Projection", bearingVal, distVal, coordStr)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalAmber, contentColor = Color(0xFF1F1600)),
                                    modifier = Modifier.weight(1f).testTag("plot_projection_button")
                                ) {
                                    Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Sur le radar", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSaveNote(
                                            "Projection depuis ${currentZone.name}",
                                            "Point projeté : $coordStr à ${String.format(Locale.US, "%.1f", distVal)} km, azimut ${GeoMath.formatCardinal(bearingVal)} depuis ${currentZone.name}."
                                        )
                                    },
                                    modifier = Modifier.weight(1f).testTag("save_projection_note_button")
                                ) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Journaliser", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
