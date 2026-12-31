package modeMagerID.i3arc.net.filter

import modeMagerID.i3arc.net.data.AppSettings
import modeMagerID.i3arc.net.data.OrderStatus
import modeMagerID.i3arc.net.data.OrderType
import modeMagerID.i3arc.net.ui.components.formatMeters

enum class Verdict { PASS, FAIL, UNKNOWN }

data class ScreenOrder(
    val priceRp: Int?,
    val pickupDistanceM: Int?,
    val rating: Double?,
    val reviews: Int?,
    val type: OrderType,
    val addressBlob: String = "",
    val destinationText: String = ""
)

data class Decision(val status: OrderStatus, val reason: String)

object OrderFilterEngine {

    fun isPriceInRange(price: Int?, s: AppSettings): Verdict {
        if (!s.priceFilter) return Verdict.PASS
        if (price == null) return Verdict.UNKNOWN
        if (s.minPrice > s.maxPrice) return Verdict.FAIL
        return if (price >= s.minPrice && price <= s.maxPrice) Verdict.PASS else Verdict.FAIL
    }

    fun isDistanceAllowed(distanceM: Int?, s: AppSettings): Verdict {
        if (!s.distanceFilter) return Verdict.PASS
        if (distanceM == null) return Verdict.UNKNOWN
        return if (distanceM <= s.maxDistanceM) Verdict.PASS else Verdict.FAIL
    }

    fun isRatingAllowed(rating: Double?, s: AppSettings): Verdict {
        if (!s.ratingFilter) return Verdict.PASS
        if (rating == null) return Verdict.UNKNOWN
        val r = Math.round(rating * 100)
        val m = Math.round(s.minRating * 100)
        return if (r >= m) Verdict.PASS else Verdict.FAIL
    }

    fun isReviewsAllowed(reviews: Int?, s: AppSettings): Verdict {
        if (!s.ratingFilter || s.minReviews <= 0) return Verdict.PASS
        if (reviews == null) return Verdict.UNKNOWN
        return if (reviews >= s.minReviews) Verdict.PASS else Verdict.FAIL
    }

    fun isOrderTypeAllowed(type: OrderType, s: AppSettings): Verdict {
        return when (type) {
            OrderType.UNKNOWN -> Verdict.UNKNOWN
            OrderType.COURIER -> if (s.autoCourier) Verdict.PASS else Verdict.FAIL
            OrderType.TRANSPORT -> Verdict.PASS
        }
    }

    private fun keywordsOf(text: String): List<String> =
        text.split(",", "\n").map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    /** Evaluasi Blacklist (Kata kunci & Radius Peta) - selalu menang jika cocok. */
    private fun evaluateDestinationBlacklist(destination: String, s: AppSettings): Pair<Verdict, String> {
        val kwBlacklistActive = s.addressBlacklistFilter && keywordsOf(s.addressBlacklist).isNotEmpty()
        val mapBlacklistActive = s.mapBlacklist.enabled && s.mapBlacklist.configured

        if (!kwBlacklistActive && !mapBlacklistActive) return Pair(Verdict.PASS, "")
        if (destination.isBlank()) return Pair(Verdict.UNKNOWN, "Alamat tujuan tidak terbaca")

        if (kwBlacklistActive) {
            val kws = keywordsOf(s.addressBlacklist)
            if (TextMatch.anyMatch(destination.lowercase(), kws)) {
                return Pair(Verdict.FAIL, "Tujuan masuk blacklist")
            }
        }

        if (mapBlacklistActive) {
            when (val res = GeoRadiusMatcher.checkZone(destination, s.mapBlacklist)) {
                is ZoneCheckResult.Inside -> {
                    return Pair(Verdict.FAIL, "Tujuan masuk radius blacklist (${formatMeters(res.distanceM)})")
                }
                is ZoneCheckResult.Pending -> {
                    return Pair(Verdict.UNKNOWN, "Memetakan koordinat tujuan...")
                }
                is ZoneCheckResult.Outside, is ZoneCheckResult.Unresolved -> Unit
            }
        }
        return Pair(Verdict.PASS, "")
    }

