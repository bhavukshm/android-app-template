package com.example.template.core.ui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * ComponentShowcase: a gallery of everyday Compose patterns, each in its own small composable so you
 * can copy just the one you need.
 *
 * The caller owns the [SnackbarHostState] and places `SnackbarHost` in its Scaffold — snackbars are
 * a screen-level concern (legacy: `Snackbar.make(rootView, ...)`).
 */
@Composable
fun ComponentShowcase(snackbarHostState: SnackbarHostState, modifier: Modifier = Modifier) {
    // Column + verticalScroll = ScrollView + LinearLayout. Fine for a short, fixed list of sections.
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ShowcaseSection("State hoisting") { StatefulCounter() }
        ShowcaseSection("Dialog") { DialogDemo() }
        ShowcaseSection("Bottom sheet") { BottomSheetDemo() }
        ShowcaseSection("Snackbar") { SnackbarDemo(snackbarHostState) }
        ShowcaseSection("Selection controls") { SelectionDemo() }
        ShowcaseSection("Menus & chips") { MenuAndChipsDemo() }
    }
}

/** Card wrapper with a title — generic layout helper. */
@Composable
fun ShowcaseSection(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 1. STATE HOISTING
// Stateless composables receive state + callbacks; a stateful wrapper owns the state.
// Legacy mapping: like a custom View exposing setValue()/setOnChangeListener() instead of
// keeping private fields — but enforced by convention for testability and reuse.
// ---------------------------------------------------------------------------------------------

/** Stateless: renders [count], reports clicks. Easy to preview and test. */
@Composable
fun Counter(count: Int, onIncrement: () -> Unit, onReset: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Count: $count", style = MaterialTheme.typography.bodyLarge)
        FilledTonalButton(onClick = onIncrement) { Icon(Icons.Default.Add, contentDescription = "Increment") }
        TextButton(onClick = onReset) { Text("Reset") }
    }
}

/**
 * Stateful: owns the state. `rememberSaveable` survives rotation/process death
 * (legacy: onSaveInstanceState). Plain `remember` survives recomposition only.
 */
@Composable
fun StatefulCounter() {
    var count by rememberSaveable { mutableIntStateOf(0) }
    Counter(count = count, onIncrement = { count++ }, onReset = { count = 0 })
}

// ---------------------------------------------------------------------------------------------
// 2. DIALOG — shown when state says so (legacy: AlertDialog.Builder(...).show()).
// ---------------------------------------------------------------------------------------------

@Composable
fun DialogDemo() {
    var showDialog by remember { mutableStateOf(false) }
    var lastChoice by remember { mutableStateOf("none") }

    Button(onClick = { showDialog = true }) { Text("Delete item…") }
    Text("Last choice: $lastChoice", style = MaterialTheme.typography.bodySmall)

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false }, // back press / tap outside
            icon = { Icon(Icons.Default.Warning, contentDescription = null) },
            title = { Text("Delete item?") },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { lastChoice = "confirmed"; showDialog = false }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { lastChoice = "cancelled"; showDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 3. MODAL BOTTOM SHEET (legacy: BottomSheetDialogFragment).
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetDemo() {
    var open by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf("—") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    OutlinedButton(onClick = { open = true }) { Text("Open sheet") }
    Text("Picked: $picked", style = MaterialTheme.typography.bodySmall)

    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }, sheetState = sheetState) {
            Column(Modifier.navigationBarsPadding()) {
                listOf("Share", "Edit", "Archive").forEach { option ->
                    ListItem(
                        headlineContent = { Text(option) },
                        modifier = Modifier.padding(horizontal = 8.dp),
                        trailingContent = {
                            IconButton(onClick = {
                                picked = option
                                // Animate closed, THEN remove from composition.
                                scope.launch { sheetState.hide() }.invokeOnCompletion { open = false }
                            }) { Icon(Icons.Default.Check, contentDescription = "Pick $option") }
                        },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 4. SNACKBAR with action. showSnackbar() is a suspend fun that returns how it was dismissed.
// ---------------------------------------------------------------------------------------------

@Composable
fun SnackbarDemo(snackbarHostState: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableIntStateOf(3) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Items: $items")
        Button(onClick = {
            items--
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = "Item deleted",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) items++
            }
        }, enabled = items > 0) {
            Icon(Icons.Default.Delete, contentDescription = null)
            Text(" Delete")
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 5. SELECTION CONTROLS — checkbox, slider, progress.
// ---------------------------------------------------------------------------------------------

@Composable
fun SelectionDemo() {
    var checked by remember { mutableStateOf(true) }
    var volume by remember { mutableFloatStateOf(0.4f) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = { checked = it })
        Text("Accept terms")
    }
    Text("Volume: ${(volume * 100).toInt()}%")
    Slider(value = volume, onValueChange = { volume = it })
    LinearProgressIndicator(progress = { volume }, modifier = Modifier.fillMaxWidth())
}

// ---------------------------------------------------------------------------------------------
// 6. MENUS & CHIPS (legacy: PopupMenu, Chip/ChipGroup).
// ---------------------------------------------------------------------------------------------

@Composable
fun MenuAndChipsDemo() {
    var menuOpen by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf("Newest") }
    var onlyUnread by remember { mutableStateOf(false) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        // DropdownMenu anchors to its parent Box/Row position.
        Column {
            AssistChip(onClick = { menuOpen = true }, label = { Text("Sort: $sort") })
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                listOf("Newest", "Oldest", "A–Z").forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { sort = option; menuOpen = false })
                }
            }
        }
        FilterChip(selected = onlyUnread, onClick = { onlyUnread = !onlyUnread }, label = { Text("Unread") })
    }
}
