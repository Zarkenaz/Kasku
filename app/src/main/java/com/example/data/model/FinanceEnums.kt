package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CatBills
import com.example.ui.theme.CatEducation
import com.example.ui.theme.CatEntertainment
import com.example.ui.theme.CatFood
import com.example.ui.theme.CatHealth
import com.example.ui.theme.CatInvestment
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatSalary
import com.example.ui.theme.CatShopping
import com.example.ui.theme.CatTransfer
import com.example.ui.theme.CatTransport

enum class AccountType(val label: String, val icon: ImageVector) {
    BANK("Rekening Bank", Icons.Rounded.AccountBalance),
    EWALLET("Dompet Digital", Icons.Rounded.AccountBalanceWallet),
    CASH("Tunai", Icons.Rounded.Payments)
}

enum class TransactionType(val label: String) {
    EXPENSE("Pengeluaran"),
    INCOME("Pemasukan"),
    TRANSFER("Transfer")
}

enum class SyncSource(val label: String) {
    MANUAL("Manual"),
    AUTO_NOTIFICATION("Auto-Sync"),
    CSV_IMPORT("Impor CSV"),
    TEXT_PARSER("Parser Teks")
}

enum class TransactionCategory(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val isIncomeCategory: Boolean = false
) {
    MAKANAN("Makanan & Minuman", Icons.Rounded.Restaurant, CatFood),
    TRANSPORTASI("Transportasi", Icons.Rounded.DirectionsCar, CatTransport),
    BELANJA("Belanja", Icons.Rounded.ShoppingBag, CatShopping),
    TAGIHAN("Tagihan & Utilitas", Icons.Rounded.ReceiptLong, CatBills),
    HIBURAN("Hiburan", Icons.Rounded.Movie, CatEntertainment),
    KESEHATAN("Kesehatan", Icons.Rounded.LocalHospital, CatHealth),
    PENDIDIKAN("Pendidikan", Icons.Rounded.School, CatEducation),
    TRANSFER("Transfer", Icons.Rounded.SwapHoriz, CatTransfer),
    LAINNYA("Lainnya", Icons.Rounded.Category, CatOther),
    GAJI("Gaji & Penghasilan", Icons.Rounded.AttachMoney, CatSalary, isIncomeCategory = true),
    INVESTASI("Investasi & Bunga", Icons.Rounded.TrendingUp, CatInvestment, isIncomeCategory = true),
    BONUS("Bonus & Hadiah", Icons.Rounded.CardGiftcard, CatSalary, isIncomeCategory = true);

    companion object {
        val expenseCategories: List<TransactionCategory>
            get() = entries.filter { !it.isIncomeCategory && it != TRANSFER }

        val incomeCategories: List<TransactionCategory>
            get() = entries.filter { it.isIncomeCategory || it == LAINNYA }

        fun fromNameOrDefault(name: String): TransactionCategory {
            return entries.firstOrNull {
                it.name.equals(name, ignoreCase = true) ||
                    it.label.equals(name, ignoreCase = true)
            } ?: LAINNYA
        }
    }
}

data class SupportedProvider(
    val code: String,
    val name: String,
    val shortCode: String,
    val type: AccountType,
    val colorHex: Long,
    val packageNames: List<String>
)

object ProviderCatalog {
    val all: List<SupportedProvider> = listOf(
        // Indonesian Banks
        SupportedProvider(
            code = "BCA",
            name = "Bank BCA",
            shortCode = "BCA",
            type = AccountType.BANK,
            colorHex = 0xFF005DAA,
            packageNames = listOf("com.bca", "com.bca.mybca.omni.android")
        ),
        SupportedProvider(
            code = "MANDIRI",
            name = "Livin' by Mandiri",
            shortCode = "MDR",
            type = AccountType.BANK,
            colorHex = 0xFF003D79,
            packageNames = listOf("id.bmri.livin", "com.bankmandiri.mandirionline")
        ),
        SupportedProvider(
            code = "BRI",
            name = "BRImo (BRI)",
            shortCode = "BRI",
            type = AccountType.BANK,
            colorHex = 0xFF00529C,
            packageNames = listOf("id.co.bri.brimo")
        ),
        SupportedProvider(
            code = "BNI",
            name = "wondr / BNI Mobile",
            shortCode = "BNI",
            type = AccountType.BANK,
            colorHex = 0xFFF15A23,
            packageNames = listOf("src.com.bni", "id.bni.wondr")
        ),
        SupportedProvider(
            code = "BSI",
            name = "BYOND / BSI Mobile",
            shortCode = "BSI",
            type = AccountType.BANK,
            colorHex = 0xFF00A39D,
            packageNames = listOf("com.bsm.activity2", "co.id.bankbsi.superapp")
        ),
        SupportedProvider(
            code = "JAGO",
            name = "Bank Jago",
            shortCode = "JGO",
            type = AccountType.BANK,
            colorHex = 0xFFD97706,
            packageNames = listOf("com.jago.digitalBanking")
        ),
        SupportedProvider(
            code = "SEABANK",
            name = "SeaBank",
            shortCode = "SEA",
            type = AccountType.BANK,
            colorHex = 0xFFEA580C,
            packageNames = listOf("id.co.bankbkemobile.digitalbank")
        ),
        SupportedProvider(
            code = "CIMB",
            name = "OCTO Mobile (CIMB)",
            shortCode = "CMB",
            type = AccountType.BANK,
            colorHex = 0xFF991B1B,
            packageNames = listOf("id.co.cimbniaga.mobile.android")
        ),
        // Indonesian E-Wallets
        SupportedProvider(
            code = "GOPAY",
            name = "GoPay",
            shortCode = "GPY",
            type = AccountType.EWALLET,
            colorHex = 0xFF00AED6,
            packageNames = listOf("com.gojek.app", "com.gojek.gopay")
        ),
        SupportedProvider(
            code = "OVO",
            name = "OVO",
            shortCode = "OVO",
            type = AccountType.EWALLET,
            colorHex = 0xFF4C3494,
            packageNames = listOf("ovo.id")
        ),
        SupportedProvider(
            code = "DANA",
            name = "DANA",
            shortCode = "DNA",
            type = AccountType.EWALLET,
            colorHex = 0xFF118EEA,
            packageNames = listOf("id.dana")
        ),
        SupportedProvider(
            code = "SHOPEEPAY",
            name = "ShopeePay",
            shortCode = "SPY",
            type = AccountType.EWALLET,
            colorHex = 0xFFEE4D2D,
            packageNames = listOf("com.shopee.id", "com.shopeepay.id")
        ),
        SupportedProvider(
            code = "LINKAJA",
            name = "LinkAja",
            shortCode = "LNK",
            type = AccountType.EWALLET,
            colorHex = 0xFFDC2626,
            packageNames = listOf("com.telkom.mwallet")
        ),
        // Cash / Custom
        SupportedProvider(
            code = "CASH",
            name = "Dompet Tunai",
            shortCode = "TUN",
            type = AccountType.CASH,
            colorHex = 0xFF047857,
            packageNames = emptyList()
        ),
        SupportedProvider(
            code = "OTHER_BANK",
            name = "Bank Lainnya",
            shortCode = "BNK",
            type = AccountType.BANK,
            colorHex = 0xFF334155,
            packageNames = emptyList()
        )
    )

    fun findByCode(code: String): SupportedProvider? =
        all.firstOrNull { it.code.equals(code, ignoreCase = true) }

    fun findByPackage(packageName: String): SupportedProvider? =
        all.firstOrNull { provider ->
            provider.packageNames.any { it.equals(packageName, ignoreCase = true) }
        }
}
