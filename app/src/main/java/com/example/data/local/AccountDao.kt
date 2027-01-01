package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM otp_accounts ORDER BY isPinned DESC, sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM otp_accounts WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<AccountEntity?>

    @Query("SELECT * FROM otp_accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AccountEntity?

    @Query("SELECT * FROM otp_accounts")
    suspend fun getAllSnapshot(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AccountEntity>)

    @Update
    suspend fun update(entity: AccountEntity)

    @Query("DELETE FROM otp_accounts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE otp_accounts SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("UPDATE otp_accounts SET isPinned = :isPinned WHERE id = :id")
    suspend fun setPinned(id: String, isPinned: Boolean)

    @Query("UPDATE otp_accounts SET lastUsedAt = :timestamp WHERE id = :id")
    suspend fun updateLastUsed(id: String, timestamp: Long)

    @Query("UPDATE otp_accounts SET counter = counter + 1, lastUsedAt = :timestamp WHERE id = :id")
    suspend fun incrementCounter(id: String, timestamp: Long)

    @Query("UPDATE otp_accounts SET counter = :counter WHERE id = :id")
    suspend fun setCounter(id: String, counter: Long)

    @Query("UPDATE otp_accounts SET groupName = :newName WHERE groupName = :oldName")
    suspend fun renameGroup(oldName: String, newName: String)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM otp_accounts")
    suspend fun getMaxSortOrder(): Int
}
