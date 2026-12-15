package com.openmusic.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.openmusic.app.data.*
import com.openmusic.app.PlaybackService
import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.*
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

class PlayerState {
    var library by mutableStateOf(listOf<Track>())
    var queue by mutableStateOf(listOf<Track>()); private set
    var track by mutableStateOf<Track?>(null); private set
    var playing by mutableStateOf(false); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableStateOf(false); private set
    var progress by mutableStateOf(0f)
    var dragging = false
    var error by mutableStateOf<String?>(null)
    private var controller: MediaController? = null
    private var future: ListenableFuture<MediaController>? = null

    fun connect(c: Context) {
        val f = MediaController.Builder(c, SessionToken(c, ComponentName(c, PlaybackService::class.java))).buildAsync()
        future = f
        f.addListener({
            if (f.isCancelled) return@addListener
            controller = f.get().also {
                it.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = sync()
                    override fun onPlayerError(e: PlaybackException) { error = "Could not play this file" }
                })
            }
            sync()
        }, ContextCompat.getMainExecutor(c))
    }
    fun release() { future?.let { MediaController.releaseFuture(it) }; controller = null }
    fun sync() {
        val c = controller ?: return
        val byId = library.associateBy { it.id.toString() }
        queue = (0 until c.mediaItemCount).mapNotNull { byId[c.getMediaItemAt(it).mediaId] }
        track = byId[c.currentMediaItem?.mediaId]
        playing = c.isPlaying; shuffle = c.shuffleModeEnabled; repeat = c.repeatMode != Player.REPEAT_MODE_OFF
        tick()
    }
    fun tick() {
        val c = controller ?: return
        if (!dragging) progress = if (c.duration > 0) (c.currentPosition.toFloat() / c.duration).coerceIn(0f, 1f) else 0f
    }
    fun play(t: Track) = controller?.run {
        error = null
        setMediaItems(library.map { it.toMediaItem() }, library.indexOf(t).coerceAtLeast(0), 0L)
        prepare(); play()
    }
    fun toggle() = controller?.run { if (isPlaying) pause() else { prepare(); play() } }
    fun next() = controller?.seekToNext()
    fun previous() = controller?.seekToPrevious()
    fun toggleShuffle() = controller?.run { shuffleModeEnabled = !shuffleModeEnabled }
    fun toggleRepeat() = controller?.run { repeatMode = if (repeatMode == Player.REPEAT_MODE_OFF) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF }
    fun seek() { controller?.run { if (duration > 0) seekTo((progress * duration).toLong()) }; dragging = false }
}

@Composable
fun Artwork(t: Track, modifier: Modifier) = Box(
    modifier.background(Brush.linearGradient(listOf(Color(t.color), Color(0xFF17121F))), RoundedCornerShape(16.dp)),
    Alignment.Center
) { Icon(Icons.Default.MusicNote, null, Modifier.fillMaxSize(0.4f), Color.White.copy(alpha = 0.7f)) }

@Composable
fun Btn(icon: ImageVector, label: String, active: Boolean = false, size: Dp = 28.dp, onClick: () -> Unit) =
    IconButton(onClick, Modifier.size(size + 24.dp)) {
        Icon(icon, label, Modifier.size(size), if (active) MaterialTheme.colorScheme.primary else Color.White)
    }

@Composable
fun MiniPlayer(p: PlayerState, open: () -> Unit) {
    val t = p.track ?: return
    Surface(
    color = Color(0xE6262433), shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(8.dp).clickable(onClick = open)
) {
    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Artwork(t, Modifier.size(44.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(t.title, fontWeight = FontWeight.SemiBold)
            Text(t.artist, style = MaterialTheme.typography.bodySmall)
        }
        Btn(if (p.playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause") { p.toggle() }
        Btn(Icons.Default.SkipNext, "Next") { p.next() }
    }
    }
}

@Composable
fun NowPlaying(p: PlayerState, close: () -> Unit) {
    var panel by remember { mutableStateOf<String?>(null) }
    val t = p.track ?: return
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(t.color), Color(0xFF0B0B0F))))
            .clickable(enabled = false) {}.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Btn(Icons.Default.KeyboardArrowDown, "Close", onClick = close)
        Crossfade(t, label = "art") { Artwork(it, Modifier.fillMaxWidth().aspectRatio(1f).padding(8.dp)) }
        Spacer(Modifier.height(24.dp))
        Text(t.title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(t.artist, color = Color.LightGray)
        Slider(p.progress, { p.dragging = true; p.progress = it }, onValueChangeFinished = { p.seek() })
        p.error?.let { Text(it, color = Color.White) }
        val now = (p.progress * t.seconds).toInt()
        Text("%d:%02d / %d:%02d".format(now / 60, now % 60, t.seconds / 60, t.seconds % 60), color = Color.LightGray)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn(Icons.Default.Shuffle, "Shuffle", p.shuffle) { p.toggleShuffle() }
            Btn(Icons.Default.SkipPrevious, "Previous", size = 40.dp) { p.previous() }
            Btn(if (p.playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause", size = 56.dp) { p.toggle() }
            Btn(Icons.Default.SkipNext, "Next", size = 40.dp) { p.next() }
            Btn(Icons.Default.Repeat, "Repeat", p.repeat) { p.toggleRepeat() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Btn(Icons.Default.FormatQuote, "Lyrics") { panel = "Lyrics" }
            Btn(Icons.Default.Speaker, "Audio output") { panel = "Audio output" }
            Btn(Icons.Default.QueueMusic, "Queue") { panel = "Queue" }
            Btn(Icons.Default.GraphicEq, "Equalizer") { panel = "Equalizer" }
        }
    }
    if (panel == "Equalizer") EqualizerDialog { panel = null }
    else panel?.let { name ->
        AlertDialog(onDismissRequest = { panel = null }, title = { Text(name) }, modifier = Modifier.heightIn(max = 500.dp),
            text = { Text(modifier = Modifier.verticalScroll(rememberScrollState()), text = if (name == "Queue") p.queue.joinToString("\n") { it.title } else "Not available yet.") },
            confirmButton = { TextButton({ panel = null }) { Text("Done") } })
    }
}
