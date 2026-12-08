
package com.tahamusic.player

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

@OptIn(UnstableApi::class)
class MainActivity : ComponentActivity() {

    private var controller: MediaController? = null
    private var controllerFuture:
        com.google.common.util.concurrent.ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        val launcher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) loadMusic()
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF1DB954),
                    background = Color(0xFF101010),
                    surface = Color(0xFF1B1B1B)
                )
            ) {
                var granted by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this,
                            permission
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }

                LaunchedEffect(Unit) {
                    if (granted) {
                        loadMusic()
                    } else {
                        launcher.launch(permission)
                    }
                }

                if (granted) {
                    MusicScreen(
                        repository = MusicRepository(this),
                        playlistStore = PlaylistStore(this),
                        playTrack = { track -> play(track) },
                        pause = { controller?.pause() },
                        resume = { controller?.play() }
                    )
                } else {
                    Box(
                        Modifier.fillMaxSize()
                            .background(Color(0xFF101010)),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(onClick = {
                            launcher.launch(permission)
                        }) {
                            Text("اجازه دسترسی به آهنگ‌ها")
                        }
                    }
                }
            }
        }
    }

    private fun loadMusic() {
        val token = SessionToken(
            this,
            ComponentName(this, PlayerService::class.java)
        )

        controllerFuture = MediaController.Builder(this, token)
            .buildAsync()

        controllerFuture?.addListener({
            try {
                controller = controllerFuture?.get()
            } catch (_: Exception) {
                controller = null
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun play(track: Track) {
        controller?.apply {
            setMediaItem(MediaItem.fromUri(track.uri))
            prepare()
            play()
        }
    }

    override fun onDestroy() {
        controllerFuture?.let {
            MediaController.releaseFuture(it)
        }
        controller = null
        super.onDestroy()
    }
}

@Composable
fun MusicScreen(
    repository: MusicRepository,
    playlistStore: PlaylistStore,
    playTrack: (Track) -> Unit,
    pause: () -> Unit,
    resume: () -> Unit
) {
    var tracks by remember {
        mutableStateOf(repository.getAllTracks())
    }

    var selectedFolder by remember {
        mutableStateOf<String?>(null)
    }

    var selectedTab by remember {
        mutableStateOf("Folders")
    }

    var playingTrack by remember {
        mutableStateOf<Track?>(null)
    }

    var playlistName by remember {
        mutableStateOf("")
    }

    var showPlaylistDialog by remember {
        mutableStateOf(false)
    }

    var playlists by remember {
        mutableStateOf(playlistStore.getPlaylists())
    }

    val folders = tracks.map { it.folder }.distinct().sorted()
    val albums = tracks.map { it.album }.distinct().sorted()

    val visibleTracks = when (selectedTab) {
        "Folders" -> if (selectedFolder == null) emptyList()
            else tracks.filter { it.folder == selectedFolder }
        "Albums" -> if (selectedFolder == null) emptyList()
            else tracks.filter { it.album == selectedFolder }
        "Playlists" -> emptyList()
        else -> tracks
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101010))
            .padding(16.dp)
    ) {
        Text(
            "TAHA MUSIC",
            color = Color(0xFF1DB954),
            fontSize = 27.sp
        )

        Spacer(Modifier.height(18.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Folders", "Songs", "Albums", "Playlists").forEach {
                Button(
                    onClick = {
                        selectedTab = it
                        selectedFolder = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == it)
                            Color(0xFF1DB954) else Color(0xFF292929)
                    )
                ) {
                    Text(it, fontSize = 11.sp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when (selectedTab) {
            "Folders" -> {
                if (selectedFolder == null) {
                    Text("YOUR FOLDERS", color = Color.White)
                    LazyColumn {
                        items(folders) { folder ->
                            MusicRow(
                                folder,
                                "${tracks.count { it.folder == folder }} آهنگ"
                            ) {
                                selectedFolder = folder
                            }
                        }
                    }
                } else {
                    TextButton(onClick = {
                        selectedFolder = null
                    }) {
                        Text("← برگشت به پوشه‌ها")
                    }
                    Text(selectedFolder ?: "", color = Color.White)
                    TrackList(visibleTracks, playTrack) {
                        playingTrack = it
                    }
                }
            }

            "Songs" -> {
                Text("ALL SONGS", color = Color.White)
                TrackList(tracks, playTrack) {
                    playingTrack = it
                }
            }

            "Albums" -> {
                if (selectedFolder == null) {
                    Text("YOUR ALBUMS", color = Color.White)
                    LazyColumn {
                        items(albums) { album ->
                            MusicRow(
                                album,
                                "${tracks.count { it.album == album }} آهنگ"
                            ) {
                                selectedFolder = album
                            }
                        }
                    }
                } else {
                    TextButton(onClick = {
                        selectedFolder = null
                    }) {
                        Text("← برگشت به آلبوم‌ها")
                    }
                    TrackList(visibleTracks, playTrack) {
                        playingTrack = it
                    }
                }
            }

            "Playlists" -> {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("YOUR PLAYLISTS", color = Color.White)
                    Button(onClick = {
                        showPlaylistDialog = true
                    }) {
                        Text("+ New")
                    }
                }

                LazyColumn {
                    items(playlists.keys.toList()) { name ->
                        MusicRow(
                            name,
                            "${playlists[name]?.size ?: 0} آهنگ"
                        ) {
                            val ids = playlists[name] ?: emptyList()
                            tracks.filter { it.id in ids }.firstOrNull()
                                ?.let {
                                    playingTrack = it
                                    playTrack(it)
                                }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        playingTrack?.let { track ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF242424)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = Color.White)
                        Text(track.artist, color = Color.Gray)
                    }

                    TextButton(onClick = pause) {
                        Text("Ⅱ")
                    }
                    TextButton(onClick = resume) {
                        Text("▶")
                    }
                }
            }
        }

        if (showPlaylistDialog) {
            AlertDialog(
                onDismissRequest = {
                    showPlaylistDialog = false
                },
                title = { Text("ساخت پلی‌لیست") },
                text = {
                    OutlinedTextField(
                        value = playlistName,
                        onValueChange = { playlistName = it },
                        label = { Text("نام پلی‌لیست") }
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (playlistName.isNotBlank()) {
                            playlistStore.savePlaylist(
                                playlistName.trim(),
                                emptyList()
                            )
                            playlists = playlistStore.getPlaylists()
                            playlistName = ""
                            showPlaylistDialog = false
                        }
                    }) {
                        Text("ساخت")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showPlaylistDialog = false
                    }) {
                        Text("لغو")
                    }
                }
            )
        }
    }
}

@Composable
fun MusicRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(45.dp)
                .background(
                    Color(0xFF292929),
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text("♫", color = Color(0xFF1DB954), fontSize = 22.sp)
        }

        Spacer(Modifier.width(12.dp))

        Column {
            Text(title, color = Color.White)
            Text(subtitle, color = Color.Gray, fontSize = 12.sp)
        }
    }
}

@Composable
fun TrackList(
    tracks: List<Track>,
    playTrack: (Track) -> Unit,
    onSelected: (Track) -> Unit
) {
    LazyColumn {
        items(tracks) { track ->
            MusicRow(
                track.title,
                track.artist
            ) {
                onSelected(track)
                playTrack(track)
            }
        }
    }
}
