package modeMagerID.i3arc.net.data

/** Satu pembacaan angka dari layar: label asli di layar + nominalnya. */
data class FinanceReading(val label: String, val amount: Long)

data class FinanceSnapshot(
    val balance: Long? = null,
    val balanceLabel: String = "",
    val earnings: Long? = null,
    val earningsLabel: String = "",
    val updatedAt: Long = 0L
)

/** 125000 -> "Rp125.000", -5000 -> "-Rp5.000" */
fun formatMoney(value: Long): String {
    val neg = value < 0
    val digits = Math.abs(value).toString()
    val sb = StringBuilder()
    digits.reversed().forEachIndexed { i, ch ->
        if (i > 0 && i % 3 == 0) sb.append('.')
        sb.append(ch)
    }
    return (if (neg) "-" else "") + "Rp" + sb.reverse().toString()
}
