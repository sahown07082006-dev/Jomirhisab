package com.rafi.jomi.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Saved calculation history entry. Keeps at most the latest 100 items.
 */
@Entity(tableName = "history_items")
data class HistoryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tool: String,
    val title: String,
    val summary: String,
    val createdAt: Long
)
