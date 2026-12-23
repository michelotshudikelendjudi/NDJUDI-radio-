package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "alert_logs")
data class AlertLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val signatureKey: String,
    val severity: String, // CRITICAL, WARNING, INFO
    val category: String, // WIFI_SECURITY, EVIL_TWIN, PROXIMITY, EMF_SPIKE, CONNECTIVITY
    val title: String,
    val detail: String,
    val emitterAddress: String = "",
    val signalMetric: String = "",
    val isResolved: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val address: String,
    val displayName: String,
    val kindLabel: String,
    val note: String = "",
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "field_notes")
data class FieldNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val body: String,
    val emfSnapshotUt: Float,
    val emitterCountSnapshot: Int,
    val transportSnapshot: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "scan_snapshots")
data class ScanSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val emitterCount: Int,
    val wifiCount: Int,
    val bleCount: Int,
    val cellCount: Int,
    val peakRssiDbm: Int?,
    val emfMicroTesla: Float,
    val threatLevel: String,
    val timestampMs: Long = System.currentTimeMillis()
)
