package modeMagerID.i3arc.net.filter

object TextMatch {

    /**
     * True jika [keyword] muncul di [haystack] dan diawali batas kata.
     * Contoh: "andir" TIDAK cocok dengan "Bank Mandiri", tapi "cimahi" cocok dengan "Cimahi Utara".
     * Kedua argumen harus sudah huruf kecil.
     */
    fun startsAtWord(haystack: String, keyword: String): Boolean {
        if (keyword.isEmpty()) return false
        var from = 0
        while (true) {
            val idx = haystack.indexOf(keyword, from)
            if (idx < 0) return false
            if (idx == 0 || !haystack[idx - 1].isLetterOrDigit()) return true
            from = idx + 1
        }
    }

    fun anyMatch(haystack: String, keywords: List<String>): Boolean =
        keywords.any { startsAtWord(haystack, it) }
}
