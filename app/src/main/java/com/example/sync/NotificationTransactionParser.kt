package com.example.sync

import com.example.data.model.TransactionCategory
import com.example.data.model.TransactionType
import java.security.MessageDigest
import java.util.Locale

data class ParsedNotificationTransaction(
    val amount: Long,
    val type: TransactionType,
    val category: TransactionCategory,
    val title: String,
    val merchant: String,
    val rawText: String,
    val rawHash: String,
    val sourcePocket: String = "",
    val targetPocket: String = ""
)

object NotificationTransactionParser {

    private val promoOrOtpKeywords = listOf(
        "otp", "kode verifikasi", "jangan bagikan", "rahasia", "pin anda",
        "promo", "diskon hingga", "cashback hingga", "kupon", "voucher gratis",
        "menangkan", "undian", "cicilan 0%", "ajukan sekarang", "flash sale"
    )

    private val pocketTransferKeywords = listOf(
        "memindahkan", "dipindahkan", "pindahkan", "pindah uang", "pindah dana",
        "pindah saldo", "antar kantong", "ke kantong", "auto-budgeting",
        "auto budgeting", "moved", "to pocket", "between pockets", "kantong lainnya"
    )

    private val incomeKeywords = listOf(
        "transfer masuk", "dana masuk", "uang masuk", "saldo masuk",
        "berhasil diterima", "kamu menerima", "anda menerima", "menerima transfer",
        "menerima dana", "kredit sebesar", "credit", "cr ", "top up berhasil",
        "top-up berhasil", "isi saldo berhasil", "cashback diterima", "refund",
        "pengembalian dana", "gaji", "bunga rekening", "dividen"
    )

    private val expenseKeywords = listOf(
        "pembayaran berhasil", "berhasil bayar", "kamu membayar", "anda membayar",
        "bayar", "qris", "transfer keluar", "berhasil transfer", "transfer berhasil",
        "berhasil kirim", "kirim uang", "debit", "db ", "penarikan", "tarik tunai",
        "pembelian", "transaksi berhasil", "terpotong", "tagihan", "autodebet",
        "biaya admin", "spent", "paid", "payment"
    )

    // Matches Rp50.000, Rp 1.250.000,00, IDR 75,000.00, Rp125000
    private val currencyRegex = Regex(
        pattern = """(?i)(?:rp\.?|idr)\s*([0-9]{1,3}(?:[.,][0-9]{3})+|[0-9]+)(?:[.,]([0-9]{2}))?"""
    )

    private val merchantRegex = Regex(
        pattern = """(?i)\b(?:di|ke|dari|at|to|from|merchant|penerima)\s+([A-Za-z0-9][A-Za-z0-9 &._/'-]{1,36}?)(?:\s+(?:sebesar|senilai|rp|idr|berhasil|pada|via|dengan|ref|no|tanggal|tgl)|[.,!?\n]|$)"""
    )

    private val pocketFromToRegex = Regex(
        pattern = """(?i)\b(?:dari|from)\s+(?:kantong\s+)?([A-Za-z0-9][A-Za-z0-9 &._'-]{1,32}?)\s+(?:ke|to)\s+(?:kantong\s+)?([A-Za-z0-9][A-Za-z0-9 &._'-]{1,32}?)(?:\s+(?:sebesar|senilai|rp|idr|berhasil|pada|via|dengan|sukses|sudah|telah)|[.,!?\n]|$)"""
    )

    private val pocketToFromRegex = Regex(
        pattern = """(?i)\b(?:ke|to)\s+(?:kantong\s+)?([A-Za-z0-9][A-Za-z0-9 &._'-]{1,32}?)\s+(?:dari|from)\s+(?:kantong\s+)?([A-Za-z0-9][A-Za-z0-9 &._'-]{1,32}?)(?:\s+(?:sebesar|senilai|rp|idr|berhasil|pada|via|dengan|sukses|sudah|telah)|[.,!?\n]|$)"""
    )

    private val singleTargetPocketRegex = Regex(
        pattern = """(?i)\b(?:ke|to)\s+(?:kantong|pocket)\s+([A-Za-z0-9][A-Za-z0-9 &._'-]{1,32}?)(?:\s+(?:sebesar|senilai|rp|idr|berhasil|pada|via|dengan|sukses|sudah|telah)|[.,!?\n]|$)"""
    )

    private val singleSourcePocketRegex = Regex(
        pattern = """(?i)\b(?:dari|from)\s+(?:kantong|pocket)\s+([A-Za-z0-9][A-Za-z0-9 &._'-]{1,32}?)(?:\s+(?:sebesar|senilai|rp|idr|berhasil|pada|via|dengan|sukses|sudah|telah)|[.,!?\n]|$)"""
    )

