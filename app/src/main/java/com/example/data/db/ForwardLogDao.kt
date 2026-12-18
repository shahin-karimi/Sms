package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.ForwardLog
import kotlinx.coroutines.flow.Flow

@Dao
interface ForwardLogDao {
    @Query("SELECT * FROM forward_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeAll(): Flow<List<ForwardLog>>

    @Query("SELECT * FROM forward_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ForwardLog?

    @Query("SELECT COUNT(*) FROM forward_logs WHERE status = 'SENT' AND timestamp >= :sinceMillis")
    fun observeSentCountSince(sinceMillis: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM forward_logs WHERE sender = :sender AND originalBody = :body AND status = 'SENT' AND timestamp >= :sinceMillis")
    suspend fun countRecentDuplicate(sender: String, body: String, sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ForwardLog): Long

    @Query("DELETE FROM forward_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM forward_logs")
    suspend fun clearAll()
}
