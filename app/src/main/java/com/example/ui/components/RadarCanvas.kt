package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AlertSeverity
import com.example.data.model.ChannelOccupancy
import com.example.data.model.RadioStation
import com.example.data.model.RfEmitter
import com.example.data.model.RfTimePoint
import com.example.data.model.ZoneEventItem
import com.example.data.model.ZoneEventKind
import com.example.ui.theme.BandBle
import com.example.ui.theme.BandCell
import com.example.ui.theme.BandEmf
import com.example.ui.theme.BandWifi24
import com.example.ui.theme.SentinelOutline
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RfRadarCanvas(
    emitters: List<RfEmitter>,
    isActive: Boolean,
    onEmitterTap: ((RfEmitter) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "threat_pulse"
    )

    val cd = stringResource(R.string.cd_radar_canvas)
    val ringColor = SentinelOutline
    val cyan = SignalCyan
    val crimson = SignalCrimson

    val density = LocalDensity.current
    val labelTextPx = with(density) { 10.sp.toPx() }
    val shadowRadiusPx = with(density) { 2.dp.toPx() }
    val hitRadiusPx = with(density) { 30.dp.toPx() }

    val labelPaint = androidx.compose.runtime.remember(labelTextPx, shadowRadiusPx) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = labelTextPx
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            setShadowLayer(shadowRadiusPx, 0f, 0f, android.graphics.Color.BLACK)
        }
    }
    val visibleEmitters = androidx.compose.runtime.remember(emitters) {
        emitters.sortedByDescending { it.rssiDbm }.take(40)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(4.dp)
                .semantics { contentDescription = cd }
                .pointerInput(visibleEmitters, onEmitterTap, hitRadiusPx) {
                    if (onEmitterTap == null) return@pointerInput
                    detectTapGestures { tapOffset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val maxR = (minOf(size.width, size.height) / 2f) - 10f
                        var nearest: RfEmitter? = null
                        var bestDist = hitRadiusPx
                        for (em in visibleEmitters) {
                            val ratio = (1f - em.normalizedStrength).coerceIn(0.14f, 0.94f)
                            val r = maxR * ratio
                            val rad = (em.radarAngleDegrees * PI / 180.0)
                            val px = cx + (cos(rad) * r).toFloat()
                            val py = cy + (sin(rad) * r).toFloat()
                            val d = kotlin.math.hypot(tapOffset.x - px, tapOffset.y - py)
                            if (d < bestDist) {
                                bestDist = d
                                nearest = em
                            }
                        }
                        if (nearest != null) onEmitterTap(nearest)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = (minOf(size.width, size.height) / 2f) - 10f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF0C2029), Color(0xFF081219), Color(0xFF060B10)),
                        center = center,
                        radius = maxRadius
                    ),
                    radius = maxRadius,
                    center = center
                )

                val fractions = listOf(0.25f, 0.50f, 0.75f, 1.0f)
                fractions.forEachIndexed { idx, frac ->
                    drawCircle(
                        color = if (idx == 3) cyan.copy(alpha = 0.42f) else ringColor.copy(alpha = 0.9f),
                        radius = maxRadius * frac,
                        center = center,
                        style = Stroke(width = if (idx == 3) 2.2f else 1.4f)
                    )
                }

                drawLine(ringColor.copy(alpha = 0.75f), Offset(center.x - maxRadius, center.y), Offset(center.x + maxRadius, center.y), 1.2f)
                drawLine(ringColor.copy(alpha = 0.75f), Offset(center.x, center.y - maxRadius), Offset(center.x, center.y + maxRadius), 1.2f)

                for (deg in 0 until 360 step 15) {
                    val rad = (deg * PI / 180.0)
                    val inner = if (deg % 45 == 0) maxRadius - 12f else maxRadius - 6f
                    drawLine(
                        color = if (deg % 90 == 0) cyan.copy(alpha = 0.65f) else ringColor,
                        start = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat()),
                        end = Offset(center.x + (cos(rad) * maxRadius).toFloat(), center.y + (sin(rad) * maxRadius).toFloat()),
                        strokeWidth = if (deg % 90 == 0) 2f else 1.2f
                    )
                }

                if (isActive) {
                    rotate(degrees = sweepAngle, pivot = center) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.80f to Color.Transparent,
                                0.96f to cyan.copy(alpha = 0.22f),
                                1.0f to cyan.copy(alpha = 0.42f),
                                center = center
                            ),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = true,
                            topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                            size = Size(maxRadius * 2f, maxRadius * 2f)
                        )
                        drawLine(cyan.copy(alpha = 0.95f), center, Offset(center.x + maxRadius, center.y), 2.6f, StrokeCap.Round)
                    }
                }

                visibleEmitters.forEachIndexed { idx, em ->
                    val distanceRatio = (1f - em.normalizedStrength).coerceIn(0.14f, 0.94f)
                    val r = maxRadius * distanceRatio
                    val rad = (em.radarAngleDegrees * PI / 180.0)
                    val pos = Offset(center.x + (cos(rad) * r).toFloat(), center.y + (sin(rad) * r).toFloat())
                    val isThreat = em.threatFlags.isNotEmpty() && !em.isTrusted
                    val dotColor = if (isThreat) crimson else emitterBandColor(em.kind)

                    if (isThreat) {
                        drawCircle(crimson.copy(alpha = 0.35f), 12f * pulse, pos, style = Stroke(2f))
                    } else if (em.isConnected) {
                        drawCircle(SignalEmerald.copy(alpha = 0.55f), 13f, pos, style = Stroke(2f))
                    }
                    drawCircle(dotColor.copy(alpha = 0.28f), 11f, pos)
                    drawCircle(dotColor, 5.8f, pos)

                    // Afficher directement la fréquence sur les cibles principales ou signalées
                    if (isThreat || em.isConnected || idx < 8) {
                        labelPaint.color = dotColor.toArgb()
                        val freqText = "${em.frequencyMhz} MHz"
                        val textW = labelPaint.measureText(freqText)
                        val pad = labelTextPx * 0.8f
                        val rawX = if (pos.x > center.x + maxRadius * 0.35f) pos.x - textW - pad else pos.x + pad
                        val textX = rawX.coerceIn(pad, (size.width - textW - pad).coerceAtLeast(pad))
                        val textY = (pos.y - pad * 0.5f).coerceIn(labelTextPx + 6f, size.height - 10f)
                        drawContext.canvas.nativeCanvas.drawText(freqText, textX, textY, labelPaint)
                    }
                }

                drawCircle(cyan.copy(alpha = 0.3f), 12f, center)
                drawCircle(SignalAmber, 4.5f, center)
            }

            Text(
                text = "N · -40 / -110 dBm",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp)
            )
            if (emitters.isEmpty()) {
                Text(
                    text = if (isActive) "AUCUNE CIBLE LOCALE" else "EN PAUSE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadarLegendDot("Wi-Fi", BandWifi24)
            RadarLegendDot("BLE", BandBle)
            RadarLegendDot("Cellulaire", BandCell)
            RadarLegendDot("Signalé", SignalCrimson)
        }
    }
}

