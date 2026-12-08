package com.mikhaildezprofi.opentune.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

object AudiusApi {
    private const val BASE_URL = "https://api.audius.co/v1"

    suspend fun searchTracks(query: String, limit: Int = 25): List<Track> = requestTracks(
        "$BASE_URL/tracks/search?query=${URLEncoder.encode(query, Charsets.UTF_8.name())}&limit=$limit"
    )

    suspend fun trendingTracks(limit: Int = 50): List<Track> =
        requestTracks("$BASE_URL/tracks/trending?time=week&limit=$limit")

    private suspend fun requestTracks(endpoint: String): List<Track> = withContext(Dispatchers.IO) {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "OpenTune/0.1 Android")
        }
        try {
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }
                ?: error("Audius вернул пустой ответ (HTTP $code)")
            if (code !in 200..299) error("Audius API: HTTP $code")
            val data = JSONObject(body).optJSONArray("data") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                    if (!item.optBoolean("is_streamable", false)) continue
                    val permalink = item.optString("permalink").takeIf { it.startsWith("/") }
                    val title = item.optString("title", "Без названия")
                    val artist = item.optJSONObject("user")?.optString("name").orEmpty()
                        .ifBlank { "Неизвестный исполнитель" }
                    val artwork = item.optJSONObject("artwork")?.optString("150x150")
                        ?.takeIf { it.startsWith("https://") }
                    add(Track(
                        id = "audius:$id", title = title, artist = artist,
                        streamUrl = "$BASE_URL/tracks/$id/stream", artworkUrl = artwork,
                        sourceUrl = permalink?.let { "https://audius.co$it" },
                        durationMs = item.optLong("duration", 0L) * 1000L,
                        source = MusicSource.AUDIUS
                    ))
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
