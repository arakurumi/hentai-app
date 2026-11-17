package com.kurumi.hentai.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watch_history")
data class HistoryEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val watchedAt: Long,
)
