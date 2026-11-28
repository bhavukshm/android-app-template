package com.example.template.core.notifications

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * State holder for the POST_NOTIFICATIONS runtime permission, usable from any composable.
 *
 * Legacy mapping: replaces `ActivityCompat.requestPermissions(...)` + overriding
 * `onRequestPermissionsResult()` in your Activity. Compose uses the Activity Result API instead,
 * via `rememberLauncherForActivityResult`, and keeps the result in Compose state.
 */
@Stable
class NotificationPermissionState internal constructor(
    private val context: Context,
    private val launch: () -> Unit,
) {
    /** True once granted. Observable: reading it in a composable recomposes on change. */
    var isGranted by mutableStateOf(checkGranted(context))
        internal set

    /**
     * True if the system recommends showing an explanation first (user denied once).
     * After a second denial Android stops showing the dialog: use [openAppSettings] instead.
     */
    var shouldShowRationale by mutableStateOf(false)
        internal set

    /** True after we asked at least once in this session (lets the UI switch to "open settings"). */
    var hasRequested by mutableStateOf(false)
        internal set

    /** Shows the system permission dialog (no-op if already granted). */
    fun request() {
        if (isGranted) return
        hasRequested = true
        launch()
    }

    /** Opens this app's notification settings page — the only path after a permanent denial. */
    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    internal fun refresh() {
        isGranted = checkGranted(context)
        shouldShowRationale = context.findActivity()?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
        } ?: false
    }

    internal companion object {
        fun checkGranted(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
    }
}

/**
 * Creates and remembers a [NotificationPermissionState].
 * Re-checks on every ON_RESUME so returning from system Settings updates the UI.
 *
 * ```kotlin
 * val permission = rememberNotificationPermissionState()
 * if (!permission.isGranted) Button(onClick = permission::request) { Text("Enable notifications") }
 * ```
 */
@Composable
fun rememberNotificationPermissionState(onResult: (granted: Boolean) -> Unit = {}): NotificationPermissionState {
    val context = LocalContext.current
    // Holder so the launcher callback can reach the state object created afterwards.
    val stateHolder = remember { arrayOfNulls<NotificationPermissionState>(1) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        stateHolder[0]?.refresh()
        onResult(granted)
    }

    val state = remember(context) {
        NotificationPermissionState(context) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
    stateHolder[0] = state

    // Lifecycle-aware effect: runs on ON_RESUME (e.g. coming back from Settings).
    LifecycleResumeEffect(state) {
        state.refresh()
        onPauseOrDispose { }
    }
    return state
}

/** Walks the ContextWrapper chain to find the hosting Activity (LocalContext may be wrapped). */
internal fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
