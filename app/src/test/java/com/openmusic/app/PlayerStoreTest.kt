package com.openmusic.app

import com.openmusic.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayerStoreTest {
    @Test fun queueRoundTrip() {
        val item = Track(7, "A", "B", "C", 1, "content://media/7", 0).toMediaItem()
        val back = decodeQueue(encodeQueue(listOf(item))).single()
        assertEquals("7", back.mediaId)
        assertEquals("content://media/7", back.localConfiguration?.uri.toString())
        assertEquals("A", back.mediaMetadata.title.toString())
    }

    @Test fun bandsMapToControls() {
        assertEquals(5f, bandGain(60, 5f, 3f))
        assertEquals(3f, bandGain(3600, 5f, 3f))
        assertEquals(0f, bandGain(14000, 5f, 3f))
    }
}
