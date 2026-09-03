package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AlertDirection
import com.example.data.local.AlertEntity
import java.util.Locale

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_RATE_CHANGES = "channel_rate_changes"
        const val CHANNEL_TARGET_ALERTS = "channel_target_alerts"
    }

    init {
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Channel 1: Price changes (Alzas y Bajas)
            val changesChannel = NotificationChannel(
                CHANNEL_RATE_CHANGES,
                "Variación de Tasas (Alzas / Bajas)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones automáticas cuando una tasa sube o baja de precio"
                enableVibration(true)
                setShowBadge(true)
            }

            // Channel 2: Target Price Alerts (Límites de Precio)
            val alertsChannel = NotificationChannel(
                CHANNEL_TARGET_ALERTS,
                "Alertas de Precio Objetivo",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas cuando una divisa alcanza tu precio objetivo personalizado"
                enableVibration(true)
                setShowBadge(true)
            }

            notificationManager.createNotificationChannel(changesChannel)
            notificationManager.createNotificationChannel(alertsChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    private fun getPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getActivity(context, 0, intent, flags)
    }

    /**
     * Sends notification when a subscribed currency rate rises or drops.
     */
    fun sendRateChangeNotification(
        currencyId: String,
        currencyName: String,
        oldPrice: Double,
        newPrice: Double,
        isRise: Boolean
    ) {
        if (!hasNotificationPermission()) return

        val percentChange = if (oldPrice > 0) ((newPrice - oldPrice) / oldPrice) * 100.0 else 0.0
        val sign = if (isRise) "+" else ""
        val iconEmoji = if (isRise) "📈" else "📉"
        val actionText = if (isRise) "subió a" else "bajó a"

        val title = "$iconEmoji $currencyName $actionText ${String.format(Locale.US, "%.2f", newPrice)} VES"
        val content = "Precio anterior: ${String.format(Locale.US, "%.2f", oldPrice)} VES ($sign${String.format(Locale.US, "%.2f", percentChange)}%)"

        val notification = NotificationCompat.Builder(context, CHANNEL_RATE_CHANGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$title\n$content\nConsulta la app para más detalles y conversión."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(getPendingIntent())
            .build()

        val notificationId = currencyId.hashCode()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: Exception) {
            // Notification failed or permission revoked
        }
    }

    /**
     * Sends notification when a user custom price alert threshold is met.
     */
    fun sendTargetAlertNotification(alert: AlertEntity, currentPrice: Double) {
        if (!hasNotificationPermission()) return

        val isAbove = alert.direction == AlertDirection.ABOVE
        val verb = if (isAbove) "superó" else "cayó por debajo de"
        val title = "🎯 ¡Alerta de Precio! ${alert.currencyName}"
        val content = "${alert.currencyName} $verb tu objetivo de ${String.format(Locale.US, "%.2f", alert.targetPrice)} VES. Precio actual: ${String.format(Locale.US, "%.2f", currentPrice)} VES."

        val notification = NotificationCompat.Builder(context, CHANNEL_TARGET_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$content\n${if (alert.note.isNotEmpty()) "Nota: " + alert.note else ""}"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(getPendingIntent())
            .build()

        val notificationId = (alert.id + 1000).toInt()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: Exception) {
            // Notification failed or permission revoked
        }
    }

    /**
     * Triggers a test notification so user can verify permissions and audio/vibration.
     */
    fun sendTestNotification(currencyName: String = "Dólar BCV") {
        if (!hasNotificationPermission()) return

        val title = "🔔 Alerta de Prueba: $currencyName"
        val content = "Las notificaciones automáticas están funcionando correctamente para $currencyName."

        val notification = NotificationCompat.Builder(context, CHANNEL_RATE_CHANGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(getPendingIntent())
            .build()

        try {
            NotificationManagerCompat.from(context).notify(9999, notification)
        } catch (e: Exception) {
            // Notification failed or permission revoked
        }
    }
}
