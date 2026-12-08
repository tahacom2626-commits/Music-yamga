
package com.tahamusic.player

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay
import java.util.concurrent.Executor

private val Purple = Color(0xFF9B5CFF)
private val Pink = Color(0xFFE34DFF)
private val Dark = Color(0xFF090910)
private val CardDark = Color(0xFF171522)
private val Muted = Color(0xFF9994A8)

class MainActivity : ComponentActivity() {

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null

    private val audioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        if (it) loadMusic()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkPermission()
        connectPlayer()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Purple,
                    background = Dark,
                    surface = CardDark
                )
            ) {
                MusicScreen(
                    getTracks = { MusicRepository(this).getAllTracks() },
                    playTrack = { track, tracks -> playTrack(track, tracks) },
                    player = controller
                )
            }
        }
    }

    private fun checkPermission() {
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            loadMusic()
        } else {
            audioPermission.launch(permission)
        }
    }

    private fun loadMusic() {
        // آهنگ‌ها هنگام نمایش صفحه از حافظه خوانده می‌شوند.
    }

    private fun connectPlayer() {
        val token = SessionToken(
            this,
            ComponentName(this, PlayerService::class.java)
        )

        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({
            try {
                controller = controllerFuture?.get()
                controller?.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        runOnUiThread { recreateContent() }
                    }
                })
                recreateContent()
            } catch (_: Exception) {
            }
        }, Executor { it.run() })
    }

    private fun recreateContent() {
        // Compose با تغییر وضعیت صفحه به‌روزرسانی می‌شود.
    }

    private fun playTrack(track: Track, tracks: List<Track>) {
        val player = controller ?: return
        val index = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        val items = tracks.map {
            MediaItem.Builder()
                .setUri(it.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(it.title)
                        .setArtist(it.artist)
                        .setAlbumTitle(it.album)
                        .build()
                )
                .build()
        }

        player.setMediaItems(items, index, 0L)
        player.prepare()
        player.play()
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onDestroy()
    }
}

