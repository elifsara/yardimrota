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

    @POST("ihtiyaclar")
    suspend fun ihtiyacGonder(@Body istek: IhtiyacIstegi): Response<Unit>

    @POST("yol-kapanmalari")
    suspend fun yolKapanmasiGonder(@Body istek: YolKapanmasiIstegi): Response<Unit>

    @GET("planlar/{planId}/araclar/{aracId}/rota")
    suspend fun rota(@Path("planId") planId: String, @Path("aracId") aracId: String): RotaDto

    @POST("teslimatlar")
    suspend fun teslimatGonder(@Body istek: TeslimatIstegi): Response<Unit>
}
