package com.example.quranoffline.data

import java.net.HttpURLConnection
import java.net.URI
import org.json.JSONObject

/** Runtime audio metadata only. No Quran text or speech-recognition behavior is replaced. */
object QuranComAudio {
 const val AYAH_RECITATION_ID=6 // API catalog: Mahmoud Khalil Al-Husary, Murattal.
 const val API="https://api.quran.com/api/v4"
 /** v18: every reciter's ayah files sit at one fixed directory plus SSSAAA.mp3 (checked live 2026-12-01 for all 12 reciters).
  *  Playing an ayah therefore needs no metadata call; the Quran Foundation API stays as the fallback when a file is missing. */
 private val ayahRoots=mapOf(
  1 to "https://verses.quran.com/AbdulBaset/Mujawwad/mp3/",
  2 to "https://verses.quran.com/AbdulBaset/Murattal/mp3/",
  3 to "https://verses.quran.com/Sudais/mp3/",
  4 to "https://verses.quran.com/Shatri/mp3/",
  5 to "https://verses.quran.com/Rifai/mp3/",
  6 to "https://mirrors.quranicaudio.com/everyayah/Husary_64kbps/",
  7 to "https://verses.quran.com/Alafasy/mp3/",
  8 to "https://verses.quran.com/Minshawi/Mujawwad/mp3/",
  9 to "https://verses.quran.com/Minshawi/Murattal/mp3/",
  10 to "https://verses.quran.com/Shuraym/mp3/",
  11 to "https://mirrors.quranicaudio.com/everyayah/Mohammad_al_Tablaway_128kbps/",
  12 to "https://mirrors.quranicaudio.com/everyayah/Husary_Muallim_128kbps/",
 )
 /** Direct ayah file for the current reciter, or null when its root is unknown (then the API path is used). */
 fun directAyahUrl(surah:Int,ayah:Int):String? {
  require(surah in 1..114&&ayah>0)
  val root=ayahRoots[Reciters.currentId]?:return null
  return root+"%03d%03d.mp3".format(java.util.Locale.ROOT,surah,ayah)
 }
 fun ayah(surah:Int,ayah:Int):String {require(surah in 1..114&&ayah>0);return "quranapi://ayah/$surah/$ayah"}
 fun word(surah:Int,ayah:Int,index:Int,text:String,count:Int):String {require(index>=0);return "quranapi://word/$surah/$ayah/${index+1}?count=$count&text="+java.net.URLEncoder.encode(text,"UTF-8")}
 // Waqf/pause marks and the spaces the API puts before them are not part of the word identity.
 fun normalizedWord(text:String)=normalized(waqfMarks.replace(text,"")).replace(Regex("\\s"),"")
  .replace('\u0649','\u064A') // alif maqsura and ya are the same sound; the asset and the API disagree
  .replace('\u0629','\u0647') // ta marbuta and ha are the same sound
 private val waqfMarks=Regex("[\\u0615\\u06D6-\\u06ED]")
 fun normalized(text:String)=java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFKD).replace(Regex("[\\p{M}ـ]"),"").replace('ٱ','ا').replace('أ','ا').replace('إ','ا').replace('آ','ا')
 /** v25.16: the official API numbers word files with a gap after each pause sign (wbw/004_070_006.mp3 for word 5 of 4:70, the last word points to a file that does not exist).
  * The real files are numbered 1..N by word position, so the file name uses the position. */
 fun wordFileUrl(apiUrl:String,position:Int):String=Regex("_\\d+\\.mp3$").replace(apiUrl,"_%03d.mp3".format(java.util.Locale.ROOT,position))
 val wordCountMismatch=setOf("2:181","8:6","13:37","15:7","27:20","36:22","37:130")
 fun isReference(source:String)=source.startsWith("quranapi://")
 private fun read(path:String):JSONObject {
  var attempt=0
  while(true){
   val c=URI(API+path).toURL().openConnection()as HttpURLConnection
   try{
    c.connectTimeout=5000;c.readTimeout=8000;c.setRequestProperty("Accept","application/json")
    val code=c.responseCode
    // v18: honour 429/503 with Retry-After instead of failing the play, as the downloader already does.
    if((code==429||code==503)&&attempt<2){
     attempt++
     val wait=(c.getHeaderField("Retry-After")?.trim()?.toLongOrNull()?:(1L shl attempt)).coerceIn(1,20)
     c.disconnect();Thread.sleep(wait*1000);continue
    }
    check(code==200){"HTTP $code $path"}
    val raw=c.inputStream.bufferedReader().use{it.readText()};require(raw.length<=2000000);return JSONObject(raw)
   } finally { runCatching{c.disconnect()} }
  }
 }
 /**
  * v25.20: the host's recitation file for the surah already carries every ayah's own URL, so one small file answers
  * what /recitations/<id>/by_ayah/<key> answered. Null (and the API is asked) when the host is off, the file is not
  * 200, is not JSON, is for another reciter or surah, or has no URL for this ayah.
  */
 private fun hostAyahUrl(surah:Int,ayah:Int):String? {
  if(!ContentBackend.enabled)return null
  return try{
   val c=ContentBackend.openConnection(ContentBackend.recitationUrl(Reciters.currentId,surah))
   c.connectTimeout=5000;c.readTimeout=8000;c.setRequestProperty("Accept","application/json")
   try{
    if(c.responseCode!=200)null else{
     val o=JSONObject(c.inputStream.bufferedReader().use{it.readText()})
     if(o.optInt("reciter",-1)!=Reciters.currentId||o.optInt("surah",-1)!=surah)null else{
      val vs=o.optJSONArray("verses");var url:String?=null
      if(vs!=null)for(i in 0 until vs.length()){val v=vs.getJSONObject(i);if(v.optInt("verse_number",-1)==ayah){url=v.optJSONObject("audio")?.optString("url","")?.takeIf{it.isNotBlank()};break}}
      if(url==null)null else media(url,"https://verses.quran.com/")
     }
    }
   }finally{runCatching{c.disconnect()}}
  }catch(e:Exception){null}
 }
 /** The Quran Foundation metadata lookup for one ayah. This is the fallback path. */
 fun resolveAyahViaApi(surah:Int,ayah:Int):String {
  require(surah in 1..114&&ayah>0)
  val key="$surah:$ayah"
  hostAyahUrl(surah,ayah)?.let{return it}
  val root=read("/recitations/${Reciters.currentId}/by_ayah/$key");val rows=root.getJSONArray("audio_files");require(rows.length()==1);val row=rows.getJSONObject(0);require(row.getString("verse_key")==key)
  return media(row.getString("url"),"https://verses.quran.com/")
 }
 /** Resolve a reference through the API only, ignoring the direct roots (used after a direct file fails). */
 fun resolveViaApi(source:String):String {
  if(!isReference(source))return source
  val u=URI(source);val parts=u.path.trim('/').split('/');val surah=parts[0].toInt();val ayah=parts[1].toInt();require(surah in 1..114&&ayah>0)
  return when(u.host){
   "ayah"->{require(parts.size==2);resolveAyahViaApi(surah,ayah)}
   "word"->resolve(source)
   else->error("Unknown audio reference")
  }
 }
 fun media(value:String,base:String):String {
  val uri=URI(if(value.startsWith("//"))"https:$value"else value).let{if(it.isAbsolute)it else URI(base).resolve(it)}
  require(uri.scheme=="https"&&uri.host in setOf("audio.qurancdn.com","verses.quran.com","verses.quran.foundation","mirrors.quranicaudio.com","download.quranicaudio.com")&&uri.userInfo==null&&uri.port in setOf(-1,443)&&uri.fragment==null)
  return uri.toASCIIString()
 }
 fun resolve(source:String):String {
  if(!isReference(source))return source
  val u=URI(source);val parts=u.path.trim('/').split('/');val surah=parts[0].toInt();val ayah=parts[1].toInt();require(surah in 1..114&&ayah>0)
  val key="$surah:$ayah"
  return when(u.host){
   "ayah"->{require(parts.size==2);directAyahUrl(surah,ayah)?:resolveAyahViaApi(surah,ayah)}
   "word"->{require(parts.size==3);val position=parts[2].toInt()
    // v25.19: no API call at play time. The word file name is fixed (wbw/SSS_AAA_WWW.mp3, numbered by position) and the app's own word count equals the API's for all
    // ayahs except the 7 in wordCountMismatch (checked against all 114 chapters). The API round trip stalled ~45 s on the user's network.
    run{val cnt=u.rawQuery?.split("&")?.firstOrNull{it.startsWith("count=")}?.substringAfter("=")?.toIntOrNull()
     if(cnt!=null&&position in 1..cnt&&key !in wordCountMismatch)return media("wbw/%03d_%03d_%03d.mp3".format(java.util.Locale.ROOT,surah,ayah,position),"https://audio.qurancdn.com/")}
    val verse=read("/verses/by_key/$key?words=true&word_fields=audio_url,text_uthmani,text_imlaei").getJSONObject("verse");require(verse.getString("verse_key")==key);val words=verse.getJSONArray("words");val query=u.rawQuery.split("&").associate{val pair=it.split("=",limit=2);pair[0] to java.net.URLDecoder.decode(pair[1],"UTF-8")};require((0 until words.length()).count{words.getJSONObject(it).getString("char_type_name")=="word"}==query.getValue("count").toInt()){ "Word count differs; refusing guessed alignment" };val matches=(0 until words.length()).map{words.getJSONObject(it)}.filter{it.getInt("position")==position&&it.getString("char_type_name")=="word"};require(matches.size==1){"Exact word audio unavailable"};val row=matches.single();require(normalizedWord(query.getValue("text")) in listOf(normalizedWord(row.getString("text_uthmani")),normalizedWord(row.getString("text_imlaei")))){"Word identity differs; refusing guessed alignment"};media(wordFileUrl(matches.single().getString("audio_url"),position),"https://audio.qurancdn.com/")}
   else->error("Unknown audio reference")
  }
 }
}
