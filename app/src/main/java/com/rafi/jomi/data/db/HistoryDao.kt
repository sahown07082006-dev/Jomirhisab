package com.rafi.jomi.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Query("SELECT * FROM history_items ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<HistoryItem>>

    @Query("SELECT * FROM history_items ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<HistoryItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: HistoryItem): Long

    @Query(
        """
        DELETE FROM history_items
        WHERE id NOT IN (
            SELECT id FROM history_items ORDER BY createdAt DESC, id DESC LIMIT :maxItems
        )
        """
    )
    suspend fun trimToLimit(maxItems: Int)

    @Query("DELETE FROM history_items")
    suspend fun clearAll()
}
