package com.openmusic.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.openmusic.app.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SearchHistoryTest {
    private fun open() = Room.databaseBuilder(ApplicationProvider.getApplicationContext<Context>(),
        AppDatabase::class.java, "test.db").build()

    @Test fun survivesReopenAndClearsOnlyWhenAsked() = runBlocking {
        var db = open()
        db.searchDao().record("Ivy Lane", SearchType.ARTIST, 100)
        db.searchDao().record(" Ivy Lane ", SearchType.ARTIST, 200)
        db.close()
        db = open()
        val saved = db.searchDao().observe().first().single()
        assertEquals(2, saved.count)
        assertEquals(100L, saved.firstSearchedAt)
        assertEquals(200L, saved.lastSearchedAt)
        db.searchDao().clearByUser()
        assertTrue(db.searchDao().observe().first().isEmpty())
        db.close()
    }
}
