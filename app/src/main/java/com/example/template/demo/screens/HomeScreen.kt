package com.example.template.demo.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.template.demo.components.DemoScaffold
import com.example.template.demo.navigation.DatabaseRoute
import com.example.template.demo.navigation.DynamicUiRoute
import com.example.template.demo.navigation.NetworkRoute
import com.example.template.demo.navigation.ShowcaseRoute
import com.example.template.demo.navigation.WebhookRoute

/** One entry on the home screen. */
private data class DemoEntry(val title: String, val subtitle: String, val icon: ImageVector, val route: Any)

private val entries = listOf(
    DemoEntry("Dynamic UI engine", "Kotlin schema → LazyColumn/LazyRow, forms, validation", Icons.Default.Build, DynamicUiRoute),
    DemoEntry("Component showcase", "Dialogs, bottom sheets, snackbars, state hoisting", Icons.Default.Star, ShowcaseRoute),
    DemoEntry("Networking", "Ktor GET/POST + OpenWrt ubus JSON-RPC", Icons.Default.Search, NetworkRoute),
    DemoEntry("Webhooks & notifications", "LAN Ktor server, ntfy SSE, foreground service", Icons.Default.Notifications, WebhookRoute),
    DemoEntry("Room database", "Router rule CRUD with Flow-backed UI", Icons.AutoMirrored.Filled.List, DatabaseRoute),
)

/** Home: a list of demo destinations (LazyColumn ~ RecyclerView, without adapters/ViewHolders). */
@Composable
fun HomeScreen(onNavigate: (Any) -> Unit) {
    DemoScaffold(title = "Android Template") { modifier ->
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(entries, key = { it.title }) { entry ->
                ElevatedCard(onClick = { onNavigate(entry.route) }, modifier = Modifier.fillMaxWidth()) {
                    ListItem(
                        leadingContent = { Icon(entry.icon, contentDescription = null) },
                        headlineContent = { Text(entry.title) },
                        supportingContent = { Text(entry.subtitle) },
                        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                    )
                }
            }
        }
    }
}
