package modeMagerID.i3arc.net.filter

import modeMagerID.i3arc.net.data.AppSettings
import modeMagerID.i3arc.net.data.OrderStatus
import modeMagerID.i3arc.net.data.OrderType

enum class Verdict { PASS, FAIL, UNKNOWN }

data class ScreenOrder(
    val priceRp: Int?,
    val pickupDistanceM: Int?,
    val rating: Double?,
    val reviews: Int?,
    val type: OrderType,
    // Gabungan semua teks yang terbaca di baris/layar order ini (nama, alamat jemput, alamat tujuan),
    // dipakai khusus untuk Filter Alamat (Trip Searah).
    val addressBlob: String = "",
    // Alamat TUJUAN saja. Whitelist/Blacklist hanya memeriksa ini, bukan alamat penjemputan.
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

    fun isOrderTypeAllowed(type: OrderType, s: AppSettings): Verdict {
        return when (type) {
            OrderType.UNKNOWN -> Verdict.UNKNOWN
            OrderType.COURIER -> if (s.autoCourier) Verdict.PASS else Verdict.FAIL
            OrderType.TRANSPORT -> Verdict.PASS
        }
    }

    private fun keywordsOf(text: String): List<String> =
        text.split(",", "\n").map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    /** Whitelist: harus cocok minimal satu kata kunci. */
    fun isAddressAllowed(destination: String, s: AppSettings): Verdict {
        if (!s.addressFilter) return Verdict.PASS
        val keywords = keywordsOf(s.addressKeyword)
        if (keywords.isEmpty()) return Verdict.PASS
        if (destination.isBlank()) return Verdict.UNKNOWN
        return if (TextMatch.anyMatch(destination.lowercase(), keywords)) Verdict.PASS else Verdict.FAIL
    }

    /** Blacklist: tidak boleh cocok satu pun kata kunci. */
    fun isAddressNotBlacklisted(destination: String, s: AppSettings): Verdict {
        if (!s.addressBlacklistFilter) return Verdict.PASS
        val keywords = keywordsOf(s.addressBlacklist)
        if (keywords.isEmpty()) return Verdict.PASS
        if (destination.isBlank()) return Verdict.UNKNOWN
        return if (TextMatch.anyMatch(destination.lowercase(), keywords)) Verdict.FAIL else Verdict.PASS
    }

    fun isAuctionAllowed(s: AppSettings): Boolean = s.autoAuction

    fun isOfferHighestAllowed(s: AppSettings): Boolean = s.autoOfferHighest

    fun shouldProcessOrder(o: ScreenOrder, s: AppSettings): Decision {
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
            s.minPrice > s.maxPrice -> "Rentang harga tidak valid"
            o.priceRp != null && o.priceRp < s.minPrice -> "Harga di bawah minimum"
            else -> "Harga di atas maksimum"
        }
        check(isPriceInRange(o.priceRp, s), priceMsg, "Harga tidak terbaca")
        check(isDistanceAllowed(o.pickupDistanceM, s), "Jarak jemput terlalu jauh", "Jarak jemput tidak terbaca")
        check(isRatingAllowed(o.rating, s), "Rating terlalu rendah", "Rating tidak terbaca")
        check(isOrderTypeAllowed(o.type, s), "Order kurir tidak diizinkan", "Jenis order tidak teridentifikasi")
        check(isAddressAllowed(o.destinationText, s), "Tujuan tidak ada di whitelist", "Alamat tujuan tidak terbaca")
        check(isAddressNotBlacklisted(o.destinationText, s), "Tujuan masuk blacklist", "Alamat tujuan tidak terbaca")

        return when {
            fails.isNotEmpty() -> Decision(OrderStatus.REJECTED, fails.joinToString("; "))
            unknowns.isNotEmpty() -> Decision(OrderStatus.UNREADABLE, "DATA TIDAK TERBACA: " + unknowns.joinToString("; "))
            else -> Decision(OrderStatus.PASSED, "Memenuhi semua filter")
        }
    }
}
