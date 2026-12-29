package com.yardimrota.app.data.remote

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.withLock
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
class SahteApiServisi(
    private val gecikmeMs: Long = 400,
    /**
     * Hesap veritabanı (gösterim hesapları + telefonda açılanlar). Verilirse giriş gerçekteki gibi denetlenir:
     * bilinmeyen ad ya da yanlış parola `giris_hatali`, yeni hesap onaysız başlar. Verilmezse (birim testleri)
     * her ad kabul edilir ve hesaplar bellekte kalır.
     */
    private val hesapDeposu: SahteHesaplar? = null,
    /** Gömülü sokak ağı (açık JSON; Android paketleyicisi .gz varlığı açıp `sokak_agi.json` adıyla koyar). Verilirse gösterimde harita açık yoldan hesaplar; dosyayı elle kopyalamak gerekmez. */
    private val sokakAgiAc: (() -> java.io.InputStream)? = null
) : ApiServisi {

    /** Gelen kayıtlar (test ve hata ayıklama için). */
    val alinanKayitlar = ConcurrentHashMap<String, Any>()

    private val senaryo = SenaryoDto(
        id = "ornek",
        ad = "Deprem sonrası ilk gün (gösterim)",
        yolAgi = "sokak",
        depolar = listOf(DepoDto("D1", "Merkez yardım deposu", listOf(38.6748, 39.2225))),
        ihtiyacNoktalari = listOf(
            IhtiyacNoktasiDto("N01", "Çınarlı Park toplanma alanı", listOf(38.6810, 39.2260), 120, "kritik",
                Miktarlar(360.0, 24.0, 120.0, 6.0)),
            IhtiyacNoktasiDto("N02", "Okul bahçesi toplanma alanı", listOf(38.6690, 39.2350), 80, "yuksek",
                Miktarlar(240.0, 16.0, 80.0, 4.0), sonBildirim = "2027-02-01T10:15:00+03:00"),
            IhtiyacNoktasiDto("N03", "Yeşilvadi spor sahası", listOf(38.6600, 39.2100), 60, "normal",
                Miktarlar(180.0, 12.0, 60.0, 3.0))
        ),
        araclar = listOf(AracDto("A1", "D1", 1500.0, hizKmsa = 30.0, plaka = "23 AEK 147"), AracDto("A2", "D1", 1000.0, hizKmsa = 30.0, plaka = "23 BH 6021")),
        // Herkese açık ekran (#97): S1'deki konumlar, uydurma adlar
        onemliYerler = listOf(
            OnemliYerDto("H1", "Merkez Hastanesi", "hastane", listOf(38.680297, 39.224543), durum = "acik"),
            OnemliYerDto("H2", "Doğu Hastanesi", "hastane", listOf(38.6665, 39.259421), durum = "acik"),
            OnemliYerDto("H3", "Batı Sağlık Merkezi", "hastane", listOf(38.675249, 39.171564), durum = "bilinmiyor"),
            OnemliYerDto("K1", "Merkez Karakolu", "karakol", listOf(38.669287, 39.233559), durum = "acik"),
            OnemliYerDto("K2", "Kuzey Karakolu", "karakol", listOf(38.690753, 39.261506), durum = "acik"),
            OnemliYerDto("K3", "Güney Karakolu", "karakol", listOf(38.667705, 39.209264), durum = "bilinmiyor")
        )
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

    /** Sokak ağı verildiyse bir kez okunur; örnek rotalar sokaklar üzerinden hesaplanır (düz çizgi değil). */
    private val sokakRotalari = kotlinx.coroutines.sync.Mutex()
    private var sokakliRotalar: Map<String, RotaDto>? = null

    private suspend fun sokakli(): Map<String, RotaDto>? {
        val ac = sokakAgiAc ?: return null
        return sokakRotalari.withLock {
            sokakliRotalar ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching {
                    val ag = ac().use { com.yardimrota.app.rota.SokakAgi.oku(it) }
                    // Değişiklik yokken duraklariDegistir rotayı sokaklarla, öncelik sırasıyla baştan hesaplar
                    rotalar.mapValues { (_, r) ->
                        com.yardimrota.app.rota.CevrimdisiRota.duraklariDegistir(ag, senaryo, r, emptyList(), emptySet(), emptySet())
                    }
                }.getOrNull()
            }.also { sokakliRotalar = it }
        }
    }

    override suspend fun rota(planId: String, aracId: String): RotaDto {
        delay(gecikmeMs)
        return sokakli()?.get(aracId) ?: rotalar[aracId] ?: error("Sahte API: $aracId için rota yok")
    }

    /** Sokak ağı verilmediyse (birim testleri) yok: telefon internetsiz rota hesaplamaz, sunucunun rotasını kullanır. */
    override suspend fun sokakAgi(etiket: String?): Response<ResponseBody> {
        val ac = sokakAgiAc
            ?: return Response.error(404, "{\"hata\":\"sokak_agi_yok\"}".toResponseBody("application/json".toMediaType()))
        if (etiket == SOKAK_AGI_ETIKETI) return Response.error(304, "".toResponseBody(null))
        val json = ac().use { it.readBytes() }
        return Response.success(json.toResponseBody("application/json".toMediaType()), okhttp3.Headers.headersOf("ETag", SOKAK_AGI_ETIKETI))
    }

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

    /** Son giriş yapan hesap; `GET /ben` bunu döner (sahte sunucuda tek telefon var). */
    @Volatile private var oturumdaki: String? = null

    private fun girisHatali(): Response<GirisYaniti> =
        Response.error(401, """{"hata":"giris_hatali","mesaj":"Kullanıcı adı ya da parola yanlış"}"""
            .toResponseBody("application/json".toMediaType()))

    override suspend fun hesapAc(istek: HesapAcmaIstegi): Response<HesapDto> {
        delay(gecikmeMs)
        hesapDeposu?.let { d ->
            val h = d.ac(istek) ?: return Response.error(409,
                """{"hata":"kullanici_adi_alinmis","mesaj":"${istek.kullaniciAdi} kullanılıyor"}""".toResponseBody("application/json".toMediaType()))
            return Response.success(201, h)
        }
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
        hesapDeposu?.let { d ->
            val h = d.giris(istek.kullaniciAdi, istek.parola) ?: return girisHatali()
            oturumdaki = h.kullaniciAdi
            return Response.success(201, GirisYaniti("sahte-belirtec", h))
        }
        val (parola, hesap) = hesaplar[istek.kullaniciAdi]
            ?: (istek.parola to HesapDto(1, istek.kullaniciAdi, when {
                    istek.kullaniciAdi == "koordinator" -> "koordinator"
                    "sofor" in istek.kullaniciAdi -> "sofor"
                    else -> "saha"
                }, true,
                ad = "Örnek hesap",
                plaka = "23 AEK 147".takeIf { "sofor" in istek.kullaniciAdi }))  // önceden açılmamış ad: örnek hesap
        if (parola != istek.parola) return girisHatali()
        return Response.success(201, GirisYaniti("sahte-belirtec", hesap))
    }

    // Sahte sunucuda onay bekleyen örnek hesaplar: koordinatör ekranı gösterimde boş kalmasın.
    private val bekleyenler = java.util.concurrent.CopyOnWriteArrayList(listOf(
        HesapDto(101, "saha.ornek", "saha", false, ad = "Fatma Yıldız", kurulus = "Arama Kurtarma Gönüllüleri", gorevBolgesi = "Bölge 2"),
        HesapDto(102, "sofor.ornek", "sofor", false, ad = "Okan Aksoy", kurulus = "Gönüllü Nakliyeciler",
            plaka = "23 HN 773", aracTuru = "kamyonet", kapasiteKg = 1500.0)
    ))

    override suspend fun hesaplar(durum: String): Response<List<HesapDto>> {
        delay(gecikmeMs)
        hesapDeposu?.let { return Response.success(it.bekleyenler()) }
        return Response.success(bekleyenler.filter { !it.onayli })
    }

    override suspend fun hesapOnayla(hesapId: Int): Response<HesapDto> {
        delay(gecikmeMs)
        hesapDeposu?.let { d ->
            return d.onayla(hesapId)?.let { Response.success(it) }
                ?: Response.error(404, """{"hata":"hesap_bulunamadi","mesaj":"$hesapId yok"}""".toResponseBody("application/json".toMediaType()))
        }
        val i = bekleyenler.indexOfFirst { it.hesapId == hesapId }
        if (i < 0) return Response.error(404, """{"hata":"hesap_bulunamadi","mesaj":"$hesapId yok"}""".toResponseBody("application/json".toMediaType()))
        val h = bekleyenler[i].copy(onayli = true)
        bekleyenler[i] = h
        return Response.success(h)
    }

    override suspend fun ben(): Response<HesapDto> {
        delay(gecikmeMs)
        val h = oturumdaki?.let { hesapDeposu?.hesap(it) }
        return if (h != null) Response.success(h) else Response.error(401, "{}".toResponseBody("application/json".toMediaType()))
    }

    override suspend fun yolYogunluguGonder(istek: YolYogunluguIstegi) = kaydet(istek.cihazKayitId, istek)

    private suspend fun kaydet(id: String, govde: Any): Response<Unit> {
        delay(gecikmeMs)
        val yeni = alinanKayitlar.putIfAbsent(id, govde) == null
        return if (yeni) Response.success(201, Unit) else Response.success(200, Unit)
    }

    private companion object {
        const val SOKAK_AGI_ETIKETI = "\"sahte-1\""
    }
}
