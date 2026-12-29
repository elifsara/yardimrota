package com.yardimrota.app.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.yardimrota.app.R
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.ui.giris.GirisEkrani
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.yardimrota.app.ui.herkes.HerkesEkrani
import com.yardimrota.app.ui.rol.RolSecimEkrani
import com.yardimrota.app.ui.saha.SahaEkrani
import com.yardimrota.app.ui.sofor.SoforEkrani

object Rotalar {
    const val ROL = "rol"
    const val SAHA = "saha"
    const val SOFOR = "sofor"
    const val HERKES = "herkes"
    const val GIRIS = "giris/{rol}"
    fun giris(rol: String) = "giris/$rol"
}

@Composable
fun Navigasyon() {
    val nav = rememberNavController()
    val oturum = (LocalContext.current.applicationContext as YardimRotaApp).oturum
    val hesap by oturum.hesap.collectAsState()
    // Saha ve şoför ekranı girişle açılır (#98); oturum uygunsa giriş ekranı atlanır. "Herkes" girişsiz.
    fun ac(rol: String) {
        val h = hesap
        nav.navigate(if (h != null && h.onayli && (h.rol == rol || h.rol == "koordinator")) rol else Rotalar.giris(rol))
    }
    // Sunucu oturumu geçersiz saydı (Kübra'nın #126 incelemesi): kişi yeniden giriş yapması gerektiğini görsün.
    val yenidenGiris by oturum.yenidenGirisGerekli.collectAsState()
    if (yenidenGiris) {
        AlertDialog(
            onDismissRequest = oturum::uyariKapat,
            title = { Text(stringResource(R.string.oturum_gecersiz_baslik)) },
            text = { Text(stringResource(R.string.oturum_gecersiz_metin)) },
            confirmButton = {
                TextButton(onClick = {
                    val rol = if (hesap?.rol == Rotalar.SOFOR) Rotalar.SOFOR else Rotalar.SAHA
                    oturum.uyariKapat(); oturum.cik()
                    nav.navigate(Rotalar.giris(rol)) { popUpTo(Rotalar.ROL) }
                }) { Text(stringResource(R.string.giris_giris)) }
            },
            dismissButton = { TextButton(onClick = oturum::uyariKapat) { Text(stringResource(R.string.oturum_sonra)) } }
        )
    }
    NavHost(navController = nav, startDestination = Rotalar.ROL) {
        composable(Rotalar.ROL) {
            RolSecimEkrani(
                sahaSecildi = { ac(Rotalar.SAHA) },
                soforSecildi = { ac(Rotalar.SOFOR) },
                herkesSecildi = { nav.navigate(Rotalar.HERKES) },
                oturum = hesap?.kullaniciAdi,
                cik = oturum::cik
            )
        }
        composable(Rotalar.GIRIS) { giris ->
            val rol = giris.arguments?.getString("rol") ?: Rotalar.SAHA
            GirisEkrani(rol, girildi = { nav.navigate(rol) { popUpTo(Rotalar.GIRIS) { inclusive = true } } },
                geri = { nav.popBackStack() })
        }
        composable(Rotalar.SAHA) { SahaEkrani(geri = { nav.popBackStack() }) }
        composable(Rotalar.SOFOR) { SoforEkrani(geri = { nav.popBackStack() }) }
        composable(Rotalar.HERKES) { HerkesEkrani(geri = { nav.popBackStack() }) }
        // İhtiyaç formu, kapalı yol ve durak detayı ayrı rota değil, ekranların alt sayfası (mobile/README "Ekranlar").
    }
}
