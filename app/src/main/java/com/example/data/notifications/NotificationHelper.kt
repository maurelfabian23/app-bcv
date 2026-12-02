package com.example.data.notifications

import com.example.data.util.AppFormatters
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
import com.example.data.local.RateEntity

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_RATE_CHANGES = "channel_rate_changes"
        const val CHANNEL_TARGET_ALERTS = "channel_target_alerts"
        const val CHANNEL_SCHEDULED_REPORTS = "channel_scheduled_reports"

        const val NOTIFICATION_ID_BCV = 1001
        const val NOTIFICATION_ID_USDT = 1002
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

            // Channel 3: Scheduled Reports (BCV 8 AM & USDT cada 2 horas)
            val scheduledChannel = NotificationChannel(
                CHANNEL_SCHEDULED_REPORTS,
                "Cotizaciones Programadas (BCV y USDT)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reporte matutino de BCV a las 8 AM y cotizaciones de USDT P2P cada 2 horas"
                enableVibration(true)
                setShowBadge(true)
            }

            notificationManager.createNotificationChannel(changesChannel)
            notificationManager.createNotificationChannel(alertsChannel)
            notificationManager.createNotificationChannel(scheduledChannel)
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
     * Envía el reporte oficial matutino de BCV (Dólar y Euro) programado para las 8:00 AM (Lunes a Viernes).
     */
    fun sendBcvMorningNotification(
        usdRate: RateEntity?,
        eurRate: RateEntity?
    ) {
        if (!hasNotificationPermission()) return
        if (usdRate == null && eurRate == null) return

        val title = "🏛️ Tasas oficiales vigentes del BCV"
        val lines = mutableListOf<String>()

        if (usdRate != null) {
            lines.add("• Dólar BCV: ${AppFormatters.price(usdRate.priceVes)} VES (${AppFormatters.percent(usdRate.changePercent)})")
        }
        if (eurRate != null) {
            lines.add("• Euro BCV: ${AppFormatters.price(eurRate.priceVes)} VES (${AppFormatters.percent(eurRate.changePercent)})")
        }

        val content = lines.joinToString("  |  ")
        val bigText = buildString {
            append("Tasas oficiales del Banco Central de Venezuela vigentes al sincronizar:\n\n")
            lines.forEach { append("$it\n") }
            append("\nTasas publicadas por el Banco Central de Venezuela. Toca para calcular o convertir.")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_SCHEDULED_REPORTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(getPendingIntent())
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_BCV, notification)
        } catch (_: Exception) {
            // Notification failed or permission revoked
        }
    }

    /**
     * Envía la actualización programada de USDT en el mercado P2P (cada 2 horas entre las 8:00 AM y las 10:00 PM).
     * Es una referencia P2P (Yadio / dólar paralelo), no el precio directo de un exchange.
     */
    fun sendUsdtScheduledNotification(usdtRate: RateEntity?) {
        if (!hasNotificationPermission()) return
        if (usdtRate == null) return

        val timeStr = AppFormatters.dateTime(System.currentTimeMillis(), "hh:mm a")

        val title = "🪙 USDT P2P · Referencia ($timeStr)"
        val lines = mutableListOf<String>()
        lines.add("• USDT P2P (ref.): ${AppFormatters.price(usdtRate.priceVes)} VES (${AppFormatters.percent(usdtRate.changePercent)})")

        val content = lines.joinToString("  |  ")
        val bigText = buildString {
            append("Referencia del mercado P2P al sincronizar ($timeStr):\n\n")
            lines.forEach { append("$it\n") }
            append("\nActualización cada 2 horas (08:00 AM a 10:00 PM). Madrugadas silenciadas.")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_SCHEDULED_REPORTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(getPendingIntent())
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_USDT, notification)
        } catch (_: Exception) {
            // Notification failed or permission revoked
        }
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
        val iconEmoji = if (isRise) "📈" else "📉"
        val actionText = if (isRise) "subió a" else "bajó a"

        val title = "$iconEmoji $currencyName $actionText ${AppFormatters.price(newPrice)} VES"
        val content = "Precio anterior: ${AppFormatters.price(oldPrice)} VES (${AppFormatters.percent(percentChange)})"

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
        } catch (_: Exception) {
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
        val content = "${alert.currencyName} $verb tu objetivo de ${AppFormatters.price(alert.targetPrice)} VES. Precio actual: ${AppFormatters.price(currentPrice)} VES."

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
        } catch (_: Exception) {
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
        } catch (_: Exception) {
            // Notification failed or permission revoked
        }
    }

    /**
     * Prueba del reporte BCV con las tasas reales guardadas. Si todavía no hay datos reales, avisa de ello
     * en lugar de mostrar precios de ejemplo.
     */
    fun sendTestBcvMorningNotification(usdRate: RateEntity?, eurRate: RateEntity?) {
        if (!hasNotificationPermission()) return
        if (usdRate == null && eurRate == null) {
            sendNoDataTestNotification()
            return
        }
        sendBcvMorningNotification(usdRate, eurRate)
    }

    /** Prueba del reporte USDT con la tasa real guardada (o aviso si aún no hay datos). */
    fun sendTestUsdtScheduledNotification(usdtRate: RateEntity?) {
        if (!hasNotificationPermission()) return
        if (usdtRate == null) {
            sendNoDataTestNotification()
            return
        }
        sendUsdtScheduledNotification(usdtRate)
    }

    private fun sendNoDataTestNotification() {
        val notification = NotificationCompat.Builder(context, CHANNEL_SCHEDULED_REPORTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Sin datos guardados todavía")
            .setContentText("Conéctate a internet y actualiza las tasas para probar este reporte con datos reales.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(getPendingIntent())
            .build()
        try {
            NotificationManagerCompat.from(context).notify(9998, notification)
        } catch (_: Exception) {
            // Notification failed or permission revoked
        }
    }
}
