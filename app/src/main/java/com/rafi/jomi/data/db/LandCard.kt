package com.rafi.jomi.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Saved land plot card. Area is always stored in base square feet along with [profileId].
 * Multiple image file paths are stored as a "|" separated string.
 */
@Entity(tableName = "land_cards")
data class LandCard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val mouza: String,
    val dagNo: String,
    val khatianNo: String,
    val areaSqft: Double,
    val profileId: String,
    val note: String,
    val imagePaths: String,
    val createdAt: Long,
    val updatedAt: Long
)
