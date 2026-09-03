package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DolarApiResponse(
    @Json(name = "moneda") val moneda: String? = null,
    @Json(name = "nombre") val nombre: String? = null,
    @Json(name = "promedio") val promedio: Double? = null,
    @Json(name = "fechaActualizacion") val fechaActualizacion: String? = null,
    @Json(name = "precio") val precio: Double? = null
)

@JsonClass(generateAdapter = true)
data class BinanceTickerResponse(
    @Json(name = "symbol") val symbol: String? = null,
    @Json(name = "price") val price: String? = null
)

@JsonClass(generateAdapter = true)
data class OkxTickerResponse(
    @Json(name = "code") val code: String? = null,
    @Json(name = "msg") val msg: String? = null,
    @Json(name = "data") val data: List<OkxTickerData>? = null
)

@JsonClass(generateAdapter = true)
data class OkxTickerData(
    @Json(name = "instId") val instId: String? = null,
    @Json(name = "last") val last: String? = null,
    @Json(name = "sodUtc0") val sodUtc0: String? = null
)

@JsonClass(generateAdapter = true)
data class YadioRateResponse(
    @Json(name = "rate") val rate: Double? = null,
    @Json(name = "usd") val usd: Double? = null,
    @Json(name = "price") val price: Double? = null,
    @Json(name = "timestamp") val timestamp: Long? = null
)

@JsonClass(generateAdapter = true)
data class HistoricoRateDto(
    @Json(name = "fecha") val fecha: String? = null,
    @Json(name = "promedio") val promedio: Double? = null,
    @Json(name = "fuente") val fuente: String? = null,
    @Json(name = "moneda") val moneda: String? = null,
    @Json(name = "compra") val compra: Double? = null,
    @Json(name = "venta") val venta: Double? = null
)

