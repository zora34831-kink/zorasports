package com.zora.sports

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.Player
import kotlinx.coroutines.delay

@Composable
fun RuangMusicPage(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val player = remember { ZoraMusicPlayer.get(context) }
    DisposableEffect(context) {
        runCatching { context.startService(Intent(context, ZoraMusicPlaybackService::class.java)) }
        onDispose { }
    }
    var playing by remember { mutableStateOf(player.isPlaying) }
    var currentIndex by remember { mutableIntStateOf(player.currentMediaItemIndex.coerceAtLeast(0)) }
    var position by remember { mutableLongStateOf(player.currentPosition) }
    var duration by remember { mutableLongStateOf(0L) }
    var showLyrics by remember { mutableStateOf(false) }
    val accent = ZoraThemeColors.accent
    val text = ZoraThemeColors.text
    val muted = ZoraThemeColors.muted
    val panel = ZoraThemeColors.panel
    val border = ZoraThemeColors.border
    val songs = ZoraMusicPlayer.songs

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                currentIndex = player.currentMediaItemIndex.coerceAtLeast(0)
                position = 0L
                duration = player.duration.coerceAtLeast(0L)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                duration = player.duration.coerceAtLeast(0L)
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            currentIndex = player.currentMediaItemIndex.coerceAtLeast(0)
            playing = player.isPlaying
            delay(500)
        }
    }

    fun playSong(index: Int) {
        if (player.mediaItemCount == 0) {
            player.setMediaItems(ZoraMusicPlayer.mediaItems(context))
            player.prepare()
        }
        player.seekToDefaultPosition(index.coerceIn(0, songs.lastIndex))
        player.playWhenReady = true
        player.play()
    }

    fun openYouTubeMusic() {
        val launchIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.youtube.music")
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            Toast.makeText(context, "YouTube Music belum terpasang.", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = modifier.fillMaxSize().background(ZoraThemeColors.background)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Kembali", tint = text)
            }
            Column(Modifier.weight(1f)) {
                Text("ZORASPORTS • AUDIO", color = accent, fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                Text("Ruang Music", color = text, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
            Icon(Icons.Default.Headphones, contentDescription = null, tint = accent,
                modifier = Modifier.size(24.dp))
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(17.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF173C54), Color(0xFF102638), ZoraThemeColors.background)))
                    .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(25.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("LOCAL MUSIC PLAYER", color = Color(0xFF8EDCF0), fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(88.dp).clip(RoundedCornerShape(19.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF79D8EA), Color(0xFF347A9A), Color(0xFF263E70)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null,
                            tint = Color.White, modifier = Modifier.size(45.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(songs.getOrNull(currentIndex)?.title ?: "Pilih lagu",
                            color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        Text("ZORASPORTS • LOCAL AUDIO", color = Color(0xFFB9CBD8),
                            fontSize = 9.sp, letterSpacing = 0.8.sp)
                    }
                    MusicBoxBars(playing = playing, color = accent)
                }
                Slider(
                    value = if (duration > 0) position.coerceAtMost(duration).toFloat() / duration else 0f,
                    onValueChange = { fraction ->
                        if (duration > 0) player.seekTo((duration * fraction).toLong())
                    },
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatMusicTime(position), color = muted, fontSize = 10.sp)
                    Text(formatMusicTime(duration), color = muted, fontSize = 10.sp)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (player.mediaItemCount == 0) playSong(0) else player.seekToPreviousMediaItem()
                    }) { Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
                    Spacer(Modifier.width(20.dp))
                    Surface(
                        onClick = {
                            if (player.mediaItemCount == 0) playSong(0)
                            else if (player.isPlaying) player.pause() else player.play()
                        },
                        shape = CircleShape, color = accent, modifier = Modifier.size(58.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (playing) "Jeda" else "Putar",
                                tint = Color(0xFF071321), modifier = Modifier.size(34.dp))
                        }
                    }
                    Spacer(Modifier.width(20.dp))
                    IconButton(onClick = {
                        if (player.mediaItemCount == 0) playSong(0) else player.seekToNextMediaItem()
                    }) { Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
                }
            }

            Surface(
                onClick = { openYouTubeMusic() },
                shape = RoundedCornerShape(18.dp),
                color = panel,
                border = androidx.compose.foundation.BorderStroke(1.dp, border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFF0033).copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = Color(0xFFFF3155), modifier = Modifier.size(25.dp))
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("YouTube Music", color = text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Buka aplikasi resmi", color = muted, fontSize = 10.sp)
                    }
                    Icon(Icons.Default.OpenInNew, null, tint = muted, modifier = Modifier.size(17.dp))
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PLAYLIST", color = text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("${songs.size} lagu tersimpan", color = muted, fontSize = 10.sp)
                }
                Icon(Icons.Default.GraphicEq, contentDescription = "Music Box", tint = accent)
                Text("MUSIC BOX", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            songs.forEachIndexed { index, song ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                        .background(if (index == currentIndex) accent.copy(alpha = 0.11f) else panel)
                        .border(1.dp, if (index == currentIndex) accent.copy(alpha = 0.35f) else border, RoundedCornerShape(15.dp))
                        .clickable { playSong(index) }.padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(39.dp).clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                        Icon(if (index == currentIndex && playing) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                            null, tint = accent)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(song.title, color = text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(if (index == currentIndex && playing) "Sedang diputar" else "Audio lokal",
                            color = muted, fontSize = 10.sp)
                    }
                    if (index == currentIndex && playing) {
                        Text("PLAYING", color = accent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.PlayArrow, null, tint = muted)
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(panel)
                    .clickable { showLyrics = !showLyrics }.padding(15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("LIRIK", color = text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(if (showLyrics) "Lirik belum ditambahkan." else "Ketuk untuk membuka panel lirik.",
                        color = muted, fontSize = 10.sp)
                }
                Text(if (showLyrics) "TUTUP" else "BUKA", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MusicBoxBars(playing: Boolean, color: Color) {
    val transition = rememberInfiniteTransition(label = "music_box")
    val a by transition.animateFloat(8f, 30f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "a")
    val b by transition.animateFloat(13f, 38f, infiniteRepeatable(tween(570), RepeatMode.Reverse), label = "b")
    val c by transition.animateFloat(6f, 25f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "c")
    Row(Modifier.height(42.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(a, b, c, b * 0.7f).forEach { h ->
            Box(Modifier.width(4.dp).height(if (playing) h.dp else 5.dp).clip(CircleShape).background(color))
        }
    }
}

private fun formatMusicTime(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
