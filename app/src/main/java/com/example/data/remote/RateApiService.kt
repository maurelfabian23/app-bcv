package com.example.data.remote

import com.example.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import java.util.concurrent.TimeUnit

interface RateApiService {
    @GET("v1/dolares/oficial")
    suspend fun getDolarOficial(): DolarApiResponse

    @GET("v1/euros/oficial")
    suspend fun getEuroOficial(): DolarApiResponse

    @GET("v1/dolares/paralelo")
    suspend fun getDolarParalelo(): DolarApiResponse

    @GET("https://api.yadio.io/rate/VES/USD")
    suspend fun getYadioRate(): YadioRateResponse

    @GET("v1/historicos/dolares/oficial")
    suspend fun getHistoricoDolarOficial(): List<HistoricoRateDto>

    @GET("v1/historicos/euros/oficial")
    suspend fun getHistoricoEuroOficial(): List<HistoricoRateDto>

    @GET("v1/historicos/dolares/paralelo")
    suspend fun getHistoricoDolarParalelo(): List<HistoricoRateDto>


    companion object {
        private const val BASE_URL = "https://ve.dolarapi.com/"

        fun create(): RateApiService {
            val clientBuilder = OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)

            // El registro de peticiones solo existe en compilaciones de depuración.
            if (BuildConfig.DEBUG) {
                clientBuilder.addInterceptor(
                    HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
                )
            }
            val client = clientBuilder.build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create())
                .build()
                .create(RateApiService::class.java)
        }
    }
}
