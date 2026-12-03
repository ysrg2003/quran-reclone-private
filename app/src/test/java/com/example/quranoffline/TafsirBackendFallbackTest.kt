package com.example.quranoffline

import com.example.quranoffline.data.*
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * The owner's content host answers 403 to a build made without the key. The tafsir must then come from api.quran.com
 * instead of showing "needs an internet connection". Two local servers: the host (403 by default) and the API (the real
 * captured answers already used by TafsirDownloadTest).
 */
class TafsirBackendFallbackTest {
    private lateinit var apiServer: ServerSocket
    private lateinit var hostServer: ServerSocket
    private val apiHits = AtomicInteger()
    private val hostHits = AtomicInteger()
    private var hostStatus = 403
    private var hostBody = ""
    private lateinit var dir: File
    private var savedKey = ""

    private fun serve(server: ServerSocket, answer: (String) -> Pair<Int, ByteArray?>) = Thread {
        while (!server.isClosed) {
            val sock = try { server.accept() } catch (e: Exception) { break }
            try {
                val line = sock.getInputStream().bufferedReader().readLine() ?: continue
                val path = line.split(' ')[1].substringBefore('?')
                val (code, body) = answer(path)
                val reason = when (code) { 200 -> "OK"; 403 -> "Forbidden"; else -> "Not Found" }
                val o = sock.getOutputStream()
                o.write("HTTP/1.1 $code $reason\r\nContent-Type: application/json\r\nContent-Length: ${body?.size ?: 0}\r\nConnection: close\r\n\r\n".toByteArray())
                body?.let { o.write(it) }
                o.flush()
            } catch (e: Exception) { } finally { runCatching { sock.close() } }
        }
    }.also { it.isDaemon = true }.start()

    private fun apiAnswer(path: String): Pair<Int, ByteArray?> {
        apiHits.incrementAndGet()
        val m = Regex("/tafsirs/(\\d+)/by_(chapter|ayah)/([0-9:]+)").find(path) ?: return 404 to null
        val book = m.groupValues[1]
        val kind = m.groupValues[2]
        val id = m.groupValues[3]
        val name = if (kind == "chapter") "chapter_${book}_$id.json" else {
            val (s, a) = id.split(':'); "ayah_${book}_${s}_$a.json"
        }
        val bytes = javaClass.getResourceAsStream("/tafsir/$name")?.readBytes() ?: return 404 to null
        if (String(bytes).trim() == "404") return 404 to null
        return 200 to bytes
    }

    @Before fun up() {
        dir = File.createTempFile("tafsir", "b").also { it.delete(); it.mkdirs() }
        apiServer = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        serve(apiServer) { apiAnswer(it) }
        hostServer = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        serve(hostServer) { hostHits.incrementAndGet(); hostStatus to (if (hostStatus == 200) hostBody.toByteArray() else null) }
        Tafsir.baseUrl = "http://127.0.0.1:${apiServer.localPort}"
        ContentBackend.baseUrl = "http://127.0.0.1:${hostServer.localPort}"
        savedKey = ContentBackend.key
        ContentBackend.key = "" // a build made without the content key
        resetHostRefusal() // the refusal flag lives for the whole process; each test starts from "host not yet refused"
    }

    private fun resetHostRefusal() {
        val f = Tafsir::class.java.getDeclaredField("backendDown")
        f.isAccessible = true
        f.setBoolean(Tafsir, false)
    }

    @After fun down() {
        apiServer.close(); hostServer.close()
        Tafsir.baseUrl = "https://api.quran.com/api/v4"
        ContentBackend.baseUrl = BuildConfig.CONTENT_BASE_URL.trim().trimEnd('/')
        ContentBackend.key = savedKey
        dir.deleteRecursively()
    }

    private fun dl(book: Int, surah: Int, n: Int) = Tafsir.downloadSurah(dir, book, surah, n, { false }, { true }, {})

    /** The 403 case: a whole surah downloads from the API, not one ABSENT file. */
    @Test fun host403StillDownloadsTheSurahFromTheApi() {
        assertEquals("DONE", dl(16, 86, 17))
        assertTrue("host was never asked", hostHits.get() >= 1)
        assertEquals(17, (1..17).count { File(dir, "t16_86_$it.json").isFile })
        assertTrue("api was never asked", apiHits.get() >= 1)
        val r = Tafsir.fetch(dir, 16, 86, 3)
        assertTrue("$r", r is TafsirResult.Found)
        println("MEASURED host403: hostRequests=${hostHits.get()} apiRequests=${apiHits.get()} files=${dir.listFiles()!!.size}")
    }

    /** One ayah opened straight from the reading page, with nothing cached: the API answers instead of "needs internet". */
    @Test fun host403ServesASingleAyahFromTheApi() {
        val r = Tafsir.fetch(dir, 16, 86, 11)
        assertTrue("$r", r is TafsirResult.Found)
        assertEquals("the ayah must not be cached as absent", false, File(dir, "t16_86_11.json").readText() == "ABSENT")
    }

    /** A keyed build against a working host must keep using the host and never touch the API. */
    @Test fun aWorkingHostIsStillUsedAndTheApiIsNot() {
        ContentBackend.key = "test-key"
        hostStatus = 200
        hostBody = JSONObject().put("rows", JSONArray().put(
            JSONObject().put("from", "86:1").put("to", "86:17").put("text", "<p>host text</p>")
        )).toString()
        assertEquals("DONE", dl(16, 86, 17))
        assertEquals("the API must not be used when the host answers", 0, apiHits.get())
        val r = Tafsir.fetch(dir, 16, 86, 5)
        assertTrue("$r", r is TafsirResult.Found && r.text == "host text")
    }
}
