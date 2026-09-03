package com.example.data.repository

import com.example.data.local.RateDao
import com.example.data.local.RateEntity
import com.example.data.remote.RateApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Patrón recomendado para llamadas de red concurrentes y actualización
 * transaccional en base de datos local Room.
 */
class ConcurrentRateUpdater(
    private val rateDao: RateDao,
    private val apiService: RateApiService
) {
    suspend fun fetchAndStoreConcurrently(): Result<List<RateEntity>> = withContext(Dispatchers.IO) {
        try {
            // Ejecutar llamadas de red en paralelo dentro del coroutineScope
            coroutineScope {
                val usdTask = async { runCatching { apiService.getDolarOficial() }.getOrNull() }
                val eurTask = async { runCatching { apiService.getEuroOficial() }.getOrNull() }
                val yadioTask = async { runCatching { apiService.getYadioRate() }.getOrNull() }

                val usdResponse = usdTask.await()
                val eurResponse = eurTask.await()
                val yadioResponse = yadioTask.await()

                val now = System.currentTimeMillis()
                val updatedEntities = mutableListOf<RateEntity>()

                // Mapear DTOs a entidades Room...
                usdResponse?.let {
                    val price = it.promedio ?: it.precio ?: 0.0
                    if (price > 0.0) {
                        updatedEntities.add(
                            RateEntity(
                                currencyId = "USD_BCV",
                                name = "Dólar BCV",
                                symbol = "USD",
                                priceVes = price,
                                changePercent = 0.0,
                                changeAmount = 0.0,
                                lastUpdated = now,
                                source = "Banco Central de Venezuela",
                                high24h = price,
                                low24h = price,
                                previousClose = price
                            )
                        )
                    }
                }

                if (updatedEntities.isNotEmpty()) {
                    rateDao.insertOrUpdateRates(updatedEntities)
                }

                Result.success(rateDao.getAllRatesList())
            }
        } catch (e: Exception) {
            // Fallback transparente al caché local
            val cached = rateDao.getAllRatesList()
            if (cached.isNotEmpty()) Result.success(cached) else Result.failure(e)
        }
    }
}

