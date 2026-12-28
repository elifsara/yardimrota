package com.yardimrota.app.data.remote

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object AgIstemcisi {
    /** [belirtec]: oturum varsa her isteğe `Authorization: Bearer …` eklenir (#98). */
    fun olustur(tabanUrl: String, belirtec: () -> String? = { null }): ApiServisi {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { zincir ->
                val istek = zincir.request()
                val b = belirtec()
                zincir.proceed(if (b == null) istek else istek.newBuilder().header("Authorization", "Bearer $b").build())
            }
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)   // plan üretimi ≤ 30 sn
            .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            .build()
        return Retrofit.Builder()
            .baseUrl(tabanUrl)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiServisi::class.java)
    }
}
