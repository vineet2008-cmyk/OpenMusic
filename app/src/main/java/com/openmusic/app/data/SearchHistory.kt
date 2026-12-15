package com.openmusic.app.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

enum class SearchType { QUERY, SONG, ARTIST, ALBUM }

@Entity(tableName = "search_history", indices = [Index(value = ["text", "type"], unique = true)])
data class SearchEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String, val type: SearchType,
    val count: Int, val firstSearchedAt: Long, val lastSearchedAt: Long,
)

@Dao
interface SearchDao {
    @Query("SELECT * FROM search_history ORDER BY lastSearchedAt DESC, id DESC")
    fun observe(): Flow<List<SearchEntry>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(e: SearchEntry)
    @Query("UPDATE search_history SET count = count + 1, lastSearchedAt = :now WHERE text = :text AND type = :type")
    suspend fun bump(text: String, type: SearchType, now: Long)
    @Transaction
    suspend fun record(text: String, type: SearchType, now: Long = System.currentTimeMillis()) {
        val t = text.trim()
        if (t.isEmpty()) return
        insert(SearchEntry(text = t, type = type, count = 0, firstSearchedAt = now, lastSearchedAt = now))
        bump(t, type, now)
    }
    /** Call only after the user confirms. */
    @Query("DELETE FROM search_history") suspend fun clearByUser()
}

// Never add fallbackToDestructiveMigration(): write a Migration for every new version.
@Database(entities = [SearchEntry::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun searchDao(): SearchDao
    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(c: Context) = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(c.applicationContext, AppDatabase::class.java, "openmusic.db")
                .build().also { instance = it }
        }
    }
}
