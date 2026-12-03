package com.rafi.jomi.data.db

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Repository for saved [LandCard] entries and their local image files in `filesDir/cards/`.
 */
class LandCardRepository(
    private val landCardDao: LandCardDao,
    private val context: Context
) {

    fun observeCards(query: String): Flow<List<LandCard>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            landCardDao.observeAll()
        } else {
            landCardDao.search(trimmed)
        }
    }

    suspend fun getById(id: Long): LandCard? {
        return landCardDao.getById(id)
    }

    suspend fun saveCard(card: LandCard): Long {
        return if (card.id == 0L) {
            landCardDao.insert(card)
        } else {
            landCardDao.update(card)
            card.id
        }
    }

    suspend fun deleteCard(card: LandCard) {
        landCardDao.deleteById(card.id)
        withContext(Dispatchers.IO) {
            parseImagePaths(card.imagePaths).forEach { path ->
                deleteFileQuietly(path)
            }
        }
    }

    suspend fun copyImageToCardsDir(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val cardsDir = File(context.filesDir, CARDS_DIR_NAME)
            if (!cardsDir.exists()) {
                cardsDir.mkdirs()
            }
            val destFile = File(cardsDir, "card_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteImageFile(path: String) = withContext(Dispatchers.IO) {
        deleteFileQuietly(path)
    }

    private fun deleteFileQuietly(path: String) {
        if (path.isBlank()) return
        try {
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {
            // Ignore file deletion failures.
        }
    }

    companion object {
        private const val CARDS_DIR_NAME = "cards"
        const val MAX_IMAGES = 5

        fun parseImagePaths(raw: String): List<String> {
            if (raw.isBlank()) return emptyList()
            return raw.split("|").filter { it.isNotBlank() }
        }

        fun joinImagePaths(paths: List<String>): String {
            return paths.filter { it.isNotBlank() }.take(MAX_IMAGES).joinToString("|")
        }
    }
}
