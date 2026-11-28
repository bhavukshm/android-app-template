package com.example.template.core.ui.dynamic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/**
 * Holds the mutable values of every input/toggle in a dynamic screen.
 *
 * `mutableStateMapOf` is a Compose-observable map: writing a key recomposes only the composables
 * that read that key. (Legacy mapping: replaces reading `editText.getText()` from views on submit —
 * in Compose the state lives OUTSIDE the UI and the UI just reflects it.)
 */
@Stable
class DynamicFormState(schema: UiNode) {
    val text = mutableStateMapOf<String, String>()
    val toggles = mutableStateMapOf<String, Boolean>()
    val errors = mutableStateMapOf<String, String>()

    init {
        schema.flatten().forEach { node ->
            when (node) {
                is TextInputNode -> text[node.key] = node.default
                is ToggleNode -> toggles[node.key] = node.default
                else -> Unit
            }
        }
    }

    /** Validates everything, updates [errors], returns true if the form is valid. */
    fun validate(schema: UiNode): Boolean {
        val result = schema.validate(text)
        errors.clear()
        errors.putAll(result)
        return result.isEmpty()
    }

    /** Combined snapshot passed to action callbacks: text values + toggle values. */
    fun values(): Map<String, Any> = text.toMap() + toggles.toMap()
}

/** Remembers a [DynamicFormState] for [schema] across recompositions. */
@Composable
fun rememberDynamicFormState(schema: UiNode): DynamicFormState = remember(schema) { DynamicFormState(schema) }

/**
 * DynamicScreen: renders any [UiNode] tree.
 *
 * ```kotlin
 * val schema = uiSchema { input("email", "Email", validators = listOf(Validator.Required(), Validator.Email))
 *                         button("Save", actionId = "save", submitsForm = true) }
 * DynamicScreen(schema, onAction = { id, values -> viewModel.handle(id, values) })
 * ```
 *
 * @param onAction called with (actionId, formValues) for buttons/cards. Keep business logic out of
 *   the schema: the schema says *what* was tapped, the caller decides *what happens*.
 */
@Composable
fun DynamicScreen(
    schema: UiNode,
    modifier: Modifier = Modifier,
    state: DynamicFormState = rememberDynamicFormState(schema),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onAction: (actionId: String, values: Map<String, Any>) -> Unit,
) {
    // Wraps onAction so "submit" buttons validate first.
    val dispatch: (ButtonNode) -> Unit = { button ->
        if (!button.submitsForm || state.validate(schema)) onAction(button.actionId, state.values())
    }
    val dispatchCard: (String) -> Unit = { actionId -> onAction(actionId, state.values()) }

    if (schema is VerticalList) {
        // Root vertical list -> LazyColumn: only visible items are composed (like RecyclerView).
        LazyColumn(
            modifier = modifier,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(schema.spacingDp.dp),
        ) {
            items(schema.children, key = { it.id }) { child ->
                RenderNode(child, state, dispatch, dispatchCard)
            }
        }
    } else {
        Column(modifier.padding(contentPadding)) { RenderNode(schema, state, dispatch, dispatchCard) }
    }
}

/** Recursive renderer: one `when` branch per node type (exhaustive thanks to `sealed`). */
@Composable
private fun RenderNode(
    node: UiNode,
    state: DynamicFormState,
    onButton: (ButtonNode) -> Unit,
    onCard: (String) -> Unit,
) {
    when (node) {
        // Nested vertical lists use a plain Column: a LazyColumn inside a LazyColumn would crash
        // ("infinite height constraints"), same as nesting scrollable RecyclerViews badly.
        is VerticalList -> Column(verticalArrangement = Arrangement.spacedBy(node.spacingDp.dp)) {
            node.children.forEach { RenderNode(it, state, onButton, onCard) }
        }

        is HorizontalList -> LazyRow(horizontalArrangement = Arrangement.spacedBy(node.spacingDp.dp)) {
            items(node.children, key = { it.id }) { child ->
                Column(Modifier.width(node.itemWidthDp.dp)) { RenderNode(child, state, onButton, onCard) }
            }
        }

        is CardNode -> {
            val content: @Composable () -> Unit = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    node.title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                    node.subtitle?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    node.children.forEach { RenderNode(it, state, onButton, onCard) }
                }
            }
            if (node.actionId != null) {
                // Clickable card overload (Material 3 handles ripple + accessibility role).
                ElevatedCard(onClick = { onCard(node.actionId) }, modifier = Modifier.fillMaxWidth()) { content() }
            } else {
                Card(Modifier.fillMaxWidth()) { content() }
            }
        }

        is TextNode -> Text(
            text = node.text,
            style = when (node.style) {
                TextStyleToken.HEADLINE -> MaterialTheme.typography.headlineSmall
                TextStyleToken.TITLE -> MaterialTheme.typography.titleMedium
                TextStyleToken.BODY -> MaterialTheme.typography.bodyMedium
                TextStyleToken.CAPTION -> MaterialTheme.typography.labelSmall
            },
        )

        is ButtonNode -> when (node.style) {
            ButtonStyle.FILLED -> Button(onClick = { onButton(node) }, Modifier.fillMaxWidth()) { Text(node.label) }
            ButtonStyle.OUTLINED -> OutlinedButton(onClick = { onButton(node) }, Modifier.fillMaxWidth()) { Text(node.label) }
            ButtonStyle.TEXT -> TextButton(onClick = { onButton(node) }) { Text(node.label) }
        }

        is ToggleNode -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(node.label, style = MaterialTheme.typography.bodyLarge)
                node.description?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Switch(
                checked = state.toggles[node.key] ?: node.default,
                onCheckedChange = { state.toggles[node.key] = it },
            )
        }

        is TextInputNode -> {
            val error = state.errors[node.key]
            OutlinedTextField(
                value = state.text[node.key].orEmpty(),
                onValueChange = {
                    state.text[node.key] = it
                    state.errors.remove(node.key) // clear the error as soon as the user edits
                },
                label = { Text(node.label) },
                placeholder = { Text(node.placeholder) },
                isError = error != null,
                // if/else (not ?.let) so the lambda picks up the @Composable expected type.
                supportingText = if (error != null) { { Text(error) } } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = node.kind.toKeyboardType()),
                visualTransformation = if (node.kind == InputKind.PASSWORD) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        is SpacerNode -> Spacer(Modifier.height(node.heightDp.dp))

        is DividerNode -> HorizontalDivider()
    }
}

private fun InputKind.toKeyboardType(): KeyboardType = when (this) {
    InputKind.TEXT -> KeyboardType.Text
    InputKind.NUMBER -> KeyboardType.Number
    InputKind.EMAIL -> KeyboardType.Email
    InputKind.PASSWORD -> KeyboardType.Password
    InputKind.URI -> KeyboardType.Uri
}
