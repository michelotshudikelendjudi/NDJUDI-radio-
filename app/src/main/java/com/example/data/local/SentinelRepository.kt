package com.example.data.local

import com.example.data.model.SentinelThresholdConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class SentinelRepository(
    private val dao: SentinelDao,
    private val preferences: SentinelPreferences
) {
    val alerts: Flow<List<AlertLogEntity>> = dao.observeAlerts()
    val watchlist: Flow<List<WatchlistEntity>> = dao.observeWatchlist()
    val fieldNotes: Flow<List<FieldNoteEntity>> = dao.observeFieldNotes()
    val snapshots: Flow<List<ScanSnapshotEntity>> = dao.observeRecentSnapshots()
    val config: StateFlow<SentinelThresholdConfig> = preferences.config

    suspend fun recordAlert(alert: AlertLogEntity): Long = dao.insertAlert(alert)

    suspend fun setAlertResolved(id: Long, resolved: Boolean) = dao.setAlertResolved(id, resolved)

    suspend fun deleteAlert(id: Long) = dao.deleteAlertById(id)

    suspend fun clearResolvedAlerts() = dao.clearResolvedAlerts()

    suspend fun addToWatchlist(item: WatchlistEntity) = dao.upsertWatchlist(item)

    suspend fun removeFromWatchlist(address: String) = dao.removeWatchlistByAddress(address)

    suspend fun addFieldNote(note: FieldNoteEntity): Long = dao.insertFieldNote(note)

    suspend fun deleteFieldNote(id: Long) = dao.deleteFieldNoteById(id)

    suspend fun recordSnapshot(snapshot: ScanSnapshotEntity) {
        dao.insertSnapshot(snapshot)
        dao.pruneSnapshots()
    }

    fun updateConfig(transform: (SentinelThresholdConfig) -> SentinelThresholdConfig) {
        preferences.updateConfig(transform)
    }
}
