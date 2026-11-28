package com.example.template.demo.screens

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.example.template.core.ui.dynamic.ButtonStyle
import com.example.template.core.ui.dynamic.DynamicScreen
import com.example.template.core.ui.dynamic.InputKind
import com.example.template.core.ui.dynamic.TextStyleToken
import com.example.template.core.ui.dynamic.Validator
import com.example.template.core.ui.dynamic.uiSchema
import com.example.template.demo.components.DemoScaffold
import kotlinx.coroutines.launch

/**
 * Builds an example schema with the DSL. In a real app this could come from a repository, feature
 * flags, or a config file — the renderer doesn't care.
 */
private val demoSchema = uiSchema("demo") {
    text("Dynamic UI", TextStyleToken.HEADLINE)
    text("Everything below is rendered from a Kotlin data structure at runtime.", TextStyleToken.CAPTION)

    // Horizontal carousel of tappable cards -> LazyRow
    row(itemWidthDp = 180) {
        card(title = "Router", subtitle = "Tap me", actionId = "open_router")
        card(title = "Logs", subtitle = "Tap me", actionId = "open_logs")
        card(title = "Settings", subtitle = "Tap me", actionId = "open_settings")
    }

    card(title = "Add device rule", subtitle = "Validated form inputs") {
        input("name", "Device name", validators = listOf(Validator.Required(), Validator.MaxLength(32)))
        input("mac", "MAC address", placeholder = "AA:BB:CC:DD:EE:FF", validators = listOf(Validator.Required(), Validator.MacAddress))
        input("ip", "Router IP", placeholder = "192.168.1.1", default = "192.168.1.1", validators = listOf(Validator.Ipv4))
        input("minutes", "Block minutes", kind = InputKind.NUMBER, default = "30", validators = listOf(Validator.NumberRange(0, 1440)))
        toggle("notify", "Notify when blocked", description = "Post a notification on rule changes", default = true)
        button("Validate & submit", actionId = "submit_rule", submitsForm = true)
        button("Reset hint", actionId = "hint", style = ButtonStyle.TEXT)
    }

    card(title = "Account") {
        input("email", "Email", kind = InputKind.EMAIL, validators = listOf(Validator.Required(), Validator.Email))
        input("password", "Password", kind = InputKind.PASSWORD, validators = listOf(Validator.MinLength(8)))
        button("Sign in", actionId = "sign_in", style = ButtonStyle.OUTLINED, submitsForm = true)
    }
}

/** Hosts the dynamic engine and reacts to actions with a snackbar. */
@Composable
fun DynamicUiDemoScreen(onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    DemoScaffold(title = "Dynamic UI", onBack = onBack, snackbarHostState = snackbar) { modifier ->
        DynamicScreen(schema = demoSchema, modifier = modifier) { actionId, values ->
            // The schema only reports WHAT was tapped; this callback decides WHAT HAPPENS.
            val message = when (actionId) {
                "submit_rule" -> "Valid rule: ${values["name"]} / ${values["mac"]} for ${values["minutes"]} min (notify=${values["notify"]})"
                "sign_in" -> "Signing in ${values["email"]}"
                else -> "Action: $actionId"
            }
            scope.launch { snackbar.showSnackbar(message) }
        }
    }
}
