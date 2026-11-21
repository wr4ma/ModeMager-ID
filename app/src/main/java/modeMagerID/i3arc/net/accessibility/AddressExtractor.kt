package modeMagerID.i3arc.net.accessibility

/**
 * Menentukan teks ALAMAT TUJUAN dari node-node sebuah order.
 *
 * Aturan: kumpulkan node yang "mirip alamat" (teks cukup panjang, bukan harga/jarak/rating/tombol),
 * lalu ambil yang posisinya PALING BAWAH di layar. Di kartu order inDrive, alamat jemput tampil di
 * atas alamat tujuan.
 */
object AddressExtractor {

    private val uiPhrases = listOf(
        "terima dengan harga", "tawarkan", "permintaan", "lihat ", "kurir", "pengiriman",
        "transportasi", "menit", "tawar", "batal", "tolak", "lewati", "saldo", "pendapatan",
        "isi ulang", "bonus", "rating"
    )

    fun isAddressLike(text: String): Boolean {
        val t = text.trim()
        if (t.length < 10) return false
        if (!t.any { it.isLetter() }) return false
        if (OrderParser.isPriceText(t) || OrderParser.isPickupDistanceText(t)) return false
        if (OrderParser.parseRating(t) != null) return false
        val low = t.lowercase()
        return uiPhrases.none { low.contains(it) }
    }

    /** @param belowTop jika diisi, hanya node yang berada di ATAS garis ini (mis. di atas tombol Terima). */
    fun destination(items: List<NodeItem>, belowTop: Int? = null): String {
        // Nama penumpang biasanya sebaris dengan rating (mis. "4.42 (66)"): jangan dianggap alamat.
        val ratingRows = items.filter { OrderParser.parseRating(it.text) != null }.map { it.bounds }
        val candidates = items.filter { item ->
            isAddressLike(item.text) &&
                (belowTop == null || item.bounds.top < belowTop) &&
                ratingRows.none { r -> item.bounds.top < r.bottom && item.bounds.bottom > r.top }
        }
        return candidates.maxByOrNull { it.bounds.top }?.text?.trim() ?: ""
    }
}