@Composable
fun LongRangeRadarCanvas(
    stations: List<RadioStation>,
    events: List<ZoneEventItem>,
    radiusKm: Int,
    isScanning: Boolean,
    highlightedBearingDeg: Double? = null,
    highlightedDistanceKm: Double? = null,
    highlightedLabel: String? = null,
    onStationTap: ((RadioStation) -> Unit)? = null,
    onEventTap: ((ZoneEventItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "lr_radar")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lr_sweep"
    )
    val cd = stringResource(R.string.cd_longrange_radar)
    val cyan = SignalCyan
    val emerald = SignalEmerald
    val ringColor = SentinelOutline
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 30.dp.toPx() }
    val ringLabelPx = with(density) { 10.sp.toPx() }
    val ringLabelPaint = androidx.compose.runtime.remember(ringLabelPx) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = ringLabelPx
            textAlign = android.graphics.Paint.Align.CENTER
            color = android.graphics.Color.argb(180, 165, 190, 205)
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.NORMAL)
        }
    }
    val geoStations = androidx.compose.runtime.remember(stations) {
        stations.filter { it.distanceKm != null && it.bearingDeg != null }.take(30)
    }
    val geoEvents = androidx.compose.runtime.remember(events) {
        events.filter { it.kind == ZoneEventKind.SEISMIC && it.distanceKm != null && it.bearingDeg != null }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(4.dp)
                .semantics { contentDescription = cd }
                .pointerInput(geoStations, geoEvents, radiusKm, onStationTap, onEventTap, hitRadiusPx) {
                    if (onStationTap == null && onEventTap == null) return@pointerInput
                    detectTapGestures { tapOffset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val maxR = (minOf(size.width, size.height) / 2f) - 10f
                        val denom = radiusKm.coerceAtLeast(1)

                        var bestDist = hitRadiusPx
                        var hitStation: RadioStation? = null
                        var hitEvent: ZoneEventItem? = null

                        for (ev in geoEvents) {
                            val frac = ((ev.distanceKm ?: 0.0) / denom).toFloat().coerceIn(0.12f, 0.96f)
                            val rad = ((ev.bearingDeg ?: 0.0) - 90.0) * PI / 180.0
                            val px = cx + (cos(rad) * maxR * frac).toFloat()
                            val py = cy + (sin(rad) * maxR * frac).toFloat()
                            val d = kotlin.math.hypot(tapOffset.x - px, tapOffset.y - py)
                            if (d < bestDist) {
                                bestDist = d
                                hitEvent = ev
                                hitStation = null
                            }
                        }

                        for (st in geoStations) {
                            val frac = ((st.distanceKm ?: 0.0) / denom).toFloat().coerceIn(0.10f, 0.96f)
                            val rad = ((st.bearingDeg ?: 0.0) - 90.0) * PI / 180.0
                            val px = cx + (cos(rad) * maxR * frac).toFloat()
                            val py = cy + (sin(rad) * maxR * frac).toFloat()
                            val d = kotlin.math.hypot(tapOffset.x - px, tapOffset.y - py)
                            if (d < bestDist) {
                                bestDist = d
                                hitStation = st
                                hitEvent = null
                            }
                        }

                        if (hitEvent != null) onEventTap?.invoke(hitEvent)
                        else if (hitStation != null) onStationTap?.invoke(hitStation)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = (minOf(size.width, size.height) / 2f) - 10f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF0A2229), Color(0xFF07131A), Color(0xFF050A0E)),
                        center = center,
                        radius = maxRadius
                    ),
                    radius = maxRadius,
                    center = center
                )

                listOf(0.25f, 0.50f, 0.75f, 1.0f).forEachIndexed { idx, frac ->
                    drawCircle(
                        color = if (idx == 3) emerald.copy(alpha = 0.45f) else ringColor.copy(alpha = 0.9f),
                        radius = maxRadius * frac,
                        center = center,
                        style = Stroke(width = if (idx == 3) 2.2f else 1.4f)
                    )
                }

                drawLine(ringColor.copy(alpha = 0.7f), Offset(center.x - maxRadius, center.y), Offset(center.x + maxRadius, center.y), 1.2f)
                drawLine(ringColor.copy(alpha = 0.7f), Offset(center.x, center.y - maxRadius), Offset(center.x, center.y + maxRadius), 1.2f)

                // Lignes diagonales (NE / SE / SO / NO)
                val diag = maxRadius * 0.7071f
                drawLine(ringColor.copy(alpha = 0.35f), Offset(center.x - diag, center.y - diag), Offset(center.x + diag, center.y + diag), 1f)
                drawLine(ringColor.copy(alpha = 0.35f), Offset(center.x + diag, center.y - diag), Offset(center.x - diag, center.y + diag), 1f)

                rotate(degrees = sweepAngle, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.82f to Color.Transparent,
                            0.97f to emerald.copy(alpha = if (isScanning) 0.32f else 0.16f),
                            1.0f to emerald.copy(alpha = if (isScanning) 0.55f else 0.34f),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = true,
                        topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                        size = Size(maxRadius * 2f, maxRadius * 2f)
                    )
                    drawLine(emerald.copy(alpha = 0.85f), center, Offset(center.x + maxRadius, center.y), 2.4f, StrokeCap.Round)
                }

                // Vecteur d'azimut / distance vers la cible sélectionnée
                if (highlightedBearingDeg != null && highlightedDistanceKm != null) {
                    val hFrac = (highlightedDistanceKm / radiusKm.coerceAtLeast(1)).toFloat().coerceIn(0.08f, 0.96f)
                    val hRad = (highlightedBearingDeg - 90.0) * PI / 180.0
                    val targetPos = Offset(
                        center.x + (cos(hRad) * maxRadius * hFrac).toFloat(),
                        center.y + (sin(hRad) * maxRadius * hFrac).toFloat()
                    )
                    drawLine(
                        color = SignalAmber.copy(alpha = 0.92f),
                        start = center,
                        end = targetPos,
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = SignalAmber.copy(alpha = 0.35f),
                        radius = 18f,
                        center = targetPos,
                        style = Stroke(width = 2.4f)
                    )
                    drawCircle(color = SignalAmber, radius = 6.5f, center = targetPos)
                }

                // Stations radio géolocalisées
                geoStations.forEach { st ->
                    val frac = ((st.distanceKm ?: 0.0) / radiusKm.coerceAtLeast(1)).toFloat().coerceIn(0.10f, 0.96f)
                    val angleRad = ((st.bearingDeg ?: 0.0) - 90.0) * PI / 180.0
                    val r = maxRadius * frac
                    val pos = Offset(center.x + (cos(angleRad) * r).toFloat(), center.y + (sin(angleRad) * r).toFloat())
                    drawCircle(cyan.copy(alpha = 0.28f), 10f, pos)
                    drawCircle(cyan, 4.8f, pos)
                }

                // Événements sismiques / météo géolocalisés
                geoEvents.forEach { ev ->
                    val frac = ((ev.distanceKm ?: 0.0) / radiusKm.coerceAtLeast(1)).toFloat().coerceIn(0.12f, 0.96f)
                    val angleRad = ((ev.bearingDeg ?: 0.0) - 90.0) * PI / 180.0
                    val r = maxRadius * frac
                    val pos = Offset(center.x + (cos(angleRad) * r).toFloat(), center.y + (sin(angleRad) * r).toFloat())
                    val color = if (ev.severity == AlertSeverity.CRITICAL) SignalCrimson else SignalAmber
                    drawCircle(color.copy(alpha = 0.45f), 12f, pos, style = Stroke(2f))
                    drawCircle(color, 5.2f, pos)
                }

                // Étiquette de distance sur l'anneau médian (50%)
                drawContext.canvas.nativeCanvas.drawText(
                    "${radiusKm / 2} km",
                    center.x,
                    center.y - maxRadius * 0.5f - 6f,
                    ringLabelPaint
                )

                drawCircle(emerald.copy(alpha = 0.35f), 11f, center)
                drawCircle(SignalAmber, 4.5f, center)
            }

            if (highlightedLabel != null) {
                Text(
                    text = highlightedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalAmber,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 38.dp)
                )
            }

            Text(
                text = "N · ${radiusKm} km",
                style = MaterialTheme.typography.labelSmall,
                color = emerald,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp)
            )
            Text(
                text = "S",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
            )
            Text(
                text = "O",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 18.dp)
            )
            Text(
                text = "E",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RadarLegendDot("Radio en direct", cyan)
            RadarLegendDot("Séisme (USGS)", SignalAmber)
            RadarLegendDot("Critique", SignalCrimson)
        }
    }
}

