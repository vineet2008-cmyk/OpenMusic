package com.openmusic.app.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject

val Context.playerStore by preferencesDataStore("player")

object Keys {
    val QUEUE = stringPreferencesKey("queue")
    val INDEX = intPreferencesKey("index")
    val POSITION = longPreferencesKey("position")
    val SHUFFLE = booleanPreferencesKey("shuffle")
    val REPEAT = intPreferencesKey("repeat")
    val BASS = floatPreferencesKey("bass")
    val VOCAL = floatPreferencesKey("vocal")
}

fun encodeQueue(items: List<MediaItem>) = JSONArray(items.map {
    JSONObject().put("id", it.mediaId)
        .put("uri", (it.localConfiguration?.uri ?: it.requestMetadata.mediaUri).toString())
        .put("title", it.mediaMetadata.title?.toString() ?: "")
        .put("artist", it.mediaMetadata.artist?.toString() ?: "")
}).toString()

fun decodeQueue(json: String): List<MediaItem> {
    val a = JSONArray(json)
    return (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        val uri = Uri.parse(o.getString("uri"))
        MediaItem.Builder().setMediaId(o.getString("id")).setUri(uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
            .setMediaMetadata(MediaMetadata.Builder().setTitle(o.getString("title")).setArtist(o.getString("artist")).build())
            .build()
    }
}

/** Gain in dB for an equalizer band: bass up to 250 Hz, vocals 900 to 4500 Hz. */
fun bandGain(hz: Int, bass: Float, vocal: Float) = when {
    hz <= 250 -> bass
    hz in 900..4500 -> vocal
    else -> 0f
}
