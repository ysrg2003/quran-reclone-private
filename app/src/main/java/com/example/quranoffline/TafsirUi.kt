package com.example.quranoffline

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranoffline.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reading-tab action "التفسير" (user 41447121): every ayah of the current page with its tafsir under it, "عرض المزيد" per ayah,
 * "عرض الكل" for all at once, and a drop-down of the seven Arabic books. Not a new section: it opens from the actions circle.
 */
@Composable
internal fun TafsirPageScreen(state: QuranUiState, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    BackHandler(onBack = onDismiss)
    val prefs = remember { ctx.getSharedPreferences("tafsir_prefs", android.content.Context.MODE_PRIVATE) }
    var bookId by rememberSaveable { mutableStateOf(prefs.getInt("book", TafsirBooks.DEFAULT_ID)) }
    var menu by remember { mutableStateOf(false) }
    var expandAll by rememberSaveable { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val book = TafsirBooks.byId(bookId)
    val ayahs = state.ayahs
    val pageKeys = ayahs.map { it.surah to it.ayah }
    val results = remember(bookId, state.currentPage) { mutableStateMapOf<String, TafsirResult?>() }
    val cache = remember { java.io.File(ctx.filesDir, "tafsir") }
    LaunchedEffect(bookId, state.currentPage, retry) {
        results.entries.removeAll { it.value is TafsirResult.Failed }
        while (true) {
            val next = Tafsir.rows(pageKeys, results.toMap()).firstOrNull { it is TafsirRow.Loading } ?: break
            val (s, a) = when (next) { is TafsirRow.Loading -> next.surah to next.ayah; else -> break }
            results["$s:$a"] = withContext(Dispatchers.IO) { Tafsir.fetch(cache, bookId, s, a) }
        }
    }
    val rows = Tafsir.rows(pageKeys, results.toMap())
    fun nm(n: Int) = state.metadata?.sura(n)?.arabicName ?: "$n"
    val green = LocalAppearance.current.primary
    Surface(Modifier.fillMaxSize(), color = Color(0xFFFBF8F1)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Surface(color = green, contentColor = Color.White) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "إغلاق التفسير", tint = Color.White) }
                        Text("التفسير • صفحة ${state.currentPage}", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Color.White)
                        TextButton(onClick = { expandAll = !expandAll; ayahs.forEach { expanded["${it.surah}:${it.ayah}"] = expandAll } }) {
                            Text(if (expandAll) "طيّ الكل" else "عرض الكل", color = Color.White)
                        }
                    }
                    Box {
                        Surface(color = Color.White, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable { menu = true }) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("كتاب التفسير: ${book.name}", Modifier.weight(1f), color = Color(0xFF1F3B30), fontWeight = FontWeight.SemiBold)
                                Icon(Icons.Default.ArrowDropDown, "اختيار الكتاب", tint = Color(0xFF1F3B30))
                            }
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            TafsirBooks.all.forEach { b ->
                                DropdownMenuItem(
                                    text = { Text(b.name, fontWeight = if (b.id == bookId) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = { bookId = b.id; prefs.edit().putInt("book", b.id).apply(); menu = false },
                                )
                            }
                        }
                    }
                }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(rows) { row ->
                    val s = when (row) { is TafsirRow.Own -> row.surah; is TafsirRow.Member -> row.surah; is TafsirRow.Missing -> row.surah; is TafsirRow.Loading -> row.surah; is TafsirRow.Error -> row.surah }
                    val a = when (row) { is TafsirRow.Own -> row.ayah; is TafsirRow.Member -> row.ayah; is TafsirRow.Missing -> row.ayah; is TafsirRow.Loading -> row.ayah; is TafsirRow.Error -> row.ayah }
                    val key = "$s:$a"
                    val ayahText = ayahs.firstOrNull { it.surah == s && it.ayah == a }?.text ?: ""
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${nm(s)} • آية $a", fontSize = 12.sp, color = green, fontWeight = FontWeight.Bold)
                            Text(ayahText, fontSize = 22.sp, lineHeight = 36.sp, color = Color(0xFF14261E))
                            HorizontalDivider()
                            when (row) {
                                is TafsirRow.Own -> {
                                    val open = expanded[key] == true
                                    Text(row.text, fontSize = 15.sp, lineHeight = 26.sp, color = Color(0xFF26352E), maxLines = if (open) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis)
                                    if (row.sharedWith.isNotEmpty()) Text("هذا التفسير يشمل أيضًا الآيات: " + row.sharedWith.joinToString("، ") { it.substringAfter(':') }, fontSize = 11.sp, color = Color(0xFF66736C))
                                    TextButton(onClick = { expanded[key] = !open }, contentPadding = PaddingValues(0.dp)) { Text(if (open) "عرض أقل" else "عرض المزيد") }
                                }
                                is TafsirRow.Member -> Text("تفسير هذه الآية ضمن تفسير الآية ${row.ownerKey.substringAfter(':')} أعلاه.", fontSize = 13.sp, color = Color(0xFF66736C))
                                is TafsirRow.Missing -> {
                                    // v1.0.12: say which of the two cases this ayah is, per ayah, instead of one global note.
                                    val k = "${row.surah}:${row.ayah}"
                                    val line = when {
                                        com.example.quranoffline.data.TafsirCoverage.coveredByPrevious[bookId]?.contains(k) == true ->
                                            "تفسيرها ضمن تفسير الآية السابقة."
                                        com.example.quranoffline.data.TafsirCoverage.coveredByNext[bookId]?.contains(k) == true ->
                                            "تفسيرها ضمن تفسير الآية التالية."
                                        else -> "لا يوجد تفسير لهذه الآية في هذا الكتاب من الخادم (API)."
                                    }
                                    Text(line, fontSize = 13.sp, color = Color(0xFF8A5A00))
                                }
                                is TafsirRow.Loading -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text("جارٍ التحميل…", fontSize = 13.sp) }
                                is TafsirRow.Error -> Column { Text("تعذّر التحميل (يحتاج اتصالاً بالإنترنت).", fontSize = 13.sp, color = Color(0xFFB3261E)); TextButton(onClick = { retry++ }, contentPadding = PaddingValues(0.dp)) { Text("إعادة المحاولة") } }
                            }
                        }
                    }
                }
                item { Text("المصدر: Quran.Foundation API (api.quran.com). النص كما يعرضه الـAPI.", fontSize = 11.sp, color = Color(0xFF66736C)) }
            }
        }
    }
}
