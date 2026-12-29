package com.yardimrota.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.yardimrota.app.R
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.data.remote.HesapDto
import com.yardimrota.app.ui.giris.GirisEkrani
import com.yardimrota.app.ui.herkes.HerkesEkrani
import com.yardimrota.app.ui.hesap.HesapEkrani
import com.yardimrota.app.ui.saha.SahaEkrani
import com.yardimrota.app.ui.sofor.SoforEkrani

object Rotalar {
    const val SAHA = "saha"
    const val SOFOR = "sofor"
    const val HERKES = "herkes"
    const val HESAP = "hesap"
    const val GIRIS = "giris/{rol}"
    fun giris(rol: String) = "giris/$rol"
}

/** Alt menüdeki bir sekme. [rota]: sekmenin ana ekranı; giriş gerekiyorsa önce giriş ekranı açılır. */
internal enum class Sekme(val rota: String, val ad: Int, val ikon: ImageVector) {
    HARITA(Rotalar.HERKES, R.string.sekme_harita, Icons.Filled.Home),
    SAHA(Rotalar.SAHA, R.string.sekme_saha, Icons.Filled.Person),
    SOFOR(Rotalar.SOFOR, R.string.sekme_sofor, Icons.Filled.LocationOn),
    HESAP(Rotalar.HESAP, R.string.sekme_hesap, Icons.Filled.AccountCircle);

    companion object {
        /**
         * Girişsiz: Harita, Saha, Şoför (görevli oradan girer). Giriş yapılmışsa: Harita, kişinin kendi ekranı
         * (koordinatörde ikisi) ve Hesap (#135).
         */
        fun gorunenler(hesap: HesapDto?): List<Sekme> = when (hesap?.rol) {
            null -> listOf(HARITA, SAHA, SOFOR)
            "sofor" -> listOf(HARITA, SOFOR, HESAP)
            "saha" -> listOf(HARITA, SAHA, HESAP)
            else -> listOf(HARITA, SAHA, SOFOR, HESAP)
        }
    }
}

/**
 * Uygulama haritayla açılır (#135): en yakın hastane, karakol, toplanma alanı ve çıkış girişsiz görünür.
 * Görevliler alttaki menüden kendi ekranlarına geçer; saha ve şoför ekranı girişle açılır (#98).
 */
@Composable
fun Navigasyon() {
    val nav = rememberNavController()
    val oturum = (LocalContext.current.applicationContext as YardimRotaApp).oturum
    val hesap by oturum.hesap.collectAsState()
    val yigin by nav.currentBackStackEntryAsState()
    val suanki = yigin?.destination?.route

    /** Sekmeye geçer; sekmeler arasında yığın büyümez, geri tuşu haritaya döner. */
    fun git(rota: String) = nav.navigate(rota) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    fun ac(rol: String) {
        val h = hesap
        git(if (h != null && h.onayli && (h.rol == rol || h.rol == "koordinator")) rol else Rotalar.giris(rol))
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
                    git(Rotalar.giris(rol))
                }) { Text(stringResource(R.string.giris_giris)) }
            },
            dismissButton = { TextButton(onClick = oturum::uyariKapat) { Text(stringResource(R.string.oturum_sonra)) } }
        )
    }

    Scaffold(
        // Üst boşluğu (durum çubuğu) iç ekranların üst çubuğu kendisi bırakır; turuncu zemin durum çubuğunun altına uzanır.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                Sekme.gorunenler(hesap).forEach { s ->
                    val secili = suanki == s.rota || (suanki == Rotalar.GIRIS && yigin?.arguments?.getString("rol") == s.rota)
                    NavigationBarItem(
                        selected = secili,
                        onClick = { if (s == Sekme.SAHA || s == Sekme.SOFOR) ac(s.rota) else git(s.rota) },
                        icon = { Icon(s.ikon, contentDescription = null) },
                        label = { Text(stringResource(s.ad)) }
                    )
                }
            }
        }
    ) { ic ->
        // İç ekranların kendi üst çubuğu var; alt boşluk burada, iç Scaffold'lar ikinci kez eklemesin.
        NavHost(nav, startDestination = Rotalar.HERKES, modifier = Modifier.padding(ic).consumeWindowInsets(ic)) {
            composable(Rotalar.HERKES) { HerkesEkrani() }
            composable(Rotalar.GIRIS) { giris ->
                val rol = giris.arguments?.getString("rol") ?: Rotalar.SAHA
                GirisEkrani(rol, girildi = { nav.navigate(rol) { popUpTo(Rotalar.GIRIS) { inclusive = true } } },
                    geri = { nav.popBackStack() })
            }
            composable(Rotalar.SAHA) { SahaEkrani() }
            composable(Rotalar.SOFOR) { SoforEkrani() }
            composable(Rotalar.HESAP) { HesapEkrani(cikildi = { git(Rotalar.HERKES) }) }
            // İhtiyaç formu, kapalı yol ve durak detayı ayrı rota değil, ekranların alt sayfası (mobile/README "Ekranlar").
        }
    }
}
