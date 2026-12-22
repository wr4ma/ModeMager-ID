package modeMagerID.i3arc.net.accessibility

object OrderParser {

    private val distanceRegex =
        Regex("^~?\\s*(\\d+(?:[.,]\\d+)?)\\s*(km|m)\$", RegexOption.IGNORE_CASE)
    private val priceRegex = Regex("(?:Rp|IDR)\\s?\\.?\\s?(\\d[\\d.,]*)", RegexOption.IGNORE_CASE)
    private val priceOnlyRegex = Regex("^(?:Rp|IDR)\\s?\\.?\\s?\\d[\\d.,]*\$", RegexOption.IGNORE_CASE)
    private val ratingRegex = Regex("(\\d[.,]\\d{1,2})\\s*\\(\\s*(\\d+)\\s*\\)")

    /** "~6,2 km" -> 6200, "850 m" -> 850. Null jika bukan jarak. */
    fun parseDistanceM(text: String): Int? {
        val m = distanceRegex.find(text.trim()) ?: return null
        val num = m.groupValues[1]
        val unit = m.groupValues[2].lowercase()
        return if (unit == "km") {
            val d = num.replace(',', '.').toDoubleOrNull() ?: return null
            Math.round(d * 1000).toInt()
        } else {
            num.filter { it.isDigit() }.toIntOrNull()
        }
    }

    /** Hanya teks berawalan "~" yang dianggap jarak penjemputan. */
    fun isPickupDistanceText(text: String): Boolean {
        val t = text.trim()
        return t.startsWith("~") && parseDistanceM(t) != null
    }

    /** "Rp13.800" atau "Terima dengan harga Rp13.800" -> 13800 */
    fun parsePriceRp(text: String): Int? {
        val m = priceRegex.find(text) ?: return null
        return m.groupValues[1].filter { it.isDigit() }.toIntOrNull()
    }

    fun isPriceText(text: String): Boolean = priceOnlyRegex.matches(text.trim())

    /** Mengenali teks tombol terima order pada layar detail/lelang inDrive. */
    fun isAcceptButtonText(text: String): Boolean {
        val low = text.trim().lowercase()
        if (low.isEmpty() || low.length > 64) return false
        if (low.contains("terima kasih") || low.contains("diterima") || low.contains("penerimaan")) {
            return false
        }
        return low.startsWith("terima dengan harga") ||
            low.startsWith("terima dengan tarif") ||
            low.startsWith("terima untuk") ||
            low.startsWith("terima pesanan") ||
            low.startsWith("terima order") ||
            low == "terima" ||
            low.startsWith("terima rp") ||
            low.startsWith("terima idr") ||
            low == "accept" ||
            low.startsWith("accept for") ||
            low.startsWith("accept rp")
    }

    /** "4.42 (66)" -> (4.42, 66). Null jika tidak ditemukan. */
    fun parseRating(text: String): Pair<Double, Int>? {
        val m = ratingRegex.find(text) ?: return null
        val rating = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val reviews = m.groupValues[2].toIntOrNull() ?: return null
        if (rating < 0.0 || rating > 5.0) return null
        return Pair(rating, reviews)
    }
}
