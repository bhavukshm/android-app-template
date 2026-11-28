package com.example.template.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.template.core.database.entity.WebhookLogEntity
import kotlinx.coroutines.flow.Flow

/**
 * WebhookLogDao: queries for [WebhookLogEntity].
 *
 * - Functions returning `Flow` are *observable*: Room re-emits whenever the table changes
 *   (like LiveData from Room in the Java days, but coroutine-native). Not `suspend`.
 * - One-shot writes are `suspend` and Room runs them off the main thread automatically.
 */
@Dao
interface WebhookLogDao {

    @Query("SELECT * FROM webhook_logs ORDER BY received_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<WebhookLogEntity>>

    @Query("SELECT COUNT(*) FROM webhook_logs")
    fun observeCount(): Flow<Int>

    @Insert
    suspend fun insert(log: WebhookLogEntity): Long

    @Query("DELETE FROM webhook_logs WHERE received_at < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int

    @Query("DELETE FROM webhook_logs")
    suspend fun deleteAll()
}
