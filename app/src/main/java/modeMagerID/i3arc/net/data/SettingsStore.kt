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
        } catch (e: IllegalArgumentException) {
            d.themeMode
        }
        return AppSettings(
            themeMode = theme,
            autoAuction = p.getBoolean("autoAuction", d.autoAuction),
            autoOfferHighest = p.getBoolean("autoOfferHighest", d.autoOfferHighest),
            autoCourier = p.getBoolean("autoCourier", d.autoCourier),
            autoSkipOrder = p.getBoolean("autoSkipOrder", d.autoSkipOrder),
            priceFilter = p.getBoolean("priceFilter", d.priceFilter),
            minPrice = p.getInt("minPrice", d.minPrice),
            maxPrice = p.getInt("maxPrice", d.maxPrice),
            distanceFilter = p.getBoolean("distanceFilter", d.distanceFilter),
            maxDistanceM = p.getInt("maxDistanceM", d.maxDistanceM),
            ratingFilter = p.getBoolean("ratingFilter", d.ratingFilter),
            minRating = p.getString("minRating", null)?.toDoubleOrNull() ?: d.minRating,
            addressFilter = p.getBoolean("addressFilter", d.addressFilter),
            addressKeyword = p.getString("addressKeyword", d.addressKeyword) ?: d.addressKeyword,
            addressBlacklistFilter = p.getBoolean("addressBlacklistFilter", d.addressBlacklistFilter),
            addressBlacklist = p.getString("addressBlacklist", d.addressBlacklist) ?: d.addressBlacklist,
            floatingPanel = p.getBoolean("floatingPanel", d.floatingPanel),
            showFinance = p.getBoolean("showFinance", d.showFinance),
            balanceKeywords = p.getString("balanceKeywords", d.balanceKeywords) ?: d.balanceKeywords,
            earningsKeywords = p.getString("earningsKeywords", d.earningsKeywords) ?: d.earningsKeywords
        )
    }

    fun loadMonitoring(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("monitoring", false)

    fun saveMonitoring(context: Context, on: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean("monitoring", on)
            .apply()
    }

    fun loadFinance(context: Context): FinanceSnapshot {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val hasB = p.contains("finBalance")
        val hasE = p.contains("finEarnings")
        return FinanceSnapshot(
            balance = if (hasB) p.getLong("finBalance", 0L) else null,
            balanceLabel = p.getString("finBalanceLabel", "") ?: "",
            earnings = if (hasE) p.getLong("finEarnings", 0L) else null,
            earningsLabel = p.getString("finEarningsLabel", "") ?: "",
            updatedAt = p.getLong("finUpdatedAt", 0L)
        )
    }

    fun saveFinance(context: Context, f: FinanceSnapshot) {
        val e = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        if (f.balance != null) e.putLong("finBalance", f.balance) else e.remove("finBalance")
        if (f.earnings != null) e.putLong("finEarnings", f.earnings) else e.remove("finEarnings")
        e.putString("finBalanceLabel", f.balanceLabel)
        e.putString("finEarningsLabel", f.earningsLabel)
        e.putLong("finUpdatedAt", f.updatedAt)
        e.apply()
    }

    fun save(context: Context, s: AppSettings) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("theme", s.themeMode.name)
            .putBoolean("autoAuction", s.autoAuction)
            .putBoolean("autoOfferHighest", s.autoOfferHighest)
            .putBoolean("autoCourier", s.autoCourier)
            .putBoolean("autoSkipOrder", s.autoSkipOrder)
            .putBoolean("priceFilter", s.priceFilter)
            .putInt("minPrice", s.minPrice)
            .putInt("maxPrice", s.maxPrice)
            .putBoolean("distanceFilter", s.distanceFilter)
            .putInt("maxDistanceM", s.maxDistanceM)
            .putBoolean("ratingFilter", s.ratingFilter)
            .putString("minRating", s.minRating.toString())
            .putBoolean("addressFilter", s.addressFilter)
            .putString("addressKeyword", s.addressKeyword)
            .putBoolean("addressBlacklistFilter", s.addressBlacklistFilter)
            .putString("addressBlacklist", s.addressBlacklist)
            .putBoolean("floatingPanel", s.floatingPanel)
            .putBoolean("showFinance", s.showFinance)
            .putString("balanceKeywords", s.balanceKeywords)
            .putString("earningsKeywords", s.earningsKeywords)
            .apply()
    }
}
