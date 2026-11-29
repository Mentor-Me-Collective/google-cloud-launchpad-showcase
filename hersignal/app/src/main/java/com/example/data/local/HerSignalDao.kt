package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SymptomDao {
    @Query("SELECT * FROM symptom_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<SymptomEntity>>

    @Query("SELECT * FROM symptom_logs ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentLogs(limit: Int): Flow<List<SymptomEntity>>

    @Query("SELECT * FROM symptom_logs WHERE id = :id LIMIT 1")
    suspend fun getLogById(id: String): SymptomEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SymptomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLogs(logs: List<SymptomEntity>)

    @Query("DELETE FROM symptom_logs WHERE id = :id")
    suspend fun deleteLogById(id: String)

    @Query("DELETE FROM symptom_logs WHERE id IN (:ids)")
    suspend fun deleteLogsByIds(ids: List<String>)
}

@Dao
interface TrustedContactDao {
    @Query("SELECT * FROM trusted_contacts")
    fun getAllContacts(): Flow<List<TrustedContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: TrustedContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllContacts(contacts: List<TrustedContactEntity>)

    @Query("DELETE FROM trusted_contacts WHERE id = :id")
    suspend fun deleteContact(id: String)
}
