package com.yardimrota.app.ui.saha

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yardimrota.app.ui.ortak.UstCubuk

/**
 * Saha görevlisi ana ekranı.
 *
 * TODO (İP-4, H4):
 *  - GET /senaryolar/{id} ile ihtiyaç noktalarını listele
 *  - Nokta seçilince ihtiyaç formu: kişi sayısı, su_l, gida_koli, battaniye, ilac_kiti, öncelik
 *  - Kaydet → KayitDeposu.kaydet(KayitTuru.IHTIYAC, IhtiyacIstegi(...)) (internet yoksa da çalışır)
 *  - "Kapalı yol bildir" → iki nokta seç → KayitTuru.YOL_KAPANMASI
 *  - Durumu bir SahaViewModel'de StateFlow ile tut
 */
@Composable
fun SahaEkrani(geri: () -> Unit) {
    Scaffold(topBar = { UstCubuk("Saha görevlisi", geri) }) { ic ->
        Column(Modifier.fillMaxSize().padding(ic).padding(16.dp)) {
            Text("İhtiyaç noktaları burada listelenecek.")
        }
    }
}
