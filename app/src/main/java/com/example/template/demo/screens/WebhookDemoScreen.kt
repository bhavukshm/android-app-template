package com.example.template.demo.screens

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.template.core.database.entity.WebhookLogEntity
import com.example.template.core.database.repository.WebhookLogRepository
import com.example.template.core.network.ApiClient
import com.example.template.core.network.NetworkUtils
import com.example.template.core.network.UiState
import com.example.template.core.network.toUiState
import com.example.template.core.notifications.rememberNotificationPermissionState
import com.example.template.core.ui.components.SectionHeader
import com.example.template.core.ui.components.UiStateView
import com.example.template.core.webhook.LocalWebhookServer
import com.example.template.core.webhook.WebhookPayload
import com.example.template.core.webhook.WebhookResponse
import com.example.template.core.webhook.WebhookService
import com.example.template.demo.TemplateApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.example.template.demo.components.DemoScaffold
import java.text.DateFormat
import java.util.Date

/** ViewModel for the webhook screen: service status, logs from Room, and a self-test sender. */
class WebhookViewModel(
    app: Application,
    private val logs: WebhookLogRepository,
    private val api: ApiClient,
) : AndroidViewModel(app) {

    val status: StateFlow<WebhookService.Status> = WebhookService.status

    /** Room Flow -> StateFlow. WhileSubscribed(5s) keeps the query alive across rotation. */
    val recentLogs: StateFlow<List<WebhookLogEntity>> =
        logs.recentLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _testResult = MutableStateFlow<UiState<String>>(UiState.Idle)
    val testResult: StateFlow<UiState<String>> = _testResult.asStateFlow()

    val localIps: List<String> get() = NetworkUtils.localIpv4Addresses(getApplication())

    fun start(port: Int, secret: String, ntfyUrl: String) =
        WebhookService.start(getApplication(), port, secret.ifBlank { null }, ntfyUrl.ifBlank { null })

    fun stop() = WebhookService.stop(getApplication())

    /** POSTs to our own server over loopback — proves the whole pipeline end to end. */
    fun sendTest(port: Int, secret: String) = viewModelScope.launch {
        _testResult.value = UiState.Loading
        val headers = if (secret.isBlank()) emptyMap() else mapOf(LocalWebhookServer.SECRET_HEADER to secret)
        val result = api.post<WebhookResponse, WebhookPayload>(
            "http://127.0.0.1:$port/webhook",
            WebhookPayload(title = "Test webhook", message = "Sent from the app at ${Date()}", source = "test"),
            headers,
        )
        _testResult.value = result.map { it.detail }.toUiState()
    }

    fun clearLogs() = viewModelScope.launch { logs.clear() }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TemplateApp
                WebhookViewModel(app, app.webhookLogRepository, app.apiClient)
            }
        }
    }
}

@Composable
fun WebhookDemoScreen(onBack: () -> Unit, vm: WebhookViewModel = viewModel(factory = WebhookViewModel.Factory)) {
    val status by vm.status.collectAsStateWithLifecycle()
    val logs by vm.recentLogs.collectAsStateWithLifecycle()
    val testResult by vm.testResult.collectAsStateWithLifecycle()
    val permission = rememberNotificationPermissionState()

    // Form fields survive rotation via rememberSaveable.
    var port by rememberSaveable { mutableStateOf(LocalWebhookServer.DEFAULT_PORT.toString()) }
    var secret by rememberSaveable { mutableStateOf("") }
    var ntfyUrl by rememberSaveable { mutableStateOf("") }
    val portInt = port.toIntOrNull()?.takeIf { it in 1025..65535 }

    DemoScaffold(title = "Webhooks", onBack = onBack) { modifier ->
        LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                // Android 13+ notification permission, requested from Compose.
                if (!permission.isGranted) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ListItem(
                                headlineContent = { Text("Notifications are off") },
                                supportingContent = { Text("Webhook alerts need the POST_NOTIFICATIONS permission.") },
                            )
                            Row {
                                TextButton(onClick = permission::request) { Text("Allow") }
                                if (permission.hasRequested && !permission.shouldShowRationale) {
                                    TextButton(onClick = permission::openAppSettings) { Text("Open settings") }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader("Service")
                Text(
                    if (status.isRunning) "Running on port ${status.port} • received ${status.receivedCount}" else "Stopped",
                    style = MaterialTheme.typography.bodyLarge,
                )
                status.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                status.remoteUrl?.let { Text("Remote: $it", style = MaterialTheme.typography.bodySmall) }
                if (status.isRunning) {
                    vm.localIps.forEach { ip ->
                        Text("POST http://$ip:${status.port}/webhook", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        port, { port = it.filter(Char::isDigit) },
                        label = { Text("Port (1025-65535)") }, isError = portInt == null, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(secret, { secret = it }, label = { Text("Shared secret (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        ntfyUrl, { ntfyUrl = it },
                        label = { Text("ntfy topic URL (optional)") },
                        placeholder = { Text("https://ntfy.sh/my-secret-topic") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { portInt?.let { vm.start(it, secret, ntfyUrl) } }, enabled = portInt != null) {
                            Text(if (status.isRunning) "Restart" else "Start")
                        }
                        OutlinedButton(onClick = { vm.stop() }, enabled = status.isRunning) { Text("Stop") }
                        OutlinedButton(onClick = { portInt?.let { vm.sendTest(it, secret) } }, enabled = status.isRunning) { Text("Send test") }
                    }
                    UiStateView(testResult) { Text("Server replied: $it") }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SectionHeader("Received (${logs.size})")
                    TextButton(onClick = { vm.clearLogs() }, enabled = logs.isNotEmpty()) { Text("Clear") }
                }
            }

            items(logs, key = { it.id }) { log -> WebhookLogRow(log) }
        }
    }
}

@Composable
private fun WebhookLogRow(log: WebhookLogEntity) {
    Card(Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(log.title) },
            supportingContent = { Text(log.message) },
            overlineContent = {
                Text("${log.source.uppercase()} • ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(log.receivedAt))}")
            },
        )
    }
}
