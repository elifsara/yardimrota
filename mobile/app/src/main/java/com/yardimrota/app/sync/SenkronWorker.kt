package com.yardimrota.app.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Bekleyen kayıtları sunucuya gönderir. İnternet gelince WorkManager çalıştırır.
 *
 * TODO (İP-4, H6):
 *  - dao.hepsi() ile kayıtları sırayla al
 *  - Türe göre JSON'u ilgili DTO'ya çevirip ApiServisi ile gönder
 *  - 2xx (veya sunucu "zaten işlendi" derse) → dao.sil(id); ağ hatası → Result.retry()
 *  - Kabul testi: docs/06-test-plani.md T4 (uçak modunda 20 kayıt, sunucuda 20 kayıt)
 */
class SenkronWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return Result.success()
    }
}

object SenkronPlanlayici {
    private const val IS_ADI = "bekleyen-kayit-senkron"

    fun planla(context: Context) {
        val istek = OneTimeWorkRequestBuilder<SenkronWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(IS_ADI, ExistingWorkPolicy.APPEND_OR_REPLACE, istek)
    }
}
