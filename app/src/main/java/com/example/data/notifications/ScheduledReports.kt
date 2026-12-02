package com.example.data.notifications

import com.example.data.local.RateEntity

/**
 * Entrega de los reportes programados (BCV a las 8:00 AM y USDT P2P cada 2 horas).
 *
 * Lo comparten el receptor de alarmas y el worker de reintento (cuando la alarma sonó sin conexión),
 * de modo que ambos envían exactamente el mismo reporte.
 */
object ScheduledReports {

    /**
     * Notifica el reporte correspondiente a [action] usando únicamente precios frescos ([freshRates]):
     * sin conexión no se envía un valor desactualizado presentado como si fuera actual.
     *
     * Tras notificar se fija el último precio avisado de cada tasa incluida, para que la suscripción
     * de subidas/bajadas no vuelva a avisar del mismo cambio.
     *
     * @return `true` si se envió algún reporte.
     */
    suspend fun deliver(
        action: String,
        freshRates: List<RateEntity>,
        notificationHelper: NotificationHelper,
        notificationPreferences: NotificationPreferences
    ): Boolean {
        if (!notificationHelper.hasNotificationPermission()) return false

        val settings = notificationPreferences.getSettingsSuspend().associateBy { it.currencyId }
        val ratesMap = freshRates.associateBy { it.currencyId }

        val sent: List<RateEntity> = when (action) {
            RateAlarmScheduler.ACTION_TRIGGER_BCV_ALARM -> {
                val usd = ratesMap["USD_BCV"]?.takeIf { settings["USD_BCV"]?.isEnabled ?: true }
                val eur = ratesMap["EUR_BCV"]?.takeIf { settings["EUR_BCV"]?.isEnabled ?: true }
                if (usd == null && eur == null) return false
                notificationHelper.sendBcvMorningNotification(usdRate = usd, eurRate = eur)
                listOfNotNull(usd, eur)
            }

            RateAlarmScheduler.ACTION_TRIGGER_USDT_ALARM -> {
                val usdt = ratesMap["USDT_P2P"]?.takeIf { settings["USDT_P2P"]?.isEnabled ?: true }
                    ?: return false
                notificationHelper.sendUsdtScheduledNotification(usdtRate = usdt)
                listOf(usdt)
            }

            else -> return false
        }

        sent.forEach { notificationPreferences.updateLastNotifiedPriceSuspend(it.currencyId, it.priceVes) }
        return true
    }
}
