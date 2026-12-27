package com.yardimrota.app.data.repo

import com.google.gson.Gson
import com.yardimrota.app.data.local.Onbellek
import com.yardimrota.app.data.local.OnbellekDao
import com.yardimrota.app.data.remote.AktifPlanDto
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.SenaryoDto
import retrofit2.HttpException
import java.io.IOException

/** Veri ve nereden geldiği. [onbellekten] true ise [zaman] verinin sunucudan alındığı an (ms). */
data class Kaynakli<T>(val veri: T, val onbellekten: Boolean, val zaman: Long)

/**
 * Okuma uçlarını önbellekle sarar: başarılı yanıt Room'a yazılır, ağ yoksa (veya sunucu 5xx)
 * son yanıt döner. 4xx (ör. plan_yok) önbelleğe düşmez, çünkü sunucu "yok" diyorsa eski veri yanıltır.
 */
class OnbellekliVeri(
    private val api: ApiServisi,
    private val dao: OnbellekDao,
    private val gson: Gson = Gson(),
    private val simdi: () -> Long = System::currentTimeMillis
) {
    suspend fun senaryo(senaryoId: String): Kaynakli<SenaryoDto> =
        getir("senaryo/$senaryoId", SenaryoDto::class.java) { api.senaryo(senaryoId) }

    suspend fun aktifPlan(senaryoId: String): Kaynakli<AktifPlanDto> =
        getir("aktif-plan/$senaryoId", AktifPlanDto::class.java) { api.aktifPlan(senaryoId) }

    suspend fun rota(planId: String, aracId: String): Kaynakli<RotaDto> =
        getir("rota/$planId/$aracId", RotaDto::class.java) { api.rota(planId, aracId) }

    /** Bu cihazda teslim edildi denen duraklar (plan ve araç için). Ekran yeniden açılınca kaybolmasın (#60). */
    suspend fun teslimler(planId: String, aracId: String): Set<String> =
        dao.oku(teslimAnahtari(planId, aracId))?.let { gson.fromJson(it.json, Array<String>::class.java).toSet() }.orEmpty()

    suspend fun teslimEkle(planId: String, aracId: String, noktaId: String) {
        val yeni = teslimler(planId, aracId) + noktaId
        dao.yaz(Onbellek(teslimAnahtari(planId, aracId), gson.toJson(yeni.sorted()), simdi()))
    }

    private fun teslimAnahtari(planId: String, aracId: String) = "teslim/$planId/$aracId"

    private suspend fun <T> getir(anahtar: String, sinif: Class<T>, agdan: suspend () -> T): Kaynakli<T> {
        try {
            val veri = agdan()
            val an = simdi()
            dao.yaz(Onbellek(anahtar, gson.toJson(veri), an))
            return Kaynakli(veri, onbellekten = false, zaman = an)
        } catch (e: Exception) {
            val agHatasi = e is IOException || (e is HttpException && e.code() >= 500)
            val eski = if (agHatasi) dao.oku(anahtar) else null
            if (eski == null) throw e
            return Kaynakli(gson.fromJson(eski.json, sinif), onbellekten = true, zaman = eski.zaman)
        }
    }
}
