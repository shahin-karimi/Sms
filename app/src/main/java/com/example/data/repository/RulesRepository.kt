package com.example.data.repository

import com.example.data.db.ForwardLogDao
import com.example.data.db.ForwardRuleDao
import com.example.data.model.ForwardLog
import com.example.data.model.ForwardRule
import kotlinx.coroutines.flow.Flow

class RulesRepository(
    private val ruleDao: ForwardRuleDao,
    private val logDao: ForwardLogDao
) {
    val allRules: Flow<List<ForwardRule>> = ruleDao.observeAll()
    val allLogs: Flow<List<ForwardLog>> = logDao.observeAll()

    fun observeSentCountSince(sinceMillis: Long): Flow<Int> =
        logDao.observeSentCountSince(sinceMillis)

    suspend fun getEnabledRules(): List<ForwardRule> = ruleDao.getEnabledRules()

    suspend fun getRuleById(id: Long): ForwardRule? = ruleDao.getById(id)

    suspend fun saveRule(rule: ForwardRule): Long {
        return if (rule.id == 0L) {
            ruleDao.insert(rule)
        } else {
            ruleDao.update(rule)
            rule.id
        }
    }

    suspend fun deleteRule(rule: ForwardRule) = ruleDao.delete(rule)

    suspend fun setRuleEnabled(id: Long, enabled: Boolean) = ruleDao.setEnabled(id, enabled)

    suspend fun recordRuleTrigger(id: Long, timestamp: Long = System.currentTimeMillis()) =
        ruleDao.recordTrigger(id, timestamp)

    suspend fun insertLog(log: ForwardLog): Long = logDao.insert(log)

    suspend fun deleteLog(id: Long) = logDao.deleteById(id)

    suspend fun clearLogs() = logDao.clearAll()

    suspend fun hasRecentDuplicate(sender: String, body: String, windowMs: Long = 10_000L): Boolean {
        val cutoff = System.currentTimeMillis() - windowMs
        return logDao.countRecentDuplicate(sender, body, cutoff) > 0
    }
}
