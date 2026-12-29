package com.yardimrota.app.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Streaming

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

    /** İnternetsiz rota için sokak ağı (docs/07 "Sokak ağı"). [etiket] son indirilenin ETag'i; değişmediyse 304. */
    @Streaming
    @GET("sokak-agi")
    suspend fun sokakAgi(@Header("If-None-Match") etiket: String?): Response<ResponseBody>

    /** Telsiz imza anahtarını kaydeder (docs/07 "Telsiz mesajı"). Aynı anahtar yeniden gelirse 200. */
    @POST("cihaz-anahtarlari")
    suspend fun cihazAnahtariKaydet(@Body istek: CihazAnahtarIstegi): Response<Unit>

    /** Telsiz mesajı doğrulamak için güvenilen telefon anahtarları. */
    @GET("cihaz-anahtarlari")
    suspend fun cihazAnahtarlari(): CihazAnahtarlariDto

    // Kayıt uçları: 201 yeni, 200 zaten işlendi, 4xx kalıcı hata, 5xx tekrar dene (docs/07).
    @POST("ihtiyaclar")
    suspend fun ihtiyacGonder(@Body istek: IhtiyacIstegi): Response<Unit>

    @POST("yol-kapanmalari")
    suspend fun yolKapanmasiGonder(@Body istek: YolKapanmasiIstegi): Response<Unit>

    @POST("hesaplar")
    suspend fun hesapAc(@Body istek: HesapAcmaIstegi): Response<HesapDto>

    @POST("oturumlar")
    suspend fun girisYap(@Body istek: GirisIstegi): Response<GirisYaniti>

    @GET("hesaplar/ben")
    suspend fun ben(): Response<HesapDto>

    /** Koordinatör: onay bekleyen hesaplar (durum = bekleyen / hepsi). */
    @GET("hesaplar")
    suspend fun hesaplar(@Query("durum") durum: String = "bekleyen"): Response<List<HesapDto>>

    @POST("hesaplar/{hesap_id}/onay")
    suspend fun hesapOnayla(@Path("hesap_id") hesapId: Int): Response<HesapDto>

    @POST("yol-yogunluklari")
    suspend fun yolYogunluguGonder(@Body istek: YolYogunluguIstegi): Response<Unit>

    @POST("nokta-guvenligi")
    suspend fun noktaGuvenligiGonder(@Body istek: NoktaGuvenligiIstegi): Response<Unit>

    @POST("teslimatlar")
    suspend fun teslimatGonder(@Body istek: TeslimatIstegi): Response<Unit>
}
