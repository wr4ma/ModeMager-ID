package modeMagerID.i3arc.net.filter

import android.content.Context
import android.location.Address
import android.location.Geocoder
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import modeMagerID.i3arc.net.data.MapZone
import org.json.JSONArray
import org.json.JSONObject

sealed class ZoneCheckResult {
    data class Inside(val distanceM: Int) : ZoneCheckResult()
    data class Outside(val distanceM: Int) : ZoneCheckResult()
    data object Pending : ZoneCheckResult()
    data object Unresolved : ZoneCheckResult()
}

data class GeoPoint(val lat: Double, val lng: Double)

object GeoRadiusMatcher {

    private const val PREF_FILE = "modemager_geo_cache"
    private const val KEY_CACHE = "coord_cache_v1"
    private const val MAX_CACHE_ENTRIES = 600
    private const val NEGATIVE_TTL_MS = 120_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = ConcurrentHashMap<String, GeoPoint>()
    private val inFlight = ConcurrentHashMap<String, Long>()
    private val failedAt = ConcurrentHashMap<String, Long>()

    private var appContext: Context? = null

    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        loadCacheFromDisk(app)
    }

    private fun normalizeKey(address: String, cityHint: String): String {
        val cleanAddr = address.trim().lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
        val cleanCity = cityHint.trim().lowercase(Locale.ROOT)
        return "$cleanCity|$cleanAddr"
    }

    fun checkZone(destinationText: String, zone: MapZone): ZoneCheckResult {
        val raw = destinationText.trim()
        if (raw.isEmpty()) return ZoneCheckResult.Unresolved

        val key = normalizeKey(raw, zone.cityHint)
        val cached = cache[key]
        if (cached != null) {
            val dist = haversineMeters(cached.lat, cached.lng, zone.lat, zone.lng).toInt()
            return if (dist <= zone.radiusM) {
                ZoneCheckResult.Inside(dist)
            } else {
                ZoneCheckResult.Outside(dist)
            }
        }

        val failTime = failedAt[key]
        if (failTime != null && System.currentTimeMillis() - failTime < NEGATIVE_TTL_MS) {
            return ZoneCheckResult.Unresolved
        }

        triggerAsyncGeocode(key, raw, zone)
        return ZoneCheckResult.Pending
    }

    private fun triggerAsyncGeocode(key: String, rawAddress: String, zone: MapZone) {
        val ctx = appContext ?: return
        val now = System.currentTimeMillis()
        val existingStart = inFlight[key]
        if (existingStart != null && now - existingStart < 6000L) return
        inFlight[key] = now

        scope.launch {
            try {
                val resolved = geocodeAddressSync(ctx, rawAddress, zone)
                if (resolved != null) {
                    cache[key] = resolved
                    failedAt.remove(key)
                    saveCacheToDisk(ctx)
                } else {
                    failedAt[key] = System.currentTimeMillis()
                }
            } catch (_: Exception) {
                failedAt[key] = System.currentTimeMillis()
            } finally {
                inFlight.remove(key)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun geocodeAddressSync(context: Context, rawAddress: String, zone: MapZone): GeoPoint? {
        val hint = zone.cityHint.trim()
        val queries = ArrayList<String>()
        if (hint.isNotEmpty() && !rawAddress.contains(hint, ignoreCase = true)) {
            queries.add("$rawAddress, $hint, Indonesia")
        }
        queries.add("$rawAddress, Indonesia")

        if (Geocoder.isPresent()) {
            val geocoder = Geocoder(context, Locale("id", "ID"))
            for (q in queries) {
                val list: List<Address> = try {
                    geocoder.getFromLocationName(q, 5) ?: emptyList()
                } catch (_: Exception) {
                    emptyList()
                }
                if (list.isNotEmpty()) {
                    val best = list.minByOrNull { addr ->
                        haversineMeters(addr.latitude, addr.longitude, zone.lat, zone.lng)
                    }
                    if (best != null) {
                        return GeoPoint(best.latitude, best.longitude)
                    }
                }
            }
        }

        return searchNominatim(queries.first(), zone.lat, zone.lng)?.first
    }

    @Suppress("DEPRECATION")
    suspend fun searchLocation(
        context: Context,
        query: String,
        biasLat: Double,
        biasLng: Double
    ): Pair<GeoPoint, String>? = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext null
        val fullQuery = if (clean.contains("indonesia", ignoreCase = true)) clean else "$clean, Indonesia"

        if (Geocoder.isPresent()) {
            try {
                val geocoder = Geocoder(context, Locale("id", "ID"))
                val results = geocoder.getFromLocationName(fullQuery, 5)
                if (!results.isNullOrEmpty()) {
                    val best = results.minByOrNull {
                        haversineMeters(it.latitude, it.longitude, biasLat, biasLng)
                    }
                    if (best != null) {
                        val label = formatAddressLabel(best, clean)
                        return@withContext Pair(GeoPoint(best.latitude, best.longitude), label)
                    }
                }
            } catch (_: Exception) {
            }
        }

        searchNominatim(fullQuery, biasLat, biasLng)
    }

    private fun searchNominatim(query: String, biasLat: Double, biasLng: Double): Pair<GeoPoint, String>? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=5&countrycodes=id")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "ModeMagerID/1.3 (Android)")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            if (arr.length() == 0) return null
            var bestPoint: GeoPoint? = null
            var bestLabel = query
            var bestDist = Double.MAX_VALUE
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                val dist = haversineMeters(lat, lon, biasLat, biasLng)
                if (dist < bestDist) {
                    bestDist = dist
                    bestPoint = GeoPoint(lat, lon)
                    bestLabel = obj.optString("display_name", query)
                        .split(",")
                        .take(3)
                        .joinToString(",")
                        .trim()
                }
            }
            bestPoint?.let { Pair(it, bestLabel) }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    suspend fun reverseGeocodeInfo(
        context: Context,
        lat: Double,
        lng: Double
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val fallbackLabel = String.format(Locale.US, "%.5f, %.5f", lat, lng)
        if (!Geocoder.isPresent()) return@withContext Pair(fallbackLabel, "Bandung")
        try {
            val geocoder = Geocoder(context, Locale("id", "ID"))
            val list = geocoder.getFromLocation(lat, lng, 1) ?: return@withContext Pair(fallbackLabel, "Bandung")
            val addr = list.firstOrNull() ?: return@withContext Pair(fallbackLabel, "Bandung")
            val label = formatAddressLabel(addr, fallbackLabel)
            val city = (addr.subAdminArea ?: addr.locality ?: addr.adminArea ?: "Bandung")
                .replace("Kota ", "", ignoreCase = true)
                .replace("Kabupaten ", "", ignoreCase = true)
                .trim()
                .ifEmpty { "Bandung" }
            Pair(label, city)
        } catch (_: Exception) {
            Pair(fallbackLabel, "Bandung")
        }
    }

    private fun formatAddressLabel(addr: Address, fallback: String): String {
        val parts = listOfNotNull(
            addr.thoroughfare ?: addr.featureName,
            addr.subLocality,
            addr.locality ?: addr.subAdminArea
        ).map { it.trim() }.filter { it.isNotEmpty() && !it.equals("Unnamed Road", ignoreCase = true) }.distinct()
        return if (parts.isNotEmpty()) parts.take(3).joinToString(", ") else fallback
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2).pow(2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return r * c
    }

    fun cacheSize(): Int = cache.size

    fun clearCache() {
        cache.clear()
        failedAt.clear()
        appContext?.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)?.edit()?.remove(KEY_CACHE)?.apply()
    }

    private fun loadCacheFromDisk(context: Context) {
        try {
            val raw = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
                .getString(KEY_CACHE, null) ?: return
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val pair = obj.optString(k, "").split(",")
                if (pair.size == 2) {
                    val lat = pair[0].toDoubleOrNull()
                    val lng = pair[1].toDoubleOrNull()
                    if (lat != null && lng != null) {
                        cache[k] = GeoPoint(lat, lng)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun saveCacheToDisk(context: Context) {
        try {
            val entries = cache.entries.toList().takeLast(MAX_CACHE_ENTRIES)
            val obj = JSONObject()
            for ((k, pt) in entries) {
                obj.put(k, "${pt.lat},${pt.lng}")
            }
            context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CACHE, obj.toString())
                .apply()
        } catch (_: Exception) {
        }
    }
}
