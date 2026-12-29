package modeMagerID.i3arc.net.accessibility

object OrderParser {

    // Awalan jarak penjemputan di inDrive: "-5,6 km", "–5,6 km", "—5,6 km", "~5,6 km", "≈5,6 km"
    private val prefixChars = setOf('~', '≈', '-', '–', '—')

    // Mendukung format: "-5,6 km", "~4,7 km", "~ 6.2 km", "6,2 km", "850 m", "-2,4 km (5 mnt)", "2,4 km • 6 mnt"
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
    private val priceOnlyRegex = Regex("^[+]?\\s*(?:Rp|IDR)\\s?\\.?\\s?\\d[\\d.,]*\$", RegexOption.IGNORE_CASE)
    private val ratingRegex = Regex("(\\d[.,]\\d{1,2})\\s*\\(\\s*(\\d+)\\s*\\)")

    private fun hasDistancePrefix(t: String): Boolean =
        t.isNotEmpty() && prefixChars.contains(t[0])

    /** "-5,6 km", "~4,7 km", "850 m", atau "2,4 km • 5 mnt" -> meter. Null jika bukan jarak. */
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
            if (d < 0.0 || d > 500.0) return null
            Math.round(d * 1000).toInt()
        } else {
            val meters = rawNum.filter { it.isDigit() }.toIntOrNull() ?: return null
            if (meters < 0 || meters > 500_000) return null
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
     * 1) Prioritaskan viewId resmi inDrive (`order_info_stage_textview_distance`).
     * 2) Prioritaskan node berawalan "-", "–", "~", atau "≈".
     * 3) Ambil indikator jarak paling atas di kartu/layar.
     */
    fun findPickupDistanceM(items: List<NodeItem>): Int? {
        val byId = items.firstNotNullOfOrNull { item ->
            if (item.viewId.contains("distance", ignoreCase = true)) {
                parseDistanceM(item.text)
            } else {
                null
            }
        }
        if (byId != null) return byId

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

    /** "Rp14.000" atau "Terima untuk Rp14.000" -> 14000 */
    fun parsePriceRp(text: String): Int? {
        val m = priceRegex.find(text) ?: return null
        return m.groupValues[1].filter { it.isDigit() }.toIntOrNull()
    }

    fun isPriceText(text: String): Boolean = priceOnlyRegex.matches(text.trim())

    /** Mengenali teks tombol terima order pada layar detail/lelang inDrive. */
    fun isAcceptButtonText(text: String): Boolean {
        val low = text.trim().lowercase()
        if (low.isEmpty() || low.length > 72) return false
        if (low.contains("terima kasih") ||
            low.contains("diterima") ||
            low.contains("penerimaan") ||
            low.contains("accept qris")
        ) {
            return false
        }
        return low == "terima" ||
            low.startsWith("terima untuk") ||
            low.startsWith("terima dengan") ||
            low.startsWith("terima permintaan") ||
            low.startsWith("terima pesanan") ||
            low.startsWith("terima order") ||
            low.startsWith("terima tawaran") ||
            low.startsWith("terima rp") ||
            low.startsWith("terima idr") ||
            low.startsWith("ambil order") ||
            low.startsWith("ambil pesanan") ||
            low == "accept" ||
            low.startsWith("accept for") ||
            low.startsWith("accept order") ||
            low.startsWith("accept request") ||
            low.startsWith("accept rp")
    }

    /** Mengenali tombol kirim tawaran pada alur penawaran 2-langkah inDrive. */
    fun isSubmitOfferButtonText(text: String): Boolean {
        val low = text.trim().lowercase()
        if (low.isEmpty() || low.length > 72) return false
        if (low.contains("tawarkan ongkos anda") || low.contains("tawarkan harga anda")) return false
        return low == "tawarkan" ||
            low.startsWith("tawarkan rp") ||
            low.startsWith("tawarkan idr") ||
            low.startsWith("tawarkan untuk") ||
            low.startsWith("tawarkan dengan") ||
            low.startsWith("kirim tawaran") ||
            low == "offer" ||
            low.startsWith("offer rp") ||
            low.startsWith("send offer")
    }

    /** Mengenali tombol lewati/tolak tawaran pada jendela detail/lelang inDrive. */
    fun isSkipOfferButtonText(text: String): Boolean {
        val low = text.trim().lowercase()
        if (low.isEmpty() || low.length > 50) return false
        return low == "lewati tawaran" ||
            low.startsWith("lewati tawaran") ||
            low == "lewati" ||
            low == "tolak tawaran" ||
            low == "skip offer" ||
            low.startsWith("skip offer") ||
            low == "skip" ||
            low == "decline" ||
            low == "decline offer"
    }

    /** "4.91 (994)" -> (4.91, 994). Null jika tidak ditemukan. */
    fun parseRating(text: String): Pair<Double, Int>? {
        val m = ratingRegex.find(text) ?: return null
        val rating = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val reviews = m.groupValues[2].toIntOrNull() ?: return null
        if (rating < 0.0 || rating > 5.0) return null
        return Pair(rating, reviews)
    }
}
