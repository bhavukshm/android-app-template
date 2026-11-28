package com.example.template.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * WebhookLogEntity: one row per received webhook / remote event (LAN POST, ntfy SSE, WebSocket, Slack...).
 *
 * Legacy mapping: `@Entity` replaces a hand-written `CREATE TABLE` in SQLiteOpenHelper.onCreate()
 * plus the Cursor -> object mapping code. Room generates both at compile time (via KSP).
 */
@Entity(
    tableName = "webhook_logs",
    indices = [Index(value = ["received_at"])], // we always sort by time, so index it
)
data class WebhookLogEntity(
    /** autoGenerate = SQLite AUTOINCREMENT. Pass 0 when inserting; Room fills the real id. */
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    /** Where it came from: "lan", "sse", "websocket", "test"... free text so it stays generic. */
    val source: String,
    /** Raw JSON body, handy for debugging payloads from new senders. */
    @ColumnInfo(name = "raw_payload") val rawPayload: String? = null,
    /** Epoch millis (System.currentTimeMillis()). Store time as Long; format only in the UI. */
    @ColumnInfo(name = "received_at") val receivedAt: Long = System.currentTimeMillis(),
)
