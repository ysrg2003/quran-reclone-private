package com.example.quranoffline

import com.example.quranoffline.data.ContentBackend
import com.example.quranoffline.data.QuranComLayoutStore
import com.example.quranoffline.data.Tafsir
import java.net.ServerSocket
import java.net.Socket
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Local content host with synthetic files in the real shapes. Counts every request, so the numbers below are measured from the app's own code. */
class ContentPackTest {
    private lateinit var server: ServerSocket
    private val hits = AtomicInteger(0)
    private val paths = ConcurrentHashMap<String, Int>()
    private val missing = HashSet<String>()      // paths answered with 404
    private val truncated = HashSet<String>()    // paths answered with a body cut in half
    private lateinit var oldBase: String
    private lateinit var tmp: File

    private fun pageJson(p: Int) = """{"page":$p,"verses":[{"key":"1:1","words":[[1,0],[1,1]]}]}"""
    private fun tafsirRows(s: Int) = """{"rows":[{"from":"$s:1","to":"$s:1","text":"t$s"}]}"""
    private fun body(path: String): String? = when {
        Regex("/mushaf/2/(\\d+)\\.json").matchEntire(path) != null -> pageJson(Regex("/mushaf/2/(\\d+)\\.json").matchEntire(path)!!.groupValues[1].toInt())
        Regex("/mushaf/2/pack/(\\d+)\\.json").matchEntire(path) != null -> {
            val r = ContentBackend.pageRange(Regex("/mushaf/2/pack/(\\d+)\\.json").matchEntire(path)!!.groupValues[1].toInt())
            """{"from":${r.first},"to":${r.last},"pages":[${r.joinToString(",") { pageJson(it) }}]}"""
        }
        Regex("/tafsir/\\d+/(\\d+)\\.json").matchEntire(path) != null -> tafsirRows(Regex("/tafsir/\\d+/(\\d+)\\.json").matchEntire(path)!!.groupValues[1].toInt())
        Regex("/tafsir/\\d+/pack/(\\d+)\\.json").matchEntire(path) != null -> {
            val r = ContentBackend.TAFSIR_PACKS[Regex("/tafsir/\\d+/pack/(\\d+)\\.json").matchEntire(path)!!.groupValues[1].toInt() - 1]
            """{"from":${r.first},"to":${r.last},"surahs":{${r.joinToString(",") { "\"$it\":${tafsirRows(it)}" }}}}"""
        }
        else -> null
    }

