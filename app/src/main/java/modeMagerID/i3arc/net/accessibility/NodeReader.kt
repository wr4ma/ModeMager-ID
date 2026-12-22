package modeMagerID.i3arc.net.accessibility

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NodeItem(
    val node: AccessibilityNodeInfo,
    val text: String,
    val bounds: Rect,
    val viewId: String = "",
    val isVisible: Boolean = true
)

object NodeReader {

    private const val MAX_ITEMS = 550
    private const val MAX_DEPTH = 50

    fun shortViewId(node: AccessibilityNodeInfo): String =
        (node.viewIdResourceName ?: "").substringAfterLast('/')

    fun textOf(node: AccessibilityNodeInfo): String {
        val t = node.text?.toString()
        if (!t.isNullOrBlank()) return t.trim()
        val d = node.contentDescription?.toString()
        if (!d.isNullOrBlank()) return d.trim()
        return ""
    }

    /**
     * Kumpulkan node bertulisan dari pohon aksesibilitas.
     * Jika [includeOffscreen] = true (dipakai pada jendela detail/lelang), node yang terpotong
     * di bawah batas Split Screen tetap dikumpulkan agar tombol tawaran tetap bisa diklik.
     */
    fun collect(
        node: AccessibilityNodeInfo,
        out: MutableList<NodeItem>,
        screenW: Int = Int.MAX_VALUE,
        screenH: Int = Int.MAX_VALUE,
        depth: Int = 0,
        includeOffscreen: Boolean = false
    ) {
        if (out.size >= MAX_ITEMS || depth > MAX_DEPTH) return
        val r = Rect()
        node.getBoundsInScreen(r)
        val hasBox = r.width() > 0 && r.height() > 0
        if (!includeOffscreen && hasBox && screenW != Int.MAX_VALUE && screenH != Int.MAX_VALUE) {
            if (r.right <= 0 || r.left >= screenW || r.bottom <= 0 || r.top >= screenH) return
        }
        val t = textOf(node)
        if (t.isNotEmpty() && (includeOffscreen || hasBox || node.isVisibleToUser)) {
            out.add(NodeItem(node, t, r, shortViewId(node), node.isVisibleToUser))
        }
        for (i in 0 until node.childCount) {
            val c = node.getChild(i) ?: continue
            collect(c, out, screenW, screenH, depth + 1, includeOffscreen)
        }
    }

    /** Gabungkan seluruh teks di dalam satu subtree (misal tombol yang terdiri dari beberapa TextView). */
    fun combinedSubtreeText(node: AccessibilityNodeInfo, maxDepth: Int = 8): String {
        val parts = ArrayList<String>()
        fun walk(n: AccessibilityNodeInfo, d: Int) {
            if (d > maxDepth || parts.size >= 14) return
            val t = textOf(n)
            if (t.isNotEmpty() && (parts.isEmpty() || parts.last() != t)) {
                parts.add(t)
            }
            for (i in 0 until n.childCount) {
                val c = n.getChild(i) ?: continue
                walk(c, d + 1)
            }
        }
        walk(node, 0)
        return parts.joinToString(" ").trim()
    }

    /** Semua teks dalam subtree sebuah node. */
    fun subtreeTexts(node: AccessibilityNodeInfo): List<String> {
        val items = ArrayList<NodeItem>()
        collect(node, items)
        return items.map { it.text }
    }

    /** Teks diagnostik ringkas untuk Node Inspector di Home. */
    fun dump(root: AccessibilityNodeInfo): String {
        val sb = StringBuilder()
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        sb.append("Dibaca pukul ").append(time).append('\n')
        var lines = 0

        fun walk(n: AccessibilityNodeInfo, depth: Int) {
            if (lines >= 150 || depth > MAX_DEPTH) return
            val t = n.text?.toString() ?: ""
            val d = n.contentDescription?.toString() ?: ""
            if (t.isNotEmpty() || d.isNotEmpty() || n.isClickable) {
                val r = Rect()
                n.getBoundsInScreen(r)
                val cls = (n.className?.toString() ?: "").substringAfterLast('.')
                sb.append("  ".repeat(minOf(depth, 8)))
                sb.append(cls)
                if (t.isNotEmpty()) sb.append(" t=\"").append(t.take(60)).append('"')
                if (d.isNotEmpty()) sb.append(" d=\"").append(d.take(60)).append('"')
                if (n.isClickable) sb.append(" [klik]")
                sb.append(" ").append(r.left).append(',').append(r.top)
                sb.append('-').append(r.right).append(',').append(r.bottom)
                sb.append('\n')
                lines++
            }
            for (i in 0 until n.childCount) {
                val c = n.getChild(i) ?: continue
                walk(c, depth + 1)
            }
        }

        walk(root, 0)
        return sb.toString()
    }

    /** Dump lengkap seluruh jendela inDrive (termasuk viewId & visibilitas) untuk Mode Debug. */
    fun dumpDetailed(roots: List<AccessibilityNodeInfo>): String {
        val sb = StringBuilder()
        sb.append("=== NODE TREE INDRIVE (${roots.size} window) ===\n")
        var totalLines = 0

        for ((wIdx, root) in roots.withIndex()) {
            sb.append("--- Window #").append(wIdx).append(" ---\n")
            fun walk(n: AccessibilityNodeInfo, depth: Int) {
                if (totalLines >= 380 || depth > MAX_DEPTH) return
                val t = n.text?.toString() ?: ""
                val d = n.contentDescription?.toString() ?: ""
                val vid = shortViewId(n)
                if (t.isNotEmpty() || d.isNotEmpty() || vid.isNotEmpty() || n.isClickable) {
                    val r = Rect()
                    n.getBoundsInScreen(r)
                    val cls = (n.className?.toString() ?: "").substringAfterLast('.')
                    sb.append("  ".repeat(minOf(depth, 10)))
                    sb.append(cls)
                    if (vid.isNotEmpty()) sb.append('#').append(vid)
                    if (t.isNotEmpty()) sb.append(" t=\"").append(t.replace('\n', ' ').take(80)).append('"')
                    if (d.isNotEmpty()) sb.append(" d=\"").append(d.replace('\n', ' ').take(80)).append('"')
                    if (n.isClickable) sb.append(" [klik]")
                    if (!n.isVisibleToUser) sb.append(" [hid]")
                    sb.append(" (").append(r.left).append(',').append(r.top)
                    sb.append('-').append(r.right).append(',').append(r.bottom).append(')')
                    sb.append('\n')
                    totalLines++
                }
                for (i in 0 until n.childCount) {
                    val c = n.getChild(i) ?: continue
                    walk(c, depth + 1)
                }
            }
            walk(root, 0)
        }
        return sb.toString()
    }
}
