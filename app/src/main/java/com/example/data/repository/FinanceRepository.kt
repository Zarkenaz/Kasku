package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.BudgetEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.ProviderCatalog
import com.example.data.model.SyncSource
import com.example.data.model.TransactionCategory
import com.example.data.model.TransactionType
import com.example.data.preferences.AppSettings
import com.example.data.preferences.UserPreferences
import com.example.sync.BudgetAlertNotifier
import com.example.sync.CsvMutationHelper
import com.example.sync.NotificationTransactionParser
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.InputStream

data class IngestResult(
    val recorded: Boolean,
    val message: String,
    val amount: Long? = null
)

data class CsvImportSummary(
    val importedCount: Int,
    val duplicateCount: Int
)

class FinanceRepository(
    private val database: AppDatabase,
    private val userPreferences: UserPreferences,
    private val notifier: BudgetAlertNotifier
) {
    private val accountDao = database.accountDao()
    private val transactionDao = database.transactionDao()
    private val budgetDao = database.budgetDao()
    private val syncLogDao = database.syncLogDao()

    val accountsFlow: Flow<List<AccountEntity>> = accountDao.observeAllAccounts()
    val allTransactionsFlow: Flow<List<TransactionEntity>> = transactionDao.observeAllTransactions()
    val allBudgetsFlow: Flow<List<BudgetEntity>> = budgetDao.observeAllBudgets()
    val syncLogsFlow: Flow<List<SyncLogEntity>> = syncLogDao.observeRecentLogs()
    val settingsFlow: Flow<AppSettings> = userPreferences.settingsFlow

    fun observeBudgetsForMonth(yearMonth: String): Flow<List<BudgetEntity>> =
        budgetDao.observeBudgetsForMonth(yearMonth)

    suspend fun saveAccount(account: AccountEntity): Long {
        return if (account.id == 0L) {
            accountDao.insert(account)
        } else {
            accountDao.update(account)
            account.id
        }
    }

    suspend fun toggleAccountAutoSync(accountId: Long, enabled: Boolean) {
        accountDao.setAutoSyncEnabled(accountId, enabled)
    }

    suspend fun deleteAccount(accountId: Long) {
        accountDao.deleteById(accountId)
    }

    suspend fun saveTransaction(
        existingId: Long = 0L,
        accountId: Long,
        targetAccountId: Long? = null,
        type: TransactionType,
        category: TransactionCategory,
        amount: Long,
        title: String,
        note: String = "",
        merchant: String = "",
        timestamp: Long = System.currentTimeMillis(),
        source: SyncSource = SyncSource.MANUAL,
        rawHash: String? = null
    ): Long {
        var savedId = existingId
        database.withTransaction {
            if (existingId != 0L) {
                val old = transactionDao.getById(existingId)
                if (old != null) {
                    revertAccountBalance(old)
                }
            }

            val entity = TransactionEntity(
                id = existingId,
                accountId = accountId,
                targetAccountId = if (type == TransactionType.TRANSFER) targetAccountId else null,
                type = type.name,
                category = if (type == TransactionType.TRANSFER) TransactionCategory.TRANSFER.name else category.name,
                amount = amount,
                title = title.trim(),
                note = note.trim(),
                merchant = merchant.trim(),
                timestamp = timestamp,
                source = source.name,
                rawHash = rawHash
            )

            savedId = if (existingId == 0L) {
                transactionDao.insert(entity)
            } else {
                transactionDao.update(entity)
                existingId
            }

            applyAccountBalance(entity)
        }

        if (type == TransactionType.EXPENSE) {
            evaluateBudgetAlert(category, Formatters.yearMonthFromTimestamp(timestamp))
        }
        return savedId
    }

    suspend fun deleteTransaction(transactionId: Long) {
        database.withTransaction {
            val existing = transactionDao.getById(transactionId) ?: return@withTransaction
            revertAccountBalance(existing)
            transactionDao.deleteById(transactionId)
        }
    }

    private suspend fun applyAccountBalance(tx: TransactionEntity) {
        val now = System.currentTimeMillis()
        when (tx.type) {
            TransactionType.INCOME.name -> accountDao.adjustBalance(tx.accountId, tx.amount, now)
            TransactionType.EXPENSE.name -> accountDao.adjustBalance(tx.accountId, -tx.amount, now)
            TransactionType.TRANSFER.name -> {
                val target = tx.targetAccountId
                if (target != null && target != tx.accountId) {
                    accountDao.adjustBalance(tx.accountId, -tx.amount, now)
                    accountDao.adjustBalance(target, tx.amount, now)
                }
            }
        }
    }

    private suspend fun revertAccountBalance(tx: TransactionEntity) {
        val now = System.currentTimeMillis()
        when (tx.type) {
            TransactionType.INCOME.name -> accountDao.adjustBalance(tx.accountId, -tx.amount, now)
            TransactionType.EXPENSE.name -> accountDao.adjustBalance(tx.accountId, tx.amount, now)
            TransactionType.TRANSFER.name -> {
                val target = tx.targetAccountId
                if (target != null && target != tx.accountId) {
                    accountDao.adjustBalance(tx.accountId, tx.amount, now)
                    accountDao.adjustBalance(target, -tx.amount, now)
                }
            }
        }
    }

    suspend fun upsertBudget(
        category: TransactionCategory,
        yearMonth: String,
        limitAmount: Long,
        alertThresholdPercent: Int
    ) {
        val existing = budgetDao.getBudget(category.name, yearMonth)
        val entity = BudgetEntity(
            id = existing?.id ?: 0L,
            category = category.name,
            yearMonth = yearMonth,
            limitAmount = limitAmount,
            alertThresholdPercent = alertThresholdPercent.coerceIn(50, 100),
            lastNotifiedLevel = 0
        )
        budgetDao.upsert(entity)
        evaluateBudgetAlert(category, yearMonth)
    }

    suspend fun deleteBudget(budgetId: Long) {
        budgetDao.deleteById(budgetId)
    }

    suspend fun evaluateBudgetAlert(category: TransactionCategory, yearMonth: String) {
        val settings = userPreferences.settingsFlow.first()
        if (!settings.budgetNotificationsEnabled) return

        val budget = budgetDao.getBudget(category.name, yearMonth) ?: return
        if (budget.limitAmount <= 0L) return

        val (startMs, endMs) = Formatters.monthBounds(yearMonth)
        val spent = transactionDao.getCategoryExpenseTotal(category.name, startMs, endMs)
        val percent = ((spent * 100L) / budget.limitAmount).toInt()

        val targetLevel = when {
            spent >= budget.limitAmount -> 2
            percent >= budget.alertThresholdPercent -> 1
            else -> 0
        }

        if (targetLevel > budget.lastNotifiedLevel) {
            notifier.notifyBudgetLimit(
                category = category,
                spentAmount = spent,
                limitAmount = budget.limitAmount,
                percentUsed = percent,
                isExceeded = targetLevel == 2
            )
            budgetDao.updateNotifiedLevel(budget.id, targetLevel)
        } else if (targetLevel < budget.lastNotifiedLevel) {
            budgetDao.updateNotifiedLevel(budget.id, targetLevel)
        }
    }

    suspend fun ingestIncomingNotification(
        packageName: String,
        title: String,
        body: String,
        source: SyncSource = SyncSource.AUTO_NOTIFICATION,
        explicitAccountId: Long? = null
    ): IngestResult {
        val settings = userPreferences.settingsFlow.first()
        if (source == SyncSource.AUTO_NOTIFICATION && !settings.autoSyncMasterEnabled) {
            return IngestResult(false, "Auto-Sync dinonaktifkan.")
        }

        val provider = ProviderCatalog.findByPackage(packageName)
        val explicitAccount = explicitAccountId?.let { accountDao.getById(it) }
        val providerName = explicitAccount?.name ?: provider?.name ?: packageName

        val parsed = NotificationTransactionParser.parse(
            title = title,
            body = body,
            providerName = providerName
        ) ?: run {
            if (source == SyncSource.TEXT_PARSER) {
                syncLogDao.insert(
                    SyncLogEntity(
                        providerName = providerName,
                        packageName = packageName,
                        message = "Teks tidak berisi nominal/kata kunci transaksi yang valid.",
                        status = "SKIPPED"
                    )
                )
            }
            return IngestResult(false, "Tidak ditemukan nominal atau kata kunci transaksi yang valid.")
        }

        if (transactionDao.existsByHash(parsed.rawHash)) {
            syncLogDao.insert(
                SyncLogEntity(
                    providerName = providerName,
                    packageName = packageName,
                    message = "Duplikat dilewati: ${parsed.title}",
                    status = "SKIPPED",
                    amountDetected = parsed.amount
                )
            )
            return IngestResult(false, "Transaksi serupa sudah tercatat sebelumnya.")
        }

        val isPocketTransfer = parsed.type == TransactionType.TRANSFER
        val effectiveProvider = provider
            ?: if (explicitAccount?.providerCode == "JAGO" ||
                (isPocketTransfer && (parsed.rawText.contains("kantong", ignoreCase = true) || parsed.rawText.contains("jago", ignoreCase = true)))
            ) {
                ProviderCatalog.findByCode("JAGO")
            } else {
                null
            }

        val sourceAccount: AccountEntity?
        var destinationAccount: AccountEntity? = null

        if (isPocketTransfer) {
            val providerCode = effectiveProvider?.code ?: explicitAccount?.providerCode ?: "JAGO"
            val providerColor = effectiveProvider?.colorHex ?: explicitAccount?.colorHex ?: 0xFFD97706
            val providerType = effectiveProvider?.type?.name ?: explicitAccount?.type ?: AccountType.BANK.name
            val labelPrefix = if (providerCode == "JAGO") "Jago" else (effectiveProvider?.shortCode ?: "Kantong")

            val allAccounts = accountDao.getAllAccountsOnce()
            val providerAccounts = allAccounts.filter { it.providerCode.equals(providerCode, ignoreCase = true) }

            sourceAccount = matchPocketAccount(parsed.sourcePocket, providerAccounts, allAccounts)
                ?: explicitAccount
                ?: if (parsed.sourcePocket.isNotBlank()) {
                    val createdId = accountDao.insert(
                        AccountEntity(
                            name = "$labelPrefix - ${parsed.sourcePocket}",
                            providerCode = providerCode,
                            type = providerType,
                            balance = 0L,
                            autoSyncEnabled = true,
                            colorHex = providerColor
                        )
                    )
                    accountDao.getById(createdId)
                } else {
                    providerAccounts.firstOrNull() ?: allAccounts.firstOrNull()
                }

            if (sourceAccount != null && parsed.targetPocket.isNotBlank()) {
                val refreshedAll = accountDao.getAllAccountsOnce()
                val refreshedProvider = refreshedAll.filter { it.providerCode.equals(providerCode, ignoreCase = true) }
                destinationAccount = matchPocketAccount(
                    pocketName = parsed.targetPocket,
                    preferred = refreshedProvider.filter { it.id != sourceAccount.id },
                    fallback = refreshedAll.filter { it.id != sourceAccount.id }
                ) ?: run {
                    val createdId = accountDao.insert(
                        AccountEntity(
                            name = "$labelPrefix - ${parsed.targetPocket}",
                            providerCode = providerCode,
                            type = providerType,
                            balance = 0L,
                            autoSyncEnabled = true,
                            colorHex = providerColor
                        )
                    )
                    accountDao.getById(createdId)
                }
            }
        } else {
            sourceAccount = explicitAccount
                ?: provider?.let { accountDao.findAutoSyncAccountByProvider(it.code) }
                ?: if (provider != null) {
                    val createdId = accountDao.insert(
                        AccountEntity(
                            name = provider.name,
                            providerCode = provider.code,
                            type = provider.type.name,
                            balance = 0L,
                            autoSyncEnabled = true,
                            colorHex = provider.colorHex
                        )
                    )
                    accountDao.getById(createdId)
                } else {
                    accountDao.getAllAccountsOnce().firstOrNull()
                }
        }

        if (sourceAccount == null) {
            return IngestResult(false, "Tambahkan minimal satu rekening atau dompet terlebih dahulu.")
        }

        saveTransaction(
            accountId = sourceAccount.id,
            targetAccountId = destinationAccount?.id,
            type = parsed.type,
            category = parsed.category,
            amount = parsed.amount,
            title = parsed.title,
            note = parsed.rawText.take(180),
            merchant = parsed.merchant,
            timestamp = System.currentTimeMillis(),
            source = source,
            rawHash = parsed.rawHash
        )

        val now = System.currentTimeMillis()
        userPreferences.setLastGlobalSyncAt(now)

        val logDetail = if (isPocketTransfer && destinationAccount != null) {
            "${sourceAccount.name} → ${destinationAccount.name} (Transfer Kantong)"
        } else {
            "${parsed.title} (${parsed.category.label})"
        }

        syncLogDao.insert(
            SyncLogEntity(
                providerName = if (isPocketTransfer && effectiveProvider != null) effectiveProvider.name else sourceAccount.name,
                packageName = packageName,
                message = logDetail,
                status = "SUCCESS",
                amountDetected = parsed.amount,
                timestamp = now
            )
        )

        if (source == SyncSource.AUTO_NOTIFICATION && settings.syncNotificationsEnabled) {
            notifier.notifyAutoSyncedTransaction(
                providerName = if (isPocketTransfer && effectiveProvider != null) effectiveProvider.name else sourceAccount.name,
                title = parsed.title,
                amount = parsed.amount,
                type = parsed.type
            )
        }

        val resultMessage = if (isPocketTransfer && destinationAccount != null) {
            "Transfer ${Formatters.formatRupiah(parsed.amount)} dari ${sourceAccount.name} ke ${destinationAccount.name} tercatat."
        } else {
            "Berhasil mencatat ${parsed.title} (${Formatters.formatRupiah(parsed.amount)}) ke ${sourceAccount.name}."
        }

        return IngestResult(
            recorded = true,
            message = resultMessage,
            amount = parsed.amount
        )
    }

    private fun matchPocketAccount(
        pocketName: String,
        preferred: List<AccountEntity>,
        fallback: List<AccountEntity>
    ): AccountEntity? {
        if (pocketName.isBlank()) return null
        val targetNorm = normalizePocketLabel(pocketName)
        if (targetNorm.isEmpty()) return null

        fun findIn(list: List<AccountEntity>): AccountEntity? {
            return list.firstOrNull { acc ->
                val accNorm = normalizePocketLabel(acc.name)
                accNorm == targetNorm || accNorm.endsWith(targetNorm) || accNorm.contains(targetNorm)
            }
        }
        return findIn(preferred) ?: findIn(fallback)
    }

    private fun normalizePocketLabel(value: String): String {
        return value
            .lowercase()
            .replace("kantong", "")
            .replace("pocket", "")
            .replace("bank jago", "")
            .replace("jago", "")
            .replace(Regex("""[^a-z0-9]"""), "")
            .trim()
    }

    suspend fun importCsvMutations(accountId: Long, inputStream: InputStream): CsvImportSummary {
        val parsedRows = CsvMutationHelper.parseCsv(inputStream)
        val account = accountDao.getById(accountId)
        var imported = 0
        var duplicates = 0
        val touchedCategories = mutableSetOf<Pair<TransactionCategory, String>>()

        database.withTransaction {
            for (row in parsedRows) {
                if (transactionDao.existsByHash(row.rawHash)) {
                    duplicates++
                    continue
                }
                val entity = TransactionEntity(
                    accountId = accountId,
                    type = row.type.name,
                    category = row.category.name,
                    amount = row.amount,
                    title = row.title,
                    note = row.note,
                    timestamp = row.timestamp,
                    source = SyncSource.CSV_IMPORT.name,
                    rawHash = row.rawHash
                )
                transactionDao.insert(entity)
                applyAccountBalance(entity)
                imported++
                if (row.type == TransactionType.EXPENSE) {
                    touchedCategories.add(row.category to Formatters.yearMonthFromTimestamp(row.timestamp))
                }
            }
        }

        touchedCategories.forEach { (cat, ym) ->
            evaluateBudgetAlert(cat, ym)
        }

        val now = System.currentTimeMillis()
        if (imported > 0) {
            userPreferences.setLastGlobalSyncAt(now)
        }
        syncLogDao.insert(
            SyncLogEntity(
                providerName = account?.name ?: "Mutasi CSV",
                packageName = "csv.import",
                message = "Impor CSV: $imported tercatat, $duplicates duplikat dilewati.",
                status = if (imported > 0) "SUCCESS" else "SKIPPED",
                timestamp = now
            )
        )

        return CsvImportSummary(importedCount = imported, duplicateCount = duplicates)
    }

    suspend fun markManualSyncChecked(listenerEnabled: Boolean) {
        val now = System.currentTimeMillis()
        userPreferences.setLastGlobalSyncAt(now)
        syncLogDao.insert(
            SyncLogEntity(
                providerName = "KasKu Auto-Sync",
                packageName = "system.check",
                message = if (listenerEnabled) {
                    "Pemeriksaan selesai. Listener notifikasi real-time aktif."
                } else {
                    "Akses notifikasi belum aktif. Aktifkan di Pengaturan Android untuk sinkronisasi otomatis."
                },
                status = if (listenerEnabled) "SUCCESS" else "SKIPPED",
                timestamp = now
            )
        )
    }

    suspend fun clearSyncLogs() {
        syncLogDao.clearAll()
    }

    suspend fun exportCsvString(): String {
        val accounts = accountDao.getAllAccountsOnce().associateBy { it.id }
        val transactions = transactionDao.observeAllTransactions().first()
        return CsvMutationHelper.exportToCsv(transactions, accounts)
    }

    suspend fun setHideBalance(hide: Boolean) = userPreferences.setHideBalance(hide)
    suspend fun setAutoSyncMasterEnabled(enabled: Boolean) = userPreferences.setAutoSyncMasterEnabled(enabled)
    suspend fun setBudgetNotificationsEnabled(enabled: Boolean) = userPreferences.setBudgetNotificationsEnabled(enabled)
    suspend fun setSyncNotificationsEnabled(enabled: Boolean) = userPreferences.setSyncNotificationsEnabled(enabled)
}
