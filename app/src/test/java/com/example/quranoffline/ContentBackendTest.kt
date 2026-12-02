package com.example.quranoffline

import com.example.quranoffline.data.ContentBackend
import com.example.quranoffline.data.QcWord
import com.example.quranoffline.data.Tafsir
import com.example.quranoffline.data.TafsirResult
import org.junit.Assert.*
import org.junit.Assume
import java.net.HttpURLConnection
import java.net.URI
import org.junit.Test

class ContentBackendTest {
    @Test fun rangeRowBecomesOneFilePerAyahThatTheReadingPageCanParse() {
        val rows = ContentBackend.parseTafsirRows("""{"rows":[{"from":"108:1","to":"108:3","text":"<p>نص</p>"},{"from":"1:1","to":"1:1","text":""}]}""")
        assertEquals(1, rows.size)
        val files = ContentBackend.rowToCacheFiles(rows[0])
        assertEquals(setOf(1, 2, 3), files.keys)
        val r = Tafsir.parse(files.getValue(2))
        assertTrue(r is TafsirResult.Found)
        assertEquals(listOf("108:1", "108:2", "108:3"), (r as TafsirResult.Found).verses.sorted())
    }

    @Test fun crossSurahRangeIsIgnored() {
        assertTrue(ContentBackend.parseTafsirRows("""{"rows":[{"from":"1:7","to":"2:1","text":"x"}]}""").isEmpty())
    }

    @Test fun pageFileParsesToWordsPerLineWithEndMarkers() {
        val p = ContentBackend.parsePage("""{"page":1,"verses":[{"key":"1:1","words":[[1,0],[1,0],[1,1]]},{"key":"1:2","words":[[2,0],[2,1]]}]}""")
        assertEquals(1, p.page)
        assertEquals(2, p.verses.size)
        assertEquals(1, p.verses[0].surah); assertEquals(2, p.verses[1].ayah)
        assertEquals(listOf(QcWord(1, false), QcWord(1, false), QcWord(1, true)), p.verses[0].words)
    }

    @Test fun urlsAreBuiltFromBase() {
        val old = ContentBackend.baseUrl
        try {
            ContentBackend.baseUrl = "https://example.test"
            assertTrue(ContentBackend.enabled)
            assertEquals("https://example.test/tafsir/16/2.json", ContentBackend.tafsirUrl(16, 2))
            assertEquals("https://example.test/mushaf/2/604.json", ContentBackend.pageUrl(604))
        } finally { ContentBackend.baseUrl = old }
    }

    /** Live check: the app's own URL builders and header helper reach the host and get real files. */
    @Test fun liveHostServesTafsirAndPageWithTheKey() {
        Assume.assumeTrue("no content host configured", ContentBackend.enabled)
        Assume.assumeTrue("no access key in this build", ContentBackend.key.isNotEmpty())
        val t = ContentBackend.openConnection(ContentBackend.tafsirUrl(16, 1))
        val tBody = try {
            assertEquals(200, t.responseCode)
            t.inputStream.bufferedReader().use { it.readText() }
        } finally { t.disconnect() }
        assertTrue(ContentBackend.parseTafsirRows(tBody).isNotEmpty())
        val p = ContentBackend.openConnection(ContentBackend.pageUrl(1))
        val pBody = try {
            assertEquals(200, p.responseCode)
            p.inputStream.bufferedReader().use { it.readText() }
        } finally { p.disconnect() }
        assertEquals(1, ContentBackend.parsePage(pBody).page)
    }

    /** Live check against a host with enforcement on: the build's key opens it, no key does not. */
    @Test fun enforcedHostAcceptsTheBuildKeyAndRejectsNoKey() {
        val enforced = System.getenv("RECLONE_CONTENT_ENFORCED_URL")?.trimEnd('/').orEmpty()
        Assume.assumeTrue("no enforced test host", enforced.isNotEmpty())
        Assume.assumeTrue("no access key in this build", ContentBackend.key.isNotEmpty())
        val withKey = ContentBackend.openConnection("$enforced/tafsir/16/1.json")
        val codeWith = try { withKey.responseCode } finally { withKey.disconnect() }
        assertEquals(200, codeWith)
        val bare = URI("$enforced/tafsir/16/1.json").toURL().openConnection() as HttpURLConnection
        val codeBare = try { bare.responseCode } finally { bare.disconnect() }
        assertEquals(403, codeBare)
    }
}
