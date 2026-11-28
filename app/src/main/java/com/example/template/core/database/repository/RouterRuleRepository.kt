package com.example.template.core.database.repository

import com.example.template.core.database.dao.RouterRuleDao
import com.example.template.core.database.entity.RouterRuleEntity
import kotlinx.coroutines.flow.Flow

/**
 * RouterRuleRepository: CRUD + validation for router block rules.
 *
 * Validation lives here (not in the UI) so every caller — screen, service, future sync job — gets
 * the same rules.
 */
class RouterRuleRepository(private val dao: RouterRuleDao) {

    val rules: Flow<List<RouterRuleEntity>> = dao.observeAll()

    /**
     * Creates or replaces the rule for [macAddress].
     * @param blockMinutes 0 = indefinite.
     * @return Result with the row id, or a failure with a readable message.
     */
    suspend fun addOrReplace(deviceName: String, macAddress: String, blockMinutes: Int): Result<Long> {
        val mac = normalizeMac(macAddress)
            ?: return Result.failure(IllegalArgumentException("Invalid MAC address: $macAddress"))
        if (deviceName.isBlank()) return Result.failure(IllegalArgumentException("Device name is required"))
        if (blockMinutes < 0) return Result.failure(IllegalArgumentException("Duration cannot be negative"))

        val now = System.currentTimeMillis()
        val existing = dao.getByMac(mac)
        val rule = RouterRuleEntity(
            id = existing?.id ?: 0, // reuse id so @Upsert updates instead of violating the unique index
            deviceName = deviceName.trim(),
            macAddress = mac,
            blockDurationMinutes = blockMinutes,
            createdAt = now,
            expiresAt = if (blockMinutes == 0) null else now + blockMinutes * 60_000L,
        )
        return Result.success(dao.upsert(rule).takeIf { it != -1L } ?: rule.id)
    }

    suspend fun setEnabled(rule: RouterRuleEntity, enabled: Boolean) = dao.setEnabled(rule.id, enabled)

    suspend fun delete(rule: RouterRuleEntity) = dao.delete(rule)

    suspend fun deleteExpired(): Int = dao.deleteExpired(System.currentTimeMillis())

    companion object {
        private val MAC_REGEX = Regex("^([0-9A-F]{2}[:-]){5}[0-9A-F]{2}$")

        /** "aa-bb-cc-dd-ee-ff" -> "AA:BB:CC:DD:EE:FF", or null if malformed. */
        fun normalizeMac(input: String): String? {
            val upper = input.trim().uppercase()
            return if (MAC_REGEX.matches(upper)) upper.replace('-', ':') else null
        }
    }
}
