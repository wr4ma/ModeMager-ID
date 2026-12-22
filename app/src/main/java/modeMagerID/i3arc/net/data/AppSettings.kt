package modeMagerID.i3arc.net.data

import modeMagerID.i3arc.net.ui.theme.ThemeMode

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val autoAuction: Boolean = true,
    val autoOfferHighest: Boolean = false,
    val autoCourier: Boolean = false,
    val autoSkipOrder: Boolean = false,
    val humanizeInput: Boolean = true,
    val autoCooldownOnWarning: Boolean = true,
    val priceFilter: Boolean = true,
    val minPrice: Int = 8000,
    val maxPrice: Int = 13000,
    val distanceFilter: Boolean = true,
    val maxDistanceM: Int = 2000,
    val ratingFilter: Boolean = true,
    val minRating: Double = 4.80,
    val addressFilter: Boolean = false,
    val addressKeyword: String = "",
    val addressBlacklistFilter: Boolean = false,
    val addressBlacklist: String = "",
    val floatingPanel: Boolean = true,
    val debugMode: Boolean = false
)
