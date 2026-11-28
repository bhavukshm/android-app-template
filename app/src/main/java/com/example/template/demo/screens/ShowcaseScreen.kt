package com.example.template.demo.screens

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.template.core.ui.showcase.ComponentShowcase
import com.example.template.demo.components.DemoScaffold

/** Wraps core/ui ComponentShowcase in a Scaffold that owns the snackbar host. */
@Composable
fun ShowcaseScreen(onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    DemoScaffold(title = "Component showcase", onBack = onBack, snackbarHostState = snackbar) { modifier ->
        ComponentShowcase(snackbarHostState = snackbar, modifier = modifier)
    }
}
