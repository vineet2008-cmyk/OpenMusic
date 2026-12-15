package com.openmusic.app

import com.openmusic.app.data.Track
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrackTest {
    @Test fun mediaItemKeepsUri() {
        val item = Track(7, "A", "B", "C", 1, "content://media/7", 0).toMediaItem()
        assertEquals("7", item.mediaId)
        assertEquals("content://media/7", item.requestMetadata.mediaUri.toString())
    }
}
