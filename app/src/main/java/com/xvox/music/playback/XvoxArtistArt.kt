package com.xvox.music.playback

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/* =====================================================================
   XVOX ARTIST ART — real artist photos from the free Deezer catalog API
   (no key needed). Cached per artist name; null = no image found.
   ===================================================================== */

object XvoxArtistArt {
    private val cache = ConcurrentHashMap<String, ImageBitmap?>()

    suspend fun fetch(name: String): ImageBitmap? = withContext(Dispatchers.IO) {
        if (cache.containsKey(name)) return@withContext cache[name]
        runCatching {
            val api = URL(
                "https://api.deezer.com/search/artist?q=" +
                    URLEncoder.encode(name, "UTF-8") + "&limit=1"
            )
            val conn = api.openConnection() as HttpURLConnection
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val pic = JSONObject(body)
                .getJSONArray("data")
                .optJSONObject(0)
                ?.optString("picture_big")
                ?.takeIf { it.isNotBlank() }
                ?: return@runCatching null
            val pconn = URL(pic).openConnection() as HttpURLConnection
            pconn.connectTimeout = 6000
            pconn.readTimeout = 6000
            val bmp = BitmapFactory.decodeStream(pconn.inputStream)
            pconn.disconnect()
            bmp?.asImageBitmap()
        }.getOrNull().also { cache[name] = it }
    }
}
