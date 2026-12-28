package com.yardimrota.app.telsiz

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

class BenzetimKanaliTest {

    /** telsiz_benzetici.py'nin gecikmesiz, kayıpsız hâli: satırı diğer bağlantılara aktarır. */
    private class Aktarici : AutoCloseable {
        val soket = ServerSocket(0)
        private val baglantilar = CopyOnWriteArrayList<Socket>()
        init {
            thread(isDaemon = true) {
                while (!soket.isClosed) {
                    val b = runCatching { soket.accept() }.getOrNull() ?: break
                    baglantilar.add(b)
                    thread(isDaemon = true) {
                        b.getInputStream().bufferedReader().forEachLine { satir ->
                            baglantilar.filter { it !== b }.forEach { runCatching { it.getOutputStream().write("$satir\n".toByteArray()) } }
                        }
                    }
                }
            }
        }
        override fun close() = soket.close()
    }

    @Test
    fun bir_telefonun_mesaji_digerine_ulasir() = runBlocking {
        Aktarici().use { aktarici ->
            val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val saha = BenzetimKanali("127.0.0.1", aktarici.soket.localPort, kapsam, yenidenDeneMs = 100)
            val sofor = BenzetimKanali("127.0.0.1", aktarici.soket.localPort, kapsam, yenidenDeneMs = 100)
            withTimeout(5_000) { saha.bagli.first { it }; sofor.bagli.first { it } }
            Thread.sleep(200)  // aktarıcı iki bağlantıyı da kaydetsin
            val gelen = kapsam.async { withTimeout(5_000) { sofor.gelenler.first() } }
            Thread.sleep(100)
            assertTrue(saha.gonder("YR1;K;s1;abc;1;2;3,4;imza"))
            assertEquals("YR1;K;s1;abc;1;2;3,4;imza", gelen.await())
            assertFalse(saha.gonder("A".repeat(EN_BUYUK_BAYT + 1)))
            assertFalse(saha.gonder("iki\nsatır"))
            kapsam.cancel()
        }
    }

    @Test
    fun benzetici_yokken_gonderim_basarisiz_olur() = runBlocking {
        val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val bos = ServerSocket(0).use { it.localPort }  // kapalı port
        val kanal = BenzetimKanali("127.0.0.1", bos, kapsam, yenidenDeneMs = 100)
        Thread.sleep(300)
        assertFalse(kanal.bagli.value)
        assertFalse(kanal.gonder("YR1;K;s1;abc;1;2;3,4;imza"))
        kapsam.cancel()
    }
}
