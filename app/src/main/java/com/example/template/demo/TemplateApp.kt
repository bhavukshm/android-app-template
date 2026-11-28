package com.example.template.demo

import android.app.Application
import com.example.template.R
import com.example.template.core.database.AppDatabase
import com.example.template.core.database.repository.RouterRuleRepository
import com.example.template.core.database.repository.WebhookLogRepository
import com.example.template.core.network.ApiClient
import com.example.template.core.notifications.NotificationHelper
import com.example.template.core.webhook.WebhookService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * TemplateApp: the Application class — and this template's tiny manual DI container.
 *
 * Why manual DI? It keeps every `core/` file framework-free (no Hilt annotations to strip when you
 * copy a file). Swap in Hilt/Koin later by moving these `by lazy` properties into modules.
 *
 * Also the glue between core modules: it subscribes to WebhookService.events and stores each event
 * in Room, so core/webhook never imports core/database.
 */
class TemplateApp : Application() {

    /** Lives as long as the process (unlike viewModelScope / lifecycleScope). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // `by lazy` = created on first access, then cached (thread-safe by default).
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val webhookLogRepository by lazy { WebhookLogRepository(database.webhookLogDao()) }
    val routerRuleRepository by lazy { RouterRuleRepository(database.routerRuleDao()) }
    val apiClient by lazy { ApiClient() }
    val notificationHelper by lazy { NotificationHelper(this, smallIcon = R.drawable.ic_notification) }

    override fun onCreate() {
        super.onCreate()
        notificationHelper.createChannels()
        WebhookService.notificationIcon = R.drawable.ic_notification

        // Persist every webhook/remote event to Room.
        appScope.launch {
            WebhookService.events.collect { event ->
                webhookLogRepository.log(
                    title = event.payload.title,
                    message = event.payload.message,
                    source = event.channel.tag,
                    rawPayload = event.rawJson,
                )
            }
        }
    }
}
