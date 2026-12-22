package modeMagerID.i3arc.net.accessibility

object OrderParser {

    // Awalan jarak penjemputan di inDrive: "-5,6 km", "–5,6 km", "—5,6 km", "~5,6 km", "≈5,6 km"
    private val prefixChars = setOf('~', '≈', '-', '–', '—')

    // Mendukung format: "-5,6 km", "~6,2 km", "~ 6.2 km", "6,2 km", "850 m", "-2,4 km (5 mnt)", "2,4 km • 6 mnt"
    private val pureDistanceRegex = Regex(
        "^[~≈\\-–—]?\\s*(\\d+(?:[.,]\\d+)?)\\s*(km|meter|m)(?:\\s*[•·(].*)?\$",
        RegexOption.IGNORE_CASE
    )
    private val distanceTokenRegex = Regex(
        "(?:^|[\\s~≈\\-–—•·(])([~≈\\-–—]?\\s*\\d+(?:[.,]\\d+)?)\\s*(km|meter|m)(?![a-zA-Z])",
        RegexOption.IGNORE_CASE
    )
    private val streetKmRegex = Regex("\\b(?:jl|jalan|km)\\.?\\s*\\d+", RegexOption.IGNORE_CASE)

    private val priceRegex = Regex("(?:Rp|IDR)\\s?\\.?\\s?(\\d[\\d.,]*)", RegexOption.IGNORE_CASE)
    private val priceOnlyRegex = Regex("^(?:Rp|IDR)\\s?\\.?\\s?\\d[\\d.,]*\$", RegexOption.IGNORE_CASE)
    private val ratingRegex = Regex("(\\d[.,]\\d{1,2})\\s*\\(\\s*(\\d+)\\s*\\)")

    private fun hasDistancePrefix(t: String): Boolean =
        t.isNotEmpty() && prefixChars.contains(t[0])

    /** "-5,6 km", "~6,2 km", "850 m", atau "2,4 km • 5 mnt" -> meter. Null jika bukan jarak. */
    fun parseDistanceM(text: String): Int? {
        val t = text.trim()
        if (t.isEmpty() || t.length > 48) return null
        val prefixed = hasDistancePrefix(t)
        if (!prefixed && streetKmRegex.containsMatchIn(t)) return null

        val m = pureDistanceRegex.find(t) ?: distanceTokenRegex.find(t) ?: return null
        val rawNum = m.groupValues[1]
            .trimStart('~', '≈', '-', '–', '—', ' ')
            .trim()
        val unit = m.groupValues[2].lowercase()
        return if (unit == "km") {
            val d = rawNum.replace(',', '.').toDoubleOrNull() ?: return null
            if (d <= 0.0 || d > 500.0) return null
            Math.round(d * 1000).toInt()
        } else {
            val meters = rawNum.filter { it.isDigit() }.toIntOrNull() ?: return null
            if (meters <= 0 || meters > 500_000) return null
            meters
        }
    }

    /** True jika teks merupakan jarak penjemputan eksplisit berawalan "-", "–", "~", atau "≈". */
    fun isExplicitPickupDistance(text: String): Boolean {
        val t = text.trim()
        return hasDistancePrefix(t) && parseDistanceM(t) != null
    }

    /** True jika teks merupakan indikator jarak (dengan atau tanpa awalan "-" / "~"). */
    fun isPickupDistanceText(text: String): Boolean {
        val t = text.trim()
        if (t.length > 36) return false
        return pureDistanceRegex.matches(t) && parseDistanceM(t) != null
    }

    /**
     * Ambil jarak penjemputan dari daftar node:
     * 1) Prioritaskan node berawalan "-", "–", "~", atau "≈" (jarak jemput eksplisit inDrive).
     * 2) Jika tidak ada awalan, ambil indikator jarak paling atas di kartu/layar.
     */
    fun findPickupDistanceM(items: List<NodeItem>): Int? {
        val explicit = items.firstNotNullOfOrNull { item ->
            if (isExplicitPickupDistance(item.text)) parseDistanceM(item.text) else null
        }
        if (explicit != null) return explicit

        val candidates = items.mapNotNull { item ->
            if (isPickupDistanceText(item.text)) {
                val m = parseDistanceM(item.text)
                if (m != null) Pair(item.bounds.top, m) else null
            } else {
                null
            }
        }
        return candidates.minByOrNull { it.first }?.second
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
