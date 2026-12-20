package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface QuestionCacheDao {
    @Query("SELECT * FROM question_cache WHERE query = :query LIMIT 1")
    suspend fun getCached(query: String): QuestionCache?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCached(cache: QuestionCache)

    @Query("SELECT COUNT(*) FROM question_cache")
    suspend fun getCacheCount(): Int

    @Query("DELETE FROM question_cache")
    suspend fun clearCache()
}
