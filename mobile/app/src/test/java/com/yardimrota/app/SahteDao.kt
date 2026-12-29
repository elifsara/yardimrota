package com.yardimrota.app

import com.yardimrota.app.data.local.BekleyenKayit
import com.yardimrota.app.data.local.BekleyenKayitDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Room yerine bellekte çalışan DAO (birim testleri için). */
class SahteDao : BekleyenKayitDao {
    val kayitlar = MutableStateFlow<List<BekleyenKayit>>(emptyList())

    override suspend fun ekle(kayit: BekleyenKayit) {
        if (kayitlar.value.none { it.cihazKayitId == kayit.cihazKayitId }) kayitlar.value = kayitlar.value + kayit
    }
    override suspend fun gonderilecekler() = kayitlar.value.filter { it.kaliciHata == null }.sortedBy { it.olusturmaZamani }
    override fun sayiAkisi(): Flow<Int> = kayitlar.map { l -> l.count { it.kaliciHata == null } }
    override fun hataliAkisi(): Flow<List<BekleyenKayit>> = kayitlar.map { l -> l.filter { it.kaliciHata != null } }
    override suspend fun bekleyenMi(id: String) = kayitlar.value.count { it.cihazKayitId == id && it.kaliciHata == null }
    override suspend fun sil(id: String) { kayitlar.value = kayitlar.value.filterNot { it.cihazKayitId == id } }
    override suspend fun denemeArttir(id: String) = degistir(id) { it.copy(denemeSayisi = it.denemeSayisi + 1) }
    override suspend fun hataliIsaretle(id: String, hata: String) = degistir(id) { it.copy(kaliciHata = hata) }

    private fun degistir(id: String, f: (BekleyenKayit) -> BekleyenKayit) {
        kayitlar.value = kayitlar.value.map { if (it.cihazKayitId == id) f(it) else it }
    }
}
