package com.mikhaildezprofi.opentune.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object LocalMusicRepository {
    suspend fun search(context: Context, query: String): List<Track> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )
        val selection = MediaStore.Audio.Media.IS_MUSIC + " != 0 AND (" + MediaStore.Audio.Media.TITLE + " LIKE ? OR " + MediaStore.Audio.Media.ARTIST + " LIKE ?)"
        val args = arrayOf("%$query%", "%$query%")
        val sort = MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC"
        val result = mutableListOf<Track>()
        context.contentResolver.query(collection, projection, selection, args, sort)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id)
                result += Track(
                    id = "local:$id",
                    title = cursor.getString(titleCol) ?: "Без названия",
                    artist = cursor.getString(artistCol) ?: "Неизвестный исполнитель",
                    streamUrl = uri.toString(),
                    durationMs = cursor.getLong(durationCol),
                    source = MusicSource.LOCAL
                )
            }
        }
        result
    }
}