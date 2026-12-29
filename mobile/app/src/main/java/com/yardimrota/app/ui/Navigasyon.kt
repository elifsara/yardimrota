package com.yardimrota.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.yardimrota.app.ui.giris.GirisSecimEkrani
import com.yardimrota.app.ui.herkes.HerkesEkrani
import com.yardimrota.app.ui.herkes.HerkesKatmani
import com.yardimrota.app.ui.hesap.HesapEkrani
import com.yardimrota.app.ui.koordinator.KoordinatorEkrani
import com.yardimrota.app.ui.saha.SahaEkrani
import com.yardimrota.app.ui.sofor.SoforEkrani

object Rotalar {
    const val SAHA = "saha"
    const val SOFOR = "sofor"
    const val KOORDINATOR = "koordinator"
    const val HERKES = "herkes"
    const val HESAP = "hesap"
    const val GIRIS_SECIM = "giris"
    const val GIRIS = "giris/{rol}"
    fun giris(rol: String) = "giris/$rol"

    /** Rolün ana ekranı: girişten sonra buraya gidilir. */
    fun anaEkran(rol: String) = when (rol) { "sofor" -> SOFOR; "koordinator" -> KOORDINATOR; else -> SAHA }
}

/** Alt menüdeki bir öğe (#135). [katman] doluysa haritayı o katmanla açar. */
internal enum class MenuOgesi(val ad: Int, val ikon: ImageVector, val katman: HerkesKatmani? = null) {
    HARITA(R.string.menu_harita, Icons.Filled.Home, HerkesKatmani.HEPSI),
    TOPLANMA(R.string.menu_toplanma, Icons.Filled.Place, HerkesKatmani.TOPLANMA),
    HASTANE(R.string.menu_hastane, Icons.Filled.Add, HerkesKatmani.HASTANE),
    KAPALI_YOL(R.string.menu_kapali_yol, Icons.Filled.Warning, HerkesKatmani.KAPALI_YOL),
    GIRIS(R.string.menu_giris, Icons.Filled.AccountCircle),
    NOKTALAR(R.string.menu_noktalar, Icons.AutoMirrored.Filled.List),
    YOL_BILDIR(R.string.menu_yol_bildir, Icons.Filled.Warning),
    ROTA(R.string.menu_rota, Icons.Filled.LocationOn),
    ONAYLAR(R.string.menu_onaylar, Icons.Filled.CheckCircle),
    HESAP(R.string.menu_hesap, Icons.Filled.AccountCircle);

    companion object {
        /**
         * Menü giriş yapan kişiye göre değişir. Ziyaretçi (girişsiz ya da hesabı henüz onaylanmamış): haritanın
         * katmanları ve giriş. Saha görevlisi: harita, noktalar, yol bildir. Şoför: harita, rota. Koordinatör: hepsi
         * ve hesap onayları.
         */
        fun menu(hesap: HesapDto?): List<MenuOgesi> = when {
            hesap == null || !hesap.onayli -> listOf(HARITA, TOPLANMA, HASTANE, KAPALI_YOL, GIRIS)
            hesap.rol == "saha" -> listOf(HARITA, NOKTALAR, YOL_BILDIR, HESAP)
            hesap.rol == "sofor" -> listOf(HARITA, ROTA, HESAP)
            else -> listOf(HARITA, NOKTALAR, ROTA, ONAYLAR, HESAP)
        }
    }
}

/**
 * Uygulama haritayla açılır (#135). Alttaki menüden haritanın katmanları (toplanma alanı, hastane, kapalı yol)
 * seçilir ya da giriş yapılır; giriş yapan kişinin menüsü rolüne göre değişir. Saha, şoför ve koordinatör ekranları
 * girişle açılır (#98).
 */
