package com.example.template.demo.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.template.core.database.entity.RouterRuleEntity
import com.example.template.core.database.repository.RouterRuleRepository
import com.example.template.core.ui.components.SectionHeader
import com.example.template.demo.TemplateApp
import com.example.template.demo.components.DemoScaffold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Form state for the "add rule" inputs. */
data class RuleForm(
    val deviceName: String = "",
    val mac: String = "",
    val minutes: String = "60",
    val error: String? = null,
)

/** CRUD ViewModel over [RouterRuleRepository]. */
class DatabaseViewModel(private val repo: RouterRuleRepository) : ViewModel() {

    /** READ: Room re-emits on every insert/update/delete, so the list updates itself. */
    val rules: StateFlow<List<RouterRuleEntity>> =
        repo.rules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _form = MutableStateFlow(RuleForm())
    val form: StateFlow<RuleForm> = _form.asStateFlow()

    fun onName(v: String) = _form.update { it.copy(deviceName = v, error = null) }
    fun onMac(v: String) = _form.update { it.copy(mac = v, error = null) }
    fun onMinutes(v: String) = _form.update { it.copy(minutes = v.filter(Char::isDigit), error = null) }

    /** CREATE / UPDATE (same MAC replaces the existing rule). */
    fun save() = viewModelScope.launch {
        val f = _form.value
        repo.addOrReplace(f.deviceName, f.mac, f.minutes.toIntOrNull() ?: 0)
            .onSuccess { _form.value = RuleForm() }
            .onFailure { e -> _form.update { it.copy(error = e.message) } }
    }

    fun toggle(rule: RouterRuleEntity, enabled: Boolean) = viewModelScope.launch { repo.setEnabled(rule, enabled) }

    /** DELETE */
    fun delete(rule: RouterRuleEntity) = viewModelScope.launch { repo.delete(rule) }

    fun purgeExpired() = viewModelScope.launch { repo.deleteExpired() }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { DatabaseViewModel((this[APPLICATION_KEY] as TemplateApp).routerRuleRepository) }
        }
    }
}

@Composable
fun DatabaseDemoScreen(onBack: () -> Unit, vm: DatabaseViewModel = viewModel(factory = DatabaseViewModel.Factory)) {
    val rules by vm.rules.collectAsStateWithLifecycle()
    val form by vm.form.collectAsStateWithLifecycle()

    DemoScaffold(title = "Room: router rules", onBack = onBack) { modifier ->
        LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Add / replace rule")
                    OutlinedTextField(form.deviceName, vm::onName, label = { Text("Device name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(form.mac, vm::onMac, label = { Text("MAC address") }, placeholder = { Text("AA:BB:CC:DD:EE:FF") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        form.minutes, vm::onMinutes,
                        label = { Text("Block minutes (0 = forever)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    form.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.save() }) { Text("Save") }
                        TextButton(onClick = { vm.purgeExpired() }) { Text("Delete expired") }
                    }
                }
            }

            item { SectionHeader("Rules (${rules.size})") }

            // key = stable id -> correct animations/state when rows move (RecyclerView stable ids).
            items(rules, key = { it.id }) { rule ->
                RuleRow(rule, onToggle = { vm.toggle(rule, it) }, onDelete = { vm.delete(rule) })
            }
        }
    }
}

@Composable
private fun RuleRow(rule: RouterRuleEntity, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    val expiry = when {
        rule.expiresAt == null -> "never expires"
        rule.isExpired() -> "EXPIRED"
        else -> "expires in ${((rule.expiresAt - System.currentTimeMillis()) / 60_000).coerceAtLeast(0)} min"
    }
    Card(Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(rule.deviceName) },
            supportingContent = { Text("${rule.macAddress} • $expiry") },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = rule.isEnabled, onCheckedChange = onToggle)
                    IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete rule") }
                }
            },
        )
    }
}
