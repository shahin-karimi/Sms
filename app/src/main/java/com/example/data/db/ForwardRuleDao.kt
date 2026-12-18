package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ForwardRule
import kotlinx.coroutines.flow.Flow

@Dao
interface ForwardRuleDao {
    @Query("SELECT * FROM forward_rules ORDER BY priority ASC, createdAt DESC")
    fun observeAll(): Flow<List<ForwardRule>>

    @Query("SELECT * FROM forward_rules WHERE isEnabled = 1 ORDER BY priority ASC, createdAt DESC")
    suspend fun getEnabledRules(): List<ForwardRule>

    @Query("SELECT * FROM forward_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ForwardRule?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: ForwardRule): Long

    @Update
    suspend fun update(rule: ForwardRule)

    @Delete
    suspend fun delete(rule: ForwardRule)

    @Query("UPDATE forward_rules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE forward_rules SET matchCount = matchCount + 1, lastTriggeredAt = :timestamp WHERE id = :id")
    suspend fun recordTrigger(id: Long, timestamp: Long)
}
