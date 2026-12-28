package com.yardimrota.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.ui.giris.GirisEkrani
import com.yardimrota.app.ui.koordinator.KoordinatorEkrani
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
    const val KOORDINATOR = "koordinator"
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
        val uygun = h != null && h.onayli && (h.rol == rol || h.rol == "koordinator")
        nav.navigate(if (uygun) rol else Rotalar.giris(rol))
    }
    NavHost(navController = nav, startDestination = Rotalar.ROL) {
        composable(Rotalar.ROL) {
            RolSecimEkrani(
                sahaSecildi = { ac(Rotalar.SAHA) },
                soforSecildi = { ac(Rotalar.SOFOR) },
                herkesSecildi = { nav.navigate(Rotalar.HERKES) },
                oturum = hesap?.kullaniciAdi,
                cik = oturum::cik,
                koordinatorSecildi = { ac(Rotalar.KOORDINATOR) }
            )
        }
        composable(Rotalar.KOORDINATOR) {
            KoordinatorEkrani(geri = { nav.popBackStack() }, cik = { oturum.cik(); nav.popBackStack() })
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