@Composable
private fun RadarLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun LiveWaveformCanvas(
    history: List<RfTimePoint>,
    emfThresholdUt: Float,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.cd_waveform_canvas)
    val gridColor = SentinelOutline
    val cyan = SignalCyan
    val amber = BandEmf

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .semantics { contentDescription = cd }
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..4) {
                val y = (h / 4f) * i
                drawLine(gridColor.copy(alpha = 0.65f), Offset(0f, y), Offset(w, y), 1f)
            }

            val maxEmfScale = maxOf(120f, emfThresholdUt * 1.35f)
            val threshY = h - ((emfThresholdUt / maxEmfScale).coerceIn(0f, 1f) * h)
            drawLine(SignalAmber.copy(alpha = 0.45f), Offset(0f, threshY), Offset(w, threshY), 1.6f)

            if (history.size < 2) return@Canvas
            val stepX = w / (history.size - 1).coerceAtLeast(1)

            val rfPoints = history.mapIndexedNotNull { idx, pt ->
                val dbm = pt.peakWifiDbm ?: pt.peakCellDbm ?: return@mapIndexedNotNull null
                val norm = ((dbm + 115f) / 90f).coerceIn(0f, 1f)
                Offset(idx * stepX, h - norm * h)
            }
            if (rfPoints.size >= 2) {
                val rfPath = Path().apply {
                    moveTo(rfPoints.first().x, rfPoints.first().y)
                    for (i in 1 until rfPoints.size) lineTo(rfPoints[i].x, rfPoints[i].y)
                }
                val rfFill = Path().apply {
                    addPath(rfPath)
                    lineTo(rfPoints.last().x, h)
                    lineTo(rfPoints.first().x, h)
                    close()
                }
                drawPath(rfFill, Brush.verticalGradient(listOf(cyan.copy(alpha = 0.28f), Color.Transparent)))
                drawPath(rfPath, cyan, style = Stroke(3f, cap = StrokeCap.Round))
            }

            val emfPath = Path().apply {
                history.forEachIndexed { idx, pt ->
                    val norm = (pt.emfMicroTesla / maxEmfScale).coerceIn(0f, 1f)
                    val x = idx * stepX
                    val y = h - norm * h
                    if (idx == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(emfPath, amber, style = Stroke(2.4f, cap = StrokeCap.Round))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            RadarLegendDot("Pic RF (dBm)", cyan)
            RadarLegendDot("Flux EMF (µT)", amber)
            Text(
                text = "Seuil ${emfThresholdUt.toInt()} µT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ChannelOccupancyCanvas(
    occupancy: List<ChannelOccupancy>,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.cd_channel_chart)
    val visibleOccupancy = occupancy.take(10)
    if (visibleOccupancy.isEmpty()) return
    val maxCount = (visibleOccupancy.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .semantics { contentDescription = cd }
        ) {
            val count = visibleOccupancy.size
            val gap = 10f
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceIn(10f, 48f)
            val totalWidth = count * barWidth + (count - 1) * gap
            val startX = (size.width - totalWidth) / 2f

            visibleOccupancy.forEachIndexed { idx, ch ->
                val frac = (ch.count.toFloat() / maxCount).coerceIn(0.12f, 1f)
                val barHeight = size.height * 0.85f * frac
                val x = startX + idx * (barWidth + gap)
                val y = size.height - barHeight
                val barColor = when {
                    ch.count >= 4 -> SignalAmber
                    ch.bandLabel == "5 GHz" -> Color(0xFF33B5FF)
                    else -> SignalCyan
                }
                drawRoundRect(
                    color = barColor.copy(alpha = 0.88f),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            visibleOccupancy.forEach { ch ->
                Text(
                    text = "C${ch.channel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
