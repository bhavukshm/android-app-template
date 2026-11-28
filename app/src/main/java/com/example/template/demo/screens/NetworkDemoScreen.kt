package com.example.template.demo.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.template.core.network.ApiClient
import com.example.template.core.network.OpenWrtUbusClient
import com.example.template.core.network.UiState
import com.example.template.core.network.toUiState
import com.example.template.core.ui.components.SectionHeader
import com.example.template.core.ui.components.UiStateView
import com.example.template.demo.TemplateApp
import com.example.template.demo.components.DemoScaffold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** Example DTO. @Serializable generates the JSON adapter at compile time (no Gson reflection). */
@Serializable
data class Todo(val id: Int, val userId: Int, val title: String, val completed: Boolean)

@Serializable
data class EchoRequest(val name: String, val tags: List<String>)

/** All UI state for this screen in one immutable object — the screen just renders it. */
data class NetworkUiState(
    val getResult: UiState<Todo> = UiState.Idle,
    val postResult: UiState<String> = UiState.Idle,
    val routerUrl: String = "http://192.168.1.1",
    val routerUser: String = "root",
    val routerPassword: String = "",
    val ubusResult: UiState<String> = UiState.Idle,
)

/**
 * NetworkViewModel. Legacy mapping: ViewModel is the same concept as before, but exposes
 * `StateFlow` instead of `LiveData`; `viewModelScope` auto-cancels requests in onCleared().
 */
class NetworkViewModel(private val api: ApiClient) : ViewModel() {
    private val _state = MutableStateFlow(NetworkUiState())
    val state: StateFlow<NetworkUiState> = _state.asStateFlow()

    private val prettyJson = Json { prettyPrint = true }

    fun runGet() = viewModelScope.launch {
        _state.update { it.copy(getResult = UiState.Loading) }
        val result = api.get<Todo>("https://jsonplaceholder.typicode.com/todos/1")
        _state.update { it.copy(getResult = result.toUiState()) }
    }

    fun runPost() = viewModelScope.launch {
        _state.update { it.copy(postResult = UiState.Loading) }
        // httpbin echoes the request back; decode the response loosely as a JsonObject.
        val result = api.post<JsonObject, EchoRequest>("https://httpbin.org/post", EchoRequest("template", listOf("ktor", "compose")))
        _state.update { s -> s.copy(postResult = result.map { prettyJson.encodeToString(JsonObject.serializer(), it) }.toUiState()) }
    }

    fun onRouterUrl(v: String) = _state.update { it.copy(routerUrl = v) }
    fun onRouterUser(v: String) = _state.update { it.copy(routerUser = v) }
    fun onRouterPassword(v: String) = _state.update { it.copy(routerPassword = v) }

    /** Logs in to OpenWrt via ubus, then calls `system.board`. */
    fun runUbus() = viewModelScope.launch {
        val s = _state.value
        _state.update { it.copy(ubusResult = UiState.Loading) }
        val ubus = OpenWrtUbusClient(api, s.routerUrl)
        val result = ubus.login(s.routerUser, s.routerPassword)
            .mapCatching { ubus.call("system", "board").getOrThrow() }
            .map { prettyJson.encodeToString(JsonObject.serializer(), it) }
        _state.update { it.copy(ubusResult = result.toUiState()) }
    }

    companion object {
        /** ViewModel factory pulling dependencies from the Application (manual DI). */
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { NetworkViewModel((this[APPLICATION_KEY] as TemplateApp).apiClient) }
        }
    }
}

@Composable
fun NetworkDemoScreen(onBack: () -> Unit, vm: NetworkViewModel = viewModel(factory = NetworkViewModel.Factory)) {
    // collectAsStateWithLifecycle stops collecting when the app is backgrounded (like LiveData's observe()).
    val state by vm.state.collectAsStateWithLifecycle()

    DemoScaffold(title = "Networking", onBack = onBack) { modifier ->
        Column(
            modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader("GET (internet, HTTPS)")
            Button(onClick = { vm.runGet() }) { Text("GET /todos/1") }
            UiStateView(state.getResult, onRetry = { vm.runGet() }) { todo ->
                Text("#${todo.id}: ${todo.title} (done=${todo.completed})")
            }

            SectionHeader("POST JSON")
            Button(onClick = { vm.runPost() }) { Text("POST to httpbin") }
            UiStateView(state.postResult, onRetry = { vm.runPost() }) { body ->
                Text(body.take(600), fontFamily = FontFamily.Monospace)
            }

            SectionHeader("OpenWrt ubus JSON-RPC (LAN, HTTP)")
            OutlinedTextField(state.routerUrl, vm::onRouterUrl, label = { Text("Router URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(state.routerUser, vm::onRouterUser, label = { Text("User") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(
                    state.routerPassword, vm::onRouterPassword,
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedButton(onClick = { vm.runUbus() }) { Text("Login + system.board") }
            UiStateView(state.ubusResult, onRetry = { vm.runUbus() }) { body ->
                Text(body, fontFamily = FontFamily.Monospace)
            }
        }
    }
}
