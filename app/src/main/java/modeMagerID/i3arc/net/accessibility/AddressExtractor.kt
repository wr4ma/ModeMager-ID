package modeMagerID.i3arc.net.accessibility

/**
 * Menentukan teks ALAMAT TUJUAN dari node-node sebuah order.
 */
object AddressExtractor {

    private val uiPhrases = listOf(
        "terima", "accept", "tawarkan", "permintaan", "lihat ", "kurir", "pengiriman",
        "transportasi", "menit", "tawar", "batal", "tolak", "lewati", "bonus", "rating",
        "perbaiki masalah", "learn how", "qris", "baru saja", "adukan", "sembunyikan", "pilih di peta"
    )

    fun isAddressLike(text: String): Boolean {
        val t = text.trim()
        if (t.length < 8) return false
        if (!t.any { it.isLetter() }) return false
        if (OrderParser.isPriceText(t) || OrderParser.isPickupDistanceText(t)) return false
        if (OrderParser.parseRating(t) != null) return false
        val low = t.lowercase()
        return uiPhrases.none { low.contains(it) }
    }

    /** @param belowTop jika diisi, hanya node yang berada di ATAS garis ini (mis. di atas tombol Terima). */
    fun destination(items: List<NodeItem>, belowTop: Int? = null): String {
        // 1. Prioritas utama: viewId resmi inDrive untuk alamat tujuan
        val byToId = items.firstOrNull { item ->
            (belowTop == null || item.bounds.top < belowTop) &&
                (item.viewId.contains("to_address", ignoreCase = true) ||
                    item.viewId.contains("destination", ignoreCase = true) ||
                    item.viewId.contains("dropoff", ignoreCase = true)) &&
                item.text.isNotBlank()
        }
        if (byToId != null) return byToId.text.trim()

        // 2. Fallback posisi geometris (abaikan from_address / pickup dan baris rating)
        val ratingRows = items.filter { OrderParser.parseRating(it.text) != null }.map { it.bounds }
        val candidates = items.filter { item ->
            !item.viewId.contains("from_address", ignoreCase = true) &&
                !item.viewId.contains("pickup", ignoreCase = true) &&
                !item.viewId.contains("name", ignoreCase = true) &&
                isAddressLike(item.text) &&
                (belowTop == null || item.bounds.top < belowTop) &&
                ratingRows.none { r -> item.bounds.top < r.bottom && item.bounds.bottom > r.top }
        }
        return candidates.maxByOrNull { it.bounds.top }?.text?.trim() ?: ""
    }
}
