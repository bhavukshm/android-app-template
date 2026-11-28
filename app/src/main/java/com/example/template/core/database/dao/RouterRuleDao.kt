package com.example.template.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.example.template.core.database.entity.RouterRuleEntity
import kotlinx.coroutines.flow.Flow

/** RouterRuleDao: full CRUD for [RouterRuleEntity]. */
@Dao
interface RouterRuleDao {

    /** Read (observable): all rules, newest first. */
    @Query("SELECT * FROM router_rules ORDER BY created_at DESC")
    fun observeAll(): Flow<List<RouterRuleEntity>>

    /** Read (one-shot). */
    @Query("SELECT * FROM router_rules WHERE id = :id")
    suspend fun getById(id: Long): RouterRuleEntity?

    @Query("SELECT * FROM router_rules WHERE mac_address = :mac LIMIT 1")
    suspend fun getByMac(mac: String): RouterRuleEntity?

    /**
     * Create OR Update: inserts, or updates the row when the primary key already exists.
     * (Room 2.5+; replaces the old insert(onConflict = REPLACE), which deleted+reinserted rows.)
     */
    @Upsert
    suspend fun upsert(rule: RouterRuleEntity): Long

    /** Delete. */
    @Delete
    suspend fun delete(rule: RouterRuleEntity)

    @Query("UPDATE router_rules SET is_enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    /** Housekeeping: remove rules whose expiry has passed. Returns rows deleted. */
    @Query("DELETE FROM router_rules WHERE expires_at IS NOT NULL AND expires_at <= :now")
    suspend fun deleteExpired(now: Long): Int
}
