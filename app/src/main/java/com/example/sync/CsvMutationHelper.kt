package com.example.sync

import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.TransactionCategory
import com.example.data.model.TransactionType
import com.example.util.Formatters
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Locale

data class CsvParsedRow(
    val timestamp: Long,
    val title: String,
    val amount: Long,
    val type: TransactionType,
    val category: TransactionCategory,
    val note: String,
    val rawHash: String
)

object CsvMutationHelper {

    private val dateFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US),
        SimpleDateFormat("yyyy-MM-dd", Locale.US),
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US),
        SimpleDateFormat("dd/MM/yyyy", Locale.US),
        SimpleDateFormat("dd-MM-yyyy", Locale.US),
        SimpleDateFormat("MM/dd/yyyy", Locale.US)
    )

    fun parseCsv(inputStream: InputStream): List<CsvParsedRow> {
        val rows = mutableListOf<CsvParsedRow>()
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            var lineNumber = 0
            while (true) {
                val rawLine = reader.readLine() ?: break
                val line = rawLine.trim().removePrefix("\uFEFF")
                if (line.isEmpty()) continue
                lineNumber++

                val columns = splitCsvLine(line)
                if (columns.size < 3) continue

                // Skip header row
                val firstLower = columns[0].lowercase(Locale.ROOT)
                if (lineNumber == 1 && (firstLower.contains("tanggal") || firstLower.contains("date") || firstLower.contains("waktu"))) {
                    continue
                }

                val timestamp = parseDate(columns[0]) ?: System.currentTimeMillis()
                val title = columns[1].trim().ifEmpty { "Mutasi CSV" }
                val rawAmountStr = columns[2].trim()
                val isNegative = rawAmountStr.startsWith("-") || rawAmountStr.contains("(")
                val cleanAmount = parseAmount(rawAmountStr) ?: continue
                if (cleanAmount <= 0L) continue

                val typeCol = columns.getOrNull(3)?.trim()?.lowercase(Locale.ROOT).orEmpty()
                val type = when {
                    typeCol.contains("masuk") || typeCol.contains("income") || typeCol == "cr" || typeCol == "kredit" -> TransactionType.INCOME
                    typeCol.contains("keluar") || typeCol.contains("expense") || typeCol == "db" || typeCol == "debit" -> TransactionType.EXPENSE
                    isNegative -> TransactionType.EXPENSE
                    else -> {
                        val lowerTitle = title.lowercase(Locale.ROOT)
                        if (lowerTitle.contains("gaji") || lowerTitle.contains("transfer masuk") || lowerTitle.contains("cr ")) {
                            TransactionType.INCOME
                        } else {
                            TransactionType.EXPENSE
                        }
                    }
                }

                val categoryCol = columns.getOrNull(4)?.trim().orEmpty()
                val category = if (categoryCol.isNotEmpty()) {
                    TransactionCategory.fromNameOrDefault(categoryCol)
                } else {
                    NotificationTransactionParser.inferCategory(title.lowercase(Locale.ROOT), "", type)
                }

                val note = columns.getOrNull(5)?.trim().orEmpty()
                val hash = NotificationTransactionParser.sha256(
                    "CSV|$timestamp|${title.lowercase(Locale.ROOT)}|$cleanAmount|$type"
                )

                rows.add(
                    CsvParsedRow(
                        timestamp = timestamp,
                        title = title.take(60),
                        amount = cleanAmount,
                        type = type,
                        category = category,
                        note = note,
                        rawHash = hash
                    )
                )
            }
        }
        return rows
    }

    fun exportToCsv(
        transactions: List<TransactionEntity>,
        accountsById: Map<Long, AccountEntity>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Tanggal,Deskripsi,Jumlah,Tipe,Kategori,Catatan,Akun,Sumber")
        transactions.forEach { tx ->
            val date = Formatters.formatCsvDate(tx.timestamp)
            val accountName = accountsById[tx.accountId]?.name ?: "-"
            val categoryLabel = TransactionCategory.fromNameOrDefault(tx.category).label
            sb.appendLine(
                listOf(
                    escapeCsv(date),
                    escapeCsv(tx.title),
                    tx.amount.toString(),
                    tx.type,
                    escapeCsv(categoryLabel),
                    escapeCsv(tx.note),
                    escapeCsv(accountName),
                    tx.source
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun parseDate(text: String): Long? {
        val trimmed = text.trim()
        for (format in dateFormats) {
            val parsed = runCatching {
                format.isLenient = false
                format.parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun parseAmount(raw: String): Long? {
        val cleaned = raw
            .replace("Rp", "", ignoreCase = true)
            .replace("IDR", "", ignoreCase = true)
            .replace("(", "")
            .replace(")", "")
            .replace("+", "")
            .replace("-", "")
            .trim()
        if (cleaned.isEmpty()) return null
        // Drop trailing decimal cents (,00 or .00)
        val withoutCents = cleaned.replace(Regex("""[.,][0-9]{2}$"""), "")
        val digits = withoutCents.filter { it.isDigit() }
        return digits.toLongOrNull()
    }

    private fun splitCsvLine(line: String): List<String> {
        val delimiter = if (line.count { it == ';' } > line.count { it == ',' }) ';' else ','
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString().trim())
        return result
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }
}
