package com.example.template.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * RouterRuleEntity: starter schema for an OpenWrt "block this device for N minutes" feature.
 *
 * A future OpenWrt app could translate each active rule into a `uci add firewall rule` call via
 * core/network/OpenWrtUbusClient.
 */
@Entity(
    tableName = "router_rules",
    indices = [Index(value = ["mac_address"], unique = true)], // one rule per device
)
data class RouterRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "device_name") val deviceName: String,
    /** Normalised to upper-case "AA:BB:CC:DD:EE:FF" by RouterRuleRepository. */
    @ColumnInfo(name = "mac_address") val macAddress: String,
    /** 0 = block indefinitely. */
    @ColumnInfo(name = "block_duration_minutes") val blockDurationMinutes: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    /** Absolute expiry (epoch millis), null = never expires. Derived from duration at creation. */
    @ColumnInfo(name = "expires_at") val expiresAt: Long? = null,
    @ColumnInfo(name = "is_enabled") val isEnabled: Boolean = true,
) {
    /** True once [expiresAt] has passed. Pure function -> easy to unit test. */
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean = expiresAt != null && now >= expiresAt
}
