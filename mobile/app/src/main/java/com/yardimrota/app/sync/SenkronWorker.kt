package com.yardimrota.app.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.yardimrota.app.YardimRotaApp
import java.util.concurrent.TimeUnit

/** İnternet gelince WorkManager çalıştırır; işi [Senkronizator] yapar. */
class SenkronWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as YardimRotaApp
        val sonuc = Senkronizator(app.veritabani.bekleyenKayitDao(), app.api, oturumSorunu = app.oturum::oturumGecersiz).calistir()
        return if (sonuc.tekrarDenenmeli) Result.retry() else Result.success()
    }

    /**
     * Acil (expedited) iş Android 12'den eski sürümlerde ön plan hizmeti olarak çalışır ve
     * bir bildirim ister. Android 12+ bu fonksiyonu çağırmaz.
     */
    override suspend fun getForegroundInfo(): ForegroundInfo {
        val yonetici = applicationContext.getSystemService(NotificationManager::class.java)
        yonetici.createNotificationChannel(
            NotificationChannel(KANAL_ID, "Kayıt gönderimi", NotificationManager.IMPORTANCE_LOW)
        )
        val bildirim = NotificationCompat.Builder(applicationContext, KANAL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("YardımRota")
            .setContentText("Kayıtlar gönderiliyor")
            .setOngoing(true)
            .build()
        return ForegroundInfo(BILDIRIM_ID, bildirim)
    }

    private companion object {
        const val KANAL_ID = "senkron"
        const val BILDIRIM_ID = 1001
    }
}

object SenkronPlanlayici {
    private const val IS_ADI = "bekleyen-kayit-senkron"

    fun planla(context: Context) = kur(context, ExistingWorkPolicy.APPEND_OR_REPLACE)

    /**
     * Giriş ya da onaydan sonra: bekleyen iş (uzamış tekrar aralığıyla) yenisiyle değiştirilir, gönderim
     * internet varsa hemen başlar (Kübra'nın #126 incelemesi).
     */
    fun hemenGonder(context: Context) = kur(context, ExistingWorkPolicy.REPLACE)

    private fun kur(context: Context, politika: ExistingWorkPolicy) {
        val istek = OneTimeWorkRequestBuilder<SenkronWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            // T3: saha kaydı pil tasarrufunda bile hemen gitsin. Kota biterse normal işe düşer.
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(IS_ADI, politika, istek)
    }
}