@Composable
private fun MusicScreen(
    getTracks: () -> List<Track>,
    playTrack: (Track, List<Track>) -> Unit,
    player: MediaController?
) {
    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var selectedTab by remember { mutableStateOf("خانه") }
    var currentTrack by remember { mutableStateOf<Track?>(null) }
    var fullPlayer by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }
    var playlists by remember { mutableStateOf<Map<String, List<Long>>>(emptyMap()) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }

    val store = remember { PlaylistStore(
        androidx.compose.ui.platform.LocalContext.current
    ) }

    fun refresh() {
        tracks = try { getTracks() } catch (_: Exception) { emptyList() }
        playlists = store.getPlaylists()
    }

    LaunchedEffect(Unit) {
        refresh()
        while (true) {
            player?.let {
                position = it.currentPosition.coerceAtLeast(0L)
                duration = it.duration.coerceAtLeast(0L)
                isPlaying = it.isPlaying
                currentTrack = tracks.getOrNull(it.currentMediaItemIndex)
                shuffle = it.shuffleModeEnabled
                repeatMode = it.repeatMode
            }
            delay(500)
        }
    }

    val folders = tracks.groupBy { it.folder }
    val albums = tracks.groupBy { it.album }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF171020), Dark, Color(0xFF08080D))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(24.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        "TAHA MUSIC",
                        color = Color.White,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "YOUR MUSIC. YOUR WORLD.",
                        color = Purple,
                        fontSize = 10.sp,
                        letterSpacing = 2.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(45.dp)
                        .clip(CircleShape)
                        .background(Purple.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = Purple,
                        modifier = Modifier.size(27.dp)
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("خانه", "پوشه‌ها", "آهنگ‌ها", "آلبوم‌ها", "پلی‌لیست").forEach {
                    val active = selectedTab == it
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (active) Purple else CardDark)
                            .clickable { selectedTab = it }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            it,
                            color = if (active) Color.White else Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            if (selectedTab == "خانه") {
                Text(
                    "کتابخانه موسیقی",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    "${tracks.size} آهنگ در دستگاه شما",
                    color = Muted,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(18.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeCard(
                        "آهنگ‌ها",
                        tracks.size.toString(),
                        Icons.Default.MusicNote,
                        Modifier.weight(1f)
                    ) { selectedTab = "آهنگ‌ها" }
                    HomeCard(
                        "پوشه‌ها",
                        folders.size.toString(),
                        Icons.Default.Folder,
                        Modifier.weight(1f)
                    ) { selectedTab = "پوشه‌ها" }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HomeCard(
                        "آلبوم‌ها",
                        albums.size.toString(),
                        Icons.Default.Album,
                        Modifier.weight(1f)
                    ) { selectedTab = "آلبوم‌ها" }
                    HomeCard(
                        "پلی‌لیست‌ها",
                        playlists.size.toString(),
                        Icons.Default.QueueMusic,
                        Modifier.weight(1f)
                    ) { selectedTab = "پلی‌لیست" }
                }

                Spacer(Modifier.height(24.dp))
                Text(
                    "آخرین آهنگ‌ها",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                TrackList(tracks.take(8), tracks, playTrack)
            } else if (selectedTab == "آهنگ‌ها") {
                SectionTitle("تمام آهنگ‌ها", "${tracks.size} آهنگ")
                TrackList(tracks, tracks, playTrack)
            } else if (selectedTab == "پوشه‌ها") {
                SectionTitle("پوشه‌های موسیقی", "${folders.size} پوشه")
                LazyColumn {
                    folders.forEach { (name, songs) ->
                        item {
                            FolderRow(name, songs.size) {
                                selectedTab = "آهنگ‌ها"
                            }
                        }
                    }
                }
            } else if (selectedTab == "آلبوم‌ها") {
                SectionTitle("آلبوم‌ها", "${albums.size} آلبوم")
                LazyColumn {
                    albums.forEach { (name, songs) ->
                        item {
                            FolderRow(name, songs.size) {
                                selectedTab = "آهنگ‌ها"
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle("پلی‌لیست‌های من", "${playlists.size} لیست")
                    IconButton(onClick = { showCreatePlaylist = true }) {
                        Icon(Icons.Default.Add, null, tint = Purple)
                    }
                }

                LazyColumn {
                    playlists.forEach { (name, ids) ->
                        item {
                            FolderRow(name, ids.size) {}
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            currentTrack?.let { track ->
                MiniPlayer(
                    track = track,
                    playing = isPlaying,
                    onPlay = {
                        if (player?.isPlaying == true) player.pause()
                        else player?.play()
                    },
                    onOpen = { fullPlayer = true },
                    onNext = { player?.seekToNextMediaItem() }
                )
            }

            Spacer(Modifier.height(8.dp))
        }

        if (fullPlayer && currentTrack != null) {
            FullPlayer(
                track = currentTrack!!,
                playing = isPlaying,
                position = position,
                duration = duration,
                shuffle = shuffle,
                repeatMode = repeatMode,
                onClose = { fullPlayer = false },
                onPlay = {
                    if (player?.isPlaying == true) player.pause()
                    else player?.play()
                },
                onNext = { player?.seekToNextMediaItem() },
                onPrevious = { player?.seekToPreviousMediaItem() },
                onShuffle = {
                    player?.shuffleModeEnabled = !(player?.shuffleModeEnabled ?: false)
                },
                onRepeat = {
                    val next = when (player?.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    player?.repeatMode = next
                },
                onSeek = { player?.seekTo(it) }
            )
        }

        if (showCreatePlaylist) {
            AlertDialog(
                onDismissRequest = { showCreatePlaylist = false },
                containerColor = CardDark,
                title = { Text("پلی‌لیست جدید", color = Color.White) },
                text = {
                    OutlinedTextField(
                        value = playlistName,
                        onValueChange = { playlistName = it },
                        label = { Text("نام پلی‌لیست") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val name = playlistName.trim()
                        if (name.isNotEmpty()) {
                            store.savePlaylist(name, emptyList())
                            playlists = store.getPlaylists()
                        }
                        playlistName = ""
                        showCreatePlaylist = false
                    }) {
                        Text("ساختن", color = Purple)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCreatePlaylist = false }) {
                        Text("لغو", color = Muted)
                    }
                }
            )
        }
    }
}

@Composable
private fun HomeCard(
    title: String,
    count: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF29203D), Color(0xFF171522))
                )
            )
            .clickable { onClick() }
            .padding(16.dp)
    ) {
        Icon(icon, null, tint = Purple, modifier = Modifier.size(25.dp))
        Spacer(Modifier.height(15.dp))
        Text(count, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(title, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(15.dp))
    }
}

@Composable
private fun TrackList(
    songs: List<Track>,
    allTracks: List<Track>,
    playTrack: (Track, List<Track>) -> Unit
) {
    LazyColumn {
        items(songs, key = { it.id }) { track ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { playTrack(track, allTracks) }
                    .padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.linearGradient(listOf(Purple, Color(0xFF44245F)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.MusicNote, null, tint = Color.White)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp)
                ) {
                    Text(
                        track.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        track.artist,
                        color = Muted,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }

                Icon(Icons.Default.MoreVert, null, tint = Muted)
            }
        }
    }
}

@Composable
private fun FolderRow(
    name: String,
    count: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(CardDark)
            .clickable { onClick() }
            .padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Folder, null, tint = Purple, modifier = Modifier.size(27.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(name, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text("$count مورد", color = Muted, fontSize = 11.sp)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Muted)
    }
    Spacer(Modifier.height(9.dp))
}

@Composable
private fun MiniPlayer(
    track: Track,
    playing: Boolean,
    onPlay: () -> Unit,
    onOpen: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF211A30))
            .clickable { onOpen() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(43.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Purple),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.MusicNote, null, tint = Color.White)
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(track.title, color = Color.White, fontSize = 12.sp, maxLines = 1)
            Text(track.artist, color = Muted, fontSize = 10.sp, maxLines = 1)
        }
        IconButton(onClick = onPlay) {
            Icon(
                if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                null,
                tint = Color.White
            )
        }
        IconButton(onClick = onNext) {
            Icon(Icons.Default.SkipNext, null, tint = Purple)
        }
    }
}

