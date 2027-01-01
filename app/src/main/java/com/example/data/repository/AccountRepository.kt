package com.example.data.repository

import com.example.core.otp.Base32
import com.example.core.otp.OtpAccount
import com.example.core.otp.OtpAlgorithm
import com.example.core.otp.OtpType
import com.example.core.security.CryptoProvider
import com.example.data.local.AccountDao
import com.example.data.local.AccountEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

data class ImportSummary(val importedCount: Int, val skippedCount: Int)

class AccountRepository(
    private val dao: AccountDao,
    private val crypto: CryptoProvider
) {
    val accounts: Flow<List<OtpAccount>> = dao.observeAll()
        .map { entities -> entities.mapNotNull { decryptSafely(it) } }
        .flowOn(Dispatchers.Default)

    fun observeAccount(id: String): Flow<OtpAccount?> = dao.observeById(id)
        .map { entity -> entity?.let { decryptSafely(it) } }
        .flowOn(Dispatchers.Default)

    suspend fun getAllSnapshot(): List<OtpAccount> = withContext(Dispatchers.Default) {
        dao.getAllSnapshot().mapNotNull { decryptSafely(it) }
    }

    suspend fun addAccount(
        issuer: String,
        accountName: String,
        secret: String,
        groupName: String,
        type: OtpType,
        algorithm: OtpAlgorithm,
        digits: Int,
        period: Int,
        counter: Long,
        isFavorite: Boolean,
        isPinned: Boolean
    ): OtpAccount = withContext(Dispatchers.IO) {
        val nextSort = dao.getMaxSortOrder() + 1
        val normalizedSecret = Base32.normalize(secret)
        val cleanIssuer = issuer.trim()
        val account = OtpAccount(
            id = UUID.randomUUID().toString(),
            issuer = cleanIssuer,
            accountName = accountName.trim(),
            secret = normalizedSecret,
            groupName = groupName.trim(),
            type = type,
            algorithm = algorithm,
            digits = if (digits == 8) 8 else 6,
            period = if (period == 60) 60 else 30,
            counter = counter.coerceAtLeast(0L),
            isFavorite = isFavorite,
            isPinned = isPinned,
            lastUsedAt = 0L,
            createdAt = System.currentTimeMillis(),
            sortOrder = nextSort,
            accentIndex = abs(cleanIssuer.hashCode()) % 6
        )
        dao.upsert(encrypt(account))
        account
    }

    suspend fun updateAccountMetadata(
        id: String,
        issuer: String,
        accountName: String,
        groupName: String,
        isFavorite: Boolean,
        isPinned: Boolean
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getById(id) ?: return@withContext
        val cleanIssuer = issuer.trim()
        dao.update(
            existing.copy(
                encryptedIssuer = crypto.encrypt(cleanIssuer),
                encryptedAccountName = crypto.encrypt(accountName.trim()),
                groupName = groupName.trim(),
                isFavorite = isFavorite,
                isPinned = isPinned,
                accentIndex = abs(cleanIssuer.hashCode()) % 6
            )
        )
    }

    suspend fun deleteAccount(id: String) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }

    suspend fun toggleFavorite(id: String, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        dao.setFavorite(id, isFavorite)
    }

    suspend fun togglePin(id: String, isPinned: Boolean) = withContext(Dispatchers.IO) {
        dao.setPinned(id, isPinned)
    }

    suspend fun markUsed(id: String) = withContext(Dispatchers.IO) {
        dao.updateLastUsed(id, System.currentTimeMillis())
    }

    suspend fun incrementCounter(id: String) = withContext(Dispatchers.IO) {
        dao.incrementCounter(id, System.currentTimeMillis())
    }

    suspend fun resetCounter(id: String, newCounter: Long = 0L) = withContext(Dispatchers.IO) {
        dao.setCounter(id, newCounter.coerceAtLeast(0L))
    }

    suspend fun renameGroup(oldName: String, newName: String) = withContext(Dispatchers.IO) {
        dao.renameGroup(oldName.trim(), newName.trim())
    }

    suspend fun deleteGroup(groupName: String) = withContext(Dispatchers.IO) {
        dao.renameGroup(groupName.trim(), "")
    }

    fun findDuplicate(
        existingAccounts: List<OtpAccount>,
        issuer: String,
        accountName: String,
        secret: String
    ): OtpAccount? {
        val normalizedSecret = Base32.normalize(secret)
        val normIssuer = issuer.trim().lowercase()
        val normName = accountName.trim().lowercase()
        return existingAccounts.firstOrNull { existing ->
            Base32.normalize(existing.secret) == normalizedSecret ||
                (normIssuer.isNotEmpty() &&
                    existing.issuer.trim().lowercase() == normIssuer &&
                    existing.accountName.trim().lowercase() == normName)
        }
    }

    suspend fun importAccounts(
        incoming: List<OtpAccount>,
        skipDuplicates: Boolean
    ): ImportSummary = withContext(Dispatchers.IO) {
        val existing = getAllSnapshot()
        val seenSecrets = existing.map { Base32.normalize(it.secret) }.toMutableSet()
        val seenPairs = existing.map {
            it.issuer.trim().lowercase() to it.accountName.trim().lowercase()
        }.toMutableSet()
        var nextSort = dao.getMaxSortOrder() + 1

        val toInsert = mutableListOf<AccountEntity>()
        var skipped = 0

        for (account in incoming) {
            val normalizedSecret = Base32.normalize(account.secret)
            val pairKey = account.issuer.trim().lowercase() to account.accountName.trim().lowercase()
            val isDuplicate = seenSecrets.contains(normalizedSecret) ||
                (pairKey.first.isNotEmpty() && seenPairs.contains(pairKey))

            if (skipDuplicates && isDuplicate) {
                skipped++
                continue
            }

            val fresh = account.copy(
                id = UUID.randomUUID().toString(),
                secret = normalizedSecret,
                sortOrder = nextSort++,
                accentIndex = abs(account.issuer.hashCode()) % 6
            )
            toInsert.add(encrypt(fresh))
            seenSecrets.add(normalizedSecret)
            seenPairs.add(pairKey)
        }

        if (toInsert.isNotEmpty()) {
            dao.upsertAll(toInsert)
        }
        ImportSummary(importedCount = toInsert.size, skippedCount = skipped)
    }

    private fun encrypt(account: OtpAccount): AccountEntity = AccountEntity(
        id = account.id,
        encryptedIssuer = crypto.encrypt(account.issuer),
        encryptedAccountName = crypto.encrypt(account.accountName),
        encryptedSecret = crypto.encrypt(account.secret),
        groupName = account.groupName,
        otpType = account.type.name,
        algorithm = account.algorithm.name,
        digits = account.digits,
        period = account.period,
        counter = account.counter,
        isFavorite = account.isFavorite,
        isPinned = account.isPinned,
        lastUsedAt = account.lastUsedAt,
        createdAt = account.createdAt,
        sortOrder = account.sortOrder,
        accentIndex = account.accentIndex
    )

    private fun decryptSafely(entity: AccountEntity): OtpAccount? {
        return try {
            OtpAccount(
                id = entity.id,
                issuer = crypto.decrypt(entity.encryptedIssuer),
                accountName = crypto.decrypt(entity.encryptedAccountName),
                secret = crypto.decrypt(entity.encryptedSecret),
                groupName = entity.groupName,
                type = OtpType.fromString(entity.otpType) ?: OtpType.TOTP,
                algorithm = OtpAlgorithm.fromString(entity.algorithm),
                digits = if (entity.digits == 8) 8 else 6,
                period = if (entity.period == 60) 60 else 30,
                counter = entity.counter,
                isFavorite = entity.isFavorite,
                isPinned = entity.isPinned,
                lastUsedAt = entity.lastUsedAt,
                createdAt = entity.createdAt,
                sortOrder = entity.sortOrder,
                accentIndex = entity.accentIndex
            )
        } catch (_: Exception) {
            null
        }
    }
}
