package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SentinelDao {
    // Alerts
    @Query("SELECT * FROM alert_logs ORDER BY timestampMs DESC LIMIT 250")
    fun observeAlerts(): Flow<List<AlertLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertLogEntity): Long

    @Query("UPDATE alert_logs SET isResolved = :resolved WHERE id = :id")
    suspend fun setAlertResolved(id: Long, resolved: Boolean)

    @Query("DELETE FROM alert_logs WHERE id = :id")
    suspend fun deleteAlertById(id: Long)

    @Query("DELETE FROM alert_logs WHERE isResolved = 1")
    suspend fun clearResolvedAlerts()

    // Watchlist
    @Query("SELECT * FROM watchlist ORDER BY addedAtMs DESC")
    fun observeWatchlist(): Flow<List<WatchlistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlist(item: WatchlistEntity)

    @Query("DELETE FROM watchlist WHERE address = :address")
    suspend fun removeWatchlistByAddress(address: String)

    // Field Notes
    @Query("SELECT * FROM field_notes ORDER BY timestampMs DESC LIMIT 100")
    fun observeFieldNotes(): Flow<List<FieldNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFieldNote(note: FieldNoteEntity): Long

    @Query("DELETE FROM field_notes WHERE id = :id")
    suspend fun deleteFieldNoteById(id: Long)

    // Scan Snapshots
    @Query("SELECT * FROM scan_snapshots ORDER BY timestampMs DESC LIMIT 60")
    fun observeRecentSnapshots(): Flow<List<ScanSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: ScanSnapshotEntity)

    @Query("DELETE FROM scan_snapshots WHERE id NOT IN (SELECT id FROM scan_snapshots ORDER BY timestampMs DESC LIMIT 200)")
    suspend fun pruneSnapshots()
}
