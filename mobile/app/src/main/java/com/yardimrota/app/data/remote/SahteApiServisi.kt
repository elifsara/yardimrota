package com.yardimrota.app.data.remote

import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response
import java.util.concurrent.ConcurrentHashMap

/**
 * Sunucu hazır olana kadar (H3–H5) ekranların kullandığı sahte API.
 * Veriler data/senaryolar/ornek-mini.json ile aynı, 2 araç eklendi.
 * Aynı cihaz_kayit_id ikinci kez gelirse 200 döner (gerçek sunucu kuralı, docs/07).
 */
class SahteApiServisi(private val gecikmeMs: Long = 400) : ApiServisi {

    /** Gelen kayıtlar (test ve hata ayıklama için). */
    val alinanKayitlar = ConcurrentHashMap<String, Any>()

    private val senaryo = SenaryoDto(
        id = "ornek",
        ad = "Biçim örneği (sahte veri)",
        yolAgi = "sokak",
        depolar = listOf(DepoDto("D1", "Merkez depo", listOf(38.6748, 39.2225))),
        ihtiyacNoktalari = listOf(
            IhtiyacNoktasiDto("N01", "Toplanma alanı 1", listOf(38.6810, 39.2260), 120, "kritik",
                Miktarlar(360.0, 24.0, 120.0, 6.0)),
            IhtiyacNoktasiDto("N02", "Toplanma alanı 2", listOf(38.6690, 39.2350), 80, "yuksek",
                Miktarlar(240.0, 16.0, 80.0, 4.0), sonBildirim = "2027-02-01T10:15:00+03:00"),
            IhtiyacNoktasiDto("N03", "Toplanma alanı 3", listOf(38.6600, 39.2100), 60, "normal",
                Miktarlar(180.0, 12.0, 60.0, 3.0))
        ),
        araclar = listOf(AracDto("A1", "D1", 1500.0, plaka = "00 TMS 01"), AracDto("A2", "D1", 1000.0, plaka = "00 TMS 02"))
    )

    private val rotalar = mapOf(
        "A1" to RotaDto(
            planId = "p-sahte", aracId = "A1", toplamKm = 6.8,
            duraklar = listOf(
                DurakDto(1, "N01", listOf(38.6810, 39.2260), 12.0, Miktarlar(360.0, 24.0, 120.0, 6.0), emptyList()),
                // N01–N02 yolu kapalı varsayımı: araç depo üzerinden dolaşır (#28)
                DurakDto(2, "N02", listOf(38.6690, 39.2350), 31.0, Miktarlar(240.0, 16.0, 80.0, 4.0),
                    gecilecekNoktalar = listOf(GecisNoktasiDto("D1", listOf(38.6748, 39.2225))))
            )
        ),
        "A2" to RotaDto(
            planId = "p-sahte", aracId = "A2", toplamKm = 4.1,
            duraklar = listOf(
                DurakDto(1, "N03", listOf(38.6600, 39.2100), 15.0, Miktarlar(180.0, 12.0, 60.0, 3.0))
            )
        )
    )

    override suspend fun saglik(): Map<String, String> = mapOf("durum" to "ayakta (sahte)")

    override suspend fun senaryo(senaryoId: String): SenaryoDto { delay(gecikmeMs); return senaryo }

    override suspend fun aktifPlan(senaryoId: String): AktifPlanDto {
        delay(gecikmeMs)
        return AktifPlanDto("p-sahte", surum = 1, aracIdleri = rotalar.keys.toList())
    }

    override suspend fun rota(planId: String, aracId: String): RotaDto {
        delay(gecikmeMs)
        return rotalar[aracId] ?: error("Sahte API: $aracId için rota yok")
    }

    /** Sahte sunucuda sokak ağı yok: telefon internetsiz rota hesaplamaz, sunucunun rotasını kullanır. */
    override suspend fun sokakAgi(etiket: String?): Response<ResponseBody> =
        Response.error(404, "{\"hata\":\"sokak_agi_yok\"}".toResponseBody("application/json".toMediaType()))

    private val anahtarlar = ConcurrentHashMap<String, CihazAnahtariDto>()

    override suspend fun cihazAnahtariKaydet(istek: CihazAnahtarIstegi): Response<Unit> {
        delay(gecikmeMs)
        val kimlik = com.yardimrota.app.telsiz.cihazKimligi(java.util.Base64.getDecoder().decode(istek.acikAnahtar))
        val yeni = anahtarlar.put(kimlik, CihazAnahtariDto(kimlik, istek.rol, istek.acikAnahtar)) == null
        return Response.success(if (yeni) 201 else 200, Unit)
    }

