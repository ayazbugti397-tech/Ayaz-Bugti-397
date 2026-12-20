package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "question_cache")
data class QuestionCache(
    @PrimaryKey
    val query: String,
    val answer: String,
    val timestamp: Long = System.currentTimeMillis()
)
