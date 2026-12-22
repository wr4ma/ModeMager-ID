package modeMagerID.i3arc.net.data

import org.json.JSONObject

enum class MapZoneType(val title: String, val hexColor: String) {
    WHITELIST("Radius Whitelist", "#00F0FF"),
    BLACKLIST("Radius Blacklist", "#FF4D6D"),
    HOME("Basecamp Arah Pulang", "#B8F22C")
}

data class MapZone(
    val enabled: Boolean = false,
    val lat: Double = -6.9175,
    val lng: Double = 107.6191,
    val radiusM: Int = 2500,
    val label: String = "",
    val cityHint: String = "Bandung",
    val configured: Boolean = false
) {
    fun toJson(): String {
        return JSONObject()
            .put("enabled", enabled)
            .put("lat", lat)
            .put("lng", lng)
            .put("radiusM", radiusM)
            .put("label", label)
            .put("cityHint", cityHint)
            .put("configured", configured)
            .toString()
    }

    companion object {
        fun fromJson(raw: String?, defaultRadiusM: Int = 2500): MapZone {
            if (raw.isNullOrBlank()) return MapZone(radiusM = defaultRadiusM)
            return try {
                val o = JSONObject(raw)
                MapZone(
                    enabled = o.optBoolean("enabled", false),
                    lat = o.optDouble("lat", -6.9175),
                    lng = o.optDouble("lng", 107.6191),
                    radiusM = o.optInt("radiusM", defaultRadiusM).coerceIn(200, 50_000),
                    label = o.optString("label", ""),
                    cityHint = o.optString("cityHint", "Bandung"),
                    configured = o.optBoolean("configured", false)
                )
            } catch (_: Exception) {
                MapZone(radiusM = defaultRadiusM)
            }
        }
    }
}
