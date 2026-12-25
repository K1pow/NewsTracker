package com.group6.newstracker.data.remote

import java.time.Duration
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

object NetworkFactory {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun createApi(
        baseUrl: String,
        apiKey: String,
        callTimeout: Duration = Duration.ofSeconds(20),
    ): GNewsApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(Duration.ofSeconds(10))
            .readTimeout(Duration.ofSeconds(15))
            .callTimeout(callTimeout)
            .addInterceptor { chain ->
                // Ключ идёт в заголовке, а не в адресе: адреса часто попадают в логи.
                val request = chain.request().newBuilder()
                    .header("X-Api-Key", apiKey)
                    .build()
                chain.proceed(request)
            }
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GNewsApi::class.java)
    }
}
