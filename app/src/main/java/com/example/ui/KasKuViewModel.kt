package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.SyncSource
import com.example.data.model.TransactionCategory
import com.example.data.model.TransactionType
import com.example.data.preferences.AppSettings
import com.example.data.repository.FinanceRepository
import com.example.sync.BudgetAlertNotifier
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

enum class AppTab {
    HOME,
    TRANSACTIONS,
    ANALYTICS,
    BUDGETS,
    WALLETS
}

enum class TransactionFilter {
    ALL,
    EXPENSE,
    INCOME,
    TRANSFER,
    AUTO_SYNC
}

data class CategoryBreakdown(
    val category: TransactionCategory,
    val amount: Long,
    val percentage: Float,
    val count: Int
)

data class AccountSpending(
    val account: AccountEntity,
    val spent: Long,
    val received: Long
)

data class MonthlyTrendPoint(
    val yearMonth: String,
    val label: String,
    val income: Long,
    val expense: Long
)

data class DailySpendingPoint(
    val day: Int,
    val amount: Long
)

data class BudgetProgressItem(
    val budget: BudgetEntity,
    val category: TransactionCategory,
    val spent: Long,
    val remaining: Long,
    val progress: Float,
    val percentInt: Int,
    val isWarning: Boolean,
    val isExceeded: Boolean
)

data class DateTransactionGroup(
    val dayKey: Long,
    val label: String,
    val dailyNet: Long,
    val items: List<TransactionEntity>
)

data class KasKuUiState(
    val selectedMonth: String = Formatters.currentYearMonth(),
    val accounts: List<AccountEntity> = emptyList(),
    val accountsById: Map<Long, AccountEntity> = emptyMap(),
    val totalBalance: Long = 0L,
    val allTransactions: List<TransactionEntity> = emptyList(),
    val monthTransactions: List<TransactionEntity> = emptyList(),
    val filteredGroups: List<DateTransactionGroup> = emptyList(),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val monthlyIncome: Long = 0L,
    val monthlyExpense: Long = 0L,
    val netCashflow: Long = 0L,
    val savingsRatePercent: Int = 0,
    val categoryBreakdowns: List<CategoryBreakdown> = emptyList(),
    val accountSpendings: List<AccountSpending> = emptyList(),
    val sixMonthTrend: List<MonthlyTrendPoint> = emptyList(),
    val dailySpending: List<DailySpendingPoint> = emptyList(),
    val budgetProgress: List<BudgetProgressItem> = emptyList(),
    val totalBudgetLimit: Long = 0L,
    val totalBudgetSpent: Long = 0L,
    val activeBudgetAlerts: List<BudgetProgressItem> = emptyList(),
    val syncLogs: List<SyncLogEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val searchQuery: String = "",
    val activeFilter: TransactionFilter = TransactionFilter.ALL,
    val filterAccountId: Long? = null,
    val isListenerEnabled: Boolean = false,
    val isNotificationPermissionGranted: Boolean = false
)

private data class FilterState(
    val selectedMonth: String,
    val searchQuery: String,
    val activeFilter: TransactionFilter,
    val filterAccountId: Long?,
    val isListenerEnabled: Boolean,
    val isNotificationPermissionGranted: Boolean
)

