package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.ui.KasKuUiState
import com.example.ui.components.AccountMiniCard
import com.example.ui.components.BudgetAlertBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.SpaceGrotesk
import com.example.util.Formatters

@Composable
fun HomeScreen(
    state: KasKuUiState,
    onToggleHideBalance: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onAddAccount: () -> Unit,
    onAccountClick: (AccountEntity) -> Unit,
    onOpenSyncSettings: () -> Unit,
    onOpenTextParser: () -> Unit,
    onImportCsv: () -> Unit,
    onSeeAllTransactions: () -> Unit,
    onSeeAllWallets: () -> Unit,
    onOpenBudgets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLiveSync = state.isListenerEnabled && state.settings.autoSyncMasterEnabled

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "KasKu",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Tersimpan lokal • Tanpa login",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SyncStatusChip(
                    isLive = isLiveSync,
                    onClick = onOpenSyncSettings
                )
            }
        }

        // Hero Total Balance Card
        item {
            HeroBalanceCard(
                totalBalance = state.totalBalance,
                monthlyIncome = state.monthlyIncome,
                monthlyExpense = state.monthlyExpense,
                selectedMonth = state.selectedMonth,
                hideBalance = state.settings.hideBalance,
                lastSyncAt = state.settings.lastGlobalSyncAt,
                accountCount = state.accounts.size,
                onToggleHideBalance = onToggleHideBalance
            )
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.Add,
                    label = "Catat",
                    onClick = onAddTransaction,
                    tag = "quick_add_tx",
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.Sync,
                    label = "Auto-Sync",
                    onClick = onOpenSyncSettings,
                    tag = "quick_auto_sync",
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "Parser Teks",
                    onClick = onOpenTextParser,
                    tag = "quick_text_parser",
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.UploadFile,
                    label = "Impor CSV",
                    onClick = onImportCsv,
                    tag = "quick_import_csv",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Active Budget Warning Banner (if any)
        if (state.activeBudgetAlerts.isNotEmpty()) {
            item {
                BudgetAlertBanner(
                    alerts = state.activeBudgetAlerts,
                    onClick = onOpenBudgets
                )
            }
        }

        // Connected Wallets & Banks Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Dompet & Rekening",
                    actionLabel = if (state.accounts.isNotEmpty()) "Kelola" else "Tambah",
                    onActionClick = if (state.accounts.isNotEmpty()) onSeeAllWallets else onAddAccount
                )
                if (state.accounts.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "Belum ada rekening terhubung",
                        subtitle = "Tambahkan rekening bank (BCA, Mandiri, BRI, Jago) atau dompet digital (GoPay, OVO, DANA, ShopeePay) untuk mulai melacak saldo.",
                        actionLabel = "Tambah Akun Pertama",
                        onAction = onAddAccount
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(state.accounts, key = { it.id }) { account ->
                            AccountMiniCard(
                                account = account,
                                hideBalance = state.settings.hideBalance,
                                isAutoSyncLive = isLiveSync,
                                onClick = { onAccountClick(account) }
                            )
                        }
                        item {
                            AddAccountMiniCard(onClick = onAddAccount)
                        }
                    }
                }
            }
        }

        // Recent Transactions Section
        item {
            SectionHeader(
                title = "Transaksi Terbaru",
                actionLabel = if (state.recentTransactions.isNotEmpty()) stringResource(R.string.action_see_all) else null,
                onActionClick = if (state.recentTransactions.isNotEmpty()) onSeeAllTransactions else null
            )
        }

        if (state.recentTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "Belum ada transaksi tercatat",
                    subtitle = "Catat transaksi manual, impor file mutasi CSV, atau aktifkan Auto-Sync notifikasi untuk pelacakan real-time.",
                    actionLabel = if (state.accounts.isEmpty()) "Hubungkan Dompet" else "Catat Transaksi",
                    onAction = if (state.accounts.isEmpty()) onAddAccount else onAddTransaction
                )
            }
        } else {
            items(state.recentTransactions, key = { it.id }) { tx ->
                val accName = state.accountsById[tx.accountId]?.name ?: "Akun"
                val targetName = tx.targetAccountId?.let { state.accountsById[it]?.name }
                TransactionRowCard(
                    transaction = tx,
                    accountName = accName,
                    targetAccountName = targetName,
                    hideBalance = state.settings.hideBalance,
                    onClick = { onEditTransaction(tx) }
                )
            }
        }
    }
}

@Composable
private fun HeroBalanceCard(
    totalBalance: Long,
    monthlyIncome: Long,
    monthlyExpense: Long,
    selectedMonth: String,
    hideBalance: Boolean,
    lastSyncAt: Long,
    accountCount: Int,
    onToggleHideBalance: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(financeColors.heroStart, financeColors.heroEnd)
                )
            )
    ) {
        // Subtle geometric accent rings on Canvas
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.92f, size.height * 0.12f)
            )
            drawCircle(
                color = financeColors.heroAccent.copy(alpha = 0.10f),
                radius = size.width * 0.28f,
                center = Offset(size.width * 0.08f, size.height * 0.95f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Total Saldo ($accountCount akun)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Text(
                        text = if (hideBalance) "Rp •••••••••" else Formatters.formatRupiah(totalBalance),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleHideBalance,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .testTag("toggle_balance_visibility")
                ) {
                    Icon(
                        imageVector = if (hideBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(R.string.cd_toggle_balance),
                        tint = Color.White
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroFlowPill(
                    icon = Icons.Rounded.ArrowDownward,
                    label = "Masuk • ${Formatters.formatMonthShort(selectedMonth)}",
                    amount = if (hideBalance) "Rp ••••••" else Formatters.formatRupiahCompact(monthlyIncome),
                    tint = Color(0xFF6EE7B7),
                    modifier = Modifier.weight(1f)
                )
                HeroFlowPill(
                    icon = Icons.Rounded.ArrowUpward,
                    label = "Keluar • ${Formatters.formatMonthShort(selectedMonth)}",
                    amount = if (hideBalance) "Rp ••••••" else Formatters.formatRupiahCompact(monthlyExpense),
                    tint = Color(0xFFFDA4AF),
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Sinkronisasi terakhir: ${Formatters.formatDateTimeShort(lastSyncAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f)
            )
        }
    }
}

@Composable
private fun HeroFlowPill(
    icon: ImageVector,
    label: String,
    amount: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.10f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SyncStatusChip(
    isLive: Boolean,
    onClick: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val bg = if (isLive) financeColors.incomeContainer else financeColors.warningContainer
    val dot = if (isLive) financeColors.income else financeColors.warning
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("home_sync_status_chip"),
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Text(
                text = if (isLive) "Sync Aktif" else "Atur Sync",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, financeColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AddAccountMiniCard(onClick: () -> Unit) {
    val financeColors = LocalFinanceColors.current
    Card(
        modifier = Modifier
            .width(124.dp)
            .height(132.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("add_account_mini_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, financeColors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Tambah akun",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tambah Akun",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
