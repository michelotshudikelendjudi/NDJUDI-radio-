package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RfEmitter
import com.example.ui.components.emitterBandColor
import com.example.ui.components.formatTimeShort
import com.example.ui.theme.SentinelOutline
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import java.util.Locale

@Composable
fun SignalTrackerScreen(
    emitter: RfEmitter,
    onManualSweep: () -> Unit,
    onHapticPulse: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val rssiHistory = remember(emitter.id) { mutableStateListOf<Int>() }
    var hapticEnabled by remember { mutableStateOf(false) }

    LaunchedEffect(emitter.rssiDbm, emitter.lastSeenMs) {
        val last = rssiHistory.lastOrNull()
        rssiHistory.add(emitter.rssiDbm)
        if (rssiHistory.size > 32) {
            rssiHistory.removeAt(0)
        }
        if (hapticEnabled && last != null && emitter.rssiDbm > last + 1) {
            onHapticPulse()
        }
    }

    val bandColor = emitterBandColor(emitter.kind)
    val animatedStrength by animateFloatAsState(
        targetValue = emitter.normalizedStrength,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "tracker_strength"
    )

    val previousSample = if (rssiHistory.size >= 2) rssiHistory[rssiHistory.size - 2] else emitter.rssiDbm
    val deltaDbm = emitter.rssiDbm - previousSample
    val peakDbm = rssiHistory.maxOrNull() ?: emitter.rssiDbm
    val minDbm = rssiHistory.minOrNull() ?: emitter.rssiDbm

    val trendLabel = when {
        deltaDbm >= 2 -> "APPROCHE (+$deltaDbm dB)"
        deltaDbm <= -2 -> "ÉLOIGNEMENT ($deltaDbm dB)"
        else -> "STABLE (${if (deltaDbm >= 0) "+$deltaDbm" else "$deltaDbm"} dB)"
    }
    val trendColor = when {
        deltaDbm >= 2 -> SignalEmerald
        deltaDbm <= -2 -> SignalAmber
        else -> SignalCyan
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("tracker_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Retour au spectre",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Traqueur de signal",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${emitter.kind.shortLabel} · ${emitter.address}",
                        style = MaterialTheme.typography.bodySmall,
                        color = bandColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onManualSweep,
                    modifier = Modifier.testTag("tracker_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Rafraîchir la mesure",
                        tint = SignalCyan
                    )
                }
            }
        }

        // Cible suivie
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, bandColor.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = emitter.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Jauge radiale haute précision
                    Box(
                        modifier = Modifier.size(210.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                            val strokeW = 20f
                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                            val topLeft = Offset(strokeW / 2f, strokeW / 2f)
                            drawArc(
                                color = SentinelOutline,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            val gaugeColor = when {
                                animatedStrength >= 0.72f -> SignalEmerald
                                animatedStrength >= 0.45f -> SignalCyan
                                else -> SignalAmber
                            }
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(SignalAmber, SignalCyan, SignalEmerald, gaugeColor)
                                ),
                                startAngle = 135f,
                                sweepAngle = 270f * animatedStrength.coerceIn(0.03f, 1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${emitter.rssiDbm}",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "dBm",
                                style = MaterialTheme.typography.labelLarge,
                                color = bandColor
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        deltaDbm >= 2 -> Icons.Rounded.TrendingUp
                                        deltaDbm <= -2 -> Icons.Rounded.TrendingDown
                                        else -> Icons.Rounded.TrendingFlat
                                    },
                                    contentDescription = trendLabel,
                                    tint = trendColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = trendLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = trendColor
                                )
                            }
                        }
                    }

                    // Indicateurs min / max / portée estimée
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TrackerStat("MIN", "$minDbm dBm", SignalAmber)
                        TrackerStat("PIC", "$peakDbm dBm", SignalEmerald)
                        TrackerStat(
                            "EST. FSPL",
                            emitter.estimatedDistanceMeters?.let { String.format(Locale.US, "~%.1f m", it) } ?: "—",
                            SignalCyan
                        )
                    }
                }
            }
        }

        // Courbe RSSI temps réel
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ÉVOLUTION RSSI EN DIRECT",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${rssiHistory.size} mesures · ${formatTimeShort(emitter.lastSeenMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalCyan
                        )
                    }

                    Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
                        val w = size.width
                        val h = size.height
                        for (i in 0..4) {
                            val y = (h / 4f) * i
                            drawLine(SentinelOutline.copy(alpha = 0.65f), Offset(0f, y), Offset(w, y), 1f)
                        }
                        if (rssiHistory.size < 2) return@Canvas
                        val stepX = w / (rssiHistory.size - 1).coerceAtLeast(1)
                        val pts = rssiHistory.mapIndexed { idx, dbm ->
                            val norm = ((dbm + 115f) / 85f).coerceIn(0f, 1f)
                            Offset(idx * stepX, h - norm * h)
                        }
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                        }
                        val fill = Path().apply {
                            addPath(path)
                            lineTo(pts.last().x, h)
                            lineTo(pts.first().x, h)
                            close()
                        }
                        drawPath(fill, Brush.verticalGradient(listOf(bandColor.copy(alpha = 0.30f), Color.Transparent)))
                        drawPath(path, bandColor, style = Stroke(3.2f, cap = StrokeCap.Round))
                        drawCircle(bandColor, 6f, pts.last())
                    }

                    Text(
                        text = "Déplacez-vous lentement en observant la courbe : une hausse vers 0 dBm indique un rapprochement vers l'émetteur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Retour haptique d'approche
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Vibration, contentDescription = null, tint = SignalEmerald)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Impulsion tactile d'approche", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Vibre brièvement lorsque le signal gagne ≥ 2 dB",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = hapticEnabled,
                        onCheckedChange = { hapticEnabled = it },
                        modifier = Modifier.testTag("tracker_haptic_switch")
                    )
                }
            }
        }

        item {
            Button(
                onClick = onManualSweep,
                colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = Color(0xFF001C22)),
                modifier = Modifier.fillMaxWidth().testTag("tracker_force_sweep_button")
            ) {
                Icon(Icons.Rounded.NearMe, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("Forcer une mesure immédiate", style = MaterialTheme.typography.labelLarge)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun TrackerStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
}
