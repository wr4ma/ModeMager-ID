package modeMagerID.i3arc.net.accessibility

import android.graphics.Rect
import modeMagerID.i3arc.net.data.FinanceReading
import modeMagerID.i3arc.net.filter.TextMatch

data class FinanceItem(val text: String, val bounds: Rect)

data class FinanceResult(val balance: FinanceReading?, val earnings: FinanceReading?)

/**
 * Membaca "Saldo" dan "Pendapatan" dari teks layar inDrive.
 * Mencari label (kata kunci dapat diubah di Pengaturan), lalu nominal Rp di label yang sama
 * atau di node terdekat (sebaris / tepat di bawahnya).
 */
object FinanceParser {

    private val moneyRegex = Regex("([-−–])?Rp\\s?\\.?\\s?(\\d[\\d.,]*)")
    private val moneyOnlyRegex = Regex("^([-−–])?\\s?Rp\\s?\\.?\\s?\\d[\\d.,]*$")
    private val decimalTail = Regex("[.,]\\d{1,2}$")

    private const val MAX_LABEL_LENGTH = 48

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
    private fun normalize(text: String): String =
        text.replace('\u00A0', ' ').replace('\u202F', ' ').replace('\u2007', ' ')
            .replace("\u200E", "").replace("\u200F", "")

    fun scan(
        rawItems: List<FinanceItem>,
        balanceKeys: List<String>,
        earningsKeys: List<String>,
        density: Float
    ): FinanceResult {
        val items = rawItems.map { FinanceItem(normalize(it.text), it.bounds) }
        var balance: FinanceReading? = null
        var earnings: FinanceReading? = null

        for (i in items.indices) {
            if (balance != null && earnings != null) break
            val text = items[i].text
            if (text.length > MAX_LABEL_LENGTH && parseMoney(text) == null) continue
            val low = text.lowercase()
            val isBalance = balance == null && TextMatch.anyMatch(low, balanceKeys)
            val isEarnings = earnings == null && TextMatch.anyMatch(low, earningsKeys)
            if (!isBalance && !isEarnings) continue

            val amount = amountFor(items, i, density) ?: continue
            val reading = FinanceReading(cleanLabel(text), amount)
            if (isBalance) balance = reading else earnings = reading
        }
        return FinanceResult(balance, earnings)
    }

    // Buang nominal dari teks label: "Saldo: Rp1.000" -> "Saldo", "Rp6.531,26 Saldo dompet" -> "Saldo dompet"
    private fun cleanLabel(text: String): String {
        val m = moneyRegex.find(text)
        val base = when {
            m == null -> text
            m.range.first > 0 -> text.substring(0, m.range.first)
            else -> text.replace(moneyRegex, " ")
        }
        return base.replace(Regex("\\s+"), " ").trim().trim(':', '-', '–', ' ').take(28)
    }

    private fun amountFor(items: List<FinanceItem>, i: Int, density: Float): Long? {
        // 1) nominal ada di teks label itu sendiri
        val inline = parseMoney(items[i].text)
        if (inline != null) return inline

        // 2) cari node nominal terdekat: sebaris, atau tepat di bawah label
        val label = items[i].bounds
        val rowTol = maxOf(label.height(), (12 * density).toInt())
        val maxGap = (52 * density).toInt()
        val aboveGap = (36 * density).toInt()
        val alignTol = (56 * density).toInt()

        var best: Long? = null
        var bestDist = Int.MAX_VALUE

        val from = maxOf(0, i - 5)
        val to = minOf(items.size - 1, i + 5)
        for (j in from..to) {
            if (j == i) continue
            val cand = items[j]
            if (!moneyOnlyRegex.matches(cand.text.trim())) continue
            val b = cand.bounds
            val sameRow = Math.abs(b.centerY() - label.centerY()) <= rowTol
            val below = j > i && b.top >= label.bottom - rowTol / 2 && (b.top - label.bottom) <= maxGap
            // Nominal tepat di atas label dan rata kiri (mis. "Rp6.531,26" lalu "Saldo dompet").
            val above = b.bottom <= label.top + rowTol / 2 &&
                (label.top - b.bottom) <= aboveGap &&
                Math.abs(b.left - label.left) <= alignTol
            if (!sameRow && !below && !above) continue
            val dist = Math.abs(b.centerY() - label.centerY()) + Math.abs(b.left - label.left) / 4
            if (dist < bestDist) {
                val v = parseMoney(cand.text) ?: continue
                bestDist = dist
                best = v
            }
        }
        return best
    }
}
