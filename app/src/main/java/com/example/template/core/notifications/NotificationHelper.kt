package com.example.template.core.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicInteger

/**
 * NotificationHelper: creates channels and posts notifications. No dependency on app resources, so
 * this file can be dropped into any project.
 *
 * Channels (Android 8+) are created once (idempotent) — call [createChannels] in Application.onCreate().
 *  - [CHANNEL_ALERTS]: IMPORTANCE_HIGH -> heads-up banner + sound (webhook alerts).
 *  - [CHANNEL_SERVICE]: IMPORTANCE_LOW -> silent, for the foreground-service "running" notification.
 *
 * ```kotlin
 * NotificationHelper(context, smallIcon = R.drawable.ic_notification).showAlert("Hi", "From webhook")
 * ```
 *
 * @param smallIcon status-bar icon. Must be a monochrome (white on transparent) drawable.
 */
class NotificationHelper(
    private val context: Context,
    @DrawableRes private val smallIcon: Int = android.R.drawable.ic_dialog_info,
) {
    private val manager: NotificationManager = context.getSystemService(NotificationManager::class.java)

    /** Registers both channels. Safe to call repeatedly; the user's per-channel settings are kept. */
    fun createChannels() {
        val alerts = NotificationChannel(CHANNEL_ALERTS, "Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "High-priority alerts from webhooks and remote events"
            enableVibration(true)
        }
        val service = NotificationChannel(CHANNEL_SERVICE, "Background service", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shows while the webhook listener is running"
            setShowBadge(false)
        }
        manager.createNotificationChannels(listOf(alerts, service))
    }

    /**
     * True if we may post notifications: runtime permission granted (Android 13+) AND the user hasn't
     * disabled notifications for the app in system settings.
     */
    fun canPostNotifications(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED && manager.areNotificationsEnabled()

    /**
     * Posts a high-priority alert. Tapping it opens the app's launcher activity.
     * @return the notification id, or null if notifications aren't allowed (silently skipped).
     */
    fun showAlert(title: String, message: String, id: Int = nextId.getAndIncrement()): Int? {
        if (!canPostNotifications()) return null
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message)) // expandable long text
            .setPriority(NotificationCompat.PRIORITY_HIGH)                 // pre-O devices; channel wins on 8+
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(launchAppPendingIntent())
            .build()
        // try/catch: the user can revoke the permission at any moment (also satisfies Lint's MissingPermission).
        return try {
            manager.notify(id, notification)
            id
        } catch (e: SecurityException) {
            null
        }
    }

    /**
     * Builds the ongoing notification required by `startForeground()`.
     * Foreground-service notifications are shown even without POST_NOTIFICATIONS on Android 14
     * (they appear in the Task Manager drawer), so no permission check here.
     *
     * @param stopIntent optional PendingIntent for a "Stop" action button.
     */
    fun buildServiceNotification(title: String, text: String, stopIntent: PendingIntent? = null): Notification =
        NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(launchAppPendingIntent())
            .apply { if (stopIntent != null) addAction(0, "Stop", stopIntent) }
            .build()

    /** Replaces an existing notification (e.g. update the service status text). */
    fun update(id: Int, notification: Notification) {
        try {
            manager.notify(id, notification)
        } catch (e: SecurityException) {
            // Permission revoked; nothing to update.
        }
    }

    fun cancel(id: Int) = manager.cancel(id)

    /** PendingIntent that opens the app's launcher activity — no hard-coded Activity class. */
    private fun launchAppPendingIntent(): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            ?: return null
        // FLAG_IMMUTABLE is mandatory for PendingIntents since Android 12.
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        const val CHANNEL_ALERTS = "alerts_high_priority"
        const val CHANNEL_SERVICE = "background_service"

        /** Reserved id for the foreground-service notification. */
        const val SERVICE_NOTIFICATION_ID = 1001

        /** Alert ids start above the reserved range. Shared across helper instances. */
        private val nextId = AtomicInteger(2000)
    }
}
