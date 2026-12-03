package com.rafi.jomi.data.db

import kotlinx.coroutines.flow.Flow

/**
 * Repository for saved calculation history. Automatically trims history to the latest 100 items.
 */
class HistoryRepository(private val historyDao: HistoryDao) {

    fun observeRecent(limit: Int = 3): Flow<List<HistoryItem>> {
        return historyDao.observeRecent(limit)
    }

    fun observeAll(): Flow<List<HistoryItem>> {
        return historyDao.observeAll()
    }

    suspend fun addHistory(tool: String, title: String, summary: String) {
        val item = HistoryItem(
            tool = tool,
            title = title,
            summary = summary,
            createdAt = System.currentTimeMillis()
        )
        historyDao.insert(item)
        historyDao.trimToLimit(MAX_HISTORY_ITEMS)
    }

    suspend fun clearAll() {
        historyDao.clearAll()
    }

    companion object {
        private const val MAX_HISTORY_ITEMS = 100
    }
}
