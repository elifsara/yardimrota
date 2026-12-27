package com.yardimrota.app.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** Sunucu uç noktaları. Kaynak: docs/07-api-sozlesmesi.md */
interface ApiServisi {

    @GET("saglik")
    suspend fun saglik(): Map<String, String>

    @GET("senaryolar/{senaryoId}")
    suspend fun senaryo(@Path("senaryoId") senaryoId: String): SenaryoDto

    @GET("senaryolar/{senaryoId}/aktif-plan")
    suspend fun aktifPlan(@Path("senaryoId") senaryoId: String): AktifPlanDto

    @GET("planlar/{planId}/araclar/{aracId}/rota")
    suspend fun rota(@Path("planId") planId: String, @Path("aracId") aracId: String): RotaDto

    // Kayıt uçları: 201 yeni, 200 zaten işlendi, 4xx kalıcı hata, 5xx tekrar dene (docs/07).
    @POST("ihtiyaclar")
    suspend fun ihtiyacGonder(@Body istek: IhtiyacIstegi): Response<Unit>

    @POST("yol-kapanmalari")
    suspend fun yolKapanmasiGonder(@Body istek: YolKapanmasiIstegi): Response<Unit>

    @POST("teslimatlar")
    suspend fun teslimatGonder(@Body istek: TeslimatIstegi): Response<Unit>
}
