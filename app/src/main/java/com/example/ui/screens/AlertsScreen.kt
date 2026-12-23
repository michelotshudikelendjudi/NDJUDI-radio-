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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AlertLogEntity
import com.example.data.local.FieldNoteEntity
import com.example.data.local.WatchlistEntity
import com.example.data.model.AlertSeverity
import com.example.ui.components.EmptySensorCard
import com.example.ui.components.formatTimeShort
import com.example.ui.components.severityColor
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.viewmodel.SentinelUiState
import java.util.Locale

private enum class AlertFilterOption(val label: String) {
    OPEN("Ouvertes"),
    ALL("Toutes"),
    CRITICAL("Critiques"),
    WARNING("Avert."),
    INFO("Info")
}

private fun severityLabelFr(sev: String): String = when (sev) {
    AlertSeverity.CRITICAL.name -> "CRITIQUE"
    AlertSeverity.WARNING.name -> "AVERT."
    else -> "INFO"
}

@Composable
fun AlertsScreen(
    state: SentinelUiState,
    onToggleAlertResolved: (AlertLogEntity) -> Unit,
    onDeleteAlert: (Long) -> Unit,
    onClearResolved: () -> Unit,
    onShareAlert: (AlertLogEntity) -> Unit,
    onShareNote: (FieldNoteEntity) -> Unit,
    onExportReport: () -> Unit,
    onAddFieldNote: (String, String) -> Unit,
    onDeleteFieldNote: (Long) -> Unit,
    onRemoveWatchlist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    var alertFilter by remember { mutableStateOf(AlertFilterOption.OPEN) }
    var showNoteDialog by remember { mutableStateOf(false) }

    val filteredAlerts = remember(state.alerts, alertFilter) {
        when (alertFilter) {
            AlertFilterOption.OPEN -> state.alerts.filter { !it.isResolved }
            AlertFilterOption.ALL -> state.alerts
            AlertFilterOption.CRITICAL -> state.alerts.filter { it.severity == AlertSeverity.CRITICAL.name }
            AlertFilterOption.WARNING -> state.alerts.filter { it.severity == AlertSeverity.WARNING.name }
            AlertFilterOption.INFO -> state.alerts.filter { it.severity == AlertSeverity.INFO.name }
        }
    }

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
                        text = "Alertes & Journal",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.unresolvedAlertCount} ouverte(s) · ${state.fieldNotes.size} note(s) · ${state.watchlist.size} confiance",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onExportReport,
                        modifier = Modifier.testTag("alerts_export_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.action_export_report),
                            tint = SignalCyan
                        )
                    }
                    Button(
                        onClick = { showNoteDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("add_field_note_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Note", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item {
            val sections = listOf("Alertes", "Notes", "Confiance")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                sections.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedSection == index,
                        onClick = { selectedSection = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = sections.size),
                        modifier = Modifier.testTag("alerts_section_${label.lowercase()}")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AlertFilterOption.entries.forEach { opt ->
                            FilterChip(
                                selected = alertFilter == opt,
                                onClick = { alertFilter = opt },
                                label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("alert_filter_${opt.name.lowercase()}")
                            )
                        }
                        if (state.alerts.any { it.isResolved }) {
                            TextButton(
                                onClick = onClearResolved,
                                modifier = Modifier.testTag("clear_resolved_button")
                            ) {
                                Text(stringResource(R.string.action_clear_resolved), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                if (filteredAlerts.isEmpty()) {
                    item {
                        EmptySensorCard(
                            icon = Icons.Rounded.NotificationsOff,
                            title = stringResource(R.string.empty_alerts_title),
                            body = stringResource(R.string.empty_alerts_body)
                        )
                    }
                } else {
                    items(filteredAlerts, key = { it.id }) { alert ->
                        AlertLogCard(
                            alert = alert,
                            onToggleResolved = { onToggleAlertResolved(alert) },
                            onShare = { onShareAlert(alert) },
                            onDelete = { onDeleteAlert(alert.id) }
                        )
                    }
                }
            }

            1 -> {
                if (state.fieldNotes.isEmpty()) {
                    item {
                        EmptySensorCard(
                            icon = Icons.Rounded.EditNote,
                            title = stringResource(R.string.empty_notes_title),
                            body = stringResource(R.string.empty_notes_body)
                        )
                    }
                } else {
                    items(state.fieldNotes, key = { it.id }) { note ->
                        FieldNoteCard(
                            note = note,
                            onShare = { onShareNote(note) },
                            onDelete = { onDeleteFieldNote(note.id) }
                        )
                    }
                }
            }

            2 -> {
                if (state.watchlist.isEmpty()) {
                    item {
                        EmptySensorCard(
                            icon = Icons.Rounded.VerifiedUser,
                            title = stringResource(R.string.empty_watchlist_title),
                            body = stringResource(R.string.empty_watchlist_body)
                        )
                    }
                } else {
                    items(state.watchlist, key = { it.address }) { entry ->
                        WatchlistCard(entry = entry, onRemove = { onRemoveWatchlist(entry.address) })
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showNoteDialog) {
        AddFieldNoteDialog(
            zoneName = state.monitoredZone.name,
            emfUt = state.emfReading.magnitudeMicroTesla,
            emitterCount = state.emitters.size,
            transport = state.networkTelemetry.transportLabel,
            onDismiss = { showNoteDialog = false },
            onSave = { title, body ->
                onAddFieldNote(title, body)
                showNoteDialog = false
            }
        )
    }
}

@Composable
private fun AlertLogCard(
    alert: AlertLogEntity,
    onToggleResolved: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = severityColor(alert.severity)
    val dimAlpha = if (alert.isResolved) 0.55f else 1f
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = if (alert.isResolved) 0.18f else 0.48f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (alert.severity == AlertSeverity.CRITICAL.name) Icons.Rounded.Security else Icons.Rounded.Warning,
                        contentDescription = severityLabelFr(alert.severity),
                        tint = accent.copy(alpha = dimAlpha),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(severityLabelFr(alert.severity), style = MaterialTheme.typography.labelSmall, color = accent.copy(alpha = dimAlpha))
                        Text(formatTimeShort(alert.timestampMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (alert.signalMetric.isNotBlank()) {
                            Text(alert.signalMetric, style = MaterialTheme.typography.labelSmall, color = SignalCyan.copy(alpha = dimAlpha))
                        }
                    }
                    Text(
                        text = alert.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = dimAlpha),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(alert.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dimAlpha))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onToggleResolved, modifier = Modifier.testTag("resolve_alert_${alert.id}")) {
                    Icon(
                        imageVector = if (alert.isResolved) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = stringResource(R.string.cd_resolve_alert),
                        tint = if (alert.isResolved) SignalEmerald else SignalCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (alert.isResolved) "Résolue" else stringResource(R.string.action_resolve), style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = onShare, modifier = Modifier.testTag("share_alert_${alert.id}")) {
                    Icon(Icons.Rounded.Share, contentDescription = "Partager l'alerte", tint = SignalCyan, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_alert_${alert.id}")) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun FieldNoteCard(note: FieldNoteEntity, onShare: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${formatTimeShort(note.timestampMs)} · ${String.format(Locale.US, "%.1f µT", note.emfSnapshotUt)} · ${note.emitterCountSnapshot} émetteurs · ${note.transportSnapshot}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShare, modifier = Modifier.testTag("share_note_${note.id}")) {
                        Icon(Icons.Rounded.Share, contentDescription = "Partager la note", tint = SignalCyan, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_note_${note.id}")) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Text(note.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WatchlistCard(entry: WatchlistEntity, onRemove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = "Émetteur de confiance", tint = SignalEmerald, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${entry.kindLabel} · ${entry.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onRemove, modifier = Modifier.testTag("remove_watchlist_${entry.address.take(6).lowercase()}")) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun AddFieldNoteDialog(
    zoneName: String,
    emfUt: Float,
    emitterCount: Int,
    transport: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val templates = remember {
        listOf(
            "Anomalie RF" to "Observation d'une activité RF inhabituelle sur secteur ",
            "Point relais" to "Position haute repérée pour liaison/antenne sur secteur ",
            "Interférence" to "Bruit ou perte de signal constaté sur secteur ",
            "Météo / Terrain" to "Conditions terrain/visibilité relevées sur secteur "
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_note_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Instantané : $zoneName · ${String.format(Locale.US, "%.1f µT", emfUt)} · $emitterCount émetteurs · $transport",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalCyan
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    templates.forEach { (tplTitle, tplPrefix) ->
                        FilterChip(
                            selected = title == tplTitle,
                            onClick = {
                                title = tplTitle
                                if (body.isBlank()) body = "$tplPrefix$zoneName."
                            },
                            label = { Text(tplTitle, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("note_tpl_${tplTitle.lowercase().replace(' ', '_')}")
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.dialog_note_label_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(stringResource(R.string.dialog_note_label_body)) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("note_body_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, "$body (Zone : $zoneName)") },
                enabled = body.isNotBlank(),
                modifier = Modifier.testTag("save_note_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
