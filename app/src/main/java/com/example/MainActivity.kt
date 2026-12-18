package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.permissions.PermissionHelper
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.RuleEditorScreen
import com.example.ui.screens.RuleTesterSheet
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RelaySmsTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RelaySmsTheme {
                RelaySmsApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RelaySmsApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val forwardedToday by viewModel.forwardedTodayCount.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val inboxMessages by viewModel.inboxMessages.collectAsStateWithLifecycle()
    val isLoadingInbox by viewModel.isLoadingInbox.collectAsStateWithLifecycle()
    val inboxSearch by viewModel.inboxSearchQuery.collectAsStateWithLifecycle()
    val inboxFilter by viewModel.inboxFilter.collectAsStateWithLifecycle()
    val logFilter by viewModel.logFilter.collectAsStateWithLifecycle()
    val editingDraft by viewModel.editingDraft.collectAsStateWithLifecycle()
    val showRuleTester by viewModel.showRuleTester.collectAsStateWithLifecycle()
    val testerSender by viewModel.testerSender.collectAsStateWithLifecycle()
    val testerBody by viewModel.testerBody.collectAsStateWithLifecycle()
    val testerResults by viewModel.testerResults.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showClearLogsDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndInbox()
    }

    // Re-check permissions when returning from system Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndInbox()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Full-screen Rule Editor overlay
    val draft = editingDraft
    if (draft != null) {
        RuleEditorScreen(
            draft = draft,
            availableInboxSenders = viewModel.uniqueInboxSenders(),
            onUpdateDraft = viewModel::updateDraft,
            onSave = viewModel::saveDraft,
            onCancel = viewModel::closeRuleEditor
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentTab) {
                                AppTab.RULES -> stringResource(R.string.app_name)
                                AppTab.INBOX -> stringResource(R.string.nav_inbox)
                                AppTab.ACTIVITY -> stringResource(R.string.nav_activity)
                                AppTab.SETTINGS -> stringResource(R.string.nav_settings)
                            },
                            style = MaterialTheme.typography.headlineMedium
                        )
                    },
                    actions = {
                        when (currentTab) {
                            AppTab.RULES -> {
                                IconButton(
                                    onClick = { viewModel.openRuleTester() },
                                    modifier = Modifier.testTag("top_test_rules_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_test_rules),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            AppTab.INBOX -> {
                                if (permissionStatus.readSms) {
                                    IconButton(
                                        onClick = { viewModel.refreshInbox() },
                                        modifier = Modifier.testTag("refresh_inbox_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = stringResource(R.string.cd_refresh_inbox)
                                        )
                                    }
                                }
                            }
                            AppTab.ACTIVITY -> {
                                if (logs.isNotEmpty()) {
                                    IconButton(
                                        onClick = { showClearLogsDialog = true },
                                        modifier = Modifier.testTag("clear_logs_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteSweep,
                                            contentDescription = stringResource(R.string.cd_clear_logs)
                                        )
                                    }
                                }
                            }
                            AppTab.SETTINGS -> Unit
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            floatingActionButton = {
                if (currentTab == AppTab.RULES) {
                    ExtendedFloatingActionButton(
                        onClick = { viewModel.openNewRuleEditor() },
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.action_new_rule)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_new_rule")
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                when (currentTab) {
                    AppTab.RULES -> RulesScreen(
                        rules = rules,
                        settings = settings,
                        forwardedTodayCount = forwardedToday,
                        permissionStatus = permissionStatus,
                        onToggleMaster = viewModel::setMasterForwardingEnabled,
                        onToggleRule = viewModel::toggleRuleEnabled,
                        onEditRule = viewModel::openEditRuleEditor,
                        onDuplicateRule = viewModel::duplicateRule,
                        onDeleteRule = viewModel::deleteRule,
                        onCreateRule = { viewModel.openNewRuleEditor() },
                        onTestRule = { rule ->
                            viewModel.openRuleTester(
                                prefillSender = rule.senderList.firstOrNull().orEmpty(),
                                prefillBody = rule.keywordList.firstOrNull()?.let { "Test alert containing $it" }.orEmpty()
                            )
                        },
                        onRequestPermissions = {
                            permissionLauncher.launch(PermissionHelper.allRequestablePermissions())
                        },
                        onOpenSettings = { PermissionHelper.openAppSettings(context) }
                    )

                    AppTab.INBOX -> InboxScreen(
                        messages = inboxMessages,
                        isLoading = isLoadingInbox,
                        searchQuery = inboxSearch,
                        activeFilter = inboxFilter,
                        permissionStatus = permissionStatus,
                        getMatchingRules = viewModel::getMatchingRulesForSms,
                        onSearchChange = viewModel::updateInboxSearch,
                        onFilterChange = viewModel::selectInboxFilter,
                        onCreateRuleFromSender = { sender ->
                            viewModel.openNewRuleEditor(
                                prefillSender = sender,
                                prefillName = "Forward $sender"
                            )
                        },
                        onForwardNow = viewModel::forwardSmsManually,
                        onRequestPermissions = {
                            permissionLauncher.launch(PermissionHelper.allRequestablePermissions())
                        },
                        onOpenSettings = { PermissionHelper.openAppSettings(context) }
                    )

                    AppTab.ACTIVITY -> ActivityScreen(
                        logs = logs,
                        activeFilter = logFilter,
                        onFilterChange = viewModel::selectLogFilter,
                        onRetryLog = viewModel::retryLog
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        permissionStatus = permissionStatus,
                        onToggleMaster = viewModel::setMasterForwardingEnabled,
                        onToggleNotify = viewModel::setNotifyOnForward,
                        onToggleDuplicates = viewModel::setPreventDuplicates,
                        onRequestPermissions = {
                            permissionLauncher.launch(PermissionHelper.allRequestablePermissions())
                        },
                        onOpenAppSettings = { PermissionHelper.openAppSettings(context) },
                        onOpenBatterySettings = { PermissionHelper.openBatteryOptimizationSettings(context) }
                    )
                }
            }
        }
    }

    if (showRuleTester) {
        RuleTesterSheet(
            sender = testerSender,
            body = testerBody,
            results = testerResults,
            hasRules = rules.isNotEmpty(),
            onSenderChange = viewModel::updateTesterSender,
            onBodyChange = viewModel::updateTesterBody,
            onDismiss = viewModel::closeRuleTester
        )
    }

    if (showClearLogsDialog) {
        AlertDialog(
            onDismissRequest = { showClearLogsDialog = false },
            title = { Text("Clear Activity History") },
            text = { Text("Remove all recorded forwarding logs from this device?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllLogs()
                        showClearLogsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearLogsDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.RULES -> if (selected) Icons.AutoMirrored.Filled.Rule else Icons.AutoMirrored.Outlined.Rule
    AppTab.INBOX -> if (selected) Icons.Filled.Inbox else Icons.Outlined.Inbox
    AppTab.ACTIVITY -> if (selected) Icons.Filled.History else Icons.Outlined.History
    AppTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}
