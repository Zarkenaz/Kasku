package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.ui.AppTab
import com.example.ui.BudgetProgressItem
import com.example.ui.KasKuViewModel
import com.example.ui.components.AdMobBanner
import com.example.ui.dialogs.AccountFormSheet
import com.example.ui.dialogs.BudgetFormSheet
import com.example.ui.dialogs.ConfirmDeleteDialog
import com.example.ui.dialogs.CsvAccountPickerDialog
import com.example.ui.dialogs.TextParserSheet
import com.example.ui.dialogs.TransactionFormSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalletsSyncScreen
import com.example.ui.theme.KasKuTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as KasKuApplication
        val factory = KasKuViewModel.Factory(app.repository)

        setContent {
            KasKuTheme {
                val vm: KasKuViewModel = viewModel(factory = factory)
                KasKuApp(viewModel = vm)
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val navDestinations = listOf(
    NavDestination(AppTab.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(AppTab.TRANSACTIONS, R.string.nav_transactions, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_transactions"),
    NavDestination(AppTab.ANALYTICS, R.string.nav_analytics, Icons.Rounded.PieChart, Icons.Outlined.PieChartOutline, "nav_analytics"),
    NavDestination(AppTab.BUDGETS, R.string.nav_budget, Icons.Rounded.Savings, Icons.Outlined.Savings, "nav_budgets"),
    NavDestination(AppTab.WALLETS, R.string.nav_wallets, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallets")
)

@Composable
private fun KasKuApp(viewModel: KasKuViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }

    // Sheet & dialog states
    var showTxSheet by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    var showAccountSheet by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var deletingAccount by remember { mutableStateOf<AccountEntity?>(null) }

    var showBudgetSheet by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetProgressItem?>(null) }

    var showTextParserSheet by remember { mutableStateOf(false) }
    var showCsvAccountPicker by remember { mutableStateOf(false) }
    var pendingCsvAccountId by remember { mutableStateOf<Long?>(null) }

    // Return to Home tab on system back when on a secondary tab
    BackHandler(enabled = currentTab != AppTab.HOME) {
        currentTab = AppTab.HOME
    }

    // Refresh Android Notification Listener & POST_NOTIFICATIONS status on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.refreshSystemStatus(context)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Observe snackbar messages
    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Runtime notification permission launcher (Android 13+)
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSystemStatus(context)
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) "Notifikasi batas anggaran diaktifkan."
                else "Izin notifikasi ditolak. Anda bisa mengaktifkannya di Pengaturan."
            )
        }
    }

    // Zero-permission SAF CSV import launcher
    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val accId = pendingCsvAccountId
        if (uri != null && accId != null) {
            viewModel.importCsv(context, uri, accId)
        }
        pendingCsvAccountId = null
    }

    // Zero-permission SAF CSV export launcher
    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsv(context, uri)
        }
    }

    fun triggerAddTransaction() {
        if (state.accounts.isEmpty()) {
            scope.launch {
                snackbarHostState.showSnackbar("Tambahkan minimal satu rekening atau dompet terlebih dahulu.")
            }
            editingAccount = null
            showAccountSheet = true
        } else {
            editingTx = null
            showTxSheet = true
        }
    }

    fun triggerCsvImport() {
        when {
            state.accounts.isEmpty() -> {
                scope.launch {
                    snackbarHostState.showSnackbar("Tambahkan rekening atau dompet tujuan sebelum impor CSV.")
                }
                editingAccount = null
                showAccountSheet = true
            }
            state.accounts.size == 1 -> {
                pendingCsvAccountId = state.accounts.first().id
                csvImportLauncher.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel"))
            }
            else -> showCsvAccountPicker = true
        }
    }

    fun openListenerSettings() {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            scope.launch {
                snackbarHostState.showSnackbar("Tidak dapat membuka pengaturan akses notifikasi di perangkat ini.")
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 680.dp

            val contentBody: @Composable (Modifier) -> Unit = { innerModifier ->
                Box(
                    modifier = innerModifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val constrained = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)

                    when (currentTab) {
                        AppTab.HOME -> HomeScreen(
                            state = state,
                            onToggleHideBalance = viewModel::toggleHideBalance,
                            onAddTransaction = ::triggerAddTransaction,
                            onEditTransaction = {
                                editingTx = it
                                showTxSheet = true
                            },
                            onAddAccount = {
                                editingAccount = null
                                showAccountSheet = true
                            },
                            onAccountClick = { acc ->
                                viewModel.setAccountFilter(acc.id)
                                currentTab = AppTab.TRANSACTIONS
                            },
                            onOpenSyncSettings = { currentTab = AppTab.WALLETS },
                            onOpenTextParser = { showTextParserSheet = true },
                            onImportCsv = ::triggerCsvImport,
                            onSeeAllTransactions = { currentTab = AppTab.TRANSACTIONS },
                            onSeeAllWallets = { currentTab = AppTab.WALLETS },
                            onOpenBudgets = { currentTab = AppTab.BUDGETS },
                            modifier = constrained
                        )

                        AppTab.TRANSACTIONS -> TransactionsScreen(
                            state = state,
                            onShiftMonth = viewModel::shiftMonth,
                            onSearchChange = viewModel::updateSearchQuery,
                            onFilterChange = viewModel::setTransactionFilter,
                            onAccountFilterToggle = viewModel::setAccountFilter,
                            onEditTransaction = {
                                editingTx = it
                                showTxSheet = true
                            },
                            onAddTransaction = ::triggerAddTransaction,
                            onImportCsv = ::triggerCsvImport,
                            onExportCsv = {
                                csvExportLauncher.launch("kasku_cadangan_${state.selectedMonth}.csv")
                            },
                            modifier = constrained
                        )

                        AppTab.ANALYTICS -> AnalyticsScreen(
                            state = state,
                            onShiftMonth = viewModel::shiftMonth,
                            onAddTransaction = ::triggerAddTransaction,
                            modifier = constrained
                        )

                        AppTab.BUDGETS -> BudgetsScreen(
                            state = state,
                            onShiftMonth = viewModel::shiftMonth,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onToggleBudgetNotifications = viewModel::setBudgetNotificationsEnabled,
                            onAddBudget = {
                                editingBudget = null
                                showBudgetSheet = true
                            },
                            onEditBudget = {
                                editingBudget = it
                                showBudgetSheet = true
                            },
                            onDeleteBudget = viewModel::deleteBudget,
                            modifier = constrained
                        )

                        AppTab.WALLETS -> WalletsSyncScreen(
                            state = state,
                            onOpenNotificationListenerSettings = ::openListenerSettings,
                            onRunManualSyncCheck = { viewModel.runManualSyncCheck(context) },
                            onToggleAutoSyncMaster = viewModel::setAutoSyncMaster,
                            onToggleSyncNotifications = viewModel::setSyncNotificationsEnabled,
                            onAddAccount = {
                                editingAccount = null
                                showAccountSheet = true
                            },
                            onEditAccount = {
                                editingAccount = it
                                showAccountSheet = true
                            },
                            onDeleteAccount = { deletingAccount = it },
                            onToggleAccountAutoSync = viewModel::toggleAccountAutoSync,
                            onOpenTextParser = { showTextParserSheet = true },
                            onImportCsv = ::triggerCsvImport,
                            onExportCsv = {
                                csvExportLauncher.launch("kasku_cadangan_${state.selectedMonth}.csv")
                            },
                            onClearSyncLogs = viewModel::clearSyncLogs,
                            modifier = constrained
                        )
                    }
                }
            }

            if (useNavRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            FloatingActionButton(
                                onClick = ::triggerAddTransaction,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .testTag("fab_add_transaction")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.cd_add_transaction)
                                )
                            }
                        }
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            AdMobBanner(modifier = Modifier.navigationBarsPadding())
                        }
                    ) { innerPadding ->
                        contentBody(Modifier.padding(innerPadding))
                    }
                }
            } else {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background,
                    floatingActionButton = {
                        if (currentTab == AppTab.HOME || currentTab == AppTab.TRANSACTIONS) {
                            FloatingActionButton(
                                onClick = ::triggerAddTransaction,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.testTag("fab_add_transaction")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.cd_add_transaction)
                                )
                            }
                        }
                    },
                    bottomBar = {
                        Column {
                            AdMobBanner()
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp
                            ) {
                                navDestinations.forEach { dest ->
                                    val selected = currentTab == dest.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = dest.tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(dest.tag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    contentBody(Modifier.padding(innerPadding))
                }
            }
        }
    }

    // Bottom sheets & dialogs
    if (showTxSheet && state.accounts.isNotEmpty()) {
        TransactionFormSheet(
            accounts = state.accounts,
            existing = editingTx,
            onDismiss = { showTxSheet = false },
            onSave = { id, accId, targetId, type, cat, amount, title, note, ts ->
                viewModel.saveTransaction(id, accId, targetId, type, cat, amount, title, note, ts)
                showTxSheet = false
            },
            onDelete = { tx ->
                viewModel.deleteTransaction(tx)
                showTxSheet = false
            }
        )
    }

    if (showAccountSheet) {
        AccountFormSheet(
            existing = editingAccount,
            onDismiss = { showAccountSheet = false },
            onSave = { account ->
                viewModel.saveAccount(account)
                showAccountSheet = false
            }
        )
    }

    deletingAccount?.let { acc ->
        ConfirmDeleteDialog(
            title = "Hapus ${acc.name}?",
            message = "Semua transaksi yang terhubung ke akun ini juga akan ikut terhapus dari perangkat.",
            onDismiss = { deletingAccount = null },
            onConfirm = {
                viewModel.deleteAccount(acc)
                deletingAccount = null
            }
        )
    }

    if (showBudgetSheet) {
        BudgetFormSheet(
            existing = editingBudget,
            usedCategories = state.budgetProgress.map { it.category }.toSet(),
            onDismiss = { showBudgetSheet = false },
            onSave = { cat, limit, threshold ->
                viewModel.saveBudget(cat, limit, threshold)
                showBudgetSheet = false
            }
        )
    }

    if (showTextParserSheet) {
        TextParserSheet(
            accounts = state.accounts,
            onDismiss = { showTextParserSheet = false },
            onParseAndSave = { title, body, accId ->
                viewModel.parseNotificationText(title, body, accId)
                showTextParserSheet = false
            }
        )
    }

    if (showCsvAccountPicker) {
        CsvAccountPickerDialog(
            accounts = state.accounts,
            onDismiss = { showCsvAccountPicker = false },
            onSelect = { acc ->
                showCsvAccountPicker = false
                pendingCsvAccountId = acc.id
                csvImportLauncher.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel"))
            }
        )
    }
}
