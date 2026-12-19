package com.xvox.music.playback

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/* =====================================================================
   XVOX LYRICS — LRCLIB (lrclib.net, free, no API key).
   Order: embedded/.lrc sidecar first (XvoxLibrary), then LRCLIB synced,
   then plain. Cached in memory for the session.
   ===================================================================== */

object XvoxLyrics {
    private val cache = HashMap<String, List<Pair<Float, String>>>()
    private val negative = HashSet<String>()

    suspend fun fetch(title: String, artist: String, durationSec: Int): List<Pair<Float, String>> =
        withContext(Dispatchers.IO) {
            val key = "$title|$artist|$durationSec"
            cache[key]?.let { return@withContext it }
            if (key in negative) return@withContext emptyList()
            runCatching {
                val q = "https://lrclib.net/api/get?track_name=" +
                    URLEncoder.encode(title, "UTF-8") + "&artist_name=" +
                    URLEncoder.encode(artist, "UTF-8") + "&duration=$durationSec"
                val conn = URL(q).openConnection() as HttpURLConnection
                conn.connectTimeout = 6000
                conn.readTimeout = 6000
                conn.setRequestProperty("User-Agent", "Xvox/1.0")
                if (conn.responseCode != 200) {
                    negative.add(key)
                    return@withContext emptyList()
                }
                val body = conn.inputStream.bufferedReader().readText()
                conn.disconnect()
                val json = JSONObject(body)
                val synced = json.optString("syncedLyrics").orEmpty()
                val parsed = if (synced.isNotBlank()) parseLrc(synced) else emptyList()
                val result = parsed.ifEmpty {
                    val plain = json.optString("plainLyrics").orEmpty()
                    plain.lines().filter { it.isNotBlank() }
                        .mapIndexed { i, l -> (i * 4f) to l }
                }
                cache[key] = result
                result
            }.getOrElse {
                negative.add(key)
                emptyList()
            }
        }

    fun parseLrc(text: String): List<Pair<Float, String>> {
        val re = Regex("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]")
        val out = ArrayList<Pair<Float, String>>()
        text.lines().forEach { raw ->
            val ms = re.findAll(raw).toList()
            if (ms.isEmpty()) return@forEach
            val body = re.replace(raw, "").trim()
            if (body.isEmpty()) return@forEach
            ms.forEach { m ->
                val min = m.groupValues[1].toFloatOrNull() ?: 0f
                val sec = m.groupValues[2].toFloatOrNull() ?: 0f
                val frac = m.groupValues[3].let { if (it.isEmpty()) 0f else ("0.$it").toFloatOrNull() ?: 0f }
                out.add((min * 60f + sec + frac) to body)
            }
        }
        return out.sortedBy { it.first }
    }
}
