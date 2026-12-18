package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.RelaySmsApplication
import com.example.data.model.DestinationType
import com.example.data.model.ForwardLog
import com.example.data.model.ForwardRule
import com.example.data.model.ForwardStatus
import com.example.data.model.KeywordMatchMode
import com.example.data.model.MatchCondition
import com.example.data.model.SmsMessageItem
import com.example.data.repository.AppSettings
import com.example.domain.IncomingSms
import com.example.domain.RuleEvaluation
import com.example.domain.RulesEngine
import com.example.ui.permissions.PermissionHelper
import com.example.ui.permissions.SmsPermissionStatus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class AppTab(val label: String) {
    RULES("Rules"),
    INBOX("Inbox"),
    ACTIVITY("Activity"),
    SETTINGS("Settings")
}

enum class InboxFilter(val label: String) {
    ALL("All"),
    MATCHED("Matches Rules"),
    UNMATCHED("Unmatched")
}

enum class LogFilter(val label: String) {
    ALL("All"),
    SENT("Sent"),
    FAILED("Failed"),
    SKIPPED("Skipped")
}

data class RuleEditorDraft(
    val id: Long = 0L,
    val name: String = "",
    val isEnabled: Boolean = true,
    val senders: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val excludeKeywords: List<String> = emptyList(),
    val condition: MatchCondition = MatchCondition.SENDER_OR_KEYWORD,
    val keywordMatchMode: KeywordMatchMode = KeywordMatchMode.ANY,
    val caseSensitive: Boolean = false,
    val destinationType: DestinationType = DestinationType.SMS,
    val destination: String = "",
    val messageTemplate: String = ForwardRule.DEFAULT_TEMPLATE,
    val priority: Int = 10,
    val stopOnMatch: Boolean = false,
    val errors: Map<String, String> = emptyMap()
) {
    companion object {
        fun fromRule(rule: ForwardRule): RuleEditorDraft = RuleEditorDraft(
            id = rule.id,
            name = rule.name,
            isEnabled = rule.isEnabled,
            senders = rule.senderList,
            keywords = rule.keywordList,
            excludeKeywords = rule.excludeKeywordList,
            condition = rule.parsedCondition,
            keywordMatchMode = rule.parsedKeywordMode,
            caseSensitive = rule.caseSensitive,
            destinationType = rule.parsedDestinationType,
            destination = rule.destination,
            messageTemplate = rule.messageTemplate,
            priority = rule.priority,
            stopOnMatch = rule.stopOnMatch
        )
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RelaySmsApplication
    private val rulesRepo = app.rulesRepository
    private val settingsRepo = app.settingsRepository
    private val inboxRepo = app.smsInboxRepository
    private val forwarder = app.smsForwarder

    val rules: StateFlow<List<ForwardRule>> = rulesRepo.allRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<ForwardLog>> = rulesRepo.allLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val forwardedTodayCount: StateFlow<Int> = rulesRepo.observeSentCountSince(startOfTodayMillis())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _permissionStatus = MutableStateFlow(PermissionHelper.checkStatus(application))
    val permissionStatus: StateFlow<SmsPermissionStatus> = _permissionStatus.asStateFlow()

    private val _currentTab = MutableStateFlow(AppTab.RULES)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _inboxMessages = MutableStateFlow<List<SmsMessageItem>>(emptyList())
    val inboxMessages: StateFlow<List<SmsMessageItem>> = _inboxMessages.asStateFlow()

    private val _isLoadingInbox = MutableStateFlow(false)
    val isLoadingInbox: StateFlow<Boolean> = _isLoadingInbox.asStateFlow()

    private val _inboxSearchQuery = MutableStateFlow("")
    val inboxSearchQuery: StateFlow<String> = _inboxSearchQuery.asStateFlow()

    private val _inboxFilter = MutableStateFlow(InboxFilter.ALL)
    val inboxFilter: StateFlow<InboxFilter> = _inboxFilter.asStateFlow()

    private val _logFilter = MutableStateFlow(LogFilter.ALL)
    val logFilter: StateFlow<LogFilter> = _logFilter.asStateFlow()

    private val _editingDraft = MutableStateFlow<RuleEditorDraft?>(null)
    val editingDraft: StateFlow<RuleEditorDraft?> = _editingDraft.asStateFlow()

    private val _showRuleTester = MutableStateFlow(false)
    val showRuleTester: StateFlow<Boolean> = _showRuleTester.asStateFlow()

    private val _testerSender = MutableStateFlow("")
    val testerSender: StateFlow<String> = _testerSender.asStateFlow()

    private val _testerBody = MutableStateFlow("")
    val testerBody: StateFlow<String> = _testerBody.asStateFlow()

    private val _testerResults = MutableStateFlow<List<RuleEvaluation>>(emptyList())
    val testerResults: StateFlow<List<RuleEvaluation>> = _testerResults.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        refreshPermissionsAndInbox()
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
        if (tab == AppTab.INBOX && _permissionStatus.value.readSms) {
            refreshInbox()
        }
    }

    fun refreshPermissionsAndInbox() {
        val status = PermissionHelper.checkStatus(getApplication())
        _permissionStatus.value = status
        if (status.readSms) {
            refreshInbox()
        } else {
            _inboxMessages.value = emptyList()
        }
    }

    fun refreshInbox() {
        if (!_permissionStatus.value.readSms) return
        viewModelScope.launch {
            _isLoadingInbox.value = true
            _inboxMessages.value = inboxRepo.loadInboxMessages()
            _isLoadingInbox.value = false
        }
    }

    fun updateInboxSearch(query: String) {
        _inboxSearchQuery.value = query
    }

    fun selectInboxFilter(filter: InboxFilter) {
        _inboxFilter.value = filter
    }

    fun selectLogFilter(filter: LogFilter) {
        _logFilter.value = filter
    }

    fun openNewRuleEditor(prefillSender: String? = null, prefillName: String? = null) {
        val initialSenders = prefillSender?.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList()
        val condition = if (initialSenders.isNotEmpty()) {
            MatchCondition.SENDER_ONLY
        } else {
            MatchCondition.SENDER_OR_KEYWORD
        }
        _editingDraft.value = RuleEditorDraft(
            name = prefillName.orEmpty(),
            senders = initialSenders,
            condition = condition
        )
    }

    fun openEditRuleEditor(rule: ForwardRule) {
        _editingDraft.value = RuleEditorDraft.fromRule(rule)
    }

    fun duplicateRule(rule: ForwardRule) {
        val copy = rule.copy(
            id = 0L,
            name = "${rule.name} (Copy)",
            createdAt = System.currentTimeMillis(),
            lastTriggeredAt = null,
            matchCount = 0
        )
        viewModelScope.launch {
            rulesRepo.saveRule(copy)
            _snackbarEvents.emit("Duplicated \"${rule.name}\"")
        }
    }

    fun closeRuleEditor() {
        _editingDraft.value = null
    }

    fun updateDraft(transform: (RuleEditorDraft) -> RuleEditorDraft) {
        _editingDraft.update { current -> current?.let(transform) }
    }

    fun saveDraft() {
        val draft = _editingDraft.value ?: return
        val validation = RulesEngine.validateRule(
            name = draft.name,
            condition = draft.condition,
            senders = draft.senders,
            keywords = draft.keywords,
            destinationType = draft.destinationType,
            destination = draft.destination
        )
        if (!validation.isValid) {
            _editingDraft.value = draft.copy(errors = validation.errors)
            return
        }

        val existing = rules.value.firstOrNull { it.id == draft.id }
        val rule = ForwardRule(
            id = draft.id,
            name = draft.name.trim(),
            isEnabled = draft.isEnabled,
            senderPatterns = ForwardRule.joinTokens(draft.senders),
            keywords = ForwardRule.joinTokens(draft.keywords),
            excludeKeywords = ForwardRule.joinTokens(draft.excludeKeywords),
            matchCondition = draft.condition.name,
            keywordMatchMode = draft.keywordMatchMode.name,
            caseSensitive = draft.caseSensitive,
            destinationType = draft.destinationType.name,
            destination = draft.destination.trim(),
            messageTemplate = draft.messageTemplate.trim().ifEmpty { ForwardRule.DEFAULT_TEMPLATE },
            priority = draft.priority.coerceIn(1, 999),
            stopOnMatch = draft.stopOnMatch,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            lastTriggeredAt = existing?.lastTriggeredAt,
            matchCount = existing?.matchCount ?: 0
        )

        viewModelScope.launch {
            rulesRepo.saveRule(rule)
            _editingDraft.value = null
            _snackbarEvents.emit(if (draft.id == 0L) "Rule created" else "Rule updated")
        }
    }

    fun toggleRuleEnabled(rule: ForwardRule, enabled: Boolean) {
        viewModelScope.launch {
            rulesRepo.setRuleEnabled(rule.id, enabled)
        }
    }

    fun deleteRule(rule: ForwardRule) {
        viewModelScope.launch {
            rulesRepo.deleteRule(rule)
            _snackbarEvents.emit("Deleted \"${rule.name}\"")
        }
    }

    fun openRuleTester(prefillSender: String = "", prefillBody: String = "") {
        if (prefillSender.isNotEmpty() || prefillBody.isNotEmpty()) {
            _testerSender.value = prefillSender
            _testerBody.value = prefillBody
        }
        runRuleEvaluation()
        _showRuleTester.value = true
    }

    fun closeRuleTester() {
        _showRuleTester.value = false
    }

    fun updateTesterSender(sender: String) {
        _testerSender.value = sender
        runRuleEvaluation()
    }

    fun updateTesterBody(body: String) {
        _testerBody.value = body
        runRuleEvaluation()
    }

    fun runRuleEvaluation() {
        val sender = _testerSender.value.trim()
        val body = _testerBody.value
        if (sender.isEmpty() && body.isEmpty()) {
            _testerResults.value = emptyList()
            return
        }
        val sms = IncomingSms(sender = sender.ifEmpty { "Unknown" }, body = body)
        _testerResults.value = RulesEngine.evaluateAll(sms, rules.value, includeDisabled = true)
    }

    fun forwardSmsManually(
        sms: SmsMessageItem,
        destinationType: DestinationType,
        destination: String,
        template: String,
        rule: ForwardRule? = null
    ) {
        viewModelScope.launch {
            val incoming = IncomingSms(sms.address, sms.body, sms.timestamp)
            val formatted = RulesEngine.formatMessage(
                template = template,
                ruleName = rule?.name ?: "Manual Forward",
                sms = incoming
            )
            val result = forwarder.forwardManually(
                sms = incoming,
                destinationType = destinationType,
                destination = destination,
                formattedBody = formatted,
                rule = rule
            )
            _snackbarEvents.emit(
                if (result.success) "Forwarded to $destination" else "Forward failed: ${result.detail}"
            )
        }
    }

    fun retryLog(log: ForwardLog) {
        viewModelScope.launch {
            val result = forwarder.retryLog(log)
            _snackbarEvents.emit(
                if (result.success) "Retry sent to ${log.destination}" else "Retry failed: ${result.detail}"
            )
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            rulesRepo.clearLogs()
            _snackbarEvents.emit("Activity history cleared")
        }
    }

    fun setMasterForwardingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setMasterForwardingEnabled(enabled)
            _snackbarEvents.emit(if (enabled) "Auto-forwarding resumed" else "Auto-forwarding paused")
        }
    }

    fun setNotifyOnForward(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setNotifyOnForward(enabled)
        }
    }

    fun setPreventDuplicates(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setPreventDuplicates(enabled)
        }
    }

    fun uniqueInboxSenders(): List<String> =
        _inboxMessages.value.map { it.address }.filter { it.isNotBlank() }.distinct()

    fun getMatchingRulesForSms(sms: SmsMessageItem): List<ForwardRule> {
        val incoming = IncomingSms(sms.address, sms.body, sms.timestamp)
        return RulesEngine.evaluateAll(incoming, rules.value, includeDisabled = false)
            .filter { it.matched }
            .map { it.rule }
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
