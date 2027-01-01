package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity storing OTP accounts with sensitive fields (issuer, accountName, secret)
 * encrypted individually using Android Keystore AES-256-GCM before persistence.
 */
@Entity(tableName = "otp_accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val encryptedIssuer: String,
    val encryptedAccountName: String,
    val encryptedSecret: String,
    val groupName: String,
    val otpType: String,
    val algorithm: String,
    val digits: Int,
    val period: Int,
    val counter: Long,
    val isFavorite: Boolean,
    val isPinned: Boolean,
    val lastUsedAt: Long,
    val createdAt: Long,
    val sortOrder: Int,
    val accentIndex: Int
)
