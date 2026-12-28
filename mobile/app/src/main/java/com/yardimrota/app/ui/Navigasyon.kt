package com.yardimrota.app.ui

import androidx.compose.runtime.Composable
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
}

@Composable
fun Navigasyon() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Rotalar.ROL) {
        composable(Rotalar.ROL) {
            RolSecimEkrani(
                sahaSecildi = { nav.navigate(Rotalar.SAHA) },
                soforSecildi = { nav.navigate(Rotalar.SOFOR) },
                herkesSecildi = { nav.navigate(Rotalar.HERKES) }
            )
        }
        composable(Rotalar.SAHA) { SahaEkrani(geri = { nav.popBackStack() }) }
        composable(Rotalar.SOFOR) { SoforEkrani(geri = { nav.popBackStack() }) }
        composable(Rotalar.HERKES) { HerkesEkrani(geri = { nav.popBackStack() }) }
        // İhtiyaç formu, kapalı yol ve durak detayı ayrı rota değil, ekranların alt sayfası (mobile/README "Ekranlar").
    }
}