    /** Evaluasi Whitelist / Mode Arah Pulang (Basecamp Lock). */
    private fun evaluateDestinationWhitelistOrHome(destination: String, s: AppSettings): Pair<Verdict, String> {
        // 1. Jika Mode Arah Pulang aktif, kunci tujuan wajib masuk radius Basecamp Pulang
        if (s.homeModeActive && s.homeZone.configured) {
            if (destination.isBlank()) return Pair(Verdict.UNKNOWN, "Alamat tujuan tidak terbaca")
            return when (val res = GeoRadiusMatcher.checkZone(destination, s.homeZone)) {
                is ZoneCheckResult.Inside -> Pair(Verdict.PASS, "")
                is ZoneCheckResult.Outside -> Pair(
                    Verdict.FAIL,
                    "Di luar radius arah pulang (${formatMeters(res.distanceM)} > ${formatMeters(s.homeZone.radiusM)})"
                )
                is ZoneCheckResult.Pending -> Pair(Verdict.UNKNOWN, "Memetakan koordinat arah pulang...")
                is ZoneCheckResult.Unresolved -> Pair(Verdict.UNKNOWN, "Koordinat tujuan belum ditemukan")
            }
        }

        // 2. Whitelist normal (Kata Kunci dan/atau Radius Peta)
        val kwWhitelistActive = s.addressFilter && keywordsOf(s.addressKeyword).isNotEmpty()
        val mapWhitelistActive = s.mapWhitelist.enabled && s.mapWhitelist.configured

        if (!kwWhitelistActive && !mapWhitelistActive) return Pair(Verdict.PASS, "")
        if (destination.isBlank()) return Pair(Verdict.UNKNOWN, "Alamat tujuan tidak terbaca")

        if (kwWhitelistActive) {
            if (TextMatch.anyMatch(destination.lowercase(), keywordsOf(s.addressKeyword))) {
                return Pair(Verdict.PASS, "")
            }
        }

        if (mapWhitelistActive) {
            return when (val res = GeoRadiusMatcher.checkZone(destination, s.mapWhitelist)) {
                is ZoneCheckResult.Inside -> Pair(Verdict.PASS, "")
                is ZoneCheckResult.Pending -> Pair(Verdict.UNKNOWN, "Memetakan koordinat tujuan...")
                is ZoneCheckResult.Outside -> Pair(
                    Verdict.FAIL,
                    "Tujuan di luar radius whitelist (${formatMeters(res.distanceM)})"
                )
                is ZoneCheckResult.Unresolved -> {
                    if (kwWhitelistActive) Pair(Verdict.FAIL, "Tujuan tidak ada di whitelist")
                    else Pair(Verdict.UNKNOWN, "Koordinat tujuan belum ditemukan")
                }
            }
        }

        return Pair(Verdict.FAIL, "Tujuan tidak ada di whitelist")
    }

    fun isAuctionAllowed(s: AppSettings): Boolean = s.autoAuction && !s.autoOfferHighest

    fun isOfferHighestAllowed(s: AppSettings): Boolean = s.autoAuction && s.autoOfferHighest

    fun shouldProcessOrder(o: ScreenOrder, s: AppSettings): Decision {
        val eff = s.effectiveFor(o.type)
        val fails = mutableListOf<String>()
        val unknowns = mutableListOf<String>()

        fun check(v: Verdict, failMsg: String, unknownMsg: String) {
            when (v) {
                Verdict.FAIL -> fails.add(failMsg)
                Verdict.UNKNOWN -> if (!unknowns.contains(unknownMsg)) unknowns.add(unknownMsg)
                Verdict.PASS -> Unit
            }
        }

        val priceMsg = when {
            eff.minPrice > eff.maxPrice -> "Rentang harga tidak valid"
            o.priceRp != null && o.priceRp < eff.minPrice -> "Harga di bawah minimum"
            else -> "Harga di atas maksimum"
        }
        check(isPriceInRange(o.priceRp, eff), priceMsg, "Harga tidak terbaca")
        check(isDistanceAllowed(o.pickupDistanceM, eff), "Jarak jemput terlalu jauh", "Jarak jemput tidak terbaca")
        check(isRatingAllowed(o.rating, eff), "Rating terlalu rendah", "Rating tidak terbaca")
        check(isReviewsAllowed(o.reviews, eff), "Orderan penumpang di bawah minimum (${eff.minReviews})", "Jumlah orderan penumpang tidak terbaca")
        check(isOrderTypeAllowed(o.type, eff), "Order kurir tidak diizinkan", "Jenis order tidak teridentifikasi")

        val bl = evaluateDestinationBlacklist(o.destinationText, eff)
        check(bl.first, bl.second.ifEmpty { "Tujuan masuk blacklist" }, bl.second.ifEmpty { "Alamat tujuan tidak terbaca" })

        val wl = evaluateDestinationWhitelistOrHome(o.destinationText, eff)
        check(wl.first, wl.second.ifEmpty { "Tujuan tidak memenuhi zona" }, wl.second.ifEmpty { "Alamat tujuan tidak terbaca" })

        return when {
            fails.isNotEmpty() -> Decision(OrderStatus.REJECTED, fails.joinToString("; "))
            unknowns.isNotEmpty() -> Decision(OrderStatus.UNREADABLE, "DATA TIDAK TERBACA: " + unknowns.joinToString("; "))
            else -> Decision(OrderStatus.PASSED, "Memenuhi semua filter")
        }
    }
}
