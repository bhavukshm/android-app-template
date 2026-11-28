package com.example.template.demo.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.template.demo.screens.DatabaseDemoScreen
import com.example.template.demo.screens.DynamicUiDemoScreen
import com.example.template.demo.screens.HomeScreen
import com.example.template.demo.screens.NetworkDemoScreen
import com.example.template.demo.screens.ShowcaseScreen
import com.example.template.demo.screens.WebhookDemoScreen
import kotlinx.serialization.Serializable

/**
 * Type-safe routes (Navigation 2.8+): each destination is a @Serializable object/class.
 * Arguments become constructor properties, e.g. `@Serializable data class Detail(val id: Long)`,
 * read back with `backStackEntry.toRoute<Detail>()`.
 *
 * Legacy mapping: replaces res/navigation/nav_graph.xml + Safe Args.
 */
@Serializable object HomeRoute
@Serializable object DynamicUiRoute
@Serializable object ShowcaseRoute
@Serializable object NetworkRoute
@Serializable object WebhookRoute
@Serializable object DatabaseRoute

/** The navigation graph (legacy: NavHostFragment + nav_graph.xml). */
@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = HomeRoute) {
        composable<HomeRoute> { HomeScreen(onNavigate = { route -> navController.navigate(route) }) }
        composable<DynamicUiRoute> { DynamicUiDemoScreen(onBack = back) }
        composable<ShowcaseRoute> { ShowcaseScreen(onBack = back) }
        composable<NetworkRoute> { NetworkDemoScreen(onBack = back) }
        composable<WebhookRoute> { WebhookDemoScreen(onBack = back) }
        composable<DatabaseRoute> { DatabaseDemoScreen(onBack = back) }
    }
}
