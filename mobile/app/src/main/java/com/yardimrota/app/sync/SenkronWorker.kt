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
import com.yardimrota.app.YardimRotaApp
import java.util.concurrent.TimeUnit

/** İnternet gelince WorkManager çalıştırır; işi [Senkronizator] yapar. */
class SenkronWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as YardimRotaApp
        val sonuc = Senkronizator(app.veritabani.bekleyenKayitDao(), app.api).calistir()
        return if (sonuc.tekrarDenenmeli) Result.retry() else Result.success()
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
