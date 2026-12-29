package com.yardimrota.app.telsiz

import com.yardimrota.app.data.remote.SahteApiServisi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TelsizMerkeziTest {
    @get:Rule val klasor = TemporaryFolder()

    /** İki telefonun paylaştığı kayıpsız yayın. */
    private class Yayin {
        val kanallar = mutableListOf<Kanal>()
        inner class Kanal : TelsizKanali {
            val _gelenler = MutableSharedFlow<String>(extraBufferCapacity = 16)
            override val gelenler: SharedFlow<String> = _gelenler
            override val bagli: StateFlow<Boolean> = MutableStateFlow(true)
            val gonderilen = mutableListOf<String>()
            init { kanallar.add(this) }
            override suspend fun gonder(metin: String): Boolean {
                gonderilen.add(metin)
                kanallar.filter { it !== this }.forEach { it._gelenler.emit(metin) }
                return true
            }
        }
    }

    private fun TestScope.merkez(kanal: TelsizKanali, anahtar: CihazAnahtari, api: SahteApiServisi, ad: String) =
        TelsizMerkezi(kanal, anahtar, api, File(klasor.root, ad), "s1", backgroundScope, saat = { 1_798_470_000_000 },
            tekrarSayisi = 3, tekrarAraligiMs = 5_000)

    @Test
    fun saha_yayinlar_sofor_bir_kez_alir_ve_anahtarlar_dosyada_kalir() = runTest {
        val api = SahteApiServisi(0)
        val yayin = Yayin()
        val sahaKanali = yayin.Kanal(); val soforKanali = yayin.Kanal()
        val sahaAnahtari = YazilimAnahtari(); val soforAnahtari = YazilimAnahtari()
        val saha = merkez(sahaKanali, sahaAnahtari, api, "saha")
        assertTrue(saha.anahtarlariEsitle("saha"))
        val sofor = merkez(soforKanali, soforAnahtari, api, "sofor")
        assertTrue(sofor.anahtarlariEsitle("sofor"))
        runCurrent()

        saha.kapaliYolYayinla(listOf(38.677761, 39.226143))
        advanceTimeBy(20_000); runCurrent()  // backgroundScope işleri advanceUntilIdle ile beklenmez
        assertEquals(3, sahaKanali.gonderilen.size)               // kayıplı telsiz için 3 kez
        assertEquals(listOf(TelsizKapanmasi(listOf(38.67776, 39.22614), saha.cihaz, 1_798_470_000)), sofor.kapanmalar.value)

        // Şoför telefonu internetsiz yeniden açıldı: kayıtlı anahtarlarla doğrulamaya devam eder
        val yeniKanal = yayin.Kanal()
        val yeniden = merkez(yeniKanal, soforAnahtari, SahteApiServisi(0), "sofor")
        runCurrent()
        saha.kapaliYolYayinla(listOf(38.6, 39.2))
        advanceTimeBy(20_000); runCurrent()  // backgroundScope işleri advanceUntilIdle ile beklenmez
        assertEquals(1, yeniden.kapanmalar.value.size)
        assertEquals(1_798_470_001, yeniden.kapanmalar.value.single().sira)  // sıra artar
    }

    @Test
    fun taninmayan_cihaz_ve_baska_senaryo_yok_sayilir() = runTest {
        val api = SahteApiServisi(0)
        val yayin = Yayin()
        val sofor = merkez(yayin.Kanal(), YazilimAnahtari(), api, "sofor")
        sofor.anahtarlariEsitle("sofor")
        runCurrent()
        val yabanci = YazilimAnahtari()  // kaydolmamış
        sofor.al(imzala(TelsizMesaji("s1", yabanci.kimlik, 1, 1, Icerik.KapaliYol(38.6, 39.2)), yabanci))
        val kayitli = YazilimAnahtari()
        merkez(yayin.Kanal(), kayitli, api, "diger").anahtarlariEsitle("saha")
        sofor.anahtarlariEsitle("sofor")
        sofor.al(imzala(TelsizMesaji("s2", kayitli.kimlik, 1, 1, Icerik.KapaliYol(38.6, 39.2)), kayitli))
        assertEquals(emptyList<TelsizKapanmasi>(), sofor.kapanmalar.value)
        sofor.al(imzala(TelsizMesaji("s1", kayitli.kimlik, 1, 1, Icerik.KapaliYol(38.6, 39.2)), kayitli))
        assertEquals(1, sofor.kapanmalar.value.size)
    }

    @Test
    fun herkes_ekrani_listeyi_indirir_anahtarini_kaydetmez() = runTest {
        // Kübra'nın #106 incelemesi: yalnızca "Herkes" kullanan telefon telsiz kapanmalarını reddetmesin
        val api = SahteApiServisi(0)
        val yayin = Yayin()
        val sahaAnahtari = YazilimAnahtari()
        val saha = merkez(yayin.Kanal(), sahaAnahtari, api, "saha")
        saha.anahtarlariEsitle("saha")
        val herkesAnahtari = YazilimAnahtari()
        val herkes = merkez(yayin.Kanal(), herkesAnahtari, api, "herkes")
        assertTrue(herkes.anahtarlariEsitle(null))
        assertEquals(listOf(saha.cihaz), api.cihazAnahtarlari().anahtarlar.map { it.cihaz })  // yalnızca saha kayıtlı
        runCurrent()
        saha.kapaliYolYayinla(listOf(38.6, 39.2))
        advanceTimeBy(20_000); runCurrent()
        assertEquals(1, herkes.kapanmalar.value.size)
    }
}