@Composable
fun Navigasyon() {
    val nav = rememberNavController()
    val oturum = (LocalContext.current.applicationContext as YardimRotaApp).oturum
    val hesap by oturum.hesap.collectAsState()
    val yigin by nav.currentBackStackEntryAsState()
    val suanki = yigin?.destination?.route
    var katman by rememberSaveable { mutableStateOf(HerkesKatmani.HEPSI) }
    var yolFormu by rememberSaveable { mutableStateOf(false) }

    /**
     * Menüden geçiş: yığın büyümez, geri tuşu haritaya döner. Sekmelerin durumu saklanıp geri getirilmez
     * (saveState/restoreState): her ekran verisini kendisi yükler, saklanan yığın ise çıkıştan sonra önceki
     * hesabın ekranını geri getirebiliyordu.
     */
    fun git(rota: String) = nav.navigate(rota) {
        popUpTo(nav.graph.findStartDestination().id) { inclusive = rota == Rotalar.HERKES }
        launchSingleTop = true
    }

    /** Çıkış: haritaya dön. */
    fun cikistanSonra() {
        katman = HerkesKatmani.HEPSI
        yolFormu = false
        git(Rotalar.HERKES)
    }

    /** Giriş seçiminde rol seçildi: oturum bu rol için uygunsa doğrudan ekranına, değilse giriş ekranına. */
    fun rolSecildi(rol: String) {
        val h = hesap
        val uygun = h != null && h.onayli && (h.rol == rol || h.rol == "koordinator")
        if (uygun) git(Rotalar.anaEkran(rol)) else nav.navigate(Rotalar.giris(rol))
    }

    fun secili(o: MenuOgesi): Boolean = when (o) {
        MenuOgesi.GIRIS -> suanki == Rotalar.GIRIS_SECIM || suanki == Rotalar.GIRIS
        MenuOgesi.NOKTALAR -> suanki == Rotalar.SAHA && !yolFormu
        MenuOgesi.YOL_BILDIR -> suanki == Rotalar.SAHA && yolFormu
        MenuOgesi.ROTA -> suanki == Rotalar.SOFOR
        MenuOgesi.ONAYLAR -> suanki == Rotalar.KOORDINATOR
        MenuOgesi.HESAP -> suanki == Rotalar.HESAP
        else -> suanki == Rotalar.HERKES && katman == o.katman
    }

    fun tiklandi(o: MenuOgesi) {
        o.katman?.let { katman = it; git(Rotalar.HERKES); return }
        when (o) {
            MenuOgesi.GIRIS -> {
                val h = hesap  // onay bekleyen hesap: doğrudan onay bekleme ekranı
                if (h != null && !h.onayli) git(Rotalar.giris(if (h.rol == "sofor") "sofor" else "saha")) else git(Rotalar.GIRIS_SECIM)
            }
            MenuOgesi.NOKTALAR -> { yolFormu = false; git(Rotalar.SAHA) }
            MenuOgesi.YOL_BILDIR -> { yolFormu = true; git(Rotalar.SAHA) }
            MenuOgesi.ROTA -> git(Rotalar.SOFOR)
            MenuOgesi.ONAYLAR -> git(Rotalar.KOORDINATOR)
            else -> git(Rotalar.HESAP)
        }
    }

    // Hesap kapandıysa (çıkış, oturum düştü) rol ekranında kalınmaz: menü ziyaretçiye döner, ekran da haritaya.
    LaunchedEffect(hesap == null, suanki) {
        if (hesap == null && suanki in setOf(Rotalar.SAHA, Rotalar.SOFOR, Rotalar.KOORDINATOR, Rotalar.HESAP)) cikistanSonra()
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
                    val rol = hesap?.rol ?: Rotalar.SAHA
                    oturum.uyariKapat(); oturum.cik()
                    git(Rotalar.giris(rol))
                }) { Text(stringResource(R.string.giris_giris)) }
            },
            dismissButton = { TextButton(onClick = oturum::uyariKapat) { Text(stringResource(R.string.oturum_sonra)) } }
        )
    }

    Scaffold(
        // Üst boşluğu (durum çubuğu) iç ekranların üst çubuğu bırakır; turuncu zemin durum çubuğunun altına uzanır.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                MenuOgesi.menu(hesap).forEach { o ->
                    NavigationBarItem(
                        selected = secili(o), onClick = { tiklandi(o) },
                        icon = { Icon(o.ikon, contentDescription = null) },
                        label = { Text(stringResource(o.ad), maxLines = 1) }
                    )
                }
            }
        }
    ) { ic ->
        // İç ekranların kendi üst çubuğu var; alt boşluk burada, iç Scaffold'lar ikinci kez eklemesin.
        NavHost(nav, startDestination = Rotalar.HERKES, modifier = Modifier.padding(ic).consumeWindowInsets(ic)) {
            composable(Rotalar.HERKES) { HerkesEkrani(katman = katman) }
            composable(Rotalar.GIRIS_SECIM) {
                GirisSecimEkrani(rolSecildi = ::rolSecildi, ziyaretci = { katman = HerkesKatmani.HEPSI; git(Rotalar.HERKES) })
            }
            composable(Rotalar.GIRIS) { giris ->
                val rol = giris.arguments?.getString("rol") ?: Rotalar.SAHA
                GirisEkrani(rol, girildi = { git(Rotalar.anaEkran(rol)) }, geri = { nav.popBackStack() })
            }
            composable(Rotalar.SAHA) { SahaEkrani(yolFormu = yolFormu, yolFormuDegisti = { yolFormu = it }) }
            composable(Rotalar.SOFOR) { SoforEkrani() }
            composable(Rotalar.KOORDINATOR) { KoordinatorEkrani() }
            composable(Rotalar.HESAP) { HesapEkrani(cikildi = ::cikistanSonra) }
            // İhtiyaç formu, kapalı yol ve durak detayı ayrı rota değil, ekranların alt sayfası (mobile/README "Ekranlar").
        }
    }
}