@Composable
private fun FullPlayer(
    track: Track,
    playing: Boolean,
    position: Long,
    duration: Long,
    shuffle: Boolean,
    repeatMode: Int,
    onClose: () -> Unit,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onSeek: (Long) -> Unit
) {
    var sliderPosition by remember(track.id) { mutableFloatStateOf(position.toFloat()) }

    LaunchedEffect(position) {
        sliderPosition = position.toFloat()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF302044), Color(0xFF100D19), Dark)
                )
            )
            .padding(horizontal = 25.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White)
            }
            Text(
                "NOW PLAYING",
                color = Muted,
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            IconButton(onClick = {}) {
                Icon(Icons.Default.MoreVert, null, tint = Color.White)
            }
        }

        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFB05CFF), Color(0xFF4D287A), Color(0xFF171323))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.GraphicEq,
                null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(120.dp)
            )
        }

        Spacer(Modifier.height(35.dp))

        Text(
            track.title,
            color = Color.White,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(track.artist, color = Muted, fontSize = 14.sp)

        Spacer(Modifier.height(25.dp))

        Slider(
            value = sliderPosition.coerceIn(0f, duration.coerceAtLeast(1L).toFloat()),
            onValueChange = { sliderPosition = it },
            onValueChangeFinished = { onSeek(sliderPosition.toLong()) },
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = Purple,
                activeTrackColor = Purple,
                inactiveTrackColor = Color(0xFF51475E)
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatTime(position), color = Muted, fontSize = 11.sp)
            Text(formatTime(duration), color = Muted, fontSize = 11.sp)
        }

        Spacer(Modifier.height(15.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onShuffle) {
                Icon(
                    Icons.Default.Shuffle,
                    null,
                    tint = if (shuffle) Purple else Muted
                )
            }
            IconButton(onClick = onPrevious) {
                Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(35.dp))
            }
            IconButton(
                onClick = onPlay,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Purple)
            ) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    null,
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(35.dp))
            }
            IconButton(onClick = onRepeat) {
                Icon(
                    if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    null,
                    tint = if (repeatMode != Player.REPEAT_MODE_OFF) Purple else Muted
                )
            }
        }

        Spacer(Modifier.weight(1f))
    }
}

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
