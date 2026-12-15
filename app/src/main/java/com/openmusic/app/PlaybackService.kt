package com.openmusic.app

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.Equalizer
import androidx.datastore.preferences.core.edit
import com.openmusic.app.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.*
import com.google.common.util.concurrent.Futures

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val scope = MainScope()
    private var equalizer: Equalizer? = null

    private fun save(p: Player) {
        val items = (0 until p.mediaItemCount).map { p.getMediaItemAt(it) }
        val index = p.currentMediaItemIndex; val position = p.currentPosition
        val shuffle = p.shuffleModeEnabled; val repeat = p.repeatMode
        scope.launch {
            playerStore.edit {
                it[Keys.QUEUE] = encodeQueue(items); it[Keys.INDEX] = index; it[Keys.POSITION] = position
                it[Keys.SHUFFLE] = shuffle; it[Keys.REPEAT] = repeat
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_LOCAL).build()
        // Restore the last queue, paused, before listening for changes
        val saved = runBlocking { playerStore.data.first() }
        runCatching {
            val items = decodeQueue(saved[Keys.QUEUE] ?: "[]")
            if (items.isNotEmpty()) {
                player.setMediaItems(items, (saved[Keys.INDEX] ?: 0).coerceIn(0, items.lastIndex), saved[Keys.POSITION] ?: 0L)
                player.shuffleModeEnabled = saved[Keys.SHUFFLE] ?: false
                player.repeatMode = saved[Keys.REPEAT] ?: Player.REPEAT_MODE_OFF
                player.prepare()
            }
        }
        player.addListener(object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) = save(p)
        })
        scope.launch { while (true) { delay(10_000); if (player.isPlaying) save(player) } }

        equalizer = runCatching { Equalizer(0, player.audioSessionId).apply { enabled = true } }.getOrNull()
        scope.launch {
            playerStore.data.map { (it[Keys.BASS] ?: 0f) to (it[Keys.VOCAL] ?: 0f) }.distinctUntilChanged()
                .collect { (bass, vocal) ->
                    val eq = equalizer ?: return@collect
                    runCatching {
                        val range = eq.bandLevelRange
                        for (i in 0 until eq.numberOfBands) {
                            val band = i.toShort()
                            val level = (bandGain(eq.getCenterFreq(band) / 1000, bass, vocal) * 100).toInt()
                            eq.setBandLevel(band, level.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
                        }
                    }
                }
        }

        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        session = MediaSession.Builder(this, player).setSessionActivity(open)
            .setCallback(object : MediaSession.Callback {
                // Restore the URI, which is not sent from the controller
                override fun onAddMediaItems(s: MediaSession, c: MediaSession.ControllerInfo, items: MutableList<MediaItem>) =
                    Futures.immediateFuture(items.map { it.buildUpon().setUri(it.requestMetadata.mediaUri).build() }.toMutableList())
            }).build()
    }
    override fun onGetSession(info: MediaSession.ControllerInfo) = session
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player ?: return
        if (!p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }
    override fun onDestroy() {
        scope.cancel()
        equalizer?.release()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}
