package com.mikhaildezprofi.opentune

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.mikhaildezprofi.opentune.data.MusicSource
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

private val Ink = Color(0xFF090A0F)
private val Panel = Color(0xFF171923)
private val Violet = Color(0xFFB99BFF)
private val Muted = Color(0xFF9699A8)

private enum class PlayerTab { HOME, LIBRARY, FAVORITES }

@Composable
private fun OpenTuneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet,
            secondary = Color(0xFF8ED8D0),
            background = Ink,
            surface = Panel,
            onBackground = Color(0xFFF5F3FA),
            onSurface = Color(0xFFF5F3FA)
        ),
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenTuneScreen(player: MediaController?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var source by remember { mutableStateOf(MusicSource.AUDIUS) }
    var selectedTab by remember { mutableStateOf(PlayerTab.HOME) }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    val favorites = remember { mutableStateListOf<Track>() }
    var currentTrack by remember { mutableStateOf<Track?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Подбираем музыку для тебя…") }
    var hasLocalPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission()) == PackageManager.PERMISSION_GRANTED)
    }

    fun play(track: Track) {
        currentTrack = track
        val item = MediaItem.Builder()
            .setUri(Uri.parse(track.streamUrl))
            .setMediaId(track.id)
            .setMediaMetadata(
                MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist)
                    .setArtworkUri(track.artworkUrl?.let(Uri::parse)).build()
            ).build()
        player?.setMediaItem(item)
        player?.prepare()
        player?.play()
        isPlaying = true
        status = "Сейчас играет: ${track.title}"
    }

    fun loadLibrary() {
        if (!hasLocalPermission) {
            status = "Разреши доступ к аудиофайлам телефона."
            return
        }
        scope.launch {
            loading = true
            status = "Сканируем локальную библиотеку…"
            runCatching { LocalMusicRepository.search(context, "") }
                .onSuccess {
                    results = it
                    status = if (it.isEmpty()) "В локальной библиотеке пока ничего не найдено." else "Треки на телефоне: ${it.size}"
                }
                .onFailure { status = "Не удалось прочитать библиотеку: ${it.message}" }
            loading = false
        }
    }

    fun loadAudius() {
        scope.launch {
            loading = true
            status = "Загружаем популярное из Audius…"
            runCatching { AudiusApi.trendingTracks() }
                .onSuccess {
                    results = it
                    status = if (it.isEmpty()) "Audius пока не вернул треки." else "Популярное в Audius"
                }
                .onFailure { status = "Audius временно недоступен: ${it.message}" }
            loading = false
        }
    }

    fun playRandomAudius() {
        scope.launch {
            loading = true
            status = "Выбираем случайный трек из Audius…"
            runCatching { AudiusApi.trendingTracks().shuffled().firstOrNull() }
                .onSuccess { track ->
                    if (track == null) status = "Audius не вернул доступных треков. Попробуй позже."
                    else {
                        results = listOf(track) + results.filterNot { it.id == track.id }
                        play(track)
                    }
                }
                .onFailure { status = "Не удалось получить музыку из Audius: ${it.message}" }
            loading = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasLocalPermission = granted
        if (granted) {
            source = MusicSource.LOCAL
            selectedTab = PlayerTab.LIBRARY
            loadLibrary()
        } else status = "Доступ к локальной музыке не предоставлен."
    }

    LaunchedEffect(Unit) { loadAudius() }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Panel,
                modifier = Modifier.width(300.dp)
            ) {
                Text("ИСТОЧНИК МУЗЫКИ", modifier = Modifier.padding(start = 22.dp, top = 30.dp, bottom = 18.dp),
                    color = Muted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                NavigationDrawerItem(
                    label = { Text("Audius") },
                    selected = source == MusicSource.AUDIUS,
                    onClick = {
                        source = MusicSource.AUDIUS
                        selectedTab = PlayerTab.HOME
                        scope.launch { drawerState.close() }
                        loadAudius()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = Color(0xFF302747),
                        selectedTextColor = Violet,
                        unselectedTextColor = Color.White
                    )
                )
                NavigationDrawerItem(
                    label = { Text("Локальная музыка") },
                    selected = source == MusicSource.LOCAL,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (hasLocalPermission) {
                            source = MusicSource.LOCAL
                            selectedTab = PlayerTab.LIBRARY
                            loadLibrary()
                        } else permissionLauncher.launch(audioPermission())
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = Color(0xFF302747),
                        selectedTextColor = Violet,
                        unselectedTextColor = Color.White
                    )
                )
                Spacer(Modifier.height(18.dp))
                Text("По умолчанию: Audius", modifier = Modifier.padding(horizontal = 22.dp),
                    color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    ) {
        Scaffold(
            containerColor = Ink,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("OpenTune", fontWeight = FontWeight.Bold)
                            Text(
                                when (selectedTab) {
                                    PlayerTab.HOME -> "МУЗЫКА БЕЗ ГРАНИЦ"
                                    PlayerTab.LIBRARY -> "ТВОЯ БИБЛИОТЕКА"
                                    PlayerTab.FAVORITES -> "ИЗБРАННОЕ"
                                },
                                color = Muted, style = MaterialTheme.typography.labelSmall
                            )
                        }
                    },
                    navigationIcon = {
                        Text("☰", modifier = Modifier.clickable { scope.launch { drawerState.open() } }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                            color = Color.White, style = MaterialTheme.typography.headlineSmall)
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink)
                )
            },
            bottomBar = {
                Column {
                    currentTrack?.let { track ->
                        Surface(color = Panel, tonalElevation = 8.dp) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable {
                                        if (isPlaying) { player?.pause(); isPlaying = false }
                                        else { player?.play(); isPlaying = true }
                                    }
                                    .padding(horizontal = 18.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(track.title, maxLines = 1, fontWeight = FontWeight.SemiBold)
                                    Text(track.artist, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                Text(if (isPlaying) "Ⅱ" else "▶", color = Violet, style = MaterialTheme.typography.headlineSmall)
                            }
                        }
                    }
                    Surface(color = Color(0xFF10111A), tonalElevation = 12.dp) {
                        Row(
                            Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BottomNavItem("⌂", "Главная", selectedTab == PlayerTab.HOME) {
                                selectedTab = PlayerTab.HOME
                                if (source != MusicSource.AUDIUS) {
                                    source = MusicSource.AUDIUS
                                    loadAudius()
                                }
                            }
                            BottomNavItem("▥", "Библиотека", selectedTab == PlayerTab.LIBRARY) {
                                if (hasLocalPermission) {
                                    selectedTab = PlayerTab.LIBRARY
                                    source = MusicSource.LOCAL
                                    loadLibrary()
                                } else permissionLauncher.launch(audioPermission())
                            }
                            BottomNavItem("♡", "Избранное", selectedTab == PlayerTab.FAVORITES) {
                                selectedTab = PlayerTab.FAVORITES
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (selectedTab == PlayerTab.HOME) {
                    Spacer(Modifier.height(4.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = Panel)
                    ) {
                        Box(
                            Modifier.fillMaxWidth()
                                .background(Brush.linearGradient(listOf(Color(0xFF302747), Color(0xFF191A26), Color(0xFF11131B))))
                                .padding(horizontal = 22.dp, vertical = 26.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("ТВОЯ МУЗЫКА. БЕЗ ГРАНИЦ.", color = Violet,
                                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("Музыка без\nграниц", style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold, color = Color.White)
                                Text("Открой для себя что-нибудь новое.", color = Color(0xFFCAC6D5))
                                Box(
                                    Modifier.size(width = 76.dp, height = 48.dp).clip(CircleShape)
                                        .background(Violet).clickable(enabled = !loading) { playRandomAudius() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("▶", color = Color(0xFF17121F), style = MaterialTheme.typography.headlineSmall)
                                }
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (selectedTab == PlayerTab.LIBRARY) "Музыка на телефоне" else "Твои любимые треки",
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (selectedTab) {
                            PlayerTab.HOME -> "Популярное в Audius"
                            PlayerTab.LIBRARY -> "Моя библиотека"
                            PlayerTab.FAVORITES -> "Избранные треки"
                        },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(if (loading) "ЗАГРУЗКА…" else status, color = Muted,
                        style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }

                val visibleTracks = when (selectedTab) {
                    PlayerTab.HOME -> results.filter { it.source == MusicSource.AUDIUS }
                    PlayerTab.LIBRARY -> results.filter { it.source == MusicSource.LOCAL }
                    PlayerTab.FAVORITES -> favorites.toList()
                }

                if (selectedTab == PlayerTab.FAVORITES && visibleTracks.isEmpty()) {
                    Text("Здесь появятся треки, которые ты отметишь сердечком.", color = Muted,
                        modifier = Modifier.padding(top = 8.dp))
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 14.dp)
                ) {
                    items(visibleTracks, key = { it.id }) { track ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .background(Panel).clickable { play(track) }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF302747)), contentAlignment = Alignment.Center) {
                                Text("♫", color = Violet, style = MaterialTheme.typography.titleLarge)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(track.title, maxLines = 1, fontWeight = FontWeight.SemiBold)
                                Text(track.artist, maxLines = 1, color = Muted, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                if (favorites.any { it.id == track.id }) "♥" else "♡",
                                modifier = Modifier.clickable {
                                    if (favorites.any { it.id == track.id }) favorites.removeAll { it.id == track.id }
                                    else favorites.add(track)
                                }.padding(horizontal = 10.dp, vertical = 6.dp),
                                color = Violet, style = MaterialTheme.typography.titleLarge
                            )
                            Text("▶", color = Violet)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(icon: String, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.widthIn(min = 88.dp).fillMaxHeight().clickable(onClick = onClick).padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.width(26.dp).height(3.dp).clip(RoundedCornerShape(3.dp))
                .background(if (selected) Violet else Color.Transparent)
        )
        Spacer(Modifier.height(4.dp))
        Text(icon, color = if (selected) Violet else Color(0xFFB4B0C2),
            style = MaterialTheme.typography.titleLarge)
        Text(label, color = if (selected) Violet else Color(0xFFB4B0C2),
            style = MaterialTheme.typography.labelSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

private fun audioPermission(): String =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE
