package com.mikhaildezprofi.opentune

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mikhaildezprofi.opentune.data.AudiusApi
import com.mikhaildezprofi.opentune.data.LocalMusicRepository
import com.mikhaildezprofi.opentune.data.Track
import com.mikhaildezprofi.opentune.player.PlaybackService
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val playerState = mutableStateOf<MediaController?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync().also { future ->
            future.addListener({ runCatching { playerState.value = future.get() } },
                ContextCompat.getMainExecutor(this))
        }
        setContent { OpenTuneTheme { OpenTuneScreen(playerState.value) } }
    }
    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        playerState.value = null
        super.onDestroy()
    }
}

@Composable
private fun OpenTuneTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFFB69CFF), secondary = Color(0xFF80CBC4),
        background = Color(0xFF101014), surface = Color(0xFF1A1A22)
    ), content = content)
}

@Composable
private fun OpenTuneScreen(player: MediaController?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var currentTrack by remember { mutableStateOf<Track?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ищем музыку в Audius и на телефоне.") }
    var hasLocalPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context,
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasLocalPermission = granted
        status = if (granted) "Доступ к локальной музыке разрешён." else "Доступ к локальной музыке не предоставлен."
    }
    fun search() {
        val term = query.trim()
        if (term.isEmpty() && !hasLocalPermission) {
            status = "Для просмотра локальной библиотеки сначала разреши доступ к музыке телефона."
            return
        }
        scope.launch {
            loading = true
            status = "Ищем в подключённых источниках…"
            val combined = mutableListOf<Track>()
            var sourceError: String? = null
            if (term.isNotEmpty()) {
                try { combined += AudiusApi.searchTracks(term) }
                catch (e: Exception) { sourceError = e.message ?: "ошибка Audius" }
            }
            if (hasLocalPermission) {
                runCatching { LocalMusicRepository.search(context, term) }
                    .onSuccess { combined += it }
                    .onFailure { if (sourceError == null) sourceError = it.message }
            }
            results = combined.distinctBy { it.id }
            status = when {
                combined.isNotEmpty() -> "Найдено: ${combined.size}. SoundCloud подключим после настройки credentials."
                sourceError != null -> "Ошибка источника: $sourceError"
                else -> "Ничего не найдено. Попробуй другой запрос."
            }
            loading = false
        }
    }
    fun play(track: Track) {
        currentTrack = track
        isPlaying = true
        val item = MediaItem.Builder().setUri(Uri.parse(track.streamUrl)).setMediaId(track.id)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist)
                .setArtworkUri(track.artworkUrl?.let(Uri::parse)).build()).build()
        player?.setMediaItem(item)
        player?.prepare()
        player?.play()
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("OpenTune", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Один плеер. Несколько музыкальных источников.", color = Color.LightGray)
            OutlinedTextField(value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(), label = { Text("Трек или исполнитель") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { search() }, enabled = !loading) { Text(if (loading) "Ищем…" else "Искать") }
                Button(onClick = {
                    if (hasLocalPermission) {
                        query = ""
                        search()
                    } else {
                        permissionLauncher.launch(
                            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                            else Manifest.permission.READ_EXTERNAL_STORAGE
                        )
                    }
                }) { Text(if (hasLocalPermission) "Показать музыку телефона" else "Подключить музыку телефона") }
            }
            Text(status, style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
            Text("Audius • Локальная музыка • SoundCloud (ожидает credentials)",
                style = MaterialTheme.typography.labelSmall)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.id }) { track ->
                    Card(Modifier.fillMaxWidth().clickable { play(track) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(14.dp)) {
                            Text(track.title, fontWeight = FontWeight.SemiBold)
                            Text(track.artist, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                            Text(track.sourceLabel, color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.labelSmall)
                            track.sourceUrl?.let { sourceUrl ->
                                Text("Оригинал на Audius", color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.clickable {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrl)))
                                    })
                            }
                        }
                    }
                }
            }
            currentTrack?.let { track ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF292438))) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("СЕЙЧАС ИГРАЕТ", style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
                            Text(track.title, fontWeight = FontWeight.Bold)
                            Text(track.artist, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = {
                            if (isPlaying) { player?.pause(); isPlaying = false }
                            else { player?.play(); isPlaying = true }
                        }) { Text(if (isPlaying) "Пауза" else "Play") }
                    }
                }
            }
        }
    }
}