    fun parse(
        title: String,
        body: String,
        providerName: String,
        timestampBucketMs: Long = System.currentTimeMillis() / 60_000L
    ): ParsedNotificationTransaction? {
        val combined = listOf(title.trim(), body.trim())
            .filter { it.isNotBlank() }
            .joinToString(" - ")

        if (combined.length < 6) return null
        val lower = combined.lowercase(Locale.ROOT)

        // Filter out OTPs and marketing promos
        if (promoOrOtpKeywords.any { lower.contains(it) }) {
            return null
        }

        val amount = extractAmount(combined) ?: return null
        if (amount <= 0L) return null

        val isJagoContext = providerName.lowercase(Locale.ROOT).contains("jago") ||
            lower.contains("kantong") || lower.contains("pocket")
        val hasPocketMoveCue = pocketTransferKeywords.any { lower.contains(it) }
        val isBothPockets = (lower.contains("dari kantong") && lower.contains("ke kantong")) ||
            (lower.contains("from pocket") && lower.contains("to pocket"))
        val isExternalIncomeCue = lower.contains("transfer masuk") ||
            lower.contains("berhasil diterima") ||
            lower.contains("menerima transfer") ||
            lower.contains("top up berhasil")
        val isPocketTransfer = (isBothPockets || (hasPocketMoveCue && !isExternalIncomeCue)) && (
            isJagoContext ||
                lower.contains("memindahkan") ||
                lower.contains("dipindahkan") ||
                lower.contains("pindahkan") ||
                lower.contains("pindah uang") ||
                lower.contains("pindah dana") ||
                lower.contains("pindah saldo")
            ) && !lower.contains("qris") && !lower.contains("pembayaran")

        if (isPocketTransfer) {
            val (sourcePocket, targetPocket) = extractPocketPair(combined)
            val cleanTitle = when {
                sourcePocket.isNotBlank() && targetPocket.isNotBlank() ->
                    "Pindah: $sourcePocket → $targetPocket"
                targetPocket.isNotBlank() -> "Pindah ke Kantong $targetPocket"
                sourcePocket.isNotBlank() -> "Pindah dari Kantong $sourcePocket"
                else -> "Pindah Antar Kantong"
            }
            val hashInput = "POCKET|$providerName|$amount|${sourcePocket.lowercase(Locale.ROOT)}|${targetPocket.lowercase(Locale.ROOT)}|$timestampBucketMs"
            return ParsedNotificationTransaction(
                amount = amount,
                type = TransactionType.TRANSFER,
                category = TransactionCategory.TRANSFER,
                title = cleanTitle.take(60),
                merchant = targetPocket.ifBlank { sourcePocket },
                rawText = combined,
                rawHash = sha256(hashInput),
                sourcePocket = sourcePocket,
                targetPocket = targetPocket
            )
        }

        val isIncome = incomeKeywords.any { lower.contains(it) }
        val isExpense = expenseKeywords.any { lower.contains(it) }

        // Require at least one financial transaction cue if text is long/ambiguous
        if (!isIncome && !isExpense) {
            return null
        }

        val type = when {
            isIncome && !lower.contains("top up ke") && !lower.contains("kirim ke") -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }

        val merchant = extractMerchant(combined)
        val category = inferCategory(lower, merchant.lowercase(Locale.ROOT), type)

        val cleanTitle = when {
            merchant.isNotBlank() && type == TransactionType.INCOME -> "Terima dari $merchant"
            merchant.isNotBlank() && lower.contains("qris") -> "QRIS $merchant"
            merchant.isNotBlank() -> merchant
            title.isNotBlank() && title.length <= 40 -> title.trim()
            type == TransactionType.INCOME -> "Dana Masuk $providerName"
            else -> "Transaksi $providerName"
        }

        val hashInput = "$providerName|$type|$amount|${merchant.lowercase(Locale.ROOT)}|$timestampBucketMs|${combined.take(80).lowercase(Locale.ROOT)}"
        val rawHash = sha256(hashInput)

        return ParsedNotificationTransaction(
            amount = amount,
            type = type,
            category = category,
            title = cleanTitle,
            merchant = merchant,
            rawText = combined,
            rawHash = rawHash
        )
    }

    private fun extractPocketPair(text: String): Pair<String, String> {
        pocketFromToRegex.find(text)?.let { match ->
            val src = cleanPocketName(match.groupValues[1])
            val dst = cleanPocketName(match.groupValues[2])
            if (src.isNotBlank() || dst.isNotBlank()) return src to dst
        }
        pocketToFromRegex.find(text)?.let { match ->
            val dst = cleanPocketName(match.groupValues[1])
            val src = cleanPocketName(match.groupValues[2])
            if (src.isNotBlank() || dst.isNotBlank()) return src to dst
        }
        val dst = singleTargetPocketRegex.find(text)?.groupValues?.get(1)?.let(::cleanPocketName).orEmpty()
        val src = singleSourcePocketRegex.find(text)?.groupValues?.get(1)?.let(::cleanPocketName).orEmpty()
        return src to dst
    }

