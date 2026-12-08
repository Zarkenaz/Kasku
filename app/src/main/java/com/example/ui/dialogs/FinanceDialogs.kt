package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.ProviderCatalog
import com.example.data.model.TransactionCategory
import com.example.data.model.TransactionType
import com.example.ui.BudgetProgressItem
import com.example.ui.theme.SpaceGrotesk
import com.example.util.Formatters
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormSheet(
    accounts: List<AccountEntity>,
    existing: TransactionEntity?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        accountId: Long,
        targetAccountId: Long?,
        type: TransactionType,
        category: TransactionCategory,
        amount: Long,
        title: String,
        note: String,
        timestamp: Long
    ) -> Unit,
    onDelete: ((TransactionEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var txType by remember {
        mutableStateOf(
            existing?.let { runCatching { TransactionType.valueOf(it.type) }.getOrNull() }
                ?: TransactionType.EXPENSE
        )
    }
    var amountText by remember { mutableStateOf(existing?.amount?.toString().orEmpty()) }
    var titleText by remember { mutableStateOf(existing?.title.orEmpty()) }
    var noteText by remember { mutableStateOf(existing?.note.orEmpty()) }
    var selectedAccountId by remember {
        mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id ?: 0L)
    }
    var targetAccountId by remember {
        mutableStateOf(
            existing?.targetAccountId
                ?: accounts.firstOrNull { it.id != selectedAccountId }?.id
        )
    }
    var selectedCategory by remember {
        mutableStateOf(
            existing?.let { TransactionCategory.fromNameOrDefault(it.category) }
                ?: TransactionCategory.MAKANAN
        )
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val availableCategories = when (txType) {
        TransactionType.INCOME -> TransactionCategory.incomeCategories
        TransactionType.EXPENSE -> TransactionCategory.expenseCategories
        TransactionType.TRANSFER -> listOf(TransactionCategory.TRANSFER)
    }
    if (selectedCategory !in availableCategories) {
        selectedCategory = availableCategories.first()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "Catat Transaksi" else "Ubah Transaksi",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Type segmented control
            val types = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                types.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = txType == type,
                        onClick = {
                            txType = type
                            errorText = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size),
                        enabled = type != TransactionType.TRANSFER || accounts.size >= 2
                    ) {
                        Text(
                            text = when (type) {
                                TransactionType.EXPENSE -> "Keluar"
                                TransactionType.INCOME -> "Masuk"
                                TransactionType.TRANSFER -> "Transfer"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Amount input
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    amountText = input.filter { it.isDigit() }.take(13)
                    errorText = null
                },
                label = { Text("Nominal (Rp)") },
                prefix = { Text("Rp ") },
                supportingText = {
                    val parsed = Formatters.parseNumericRupiah(amountText)
                    if (parsed != null && parsed > 0L) {
                        Text(Formatters.formatRupiah(parsed))
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input")
            )

            // Quick nominal chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(15_000L, 25_000L, 50_000L, 100_000L, 250_000L, 500_000L).forEach { preset ->
                    SuggestionChip(
                        onClick = {
                            amountText = preset.toString()
                            errorText = null
                        },
                        label = { Text(Formatters.formatRupiahCompact(preset)) }
                    )
                }
            }

            // Title input
            OutlinedTextField(
                value = titleText,
                onValueChange = {
                    titleText = it
                    errorText = null
                },
                label = { Text("Deskripsi / Merchant") },
                placeholder = { Text("Mis. Makan siang, QRIS Kopi, Gaji") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_title_input")
            )

            // Source Account picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (txType == TransactionType.TRANSFER) "Dari Rekening / Dompet" else "Rekening / Dompet",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = {
                                selectedAccountId = acc.id
                                if (targetAccountId == acc.id) {
                                    targetAccountId = accounts.firstOrNull { it.id != acc.id }?.id
                                }
                            },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }

            // Target account picker for transfers
            if (txType == TransactionType.TRANSFER && accounts.size >= 2) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ke Rekening / Dompet",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        accounts.filter { it.id != selectedAccountId }.forEach { acc ->
                            FilterChip(
                                selected = targetAccountId == acc.id,
                                onClick = { targetAccountId = acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                }
            }

            // Category picker
            if (txType != TransactionType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Kategori",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                leadingIcon = {
                                    Icon(
                                        imageVector = cat.icon,
                                        contentDescription = null,
                                        tint = cat.color,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(cat.label.substringBefore(" &")) }
                            )
                        }
                    }
                }
            }

            // Note input
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Catatan (opsional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            errorText?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(existing) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_delete))
                    }
                }
                Button(
                    onClick = {
                        val amount = Formatters.parseNumericRupiah(amountText)
                        when {
                            amount == null || amount <= 0L -> errorText = "Masukkan nominal lebih dari Rp 0."
                            selectedAccountId == 0L -> errorText = "Pilih rekening atau dompet."
                            txType == TransactionType.TRANSFER && (targetAccountId == null || targetAccountId == selectedAccountId) ->
                                errorText = "Pilih rekening tujuan yang berbeda."
                            else -> {
                                val finalTitle = titleText.trim().ifEmpty {
                                    if (txType == TransactionType.TRANSFER) "Transfer Saldo" else selectedCategory.label
                                }
                                onSave(
                                    existing?.id ?: 0L,
                                    selectedAccountId,
                                    targetAccountId,
                                    txType,
                                    selectedCategory,
                                    amount,
                                    finalTitle,
                                    noteText,
                                    existing?.timestamp ?: System.currentTimeMillis()
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_save_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountFormSheet(
    existing: AccountEntity?,
    onDismiss: () -> Unit,
    onSave: (AccountEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedType by remember {
        mutableStateOf(
            existing?.let { runCatching { AccountType.valueOf(it.type) }.getOrNull() }
                ?: AccountType.EWALLET
        )
    }
    var selectedProvider by remember {
        mutableStateOf(
            existing?.let { ProviderCatalog.findByCode(it.providerCode) }
                ?: ProviderCatalog.all.first { it.type == selectedType }
        )
    }
    var customName by remember { mutableStateOf(existing?.name ?: selectedProvider.name) }
    var lastDigits by remember { mutableStateOf(existing?.accountNumberMasked.orEmpty()) }
    var balanceText by remember { mutableStateOf(existing?.balance?.toString() ?: "0") }
    var autoSyncEnabled by remember { mutableStateOf(existing?.autoSyncEnabled ?: true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "Hubungkan Akun Baru" else "Ubah Akun",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Account type selector
            val types = listOf(AccountType.EWALLET, AccountType.BANK, AccountType.CASH)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                types.forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            val firstMatch = ProviderCatalog.all.first { it.type == type }
                            selectedProvider = firstMatch
                            if (existing == null) customName = firstMatch.name
                        },
                        shape = SegmentedButtonDefaults.itemShape(idx, types.size)
                    ) {
                        Text(
                            text = when (type) {
                                AccountType.EWALLET -> "E-Wallet"
                                AccountType.BANK -> "Bank"
                                AccountType.CASH -> "Tunai"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Provider picker
            val providersForType = ProviderCatalog.all.filter { it.type == selectedType }
            if (providersForType.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pilih Penyedia", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        providersForType.forEach { provider ->
                            val isSelected = selectedProvider.code == provider.code
                            val brandColor = Color(provider.colorHex)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedProvider = provider
                                    if (existing == null) customName = provider.name
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(brandColor)
                                    )
                                },
                                label = { Text(provider.name) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = customName,
                onValueChange = {
                    customName = it
                    errorText = null
                },
                label = { Text("Nama Akun") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_name_input")
            )

            if (selectedType != AccountType.CASH) {
                OutlinedTextField(
                    value = lastDigits,
                    onValueChange = { lastDigits = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("4 Digit Terakhir Rekening / HP (opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = balanceText,
                onValueChange = { balanceText = it.filter { ch -> ch.isDigit() }.take(14) },
                label = { Text(if (existing == null) "Saldo Awal (Rp)" else "Saldo Saat Ini (Rp)") },
                prefix = { Text("Rp ") },
                supportingText = {
                    val parsed = Formatters.parseNumericRupiah(balanceText) ?: 0L
                    Text(Formatters.formatRupiah(parsed))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_balance_input")
            )

            if (selectedProvider.packageNames.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Sync Notifikasi",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Otomatis mencatat transaksi dari aplikasi ${selectedProvider.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoSyncEnabled,
                        onCheckedChange = { autoSyncEnabled = it }
                    )
                }
            }

            errorText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val name = customName.trim()
                    if (name.isEmpty()) {
                        errorText = "Nama akun wajib diisi."
                        return@Button
                    }
                    val balance = Formatters.parseNumericRupiah(balanceText) ?: 0L
                    onSave(
                        AccountEntity(
                            id = existing?.id ?: 0L,
                            name = name,
                            providerCode = selectedProvider.code,
                            type = selectedType.name,
                            accountNumberMasked = lastDigits,
                            balance = balance,
                            autoSyncEnabled = autoSyncEnabled && selectedProvider.packageNames.isNotEmpty(),
                            colorHex = selectedProvider.colorHex,
                            lastSyncedAt = System.currentTimeMillis(),
                            createdAt = existing?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_save_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.action_save))
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetFormSheet(
    existing: BudgetProgressItem?,
    usedCategories: Set<TransactionCategory>,
    onDismiss: () -> Unit,
    onSave: (TransactionCategory, Long, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val choices = TransactionCategory.expenseCategories
    var selectedCategory by remember {
        mutableStateOf(
            existing?.category
                ?: choices.firstOrNull { it !in usedCategories }
                ?: choices.first()
        )
    }
    var limitText by remember { mutableStateOf(existing?.budget?.limitAmount?.toString().orEmpty()) }
    var threshold by remember {
        mutableFloatStateOf((existing?.budget?.alertThresholdPercent ?: 80).toFloat())
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "Atur Batas Anggaran" else "Ubah Batas Anggaran",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Kategori Pengeluaran", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    choices.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { if (existing == null) selectedCategory = cat },
                            enabled = existing == null || existing.category == cat,
                            leadingIcon = {
                                Icon(cat.icon, null, tint = cat.color, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(cat.label.substringBefore(" &")) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = limitText,
                onValueChange = {
                    limitText = it.filter { ch -> ch.isDigit() }.take(13)
                    errorText = null
                },
                label = { Text("Batas Bulanan (Rp)") },
                prefix = { Text("Rp ") },
                supportingText = {
                    val parsed = Formatters.parseNumericRupiah(limitText)
                    if (parsed != null && parsed > 0L) {
                        Text(Formatters.formatRupiah(parsed))
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_limit_input")
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(500_000L, 1_000_000L, 1_500_000L, 2_000_000L, 3_000_000L).forEach { preset ->
                    SuggestionChip(
                        onClick = {
                            limitText = preset.toString()
                            errorText = null
                        },
                        label = { Text(Formatters.formatRupiahCompact(preset)) }
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Kirim notifikasi peringatan di", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "${threshold.roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = threshold,
                    onValueChange = { threshold = it },
                    valueRange = 50f..95f,
                    steps = 8
                )
            }

            errorText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val limit = Formatters.parseNumericRupiah(limitText)
                    if (limit == null || limit <= 0L) {
                        errorText = "Masukkan batas anggaran lebih dari Rp 0."
                        return@Button
                    }
                    onSave(selectedCategory, limit, threshold.roundToInt())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_save_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.action_save))
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TextParserSheet(
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onParseAndSave: (title: String, body: String, accountId: Long?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var rawText by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Parser Teks Notifikasi",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tempel teks notifikasi/SMS dari bank atau e-wallet Anda (mis. \"Pembayaran QRIS di Kopi Kenangan Rp38.000 berhasil\" atau pindah Kantong Jago: \"Berhasil memindahkan Rp250.000 dari Kantong Utama ke Kantong Tabungan\"). Nominal, tipe, kantong/merchant, dan kategori akan diekstrak otomatis.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (accounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Catat ke Akun", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        accounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                label = { Text("Teks notifikasi / SMS transaksi") },
                placeholder = { Text("Tempel teks transaksi di sini...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("parser_text_input")
            )

            Button(
                onClick = {
                    if (rawText.isNotBlank()) {
                        onParseAndSave("", rawText, selectedAccountId)
                    }
                },
                enabled = rawText.isNotBlank() && accounts.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("parser_submit_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Ekstrak & Simpan Transaksi")
            }
            if (accounts.isEmpty()) {
                Text(
                    text = "Tambahkan minimal satu rekening atau dompet terlebih dahulu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun CsvAccountPickerDialog(
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onSelect: (AccountEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Akun Tujuan CSV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Format CSV yang didukung: tanggal,deskripsi,jumlah[,tipe,kategori,catatan]. Duplikat dilewati otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                accounts.forEach { acc ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(acc) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(acc.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = Formatters.formatRupiahCompact(acc.balance),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
