package com.mikhaildezprofi.opentune.data

enum class MusicSource { AUDIUS, SOUNDCLOUD, LOCAL }

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val streamUrl: String,
    val artworkUrl: String? = null,
    val sourceUrl: String? = null,
    val durationMs: Long = 0L,
    val source: MusicSource
) {
    val sourceLabel: String
        get() = when (source) {
            MusicSource.AUDIUS -> "Audius"
            MusicSource.SOUNDCLOUD -> "SoundCloud"
            MusicSource.LOCAL -> "На телефоне"
        }
}