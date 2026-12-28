package com.yardimrota.app.oturum

import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.ui.koordinator.KoordinatorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Koordinatör onay ekranı (#98): bekleyenler listelenir, onaylanan listeden çıkar. */
@OptIn(ExperimentalCoroutinesApi::class)
class KoordinatorTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun kur() = Dispatchers.setMain(dispatcher)
    @After fun bitir() = Dispatchers.resetMain()

    @Test
    fun onaylanan_hesap_listeden_cikar_yenileyince_geri_gelmez() = runTest(dispatcher) {
        val api = SahteApiServisi(gecikmeMs = 0)
        val vm = KoordinatorViewModel(api)
        advanceUntilIdle()
        assertEquals(listOf("saha.ornek", "sofor.ornek"), vm.durum.value.bekleyenler.map { it.kullaniciAdi })
        vm.onayla(vm.durum.value.bekleyenler.first())
        advanceUntilIdle()
        assertEquals("saha.ornek onaylandı", vm.durum.value.mesaj)
        assertNull(vm.durum.value.hata)
        vm.yenile()
        advanceUntilIdle()
        assertEquals(listOf("sofor.ornek"), vm.durum.value.bekleyenler.map { it.kullaniciAdi })
    }
}