    @Before fun up() {
        tmp = File.createTempFile("pack", "").also { it.delete(); it.mkdirs() }
        server = ServerSocket(0, 100, java.net.InetAddress.getByName("127.0.0.1"))
        Thread {
            while (!server.isClosed) {
                val sock = try { server.accept() } catch (e: Exception) { break }
                Thread { serve(sock) }.start()
            }
        }.start()
        oldBase = ContentBackend.baseUrl
        ContentBackend.baseUrl = "http://127.0.0.1:${server.localPort}"
    }
    private fun serve(sock: Socket) {
        try {
            sock.use {
                val line = it.getInputStream().bufferedReader().readLine() ?: return
                val path = line.split(' ')[1].substringBefore('?')
                hits.incrementAndGet(); paths.merge(path, 1, Int::plus)
                val b = if (path in missing) null else body(path)
                val o = it.getOutputStream()
                if (b == null) { o.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()) }
                else {
                    val bytes = b.toByteArray()
                    o.write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    // A cut-off download: the header promises the full size, the connection ends halfway.
                    o.write(if (path in truncated) bytes.copyOf(bytes.size / 2) else bytes)
                }
                o.flush()
            }
        } catch (e: Exception) { }
    }

    @After fun down() { server.close(); ContentBackend.baseUrl = oldBase; tmp.deleteRecursively() }

    @Test fun layoutRequestCountBeforeAndAfter() {
        // Before (1.0.2): one request per page.
        hits.set(0)
        (1..604).forEach { QuranComLayoutStore.fetchPage(it) }
        val before = hits.get()
        // After (1.0.3): the app's own download routine.
        hits.set(0)
        val r = QuranComLayoutStore.fetchAllPages { }
        val after = hits.get()
        println("MEASURED layout full download: before=$before requests, after=$after requests")
        assertEquals(604, before); assertEquals(10, after)
        assertTrue((1..604).all { r[it]?.page == it })
    }

    @Test fun tafsirBookRequestCountBeforeAndAfter() {
        val old = File(tmp, "old/tafsir"); val new = File(tmp, "new/tafsir")
        hits.set(0)
        (1..114).forEach { Tafsir.fetchChapter(old, 16, it) }
        val before = hits.get()
        hits.set(0)
        Tafsir.prefetchPacks(new, 16, (1..114).toList(), { false }, { true })
        val after = hits.get()
        println("MEASURED tafsir book 16 full download: before=$before requests, after=$after requests")
        assertEquals(114, before); assertEquals(8, after)
        // Same files either way, and every surah is marked complete.
        assertEquals(old.list()!!.toSet(), new.list()!!.toSet())
        assertTrue((1..114).all { File(new, "c16_$it.done").isFile && File(new, "t16_${it}_1.json").isFile })
        assertFalse(File(tmp, "new").list()!!.any { it.startsWith("tafsir_stage") })
    }

    @Test fun cutOffTafsirArchiveLeavesNothingBehind() {
        truncated.add("/tafsir/16/pack/2.json")
        File(tmp, "t").mkdirs(); val dir = File(tmp, "t/tafsir")
        assertEquals(-1, Tafsir.fetchPackBackend(dir, 16, 2))
        assertTrue(dir.list().isNullOrEmpty())
        assertFalse(File(tmp, "t").list()!!.any { it.startsWith("tafsir_stage") })
        // The next try works.
        truncated.clear()
        assertEquals(6, Tafsir.fetchPackBackend(dir, 16, 2))
        assertTrue(File(dir, "c16_11.done").isFile)
    }

    @Test fun missingTafsirArchiveReportsNotPublished() {
        missing.add("/tafsir/16/pack/1.json")
        assertEquals(-2, Tafsir.fetchPackBackend(File(tmp, "t/tafsir"), 16, 1))
    }

    @Test fun layoutWithOneBrokenArchiveFailsAsAWholeAndKeepsNothing() {
        truncated.add("/mushaf/2/pack/4.json")
        assertThrows(Exception::class.java) { QuranComLayoutStore.fetchAllPages { } }
        // 3 tries on the broken archive, and no per-page fallback (that is only for 404).
        assertEquals(3, paths["/mushaf/2/pack/4.json"])
        assertNull(paths["/mushaf/2/301.json"])
    }

    @Test fun layoutFallsBackToSinglePagesWhenArchivesAreNotPublished() {
        (1..10).forEach { missing.add("/mushaf/2/pack/$it.json") }
        val r = QuranComLayoutStore.fetchAllPages { }
        assertTrue((1..604).all { r[it]?.page == it })
    }

    @Test fun archiveWithWrongRangeIsRejected() {
        assertThrows(IllegalStateException::class.java) { ContentBackend.parseTafsirPack("""{"from":1,"to":4,"surahs":{}}""", 1) }
        assertThrows(IllegalStateException::class.java) { ContentBackend.parsePagePack("""{"from":1,"to":61,"pages":[]}""", 1) }
    }

    @Test fun archiveRangesCoverEverything() {
        assertEquals((1..114).toList(), ContentBackend.TAFSIR_PACKS.flatMap { it.toList() })
        assertEquals((1..604).toList(), (1..ContentBackend.MUSHAF_PACK_COUNT).flatMap { ContentBackend.pageRange(it).toList() })
        assertEquals(10, ContentBackend.MUSHAF_PACK_COUNT)
    }
}
