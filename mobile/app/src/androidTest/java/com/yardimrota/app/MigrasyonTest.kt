package com.yardimrota.app

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yardimrota.app.data.local.MIGRASYONLAR
import com.yardimrota.app.data.local.YardimRotaVeritabani
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Eski sürümde telefona yazılmış, henüz gönderilmemiş kayıtlar güncellemeden sonra da duruyor mu?
 * Çalıştırma (emülatör veya telefon bağlı): ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class MigrasyonTest {

    private val ad = "migrasyon-test.db"

    @get:Rule
    val yardimci = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), YardimRotaVeritabani::class.java)

    @Test
    fun v1_kayitlari_v3e_gecince_korunur() {
        yardimci.createDatabase(ad, 1).apply {
            execSQL(
                "INSERT INTO bekleyen_kayitlar (cihazKayitId, tur, govdeJson, olusturmaZamani, denemeSayisi) " +
                    "VALUES ('k1', 'IHTIYAC', '{\"nokta_id\":\"N01\"}', 1000, 2)"
            )
            close()
        }
        val db = yardimci.runMigrationsAndValidate(ad, 3, true, *MIGRASYONLAR)
        db.query("SELECT cihazKayitId, tur, govdeJson, denemeSayisi, kaliciHata FROM bekleyen_kayitlar").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("k1", c.getString(0))
            assertEquals("IHTIYAC", c.getString(1))
            assertEquals("{\"nokta_id\":\"N01\"}", c.getString(2))
            assertEquals(2, c.getInt(3))
            assertNull(c.getString(4))
        }
        db.query("SELECT COUNT(*) FROM onbellek").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
    }

    @Test
    fun v2_hatali_kayit_v3te_hatali_kalir() {
        yardimci.createDatabase(ad, 2).apply {
            execSQL(
                "INSERT INTO bekleyen_kayitlar (cihazKayitId, tur, govdeJson, olusturmaZamani, denemeSayisi, kaliciHata) " +
                    "VALUES ('k2', 'TESLIMAT', '{}', 2000, 0, 'Nokta bulunamadı')"
            )
            close()
        }
        val db = yardimci.runMigrationsAndValidate(ad, 3, true, *MIGRASYONLAR)
        db.query("SELECT kaliciHata FROM bekleyen_kayitlar WHERE cihazKayitId = 'k2'").use { c ->
            c.moveToFirst(); assertEquals("Nokta bulunamadı", c.getString(0))
        }
    }
}
