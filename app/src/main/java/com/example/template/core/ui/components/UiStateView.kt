package com.example.template.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.template.core.network.UiState

/**
 * UiStateView: renders a [UiState] — spinner for Loading, message + Retry for Error, [content] for Success.
 *
 * Legacy mapping: replaces toggling `progressBar.visibility` / `errorView.visibility` by hand.
 *
 * ```kotlin
 * UiStateView(state, onRetry = vm::load) { data -> Text(data.title) }
 * ```
 */
@Composable
fun <T> UiStateView(
    state: UiState<T>,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    idle: @Composable () -> Unit = {},
    content: @Composable (T) -> Unit,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (state) {
            UiState.Idle -> idle()
            UiState.Loading -> CircularProgressIndicator(Modifier.padding(16.dp))
            is UiState.Success -> content(state.data)
            is UiState.Error -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(8.dp),
            ) {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                if (onRetry != null) TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
    }
}

/** Simple section title used across screens. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(vertical = 8.dp),
    )
}
