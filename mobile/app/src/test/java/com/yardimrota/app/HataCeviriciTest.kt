package com.yardimrota.app

import com.yardimrota.app.data.remote.HataCevirici
import org.junit.Assert.assertEquals
import org.junit.Test

class HataCeviriciTest {

    @Test
    fun bilinen_kod_baslik_ve_ayrintiyla_doner() = assertEquals(
        "Nokta bulunamadı (N99 senaryoda yok)",
        HataCevirici.kullaniciMesaji(404, """{"hata":"nokta_bulunamadi","mesaj":"N99 senaryoda yok"}""")
    )

    @Test
    fun dogrulama_hatasinin_ingilizce_ayrintisi_gosterilmez() = assertEquals(
        "Kayıt eksik veya hatalı",
        HataCevirici.kullaniciMesaji(422, """{"hata":"gecersiz_istek","mesaj":"talep.su_l: Input should be greater than or equal to 0"}""")
    )

    @Test
    fun bilinmeyen_kod_sunucu_mesajini_kullanir() = assertEquals(
        "Yeni bir kural",
        HataCevirici.kullaniciMesaji(409, """{"hata":"yeni_kod","mesaj":"Yeni bir kural"}""")
    )

    @Test
    fun json_olmayan_govde_http_koduyla_doner() {
        assertEquals("Sunucu kaydı kabul etmedi (HTTP 400)", HataCevirici.kullaniciMesaji(400, "<html>hata</html>"))
        assertEquals("Sunucu kaydı kabul etmedi (HTTP 404)", HataCevirici.kullaniciMesaji(404, null))
    }
}
