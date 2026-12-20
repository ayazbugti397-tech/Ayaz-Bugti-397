package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    /** 0 = none, 1 = liked, -1 = disliked */
    val reaction: Int = 0,
    val imageUri: String? = null,
    val isPinned: Boolean = false
)
