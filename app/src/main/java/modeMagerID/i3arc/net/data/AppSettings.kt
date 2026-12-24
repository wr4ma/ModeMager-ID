package modeMagerID.i3arc.net.data

import modeMagerID.i3arc.net.ui.theme.ThemeMode

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val autoAuction: Boolean = true,
    val autoOfferHighest: Boolean = false,
    val autoCourier: Boolean = false,
    val autoSkipOrder: Boolean = false,
    val autoRefreshOrder: Boolean = false,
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
    val mapWhitelist: MapZone = MapZone(radiusM = 3000),
    val mapBlacklist: MapZone = MapZone(radiusM = 1500),
    val homeZone: MapZone = MapZone(radiusM = 2500),
    val homeModeActive: Boolean = false,
    val floatingPanel: Boolean = true,
    val splitScreenMaps: Boolean = false,
    val autoMotorNav: Boolean = false,
    val debugMode: Boolean = false
)
