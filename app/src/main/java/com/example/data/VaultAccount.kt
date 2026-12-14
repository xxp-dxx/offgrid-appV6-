package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_accounts")
data class VaultAccount(
    @PrimaryKey val username: String,
    val displayName: String,
    val passwordSaltBase64: String,
    val passwordVerifierBase64: String,
    val safFolderUri: String? = null,
    val mediaStoreUri: String? = null,
    val lastSyncAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = false
)
