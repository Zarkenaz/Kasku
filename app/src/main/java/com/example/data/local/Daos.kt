package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY createdAt ASC")
    fun observeAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY createdAt ASC")
    suspend fun getAllAccountsOnce(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE providerCode = :providerCode AND autoSyncEnabled = 1 LIMIT 1")
    suspend fun findAutoSyncAccountByProvider(providerCode: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE providerCode = :providerCode AND autoSyncEnabled = 1 ORDER BY createdAt ASC")
    suspend fun findAutoSyncAccountsByProvider(providerCode: String): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET balance = balance + :delta, lastSyncedAt = :updatedAt WHERE id = :accountId")
    suspend fun adjustBalance(accountId: Long, delta: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE accounts SET autoSyncEnabled = :enabled WHERE id = :accountId")
    suspend fun setAutoSyncEnabled(accountId: Long, enabled: Boolean)

    @Query("DELETE FROM accounts WHERE id = :accountId")
    suspend fun deleteById(accountId: Long)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startMs AND timestamp < :endMs ORDER BY timestamp DESC, id DESC")
    fun observeTransactionsBetween(startMs: Long, endMs: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startMs AND timestamp < :endMs ORDER BY timestamp DESC, id DESC")
    suspend fun getTransactionsBetweenOnce(startMs: Long, endMs: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE rawHash = :hash)")
    suspend fun existsByHash(hash: String): Boolean

    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
            "WHERE type = 'EXPENSE' AND category = :category AND timestamp >= :startMs AND timestamp < :endMs"
    )
    suspend fun getCategoryExpenseTotal(category: String, startMs: Long, endMs: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth ORDER BY category ASC")
    fun observeBudgetsForMonth(yearMonth: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets ORDER BY yearMonth DESC, category ASC")
    fun observeAllBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE category = :category AND yearMonth = :yearMonth LIMIT 1")
    suspend fun getBudget(category: String, yearMonth: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity): Long

    @Query("UPDATE budgets SET lastNotifiedLevel = :level WHERE id = :budgetId")
    suspend fun updateNotifiedLevel(budgetId: Long, level: Int)

    @Query("DELETE FROM budgets WHERE id = :budgetId")
    suspend fun deleteById(budgetId: Long)
}

@Dao
interface SyncLogDao {
    @Query("SELECT * FROM sync_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentLogs(): Flow<List<SyncLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: SyncLogEntity): Long

    @Query("DELETE FROM sync_logs")
    suspend fun clearAll()
}
