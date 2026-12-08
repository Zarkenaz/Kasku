package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TransactionEntity
import com.example.ui.KasKuUiState
import com.example.ui.TransactionFilter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.SpaceGrotesk
import com.example.util.Formatters

@Composable
fun TransactionsScreen(
    state: KasKuUiState,
    onShiftMonth: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (TransactionFilter) -> Unit,
    onAccountFilterToggle: (Long) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onAddTransaction: () -> Unit,
    onImportCsv: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Transaksi",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            MonthSelectorBar(
                yearMonth = state.selectedMonth,
                onPrevious = { onShiftMonth(-1) },
                onNext = { onShiftMonth(1) }
            )
        }

        // Search input
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transaction_search_input"),
                placeholder = { Text("Cari merchant, kategori, catatan...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search)
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
        }

        // Type filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf(
                    TransactionFilter.ALL to "Semua",
                    TransactionFilter.EXPENSE to "Keluar",
                    TransactionFilter.INCOME to "Masuk",
                    TransactionFilter.TRANSFER to "Transfer",
                    TransactionFilter.AUTO_SYNC to "Auto-Sync"
                )
                items(filters) { (filter, label) ->
                    FilterChip(
                        selected = state.activeFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // Account filter chips
        if (state.accounts.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.accounts, key = { it.id }) { acc ->
                        FilterChip(
                            selected = state.filterAccountId == acc.id,
                            onClick = { onAccountFilterToggle(acc.id) },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }
        }

        // CSV Import / Export bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onImportCsv,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_import_csv_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_import_csv))
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    enabled = state.allTransactions.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_export_csv_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_export_csv))
                }
            }
        }

        if (state.filteredGroups.isEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = if (state.searchQuery.isNotBlank() || state.activeFilter != TransactionFilter.ALL || state.filterAccountId != null) {
                        "Tidak ada transaksi cocok"
                    } else {
                        "Belum ada transaksi bulan ini"
                    },
                    subtitle = "Coba ubah filter pencarian, pilih bulan lain, atau catat transaksi baru.",
                    actionLabel = "Catat Transaksi",
                    onAction = onAddTransaction
                )
            }
        } else {
            state.filteredGroups.forEach { group ->
                item(key = "header_${group.dayKey}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (group.dailyNet != 0L) {
                            Text(
                                text = if (state.settings.hideBalance) "Rp •••••" else Formatters.formatRupiah(group.dailyNet, showSign = true),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = SpaceGrotesk,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (group.dailyNet > 0L) financeColors.income else financeColors.expense
                            )
                        }
                    }
                }
                items(group.items, key = { it.id }) { tx ->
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
}