class KasKuViewModel(
    private val repository: FinanceRepository
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(Formatters.currentYearMonth())
    private val searchQuery = MutableStateFlow("")
    private val activeFilter = MutableStateFlow(TransactionFilter.ALL)
    private val filterAccountId = MutableStateFlow<Long?>(null)
    private val isListenerEnabled = MutableStateFlow(false)
    private val isNotificationPermissionGranted = MutableStateFlow(false)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val filterStateFlow = combine(
        selectedMonth,
        searchQuery,
        activeFilter,
        filterAccountId,
        combine(isListenerEnabled, isNotificationPermissionGranted) { l, p -> l to p }
    ) { month, query, filter, accId, (listener, notifPerm) ->
        FilterState(
            selectedMonth = month,
            searchQuery = query,
            activeFilter = filter,
            filterAccountId = accId,
            isListenerEnabled = listener,
            isNotificationPermissionGranted = notifPerm
        )
    }

    private val dataBundleFlow = combine(
        repository.accountsFlow,
        repository.allTransactionsFlow,
        repository.allBudgetsFlow,
        repository.syncLogsFlow,
        repository.settingsFlow
    ) { accounts, transactions, budgets, logs, settings ->
        DataBundle(accounts, transactions, budgets, logs, settings)
    }

    val uiState: StateFlow<KasKuUiState> = combine(
        dataBundleFlow,
        filterStateFlow
    ) { data, filter ->
        computeUiState(data, filter)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = KasKuUiState()
    )

    private data class DataBundle(
        val accounts: List<AccountEntity>,
        val transactions: List<TransactionEntity>,
        val budgets: List<BudgetEntity>,
        val syncLogs: List<SyncLogEntity>,
        val settings: AppSettings
    )

    private fun computeUiState(data: DataBundle, filter: FilterState): KasKuUiState {
        val accountsById = data.accounts.associateBy { it.id }
        val totalBalance = data.accounts.sumOf { it.balance }

        val (startMs, endMs) = Formatters.monthBounds(filter.selectedMonth)
        val monthTransactions = data.transactions.filter { it.timestamp in startMs until endMs }

        val monthlyIncome = monthTransactions
            .filter { it.type == TransactionType.INCOME.name }
            .sumOf { it.amount }
        val monthlyExpense = monthTransactions
            .filter { it.type == TransactionType.EXPENSE.name }
            .sumOf { it.amount }
        val netCashflow = monthlyIncome - monthlyExpense
        val savingsRate = if (monthlyIncome > 0L) {
            (((monthlyIncome - monthlyExpense).coerceAtLeast(0L) * 100L) / monthlyIncome).toInt()
        } else {
            0
        }

        // Filtered transactions for Transaksi screen
        val queryLower = filter.searchQuery.trim().lowercase(Locale.ROOT)
        val filtered = monthTransactions.filter { tx ->
            val matchesType = when (filter.activeFilter) {
                TransactionFilter.ALL -> true
                TransactionFilter.EXPENSE -> tx.type == TransactionType.EXPENSE.name
                TransactionFilter.INCOME -> tx.type == TransactionType.INCOME.name
                TransactionFilter.TRANSFER -> tx.type == TransactionType.TRANSFER.name
                TransactionFilter.AUTO_SYNC -> tx.source == SyncSource.AUTO_NOTIFICATION.name
            }
            val matchesAccount = filter.filterAccountId == null ||
                tx.accountId == filter.filterAccountId ||
                tx.targetAccountId == filter.filterAccountId
            val matchesQuery = queryLower.isEmpty() ||
                tx.title.lowercase(Locale.ROOT).contains(queryLower) ||
                tx.note.lowercase(Locale.ROOT).contains(queryLower) ||
                tx.merchant.lowercase(Locale.ROOT).contains(queryLower) ||
                TransactionCategory.fromNameOrDefault(tx.category).label.lowercase(Locale.ROOT).contains(queryLower) ||
                (accountsById[tx.accountId]?.name?.lowercase(Locale.ROOT)?.contains(queryLower) == true)
            matchesType && matchesAccount && matchesQuery
        }

        val grouped = filtered
            .groupBy { Formatters.dayStartKey(it.timestamp) }
            .entries
            .sortedByDescending { it.key }
            .map { (dayKey, items) ->
                val net = items.sumOf { tx ->
                    when (tx.type) {
                        TransactionType.INCOME.name -> tx.amount
                        TransactionType.EXPENSE.name -> -tx.amount
                        else -> 0L
                    }
                }
                DateTransactionGroup(
                    dayKey = dayKey,
                    label = Formatters.formatDateGroupHeader(dayKey),
                    dailyNet = net,
                    items = items
                )
            }

        // Category expense breakdown
        val expenseTx = monthTransactions.filter { it.type == TransactionType.EXPENSE.name }
        val categoryBreakdowns = expenseTx
            .groupBy { TransactionCategory.fromNameOrDefault(it.category) }
            .map { (category, list) ->
                val sum = list.sumOf { it.amount }
                val pct = if (monthlyExpense > 0L) sum.toFloat() / monthlyExpense.toFloat() else 0f
                CategoryBreakdown(
                    category = category,
                    amount = sum,
                    percentage = pct,
                    count = list.size
                )
            }
            .sortedByDescending { it.amount }

        // Per-account spending breakdown
        val accountSpendings = data.accounts.map { account ->
            val spent = monthTransactions
                .filter { it.accountId == account.id && it.type == TransactionType.EXPENSE.name }
                .sumOf { it.amount }
            val received = monthTransactions
                .filter { it.accountId == account.id && it.type == TransactionType.INCOME.name }
                .sumOf { it.amount }
            AccountSpending(account = account, spent = spent, received = received)
        }.sortedByDescending { it.spent }

        // 6-month trend ending at selectedMonth
        val sixMonthTrend = (-5..0).map { offset ->
            val ym = Formatters.shiftYearMonth(filter.selectedMonth, offset)
            val (s, e) = Formatters.monthBounds(ym)
            val txs = data.transactions.filter { it.timestamp in s until e }
            MonthlyTrendPoint(
                yearMonth = ym,
                label = Formatters.formatMonthShort(ym),
                income = txs.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount },
                expense = txs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
            )
        }

        // Daily spending within selectedMonth
        val (year, month) = Formatters.parseYearMonth(filter.selectedMonth)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val spendingByDay = LongArray(maxDays + 1)
        val txCal = Calendar.getInstance()
        expenseTx.forEach { tx ->
            txCal.timeInMillis = tx.timestamp
            val d = txCal.get(Calendar.DAY_OF_MONTH).coerceIn(1, maxDays)
            spendingByDay[d] += tx.amount
        }
        val dailySpending = (1..maxDays).map { d -> DailySpendingPoint(d, spendingByDay[d]) }

        // Budgets for selectedMonth
        val monthBudgets = data.budgets.filter { it.yearMonth == filter.selectedMonth }
        val spentByCategory = expenseTx
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val budgetProgress = monthBudgets.map { b ->
            val cat = TransactionCategory.fromNameOrDefault(b.category)
            val spent = spentByCategory[b.category] ?: 0L
            val pct = if (b.limitAmount > 0L) ((spent * 100L) / b.limitAmount).toInt() else 0
            val progress = if (b.limitAmount > 0L) (spent.toFloat() / b.limitAmount.toFloat()) else 0f
            BudgetProgressItem(
                budget = b,
                category = cat,
                spent = spent,
                remaining = b.limitAmount - spent,
                progress = progress,
                percentInt = pct,
                isWarning = pct >= b.alertThresholdPercent && spent < b.limitAmount,
                isExceeded = spent >= b.limitAmount
            )
        }.sortedByDescending { it.percentInt }

        val totalBudgetLimit = budgetProgress.sumOf { it.budget.limitAmount }
        val totalBudgetSpent = budgetProgress.sumOf { it.spent }
        val activeAlerts = budgetProgress.filter { it.isWarning || it.isExceeded }

        return KasKuUiState(
            selectedMonth = filter.selectedMonth,
            accounts = data.accounts,
            accountsById = accountsById,
            totalBalance = totalBalance,
            allTransactions = data.transactions,
            monthTransactions = monthTransactions,
            filteredGroups = grouped,
            recentTransactions = data.transactions.take(6),
            monthlyIncome = monthlyIncome,
            monthlyExpense = monthlyExpense,
            netCashflow = netCashflow,
            savingsRatePercent = savingsRate,
            categoryBreakdowns = categoryBreakdowns,
            accountSpendings = accountSpendings,
            sixMonthTrend = sixMonthTrend,
            dailySpending = dailySpending,
            budgetProgress = budgetProgress,
            totalBudgetLimit = totalBudgetLimit,
            totalBudgetSpent = totalBudgetSpent,
            activeBudgetAlerts = activeAlerts,
            syncLogs = data.syncLogs,
            settings = data.settings,
            searchQuery = filter.searchQuery,
            activeFilter = filter.activeFilter,
            filterAccountId = filter.filterAccountId,
            isListenerEnabled = filter.isListenerEnabled,
            isNotificationPermissionGranted = filter.isNotificationPermissionGranted
        )
    }

    fun refreshSystemStatus(context: Context) {
        isListenerEnabled.value = BudgetAlertNotifier.isNotificationListenerEnabled(context)
        isNotificationPermissionGranted.value = BudgetAlertNotifier.isNotificationPermissionGranted(context)
    }

    fun shiftMonth(delta: Int) {
        selectedMonth.value = Formatters.shiftYearMonth(selectedMonth.value, delta)
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setTransactionFilter(filter: TransactionFilter) {
        activeFilter.value = filter
    }

    fun setAccountFilter(accountId: Long?) {
        filterAccountId.value = if (filterAccountId.value == accountId) null else accountId
    }

    fun toggleHideBalance() {
        viewModelScope.launch {
            repository.setHideBalance(!uiState.value.settings.hideBalance)
        }
    }

    fun setAutoSyncMaster(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoSyncMasterEnabled(enabled)
        }
    }

    fun setBudgetNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBudgetNotificationsEnabled(enabled)
        }
    }

    fun setSyncNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSyncNotificationsEnabled(enabled)
        }
    }

    fun saveAccount(account: AccountEntity) {
        viewModelScope.launch {
            val isNew = account.id == 0L
            repository.saveAccount(account)
            _snackbarMessages.tryEmit(
                if (isNew) "Akun ${account.name} berhasil ditambahkan."
                else "Akun ${account.name} diperbarui."
            )
        }
    }

    fun toggleAccountAutoSync(accountId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAccountAutoSync(accountId, enabled)
        }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch {
            repository.deleteAccount(account.id)
            if (filterAccountId.value == account.id) {
                filterAccountId.value = null
            }
            _snackbarMessages.tryEmit("Akun ${account.name} dihapus.")
        }
    }

    fun saveTransaction(
        existingId: Long,
        accountId: Long,
        targetAccountId: Long?,
        type: TransactionType,
        category: TransactionCategory,
        amount: Long,
        title: String,
        note: String,
        timestamp: Long
    ) {
        viewModelScope.launch {
            repository.saveTransaction(
                existingId = existingId,
                accountId = accountId,
                targetAccountId = targetAccountId,
                type = type,
                category = category,
                amount = amount,
                title = title,
                note = note,
                timestamp = timestamp,
                source = SyncSource.MANUAL
            )
            _snackbarMessages.tryEmit(
                if (existingId == 0L) "Transaksi ${Formatters.formatRupiah(amount)} tercatat."
                else "Transaksi diperbarui."
            )
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx.id)
            _snackbarMessages.tryEmit("Transaksi \"${tx.title}\" dihapus.")
        }
    }

    fun saveBudget(
        category: TransactionCategory,
        limitAmount: Long,
        alertThresholdPercent: Int
    ) {
        viewModelScope.launch {
            repository.upsertBudget(
                category = category,
                yearMonth = selectedMonth.value,
                limitAmount = limitAmount,
                alertThresholdPercent = alertThresholdPercent
            )
            _snackbarMessages.tryEmit("Anggaran ${category.label} disimpan.")
        }
    }

    fun deleteBudget(item: BudgetProgressItem) {
        viewModelScope.launch {
            repository.deleteBudget(item.budget.id)
            _snackbarMessages.tryEmit("Anggaran ${item.category.label} dihapus.")
        }
    }

    fun parseNotificationText(rawTitle: String, rawBody: String, accountId: Long?) {
        viewModelScope.launch {
            val result = repository.ingestIncomingNotification(
                packageName = "manual.text.parser",
                title = rawTitle,
                body = rawBody,
                source = SyncSource.TEXT_PARSER,
                explicitAccountId = accountId
            )
            _snackbarMessages.tryEmit(result.message)
        }
    }

    fun runManualSyncCheck(context: Context) {
        refreshSystemStatus(context)
        viewModelScope.launch {
            val enabled = BudgetAlertNotifier.isNotificationListenerEnabled(context)
            repository.markManualSyncChecked(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Sinkronisasi real-time aktif dan siap mendeteksi transaksi."
                else "Aktifkan Akses Notifikasi di Pengaturan Android untuk Auto-Sync."
            )
        }
    }

    fun clearSyncLogs() {
        viewModelScope.launch {
            repository.clearSyncLogs()
            _snackbarMessages.tryEmit("Riwayat sinkronisasi dibersihkan.")
        }
    }

    fun importCsv(context: Context, uri: Uri, accountId: Long) {
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        repository.importCsvMutations(accountId, stream)
                    }
                }.getOrNull()
            }
            if (summary != null) {
                _snackbarMessages.tryEmit(
                    "Impor selesai: ${summary.importedCount} transaksi masuk, ${summary.duplicateCount} duplikat dilewati."
                )
            } else {
                _snackbarMessages.tryEmit("Gagal membaca file CSV. Pastikan format tanggal,deskripsi,jumlah.")
            }
        }
    }

    fun exportCsv(context: Context, uri: Uri) {
        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = repository.exportCsvString()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            _snackbarMessages.tryEmit(
                if (success) "Cadangan CSV berhasil diekspor."
                else "Gagal mengekspor file CSV."
            )
        }
    }

    class Factory(private val repository: FinanceRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return KasKuViewModel(repository) as T
        }
    }
}