    override suspend fun cihazAnahtarlari(): CihazAnahtarlariDto {
        delay(gecikmeMs)
        return CihazAnahtarlariDto(anahtarlar.values.sortedBy { it.cihaz })
    }

    override suspend fun noktaGuvenligiGonder(istek: NoktaGuvenligiIstegi): Response<Unit> {
        delay(gecikmeMs)
        return Response.success(201, Unit)
    }

    override suspend fun ihtiyacGonder(istek: IhtiyacIstegi) = kaydet(istek.cihazKayitId, istek)
    override suspend fun yolKapanmasiGonder(istek: YolKapanmasiIstegi) = kaydet(istek.cihazKayitId, istek)
    override suspend fun teslimatGonder(istek: TeslimatIstegi) = kaydet(istek.cihazKayitId, istek)
    // Sahte sunucuda hesaplar bellekte durur ve hemen onaylı sayılır (gösterim için; gerçek sunucuda koordinatör onaylar).
    private val hesaplar = java.util.concurrent.ConcurrentHashMap<String, Pair<String, HesapDto>>()

    override suspend fun hesapAc(istek: HesapAcmaIstegi): Response<HesapDto> {
        delay(gecikmeMs)
        val hesap = HesapDto(hesaplar.size + 2, istek.kullaniciAdi, istek.rol, onayli = true, ad = istek.ad,
            kurulus = istek.kurulus, plaka = istek.plaka, aracTuru = istek.aracTuru, kapasiteKg = istek.kapasiteKg,
            gorevBolgesi = istek.gorevBolgesi)
        if (hesaplar.putIfAbsent(istek.kullaniciAdi, istek.parola to hesap) != null) {
            return Response.error(409, """{"hata":"kullanici_adi_alinmis","mesaj":"${istek.kullaniciAdi} kullanılıyor"}"""
                .toResponseBody("application/json".toMediaType()))
        }
        return Response.success(201, hesap)
    }

    override suspend fun girisYap(istek: GirisIstegi): Response<GirisYaniti> {
        delay(gecikmeMs)
        val (parola, hesap) = hesaplar[istek.kullaniciAdi]
            ?: (istek.parola to HesapDto(1, istek.kullaniciAdi, when {
                    istek.kullaniciAdi == "koordinator" -> "koordinator"
                    "sofor" in istek.kullaniciAdi -> "sofor"
                    else -> "saha"
                }, true,
                ad = "Örnek hesap (temsili)",
                plaka = "00 TMS 01".takeIf { "sofor" in istek.kullaniciAdi }))  // önceden açılmamış ad: örnek hesap
        if (parola != istek.parola) {
            return Response.error(401, """{"hata":"giris_hatali","mesaj":"Kullanıcı adı ya da parola yanlış"}"""
                .toResponseBody("application/json".toMediaType()))
        }
        return Response.success(201, GirisYaniti("sahte-belirtec", hesap))
    }

    // Sahte sunucuda onay bekleyen örnek hesaplar: koordinatör ekranı gösterimde boş kalmasın.
    private val bekleyenler = java.util.concurrent.CopyOnWriteArrayList(listOf(
        HesapDto(101, "saha.ornek", "saha", false, ad = "Örnek görevli (temsili)", kurulus = "Kurum B (temsili)", gorevBolgesi = "Bölge 2"),
        HesapDto(102, "sofor.ornek", "sofor", false, ad = "Örnek şoför (temsili)", kurulus = "Kurum A (temsili)",
            plaka = "00 TMS 02", aracTuru = "kamyonet", kapasiteKg = 1500.0)
    ))

    override suspend fun hesaplar(durum: String): Response<List<HesapDto>> {
        delay(gecikmeMs)
        return Response.success(bekleyenler.filter { !it.onayli })
    }

    override suspend fun hesapOnayla(hesapId: Int): Response<HesapDto> {
        delay(gecikmeMs)
        val i = bekleyenler.indexOfFirst { it.hesapId == hesapId }
        if (i < 0) return Response.error(404, """{"hata":"hesap_bulunamadi","mesaj":"$hesapId yok"}""".toResponseBody("application/json".toMediaType()))
        val h = bekleyenler[i].copy(onayli = true)
        bekleyenler[i] = h
        return Response.success(h)
    }

    override suspend fun ben(): Response<HesapDto> = Response.error(401, "{}".toResponseBody("application/json".toMediaType()))

    override suspend fun yolYogunluguGonder(istek: YolYogunluguIstegi) = kaydet(istek.cihazKayitId, istek)

    private suspend fun kaydet(id: String, govde: Any): Response<Unit> {
        delay(gecikmeMs)
        val yeni = alinanKayitlar.putIfAbsent(id, govde) == null
        return if (yeni) Response.success(201, Unit) else Response.success(200, Unit)
    }
}
