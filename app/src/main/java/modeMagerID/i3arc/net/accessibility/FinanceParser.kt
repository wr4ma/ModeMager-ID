package modeMagerID.i3arc.net.accessibility

import android.graphics.Rect
import modeMagerID.i3arc.net.filter.TextMatch

data class FinanceItem(val text: String, val bounds: Rect)

/**
 * Membaca "Saldo" dan "Pendapatan" dari teks layar inDrive.
 *
 * Prinsip (supaya tidak salah baca):
 * 1. Label harus benar-benar label ("Saldo dompet"), bukan kalimat ("Saldo kurang. Tambah dana").
 * 2. Nominal hanya dicari di dalam GRUP KECIL yang satu induk dengan label, bukan di seluruh layar.
 * 3. Nominal harus menempel pada label: tepat di atas, tepat di bawah (rata kiri), atau di sebelah kanan.
 * 4. Nominal yang didahului "Gol:" / "Target:" dst. diabaikan.
 */
object FinanceParser {

    private val moneyRegex = Regex("([-−–])?Rp\\s?\\.?\\s?(\\d[\\d.,]*)")
    private val moneyOnlyRegex = Regex("^([-−–])?\\s?Rp\\s?\\.?\\s?\\d[\\d.,]*$")
    private val decimalTail = Regex("[.,]\\d{1,2}$")

    private const val MAX_LABEL_LENGTH = 40

    // Kalimat yang memuat kata "saldo"/"pendapatan" tetapi bukan label angka.
    private val notLabelWords = listOf(
        "kurang", "tambah", "isi ulang", "tidak cukup", "habis", "rendah", "top up", "topup",
        "minimum", "batas", "lihat", "riwayat", "cara", "bantuan", "notifikasi"
    )

    // Teks di kiri nominal yang menandakan nominal itu BUKAN saldo/pendapatan (mis. "Gol: Rp100,000").
    private val ignoreLeftOf = setOf("gol", "target", "maks", "maksimum", "bonus", "minimum")

    /** "Rp125.000" -> 125000, "-Rp5.000" -> -5000, "Rp1.250.000,00" -> 1250000. */
    fun parseMoney(text: String): Long? {
        val m = moneyRegex.find(text) ?: return null
        var num = m.groupValues[2].trimEnd('.', ',')
        num = num.replace(decimalTail, "")
        val digits = num.filter { it.isDigit() }
        if (digits.isEmpty() || digits.length > 12) return null
        val v = digits.toLongOrNull() ?: return null
        return if (m.groupValues[1].isNotEmpty()) -v else v
    }

    fun keywordList(text: String): List<String> =
        text.split(",", "\n").map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    // Spasi khusus (NBSP, narrow NBSP) dan penanda arah teks sering dipakai pada format mata uang.
    fun normalize(text: String): String =
        text.replace('\u00A0', ' ').replace('\u202F', ' ').replace('\u2007', ' ')
            .replace("\u200E", "").replace("\u200F", "")

    /** Apakah teks ini sebuah LABEL (bukan kalimat) untuk salah satu kata kunci. Teks sudah dinormalisasi. */
    fun isLabel(text: String, keys: List<String>): Boolean {
        if (text.length > MAX_LABEL_LENGTH && parseMoney(text) == null) return false
        val low = text.lowercase()
        if (!TextMatch.anyMatch(low, keys)) return false
        return notLabelWords.none { low.contains(it) }
    }

    // Buang nominal dari teks label: "Saldo: Rp1.000" -> "Saldo", "Rp6.531,26 Saldo dompet" -> "Saldo dompet"
    fun cleanLabel(text: String): String {
        val m = moneyRegex.find(text)
        val base = when {
            m == null -> text
            m.range.first > 0 -> text.substring(0, m.range.first)
            else -> text.replace(moneyRegex, " ")
        }
        return base.replace(Regex("\\s+"), " ").trim().trim(':', '-', '–', ' ').take(28)
    }

    /**
     * Nominal milik label pada indeks [i] di dalam [items] (satu grup kecil, teks sudah dinormalisasi).
     * Mengembalikan null bila tidak ada nominal yang menempel pada label.
     */
    fun amountFor(items: List<FinanceItem>, i: Int, density: Float): Long? {
        // 1) nominal ada di teks label itu sendiri
        val inline = parseMoney(items[i].text)
        if (inline != null) return inline

        // 2) nominal terdekat yang menempel: di atas, di bawah (rata kiri), atau di sebelah kanan
        val label = items[i].bounds
        val rowTol = maxOf(label.height(), (12 * density).toInt())
        val belowGap = (28 * density).toInt()
        val aboveGap = (36 * density).toInt()
        val alignTol = (56 * density).toInt()

        var best: Long? = null
        var bestDist = Int.MAX_VALUE

        for (j in items.indices) {
            if (j == i) continue
            val cand = items[j]
            if (!moneyOnlyRegex.matches(cand.text.trim())) continue
            val b = cand.bounds
            val aligned = Math.abs(b.left - label.left) <= alignTol
            val below = aligned && b.top >= label.bottom - rowTol / 2 && (b.top - label.bottom) <= belowGap
            val above = aligned && b.bottom <= label.top + rowTol / 2 && (label.top - b.bottom) <= aboveGap
            val beside = Math.abs(b.centerY() - label.centerY()) <= rowTol / 2 && b.left >= label.right - 8
            if (!below && !above && !beside) continue
            if (hasIgnoredNeighbor(items, j)) continue

            val dist = Math.abs(b.centerY() - label.centerY()) + Math.abs(b.left - label.left) / 4
            if (dist < bestDist) {
                val v = parseMoney(cand.text) ?: continue
                bestDist = dist
                best = v
            }
        }
        return best
    }

    // "Gol:" + "Rp100,000" dalam satu baris: nominal itu target, bukan pendapatan.
    private fun hasIgnoredNeighbor(items: List<FinanceItem>, j: Int): Boolean {
        val b = items[j].bounds
        for (k in items.indices) {
            if (k == j) continue
            val o = items[k].bounds
            val sameRow = Math.abs(o.centerY() - b.centerY()) <= maxOf(b.height() / 2, 1)
            if (!sameRow || o.right > b.left + 4) continue
            val t = items[k].text.lowercase().trim().trimEnd(':').trim()
            if (t in ignoreLeftOf) return true
        }
        return false
    }
}
