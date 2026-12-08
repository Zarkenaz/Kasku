package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val providerCode: String,
    val type: String, // AccountType.name
    val accountNumberMasked: String = "",
    val balance: Long = 0L,
    val autoSyncEnabled: Boolean = true,
    val colorHex: Long = 0xFF064E3B,
    val lastSyncedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["timestamp"]),
        Index(value = ["rawHash"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val accountId: Long,
    val targetAccountId: Long? = null,
    val type: String, // TransactionType.name
    val category: String, // TransactionCategory.name
    val amount: Long,
    val title: String,
    val note: String = "",
    val merchant: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val source: String = "MANUAL", // SyncSource.name
    val rawHash: String? = null
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["category", "yearMonth"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String, // TransactionCategory.name
    val yearMonth: String, // e.g. "2026-12"
    val limitAmount: Long,
    val alertThresholdPercent: Int = 80,
    val lastNotifiedLevel: Int = 0 // 0 = none, 1 = warning threshold, 2 = exceeded 100%
)

@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val providerName: String,
    val packageName: String,
    val message: String,
    val status: String, // "SUCCESS", "SKIPPED", "ERROR"
    val amountDetected: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)
