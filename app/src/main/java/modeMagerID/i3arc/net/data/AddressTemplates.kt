package modeMagerID.i3arc.net.data

/** Template kata kunci alamat per wilayah, dipakai di Whitelist dan Blacklist. */
data class AddressTemplate(val name: String, val keywords: List<String>)

object AddressTemplates {

    val all: List<AddressTemplate> = listOf(
        AddressTemplate(
            "Cimahi",
            listOf(
                "cimahi", "kota cimahi", "cibabat", "cipageran", "citeureup", "pasirkaliki",
                "setiamanah", "karangmekar", "cigugur tengah", "leuwigajah", "melong",
                "cibeber", "baros", "cimindi"
            )
        ),
        AddressTemplate(
            "Kabupaten Bandung Barat",
            listOf(
                "bandung barat", "kbb", "batujajar", "cihampelas", "cikalongwetan", "cipatat",
                "cipeundeuy", "cisarua", "gununghalu", "lembang", "ngamprah", "padalarang",
                "parongpong", "rongga", "saguling", "sindangkerta", "cililin", "cipongkor",
                "kota baru parahyangan"
            )
        ),
        AddressTemplate(
            "Kota Bandung",
            listOf(
                "kota bandung", "bandung kulon", "babakan ciparay", "bojongloa", "astanaanyar",
                "regol", "lengkong", "bandung kidul", "buahbatu", "buah batu", "rancasari",
                "gedebage", "cibiru", "panyileukan", "ujungberung", "cinambo", "arcamanik",
                "antapani", "mandalajati", "kiaracondong", "batununggal", "sumur bandung",
                "andir", "cicendo", "bandung wetan", "cibeunying", "coblong", "sukajadi",
                "sukasari", "cidadap", "dago", "kopo", "pasteur", "braga", "cicadas"
            )
        ),
        AddressTemplate(
            "Bandung Timur",
            listOf(
                "bandung timur", "arcamanik", "antapani", "mandalajati", "ujungberung",
                "cinambo", "panyileukan", "cibiru", "gedebage", "kiaracondong", "cicaheum",
                "cisaranten", "sukamiskin", "cipadung"
            )
        ),
        AddressTemplate(
            "Kabupaten Bandung",
            listOf(
                "kabupaten bandung", "arjasari", "baleendah", "banjaran", "bojongsoang",
                "cangkuang", "cicalengka", "cikancung", "cilengkrang", "cileunyi", "cimaung",
                "cimenyan", "ciparay", "ciwidey", "dayeuhkolot", "ibun", "katapang",
                "kertasari", "kutawaringin", "majalaya", "margaasih", "margahayu", "nagreg",
                "pacet", "pameungpeuk", "pangalengan", "paseh", "pasirjambu", "rancabali",
                "rancaekek", "solokanjeruk", "soreang"
            )
        )
    )

    fun parse(text: String): List<String> =
        text.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }

    fun count(text: String): Int = parse(text).distinctBy { it.lowercase() }.size

    fun preview(text: String, limit: Int = 3): String {
        val items = parse(text).distinctBy { it.lowercase() }
        if (items.isEmpty()) return ""
        val head = items.take(limit).joinToString(", ")
        return if (items.size > limit) "$head +${items.size - limit}" else head
    }

    /** Gabungkan kata kunci template ke isi yang sudah ada, tanpa duplikat. */
    fun merge(existing: String, template: AddressTemplate): String {
        val seen = HashSet<String>()
        val out = ArrayList<String>()
        for (k in parse(existing) + template.keywords) {
            if (seen.add(k.lowercase())) out.add(k)
        }
        return out.joinToString(", ")
    }
}
