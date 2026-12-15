package com.openmusic.app.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore.Audio.Media
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

data class Track(val id: Long, val title: String, val artist: String, val album: String,
                 val seconds: Int, val uri: String, val added: Long) {
    val color get() = listOf(0xFF7B4DFF, 0xFFFF5C7A, 0xFF1FA2A6, 0xFFFF9F43, 0xFF3D7BFF)[(id % 5).toInt()]
    fun toMediaItem() = MediaItem.Builder().setMediaId(id.toString()).setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(uri)).build())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).build())
        .build()
}

fun scanLibrary(c: Context): List<Track> {
    val out = mutableListOf<Track>()
    c.contentResolver.query(Media.EXTERNAL_CONTENT_URI,
        arrayOf(Media._ID, Media.TITLE, Media.ARTIST, Media.ALBUM, Media.DURATION, Media.DATE_ADDED),
        "${Media.IS_MUSIC} != 0", null, "${Media.TITLE} COLLATE NOCASE")?.use {
        while (it.moveToNext()) {
            val id = it.getLong(0)
            out += Track(id, it.getString(1) ?: "Unknown title", it.getString(2) ?: "Unknown artist",
                it.getString(3) ?: "Unknown album", (it.getLong(4) / 1000).toInt(),
                ContentUris.withAppendedId(Media.EXTERNAL_CONTENT_URI, id).toString(), it.getLong(5))
        }
    }
    return out
}
