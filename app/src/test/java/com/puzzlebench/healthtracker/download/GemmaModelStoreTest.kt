package com.puzzlebench.healthtracker.download

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GemmaModelStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val payload = ByteArray(300_000) { (it % 251).toByte() }
    private lateinit var server: HttpServer
    private var honourRange = true
    private val rangeHeaders = mutableListOf<String?>()
    private var servedBody: ByteArray = payload

    @Before
    fun startServer() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/model") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range")
            rangeHeaders += range
            val start = if (honourRange && range != null) range.removePrefix("bytes=").removeSuffix("-").toInt() else 0
            val body = servedBody.copyOfRange(start, servedBody.size)
            exchange.sendResponseHeaders(if (start > 0) 206 else 200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
    }

    @After
    fun stopServer() = server.stop(0)

    private fun store(dir: File = folder.newFolder(), size: Long = payload.size.toLong()) =
        GemmaModelStore(dir, url = "http://127.0.0.1:${server.address.port}/model", expectedSize = size)

    @Test
    fun download_savesTheFileAndBecomesReady() = runBlocking {
        val store = store()

        store.downloadNow()

        assertEquals(ModelState.Ready, store.state.value)
        assertTrue(store.isReady())
        assertTrue(payload.contentEquals(store.file.readBytes()))
        assertFalse(File(store.file.path + ".part").exists())
    }

    @Test
    fun download_resumesAPartialFile() = runBlocking {
        val dir = folder.newFolder()
        File(dir, GemmaModelStore.FILE_NAME + ".part").writeBytes(payload.copyOfRange(0, 100_000))
        val store = store(dir)

        store.downloadNow()

        assertEquals(ModelState.Ready, store.state.value)
        assertEquals("bytes=100000-", rangeHeaders.single())
        assertTrue(payload.contentEquals(store.file.readBytes()))
    }

    @Test
    fun download_restartsWhenTheServerIgnoresTheRangeHeader() = runBlocking {
        honourRange = false
        val dir = folder.newFolder()
        File(dir, GemmaModelStore.FILE_NAME + ".part").writeBytes(payload.copyOfRange(0, 100_000))
        val store = store(dir)

        store.downloadNow()

        assertEquals(ModelState.Ready, store.state.value)
        assertTrue(payload.contentEquals(store.file.readBytes()))
    }

    @Test
    fun download_failsAndDiscardsAFileOfTheWrongSize() = runBlocking {
        servedBody = payload.copyOfRange(0, 1_000)
        val store = store()

        store.downloadNow()

        assertEquals(ModelState.Failed(DownloadFailure.Network), store.state.value)
        assertFalse(store.isReady())
        assertFalse(File(store.file.path + ".part").exists())
    }

    @Test
    fun download_failsWhenTheServerIsUnreachable() = runBlocking {
        val store = store()
        server.stop(0)

        store.downloadNow()

        assertEquals(ModelState.Failed(DownloadFailure.Network), store.state.value)
    }

    @Test
    fun delete_removesTheModel() = runBlocking {
        val store = store()
        store.downloadNow()

        store.delete()

        assertEquals(ModelState.NotDownloaded, store.state.value)
        assertFalse(store.file.exists())
    }

    @Test
    fun newStore_startsReadyWhenTheFileIsAlreadyThere() {
        val dir = folder.newFolder()
        File(dir, GemmaModelStore.FILE_NAME).writeBytes(payload)

        assertEquals(ModelState.Ready, store(dir).state.value)
    }
}
