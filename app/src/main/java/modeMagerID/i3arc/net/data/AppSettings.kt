package modeMagerID.i3arc.net.data

import modeMagerID.i3arc.net.ui.theme.ThemeMode

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val autoAuction: Boolean = true,
    val autoOfferHighest: Boolean = false,
    val autoCourier: Boolean = false,
    val courierOfferHighest: Boolean = false,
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
    val minReviews: Int = 0,
    val courierFollowPassenger: Boolean = false,
    val courierPriceFilter: Boolean = true,
    val courierMinPrice: Int = 8000,
    val courierMaxPrice: Int = 13000,
    val courierDistanceFilter: Boolean = true,
    val courierMaxDistanceM: Int = 2000,
    val courierRatingFilter: Boolean = false,
    val courierMinRating: Double = 4.80,
    val courierMinReviews: Int = 0,
    val addressFilter: Boolean = false,
    val addressKeyword: String = "",
    val addressBlacklistFilter: Boolean = false,
    val addressBlacklist: String = "",
    val mapWhitelist: MapZone = MapZone(radiusM = 3000),
    val mapBlacklist: MapZone = MapZone(radiusM = 1500),
    val homeZone: MapZone = MapZone(radiusM = 2500),
    val homeModeActive: Boolean = false,
    val floatingPanel: Boolean = true,
    val showTapIndicator: Boolean = true,
    val tapIndicatorColor: Int = 0xFFFF2E63.toInt(),
    val debugMode: Boolean = false
) {
    fun effectiveFor(type: OrderType): AppSettings {
        if (type == OrderType.COURIER && autoCourier) {
            return if (courierFollowPassenger) {
                copy(
                    autoAuction = true,
                    autoOfferHighest = courierOfferHighest
                )
            } else {
                copy(
                    autoAuction = true,
                    autoOfferHighest = courierOfferHighest,
                    priceFilter = courierPriceFilter,
                    minPrice = courierMinPrice,
                    maxPrice = courierMaxPrice,
                    distanceFilter = courierDistanceFilter,
                    maxDistanceM = courierMaxDistanceM,
                    ratingFilter = courierRatingFilter,
                    minRating = courierMinRating,
                    minReviews = courierMinReviews
                )
            }
        }
        return this
    }
}
