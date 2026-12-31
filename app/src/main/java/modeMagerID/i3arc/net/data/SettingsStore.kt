package modeMagerID.i3arc.net.data

import android.content.Context
import modeMagerID.i3arc.net.ui.theme.ThemeMode

object SettingsStore {
    private const val FILE = "modemager_settings"

    fun load(context: Context): AppSettings {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val d = AppSettings()
        val theme = try {
            ThemeMode.valueOf(p.getString("theme", d.themeMode.name) ?: d.themeMode.name)
        } catch (_: IllegalArgumentException) {
            d.themeMode
        }
        val rawAutoAuction = p.getBoolean("autoAuction", d.autoAuction)
        val rawAutoOfferHighest = p.getBoolean("autoOfferHighest", d.autoOfferHighest)
        val migratedUnified = p.getBoolean("autoAcceptUnified", false)
        val unifiedAutoAuction = if (!migratedUnified && rawAutoOfferHighest && !rawAutoAuction) {
            true
        } else {
            rawAutoAuction
        }
        return AppSettings(
            themeMode = theme,
            autoAuction = unifiedAutoAuction,
            autoOfferHighest = rawAutoOfferHighest,
            autoCourier = p.getBoolean("autoCourier", d.autoCourier),
            courierOfferHighest = p.getBoolean("courierOfferHighest", d.courierOfferHighest),
            autoSkipOrder = p.getBoolean("autoSkipOrder", d.autoSkipOrder),
            autoRefreshOrder = p.getBoolean("autoRefreshOrder", d.autoRefreshOrder),
            humanizeInput = p.getBoolean("humanizeInput", d.humanizeInput),
            autoCooldownOnWarning = p.getBoolean("autoCooldownOnWarning", d.autoCooldownOnWarning),
            priceFilter = p.getBoolean("priceFilter", d.priceFilter),
            minPrice = p.getInt("minPrice", d.minPrice),
            maxPrice = p.getInt("maxPrice", d.maxPrice),
            distanceFilter = p.getBoolean("distanceFilter", d.distanceFilter),
            maxDistanceM = p.getInt("maxDistanceM", d.maxDistanceM),
            ratingFilter = p.getBoolean("ratingFilter", d.ratingFilter),
            minRating = p.getString("minRating", null)?.toDoubleOrNull() ?: d.minRating,
            minReviews = p.getInt("minReviews", d.minReviews).coerceAtLeast(0),
            courierFollowPassenger = p.getBoolean("courierFollowPassenger", d.courierFollowPassenger),
            courierPriceFilter = p.getBoolean("courierPriceFilter", d.courierPriceFilter),
            courierMinPrice = p.getInt("courierMinPrice", d.courierMinPrice),
            courierMaxPrice = p.getInt("courierMaxPrice", d.courierMaxPrice),
            courierDistanceFilter = p.getBoolean("courierDistanceFilter", d.courierDistanceFilter),
            courierMaxDistanceM = p.getInt("courierMaxDistanceM", d.courierMaxDistanceM),
            courierRatingFilter = p.getBoolean("courierRatingFilter", d.courierRatingFilter),
            courierMinRating = p.getString("courierMinRating", null)?.toDoubleOrNull() ?: d.courierMinRating,
            courierMinReviews = p.getInt("courierMinReviews", d.courierMinReviews).coerceAtLeast(0),
            addressFilter = p.getBoolean("addressFilter", d.addressFilter),
            addressKeyword = p.getString("addressKeyword", d.addressKeyword) ?: d.addressKeyword,
            addressBlacklistFilter = p.getBoolean("addressBlacklistFilter", d.addressBlacklistFilter),
            addressBlacklist = p.getString("addressBlacklist", d.addressBlacklist) ?: d.addressBlacklist,
            mapWhitelist = MapZone.fromJson(p.getString("mapWhitelist", null), 3000),
            mapBlacklist = MapZone.fromJson(p.getString("mapBlacklist", null), 1500),
            homeZone = MapZone.fromJson(p.getString("homeZone", null), 2500),
            homeModeActive = p.getBoolean("homeModeActive", d.homeModeActive),
            floatingPanel = p.getBoolean("floatingPanel", d.floatingPanel),
            showTapIndicator = p.getBoolean("showTapIndicator", d.showTapIndicator),
            tapIndicatorColor = p.getInt("tapIndicatorColor", d.tapIndicatorColor),
            debugMode = p.getBoolean("debugMode", d.debugMode)
        )
    }

    fun loadMonitoring(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("monitoring", false)

    fun saveMonitoring(context: Context, on: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean("monitoring", on)
            .apply()
    }

    fun save(context: Context, s: AppSettings) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("theme", s.themeMode.name)
            .putBoolean("autoAuction", s.autoAuction)
            .putBoolean("autoOfferHighest", s.autoOfferHighest)
            .putBoolean("autoAcceptUnified", true)
            .putBoolean("autoCourier", s.autoCourier)
            .putBoolean("courierOfferHighest", s.courierOfferHighest)
            .putBoolean("autoSkipOrder", s.autoSkipOrder)
            .putBoolean("autoRefreshOrder", s.autoRefreshOrder)
            .putBoolean("humanizeInput", s.humanizeInput)
            .putBoolean("autoCooldownOnWarning", s.autoCooldownOnWarning)
            .putBoolean("priceFilter", s.priceFilter)
            .putInt("minPrice", s.minPrice)
            .putInt("maxPrice", s.maxPrice)
            .putBoolean("distanceFilter", s.distanceFilter)
            .putInt("maxDistanceM", s.maxDistanceM)
            .putBoolean("ratingFilter", s.ratingFilter)
            .putString("minRating", s.minRating.toString())
            .putInt("minReviews", s.minReviews.coerceAtLeast(0))
            .putBoolean("courierFollowPassenger", s.courierFollowPassenger)
            .putBoolean("courierPriceFilter", s.courierPriceFilter)
            .putInt("courierMinPrice", s.courierMinPrice)
            .putInt("courierMaxPrice", s.courierMaxPrice)
            .putBoolean("courierDistanceFilter", s.courierDistanceFilter)
            .putInt("courierMaxDistanceM", s.courierMaxDistanceM)
            .putBoolean("courierRatingFilter", s.courierRatingFilter)
            .putString("courierMinRating", s.courierMinRating.toString())
            .putInt("courierMinReviews", s.courierMinReviews.coerceAtLeast(0))
            .putBoolean("addressFilter", s.addressFilter)
            .putString("addressKeyword", s.addressKeyword)
            .putBoolean("addressBlacklistFilter", s.addressBlacklistFilter)
            .putString("addressBlacklist", s.addressBlacklist)
            .putString("mapWhitelist", s.mapWhitelist.toJson())
            .putString("mapBlacklist", s.mapBlacklist.toJson())
            .putString("homeZone", s.homeZone.toJson())
            .putBoolean("homeModeActive", s.homeModeActive)
            .putBoolean("floatingPanel", s.floatingPanel)
            .putBoolean("showTapIndicator", s.showTapIndicator)
            .putInt("tapIndicatorColor", s.tapIndicatorColor)
            .putBoolean("debugMode", s.debugMode)
            .apply()
    }
}
