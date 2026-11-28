package com.example.template.core.database.repository

import com.example.template.core.database.dao.WebhookLogDao
import com.example.template.core.database.entity.WebhookLogEntity
import kotlinx.coroutines.flow.Flow

/**
 * WebhookLogRepository: the single entry point the UI/services use for webhook logs.
 *
 * Why a repository over calling the DAO directly? It hides the data source (Room today, maybe
 * Room + network tomorrow) and is the natural place for business rules like retention.
 */
class WebhookLogRepository(private val dao: WebhookLogDao) {

    /** Observable list for Compose: `repo.recentLogs.collectAsStateWithLifecycle(emptyList())`. */
    val recentLogs: Flow<List<WebhookLogEntity>> = dao.observeRecent(limit = 200)

    val count: Flow<Int> = dao.observeCount()

    suspend fun log(title: String, message: String, source: String, rawPayload: String? = null): Long =
        dao.insert(WebhookLogEntity(title = title, message = message, source = source, rawPayload = rawPayload))

    /** Retention helper: keep only the last [days] days. */
    suspend fun pruneOlderThan(days: Int): Int =
        dao.deleteOlderThan(System.currentTimeMillis() - days * 24L * 60 * 60 * 1000)

    suspend fun clear() = dao.deleteAll()
}