    private fun cleanPocketName(raw: String): String {
        val cleaned = raw
            .replace(Regex("""(?i)\b(kantong|pocket)\b"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', ':', '.', ',')
        val stopWords = setOf("rekening", "saldo", "akun", "lain", "lainnya", "anda", "kamu", "bank", "jago")
        if (cleaned.lowercase(Locale.ROOT) in stopWords) return ""
        return cleaned.take(28)
    }

    fun extractAmount(text: String): Long? {
        val match = currencyRegex.find(text) ?: return null
        val wholePart = match.groupValues[1]
        val normalizedDigits = wholePart.filter { it.isDigit() }
        return normalizedDigits.toLongOrNull()
    }

    private fun extractMerchant(text: String): String {
        val match = merchantRegex.find(text) ?: return ""
        val raw = match.groupValues[1].trim()
        val stopWords = setOf("rekening", "saldo", "akun", "dompet", "aplikasi", "anda", "kamu")
        if (raw.lowercase(Locale.ROOT) in stopWords) return ""
        return raw.replace(Regex("""\s+"""), " ").take(36)
    }

    fun inferCategory(
        lowerText: String,
        lowerMerchant: String = "",
        type: TransactionType
    ): TransactionCategory {
        val corpus = "$lowerText $lowerMerchant"
        if (type == TransactionType.INCOME) {
            return when {
                corpus.containsAny("gaji", "payroll", "salary", "upah", "honor") -> TransactionCategory.GAJI
                corpus.containsAny("bunga", "dividen", "kupon", "reksadana", "saham", "deposito", "bibit", "stockbit") -> TransactionCategory.INVESTASI
                corpus.containsAny("cashback", "bonus", "hadiah", "reward", "thr") -> TransactionCategory.BONUS
                else -> TransactionCategory.LAINNYA
            }
        }
        return when {
            corpus.containsAny(
                "gofood", "grabfood", "shopeefood", "kopi", "coffee", "starbucks", "kenangan",
                "fore", "janji jiwa", "kfc", "mcd", "mcdonald", "hokben", "warteg", "resto",
                "restaurant", "cafe", "kafe", "bakery", "mixue", "chatime", "makan", "minum", "kuliner"
            ) -> TransactionCategory.MAKANAN

            corpus.containsAny(
                "goride", "gocar", "grab", "bluebird", "maxim", "gojek", "pertamina", "shell",
                "spbu", "bensin", "bbm", "parkir", "tol", "etoll", "flazz", "emoney", "kai",
                "commuter", "mrt", "lrt", "transjakarta", "tiket.com", "traveloka", "garuda", "lion"
            ) -> TransactionCategory.TRANSPORTASI

            corpus.containsAny(
                "tokopedia", "shopee", "lazada", "blibli", "bukalapak", "indomaret", "alfamart",
                "alfamidi", "superindo", "hypermart", "transmart", "ikea", "uniqlo", "zara", "mall", "belanja"
            ) -> TransactionCategory.BELANJA

            corpus.containsAny(
                "pln", "listrik", "token", "pdam", "air", "telkomsel", "indosat", "xl ", "tri ",
                "by.u", "smartfren", "indihome", "biznet", "first media", "myrepublic", "wifi",
                "internet", "pulsa", "paket data", "bpjs", "asuransi", "pajak", "tagihan", "sewa", "kos"
            ) -> TransactionCategory.TAGIHAN

            corpus.containsAny(
                "netflix", "spotify", "youtube", "disney", "vidio", "cinema", "xxi", "cgv",
                "cinepolis", "steam", "playstation", "google play", "game", "bioskop", "konser", "karaoke"
            ) -> TransactionCategory.HIBURAN

            corpus.containsAny(
                "apotek", "kimia farma", "k24", "guardian", "watson", "halodoc", "alodokter",
                "rumah sakit", "rs ", "klinik", "dokter", "lab ", "prodia", "obat", "kesehatan"
            ) -> TransactionCategory.KESEHATAN

            corpus.containsAny(
                "kampus", "universitas", "sekolah", "kursus", "ruangguru", "udemy", "coursera",
                "gramedia", "buku", "spp", "ukt", "pendidikan"
            ) -> TransactionCategory.PENDIDIKAN

            corpus.containsAny("transfer", "kirim uang", "bi-fast", "bifast", "virtual account") -> TransactionCategory.LAINNYA

            else -> TransactionCategory.LAINNYA
        }
    }

    private fun String.containsAny(vararg needles: String): Boolean {
        return needles.any { this.contains(it) }
    }

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
