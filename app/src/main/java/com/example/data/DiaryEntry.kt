package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = Diary::class,
            parentColumns = ["id"],
            childColumns = ["diaryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["diaryId"]), Index(value = ["date"])]
)
data class DiaryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val diaryId: Long,
    val date: String, // format: YYYY-MM-DD
    val title: String,
    val content: String,
    val isDraft: Boolean = false,
    val lockUntilDate: String? = null, // format: YYYY-MM-DD for Time Capsule
    val mood: String? = null,
    val tagsJson: String = "[]",
    val attachmentsJson: String = "[]",
    val sketchJson: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
