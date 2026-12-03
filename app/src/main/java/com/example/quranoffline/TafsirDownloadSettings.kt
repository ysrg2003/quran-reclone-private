package com.example.quranoffline

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranoffline.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Settings > Downloads: optional offline tafsir, one book at a time, per surah or the whole book (user 41518153). */
@Composable
fun TafsirDownloadSettingsCard(suras: List<QuranSuraMetadata>) {
    val ctx = LocalContext.current
    val mgr = remember { TafsirDownloadManager.get(ctx) }
    val jobs by mgr.jobs.collectAsState()
    val rev by mgr.revision.collectAsState()
    val prefs = remember { ctx.getSharedPreferences("tafsir_prefs", android.content.Context.MODE_PRIVATE) }
    var bookId by remember { mutableStateOf(prefs.getInt("dl_book", TafsirBooks.DEFAULT_ID)) }
    var menu by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var sel by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(listOf(1)) }
    val book = TafsirBooks.byId(bookId)
    var tick by remember { mutableStateOf(0) }
    val anyRunning = jobs.values.any { it.running }
    LaunchedEffect(anyRunning, expanded) { while (anyRunning || expanded) { kotlinx.coroutines.delay(1500); tick++ } }
    val counts by produceState(IntArray(115), bookId, rev, tick) { value = withContext(Dispatchers.IO) { mgr.countsBySurah(bookId) } }
    val used by produceState(0L, bookId, rev, tick) { value = withContext(Dispatchers.IO) { mgr.usedBytes(bookId) } }
    var confirmBook by remember { mutableStateOf(false) }
    val netTotal = remember(bookId) { MeasuredSizes.tafsirNetTotal(ctx, bookId) }
    val diskTotal = remember(bookId) { MeasuredSizes.tafsirDiskTotal(ctx, bookId) }
    val done = suras.sumOf { counts[it.index] }
    val totalAyahs = suras.sumOf { it.ayahCount }
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("تنزيل التفسير", fontWeight = FontWeight.Bold, color = Color(0xFF123F35))
            Text("اختر كتاب التفسير ثم نزّل السور التي تريد أو الكتاب كاملاً ليعمل التفسير في القراءة بدون إنترنت. بدون تنزيل يُجلب التفسير من الإنترنت عند فتحه. المصدر: Quran.Foundation API. يحترم إعداد Wi-Fi فقط أعلاه.", color = Color(0xFF66736C), fontSize = 12.sp)
            Box {
                OutlinedButton(onClick = { menu = true }, Modifier.fillMaxWidth()) { Text("الكتاب: ${book.name}") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    TafsirBooks.all.forEach { b ->
                        DropdownMenuItem(text = { Column { Text(b.name); if (com.example.quranoffline.BuildConfig.DEBUG) b.gapNote?.let { Text(it, fontSize = 11.sp, color = Color(0xFF8A5A00)) } } }, onClick = { bookId = b.id; prefs.edit().putInt("dl_book", b.id).apply(); menu = false })
                    }
                }
            }
            if (com.example.quranoffline.BuildConfig.DEBUG) book.gapNote?.let { Text("ملاحظة: $it", fontSize = 11.sp, color = Color(0xFF8A5A00)) }
            Text("المنزّل لهذا الكتاب: $done من $totalAyahs آية (${"%.1f".format(java.util.Locale.ROOT, used / 1048576.0)} ميغابايت). الآيات التي لا يوفر الـAPI تفسيرًا لها تُحتسب مفحوصة.", color = Color(0xFF66736C))
            Text(if (netTotal != null && diskTotal != null) "حجم الكتاب كاملاً: تنزيل ${mb(netTotal)} من الإنترنت (مقاس فعليًا)، ويشغل ${mb(diskTotal)} على الجهاز (حجم الملفات التي يحفظها التطبيق)." else "حجم هذا الكتاب غير متاح.", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { confirmBook = true }) { Text("تنزيل الكتاب كاملاً") }
                if (anyRunning) OutlinedButton(onClick = { suras.forEach { mgr.pause(bookId, it.index) } }) { Text("إيقاف مؤقت للكل") }
            }
            OutlinedButton(onClick = { expanded = !expanded }, Modifier.fillMaxWidth()) { Text(if (expanded) "إخفاء اختيار السور" else "اختيار السور للتنزيل") }
            if (expanded) SurahMultiPicker(suras, sel) { sel = it }
            if (expanded) SelectionGroupRow(
                selected = suras.filter { it.index in sel },
                sizeText = suras.filter { it.index in sel }.let { chosen ->
                    val net = chosen.map { MeasuredSizes.tafsirNet(ctx, bookId, it.index) }; val disk = chosen.map { MeasuredSizes.tafsirDisk(ctx, bookId, it.index) }
                    if (chosen.isEmpty()) "" else if (net.any { it == null } || disk.any { it == null }) "حجم المحدد غير متاح كاملاً." else "حجم المحدد: تنزيل ${mb(net.filterNotNull().sum())} (مقاس فعليًا)، ويشغل ${mb(disk.filterNotNull().sum())} على الجهاز (حجم الملفات التي يحفظها التطبيق). المساحة الحرة: ${mb(AudioDownloadManager.get(ctx).freeBytes())}."
                },
                running = suras.filter { it.index in sel }.count { (jobs[mgr.key(bookId, it.index)] ?: TafsirDownloadManager.JobState()).running },
                complete = suras.filter { it.index in sel }.count { counts[it.index] >= it.ayahCount },
                onStart = { mgr.startMany(bookId, suras.filter { it.index in sel && counts[it.index] < it.ayahCount }.map { it.index to it.ayahCount }) },
                onPause = { suras.filter { it.index in sel }.forEach { mgr.pause(bookId, it.index) } },
                onDelete = { suras.filter { it.index in sel && counts[it.index] > 0 }.forEach { mgr.delete(bookId, it.index) } },
            )
            if (expanded) suras.filter { it.index in sel }.forEach { s ->
                val job = jobs[mgr.key(bookId, s.index)] ?: TafsirDownloadManager.JobState()
                val have = counts[s.index]; val complete = have >= s.ayahCount
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${s.index}. ${s.arabicName}  (${MeasuredSizes.tafsirNet(ctx, bookId, s.index)?.let { mb(it) } ?: "حجم غير متاح"})", fontWeight = FontWeight.SemiBold)
                    Text(if (job.running) "$have/${s.ayahCount} آية، ${job.message}" else if (complete) "منزّلة بالكامل" else if (have > 0) "$have/${s.ayahCount} آية. ${job.message}" else job.message.ifBlank { "غير منزّلة" }, color = Color(0xFF66736C))
                    if (job.running && job.total > 0) LinearProgressIndicator(progress = { have.toFloat() / job.total }, Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (job.running) OutlinedButton(onClick = { mgr.pause(bookId, s.index) }) { Text("إيقاف مؤقت") }
                        else if (!complete) OutlinedButton(onClick = { mgr.start(bookId, s.index, s.ayahCount) }) { Text(if (have > 0) "متابعة" else "تنزيل") }
                        if (have > 0 && !job.running) OutlinedButton(onClick = { mgr.delete(bookId, s.index) }) { Text("حذف") }
                    }
                }
            }
            if (used > 0) OutlinedButton(onClick = { mgr.deleteBook(bookId) }, Modifier.fillMaxWidth()) { Text("حذف تنزيلات هذا الكتاب") }
        }
    }
    if (confirmBook) {
        val free = AudioDownloadManager.get(ctx).freeBytes()
        val needDisk = diskTotal?.let { (it - used).coerceAtLeast(0) }
        val enough = needDisk != null && free >= needDisk + 50L * 1024 * 1024
        AlertDialog(onDismissRequest = { confirmBook = false },
            title = { Text("تنزيل ${book.name} كاملاً؟") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (netTotal != null) "حجم التنزيل: ${mb(netTotal)} (مقاس فعليًا)" else "الحجم غير متاح لهذا الكتاب.")
                    if (diskTotal != null) Text("يشغل على الجهاز: ${mb(diskTotal)}")
                    if (needDisk != null) Text("المتبقي بعد ما نُزِّل سابقًا: ${mb(needDisk)}")
                    Text("المساحة الحرة على الجهاز: ${mb(free)}")
                    if (needDisk != null && !enough) Text("المساحة غير كافية (يلزم المتبقي + 50 ميغابايت احتياطي).", color = Color(0xFF9A3B3B))
                }
            },
            confirmButton = { TextButton(enabled = enough || needDisk == null, onClick = { mgr.startMany(bookId, suras.filter { counts[it.index] < it.ayahCount }.map { it.index to it.ayahCount }); confirmBook = false }) { Text("ابدأ التنزيل") } },
            dismissButton = { TextButton(onClick = { confirmBook = false }) { Text("إلغاء") } })
    }
}
