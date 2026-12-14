package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diaries")
data class Diary(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#B5622A",
    val fontStyle: String = "Serif",
    val password: String? = null,
    val aiSummary: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
