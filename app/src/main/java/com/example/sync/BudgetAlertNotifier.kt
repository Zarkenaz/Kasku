package com.example.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.TransactionCategory
import com.example.data.model.TransactionType
import com.example.util.Formatters

class BudgetAlertNotifier(private val context: Context) {

    companion object {
        const val CHANNEL_BUDGET = "kasku_budget_alerts"
        const val CHANNEL_SYNC = "kasku_auto_sync"

        fun isNotificationPermissionGranted(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun isNotificationListenerEnabled(context: Context): Boolean {
            val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
            return enabledPackages.contains(context.packageName)
        }
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val budgetChannel = NotificationChannel(
                CHANNEL_BUDGET,
                context.getString(R.string.notif_channel_budget_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_budget_desc)
                enableVibration(true)
            }

            val syncChannel = NotificationChannel(
                CHANNEL_SYNC,
                context.getString(R.string.notif_channel_sync_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_sync_desc)
            }

            manager.createNotificationChannel(budgetChannel)
            manager.createNotificationChannel(syncChannel)
        }
    }

    fun notifyBudgetLimit(
        category: TransactionCategory,
        spentAmount: Long,
        limitAmount: Long,
        percentUsed: Int,
        isExceeded: Boolean
    ) {
        if (!isNotificationPermissionGranted(context)) return
        ensureChannels()

        val title = if (isExceeded) {
            "Anggaran ${category.label} Terlampaui!"
        } else {
            "Peringatan Anggaran ${category.label}"
        }

        val body = if (isExceeded) {
            val over = spentAmount - limitAmount
            "Pengeluaran ${Formatters.formatRupiah(spentAmount)} ($percentUsed%) melewati batas ${Formatters.formatRupiah(limitAmount)} sebesar ${Formatters.formatRupiah(over)}."
        } else {
            val remaining = (limitAmount - spentAmount).coerceAtLeast(0L)
            "Terpakai $percentUsed% (${Formatters.formatRupiah(spentAmount)} dari ${Formatters.formatRupiah(limitAmount)}). Sisa ${Formatters.formatRupiah(remaining)}."
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            category.ordinal + 100,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_BUDGET)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(1000 + category.ordinal, notification)
        }
    }

    fun notifyAutoSyncedTransaction(
        providerName: String,
        title: String,
        amount: Long,
        type: TransactionType
    ) {
        if (!isNotificationPermissionGranted(context)) return
        ensureChannels()

        val sign = when (type) {
            TransactionType.INCOME -> "+"
            TransactionType.EXPENSE -> "-"
            TransactionType.TRANSFER -> "⇄ "
        }
        val notifTitle = if (type == TransactionType.TRANSFER) {
            "Pindah Kantong $providerName Tercatat"
        } else {
            "Transaksi $providerName Tercatat"
        }
        val notifBody = "$title • $sign${Formatters.formatRupiah(amount)}"

        val contentIntent = PendingIntent.getActivity(
            context,
            200,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_SYNC)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(notifTitle)
            .setContentText(notifBody)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify((System.currentTimeMillis() % 100_000).toInt() + 2000, notification)
        }
    }
}
