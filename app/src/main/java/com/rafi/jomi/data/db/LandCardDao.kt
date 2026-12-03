package com.rafi.jomi.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LandCardDao {

    @Query("SELECT * FROM land_cards ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<LandCard>>

    @Query(
        """
        SELECT * FROM land_cards
        WHERE title LIKE '%' || :query || '%'
           OR mouza LIKE '%' || :query || '%'
           OR dagNo LIKE '%' || :query || '%'
           OR khatianNo LIKE '%' || :query || '%'
        ORDER BY updatedAt DESC, id DESC
        """
    )
    fun search(query: String): Flow<List<LandCard>>

    @Query("SELECT * FROM land_cards WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LandCard?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(card: LandCard): Long

    @Update
    suspend fun update(card: LandCard)

    @Query("DELETE FROM land_cards WHERE id = :id")
    suspend fun deleteById(id: Long)
}
