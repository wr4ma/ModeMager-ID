package modeMagerID.i3arc.net.data

import modeMagerID.i3arc.net.ui.theme.ThemeMode

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val autoAuction: Boolean = true,
    val autoOfferHighest: Boolean = false,
    val autoCourier: Boolean = false,
    val autoSkipOrder: Boolean = false,
    val priceFilter: Boolean = true,
    val minPrice: Int = 8000,
    val maxPrice: Int = 13000,
    val distanceFilter: Boolean = true,
    val maxDistanceM: Int = 2000,
    val ratingFilter: Boolean = true,
    val minRating: Double = 4.80,
    // Whitelist alamat: hanya order yang alamatnya cocok salah satu kata kunci yang lolos.
    val addressFilter: Boolean = false,
    val addressKeyword: String = "",
    // Blacklist alamat: order yang alamatnya cocok salah satu kata kunci ditolak.
    val addressBlacklistFilter: Boolean = false,
    val addressBlacklist: String = "",
    val floatingPanel: Boolean = true,
    // Saldo & pendapatan di panel melayang (dibaca dari layar inDrive).
    val showFinance: Boolean = true,
    val balanceKeywords: String = "saldo,balance",
    val earningsKeywords: String = "pendapatan,penghasilan,earnings,income"
)
