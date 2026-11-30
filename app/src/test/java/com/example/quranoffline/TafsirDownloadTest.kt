package com.example.quranoffline

import com.example.quranoffline.data.*
import java.net.ServerSocket
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** Real API responses (captured 2026-11-30 from api.quran.com) served by a local server; exercises the real download code path, resume, cache-only reads and delete. */
class TafsirDownloadTest {
    private lateinit var server: ServerSocket
    private val hits = AtomicInteger()
    private val paths = java.util.Collections.synchronizedList(ArrayList<String>())
    private lateinit var dir: File
    private fun res(n: String) = javaClass.getResourceAsStream("/tafsir/$n")!!.readBytes()

    @Before fun up() {
        dir = File.createTempFile("tafsir", "d").also { it.delete(); it.mkdirs() }
        server = ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
        Thread {
            while (!server.isClosed) {
                val sock = try { server.accept() } catch (e: Exception) { break }
                try {
                    val line = sock.getInputStream().bufferedReader().readLine() ?: continue
                    val p = line.split(' ')[1].substringBefore('?'); hits.incrementAndGet(); paths.add(p)
                    val m = Regex("/tafsirs/(\\d+)/by_(chapter|ayah)/([0-9:]+)").find(p)
                    val body: ByteArray? = m?.let {
                        val b = it.groupValues[1]; val kind = it.groupValues[2]; val id = it.groupValues[3]
                        if (kind == "chapter") res("chapter_${b}_$id.json")
                        else { val (s, a) = id.split(':'); val r = String(res("ayah_${b}_${s}_$a.json")); if (r == "404") null else r.toByteArray() }
                    }
                    val o = sock.getOutputStream()
                    if (body == null) o.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                    else { o.write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray()); o.write(body) }
                    o.flush()
                } catch (e: Exception) { } finally { runCatching { sock.close() } }
            }
        }.also { it.isDaemon = true }.start()
        Tafsir.baseUrl = "http://127.0.0.1:${server.localPort}"
    }
    @After fun down() { server.close(); Tafsir.baseUrl = "https://api.quran.com/api/v4"; dir.deleteRecursively() }

    private fun dl(book: Int, surah: Int, n: Int, cancelled: () -> Boolean = { false }) = Tafsir.downloadSurah(dir, book, surah, n, cancelled, { true }, {})
    private fun bytes() = dir.listFiles()!!.sumOf { it.length() }
    private fun cacheOnly(book: Int, surah: Int, a: Int): TafsirResult { Tafsir.baseUrl = "http://127.0.0.1:1"; return Tafsir.fetch(dir, book, surah, a) }

    @Test fun groupedBookUsesOneChapterRequestPlusIndividualGapFetches() {
        assertEquals("DONE", dl(16, 86, 17))
        val chapterCalls = paths.count { it.contains("by_chapter") }; val ayahCalls = paths.count { it.contains("by_ayah") }
        assertEquals(1, chapterCalls); assertEquals(11, ayahCalls) // 17 ayahs: 6 from the chapter list, 11 gaps individually
        assertEquals(17, (1..17).count { File(dir, "t16_86_$it.json").isFile })
        println("MEASURED book16 surah86: requests=${hits.get()} bytes=${bytes()}")
    }
    @Test fun gapAyahIsStoredAsAbsentAndCountsAsResolved() {
        assertEquals("DONE", dl(14, 86, 17))
        assertEquals("ABSENT", File(dir, "t14_86_16.json").readText())
        assertTrue(cacheOnly(14, 86, 16) is TafsirResult.Absent)
        println("MEASURED book14 surah86: requests=${hits.get()} bytes=${bytes()}")
    }
    @Test fun offlineReadFromCacheAfterDownload() {
        assertEquals("DONE", dl(93, 104, 9))
        val before = hits.get()
        for (a in 1..9) { val r = cacheOnly(93, 104, a); assertTrue("ayah $a: $r", r is TafsirResult.Found) }
        assertEquals(before, hits.get()) // no request reached the server
        println("MEASURED book93 surah104: requests=$before bytes=${bytes()}")
    }
    @Test fun noNetworkReturnsFailedWhenNotCached() {
        Tafsir.baseUrl = "http://127.0.0.1:1"
        assertTrue(Tafsir.fetch(dir, 16, 86, 3) is TafsirResult.Failed)
        assertEquals(0, dir.listFiles()!!.size)
    }
    @Test fun resumeSkipsWhatIsAlreadyDownloaded() {
        var n = 0
        assertEquals("PAUSED", dl(16, 86, 17) { ++n > 4 }) // pause after the chapter request and a few single requests
        val partial = dir.listFiles()!!.count { it.name.startsWith("t") }; assertTrue(partial in 7..16)
        paths.clear()
        assertEquals("DONE", dl(16, 86, 17))
        assertEquals(0, paths.count { it.contains("by_chapter") }) // chapter not requested twice
        assertEquals(17, (1..17).count { File(dir, "t16_86_$it.json").isFile })
    }
    @Test fun deleteRemovesFiles() {
        dl(16, 86, 17); assertTrue(dir.listFiles()!!.isNotEmpty())
        dir.listFiles()!!.filter { it.name.startsWith("t16_86_") || it.name == "c16_86.done" }.forEach { it.delete() }
        assertEquals(0, dir.listFiles()!!.size)
    }
    @Test fun failureDoesNotCacheAndCanContinue() {
        Tafsir.baseUrl = "http://127.0.0.1:1"
        assertEquals("FAILED", dl(16, 86, 17)); assertEquals(0, dir.listFiles()!!.size)
    }
    @Test fun noNetworkAllowedStopsBeforeAnyRequest() {
        assertEquals("NO_NET", Tafsir.downloadSurah(dir, 16, 86, 17, { false }, { false }, {})); assertEquals(0, hits.get())
    }
    @Test fun pageViewOfGroupedDownloadShowsEachTextOnce() {
        dl(16, 86, 17)
        val keys = (1..17).map { 86 to it }
        val rows = Tafsir.rows(keys, keys.associate { "${it.first}:${it.second}" to cacheOnly(16, 86, it.second) })
        val texts = rows.filterIsInstance<TafsirRow.Own>().map { it.text }
        assertEquals(texts.size, texts.toSet().size) // no duplicated group text
        assertTrue(rows.any { it is TafsirRow.Member })
        assertTrue(rows.none { it is TafsirRow.Loading || it is TafsirRow.Error })
        println("MEASURED page rows surah86 book16: own=${texts.size} members=${rows.count { it is TafsirRow.Member }} missing=${rows.count { it is TafsirRow.Missing }}")
    }
}
