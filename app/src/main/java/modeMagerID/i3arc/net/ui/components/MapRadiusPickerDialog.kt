package modeMagerID.i3arc.net.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlinx.coroutines.launch
import modeMagerID.i3arc.net.data.MapZone
import modeMagerID.i3arc.net.data.MapZoneType
import modeMagerID.i3arc.net.filter.GeoRadiusMatcher
import modeMagerID.i3arc.net.ui.theme.ModeTheme

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MapRadiusPickerDialog(
    zoneType: MapZoneType,
    initialZone: MapZone,
    onDismiss: () -> Unit,
    onSave: (MapZone) -> Unit
) {
    val c = ModeTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var lat by remember { mutableDoubleStateOf(initialZone.lat) }
    var lng by remember { mutableDoubleStateOf(initialZone.lng) }
    var radiusM by remember { mutableIntStateOf(initialZone.radiusM.coerceIn(300, 20_000)) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var mapReady by remember { mutableStateOf(false) }

    val zoneAccent = when (zoneType) {
        MapZoneType.WHITELIST -> c.cyan
        MapZoneType.BLACKLIST -> c.error
        MapZoneType.HOME -> c.accent
    }

    fun pushToMap(newLat: Double, newLng: Double, newRadius: Int, recenter: Boolean) {
        webViewRef?.evaluateJavascript(
            "if(window.updateZone){window.updateZone($newLat,$newLng,$newRadius,$recenter);}",
            null
        )
    }

    fun runSearch() {
        val q = searchQuery.trim()
        if (q.isEmpty() || isSearching) return
        focusManager.clearFocus()
        scope.launch {
            isSearching = true
            val found = GeoRadiusMatcher.searchLocation(context, q, lat, lng)
            isSearching = false
            if (found != null) {
                lat = found.first.lat
                lng = found.first.lng
                pushToMap(lat, lng, radiusM, recenter = true)
            } else {
                Toast.makeText(context, "Lokasi tidak ditemukan", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val loc = getBestLastKnownLocation(context)
            if (loc != null) {
                lat = loc.latitude
                lng = loc.longitude
                pushToMap(lat, lng, radiusM, recenter = true)
            } else {
                Toast.makeText(context, "Sinyal GPS belum tersedia, geser pin manual", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Izin lokasi ditolak, silakan geser pin di peta", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(radiusM, mapReady) {
        if (mapReady) {
            pushToMap(lat, lng, radiusM, recenter = false)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(c.surface)
                .border(1.dp, zoneAccent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ">_ ${zoneType.title.uppercase()}",
                        color = zoneAccent,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "LAT %.5f · LNG %.5f", lat, lng),
                        color = c.textSecondary,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.surface2)
                        .border(1.dp, c.border, RoundedCornerShape(6.dp))
                        .clickable {
                            val hasFine = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                val loc = getBestLastKnownLocation(context)
                                if (loc != null) {
                                    lat = loc.latitude
                                    lng = loc.longitude
                                    pushToMap(lat, lng, radiusM, recenter = true)
                                } else {
                                    Toast.makeText(context, "GPS belum terkunci, geser pin manual", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "[GPS SAYA]",
                        color = c.cyan,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Search bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(80) },
                    placeholder = { Text("Cari jalan / kecamatan...", fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                    shape = RoundedCornerShape(6.dp),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.surface2)
                        .border(1.dp, c.border, RoundedCornerShape(6.dp))
                        .clickable(enabled = !isSearching && searchQuery.isNotBlank()) { runSearch() }
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = if (isSearching) "..." else "CARI",
                        color = c.accent,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Map Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(275.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, c.border, RoundedCornerShape(6.dp))
                    .background(Color(0xFF0A100E))
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(0xFF080D0B.toInt())
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                userAgentString =
                                    "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36 ModeMagerID/1.3"
                            }
                            webChromeClient = WebChromeClient()
                            addJavascriptInterface(
                                object {
                                    @JavascriptInterface
                                    fun onPinMoved(newLat: Double, newLng: Double) {
                                        post {
                                            lat = newLat
                                            lng = newLng
                                        }
                                    }
                                },
                                "AndroidBridge"
                            )
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    mapReady = true
                                    pushToMap(lat, lng, radiusM, recenter = true)
                                }
                            }
                            loadDataWithBaseURL(
                                "https://wr4ma.my.id/",
                                buildLeafletHtml(lat, lng, radiusM, zoneType.hexColor),
                                "text/html",
                                "UTF-8",
                                null
                            )
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    text = "Ketuk / geser pin pada peta",
                    color = Color(0xFFEAF7F0),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .background(Color(0xCC060908), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }

            // Radius Slider & Presets
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "RADIUS ZONA",
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatMeters(radiusM),
                        color = zoneAccent,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = radiusM.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 100f).toInt() * 100).coerceIn(300, 20_000)
                        radiusM = snapped
                    },
                    valueRange = 300f..20_000f,
                    colors = SliderDefaults.colors(
                        thumbColor = zoneAccent,
                        activeTrackColor = zoneAccent,
                        inactiveTrackColor = c.surface2
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(500, 1000, 2000, 3000, 5000, 10000).forEach { preset ->
                        val active = radiusM == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) zoneAccent else c.surface2)
                                .border(1.dp, if (active) zoneAccent else c.border, RoundedCornerShape(4.dp))
                                .clickable { radiusM = preset }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (preset >= 1000) "${preset / 1000}km" else "${preset}m",
                                color = if (active) Color(0xFF060908) else c.textPrimary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(
                    text = "Batal",
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier.weight(0.8f)
                )
                PrimaryButton(
                    text = if (isSaving) "Menyimpan..." else "Simpan Zona",
                    enabled = !isSaving,
                    containerColor = zoneAccent,
                    onClick = {
                        scope.launch {
                            isSaving = true
                            val (resolvedLabel, resolvedCity) = GeoRadiusMatcher.reverseGeocodeInfo(context, lat, lng)
                            isSaving = false
                            onSave(
                                MapZone(
                                    enabled = true,
                                    lat = lat,
                                    lng = lng,
                                    radiusM = radiusM,
                                    label = resolvedLabel,
                                    cityHint = resolvedCity,
                                    configured = true
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1.3f)
                )
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun getBestLastKnownLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )
    var best: Location? = null
    for (p in providers) {
        val loc = try {
            lm.getLastKnownLocation(p)
        } catch (_: Exception) {
            null
        } ?: continue
        if (best == null || loc.time > best.time) {
            best = loc
        }
    }
    return best
}

private fun buildLeafletHtml(lat: Double, lng: Double, radiusM: Int, hexColor: String): String {
    return """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.css" />
<script src="https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.js"></script>
<style>
  html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #080d0b; }
  .leaflet-control-attribution { display: none !important; }
  .pin-dot {
    width: 18px; height: 18px; border-radius: 50%;
    background: $hexColor; border: 2px solid #060908;
    box-shadow: 0 0 10px $hexColor;
  }
  #fallback {
    display: none; width: 100%; height: 100%; color: #00F0FF;
    font-family: monospace; font-size: 12px; align-items: center; justify-content: center;
    text-align: center; padding: 16px; box-sizing: border-box;
    background-image: linear-gradient(#13221d 1px, transparent 1px), linear-gradient(90deg, #13221d 1px, transparent 1px);
    background-size: 24px 24px;
  }
</style>
</head>
<body>
<div id="map"></div>
<div id="fallback">OFFLINE RADAR GRID<br/>Gunakan pencarian atau simpan koordinat</div>
<script>
  var initLat = $lat;
  var initLng = $lng;
  var initRad = $radiusM;
  var zoneColor = "$hexColor";
  var map, marker, circle, activeLayer;

  function showFallback() {
    document.getElementById('map').style.display = 'none';
    document.getElementById('fallback').style.display = 'flex';
  }

  function createTileLayer() {
    var tileErrors = 0;
    var switched = false;
    var carto = L.tileLayer('https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png', {
      subdomains: 'abcd',
      maxZoom: 19
    });
    var osm = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19
    });
    carto.on('tileerror', function() {
      tileErrors++;
      if (tileErrors >= 4 && !switched && map) {
        switched = true;
        map.removeLayer(carto);
        osm.addTo(map);
      }
    });
    return carto;
  }

  function initMap() {
    if (typeof L === 'undefined') {
      showFallback();
      return;
    }
    map = L.map('map', { zoomControl: false, attributionControl: false }).setView([initLat, initLng], 13);
    activeLayer = createTileLayer();
    activeLayer.addTo(map);

    circle = L.circle([initLat, initLng], {
      color: zoneColor,
      fillColor: zoneColor,
      fillOpacity: 0.18,
      weight: 2,
      radius: initRad
    }).addTo(map);

    var pinIcon = L.divIcon({
      className: '',
      html: '<div class="pin-dot"></div>',
      iconSize: [18, 18],
      iconAnchor: [9, 9]
    });

    marker = L.marker([initLat, initLng], { draggable: true, icon: pinIcon }).addTo(map);
    marker.on('dragend', function() {
      var pos = marker.getLatLng();
      circle.setLatLng(pos);
      if (window.AndroidBridge) {
        AndroidBridge.onPinMoved(pos.lat, pos.lng);
      }
    });

    map.on('click', function(e) {
      marker.setLatLng(e.latlng);
      circle.setLatLng(e.latlng);
      if (window.AndroidBridge) {
        AndroidBridge.onPinMoved(e.latlng.lat, e.latlng.lng);
      }
    });

    setTimeout(function() { if (map) map.invalidateSize(true); }, 150);
    setTimeout(function() { if (map) map.invalidateSize(true); }, 500);
  }

  window.updateZone = function(newLat, newLng, newRad, recenter) {
    if (!map || !marker || !circle) return;
    map.invalidateSize(false);
    var ll = L.latLng(newLat, newLng);
    marker.setLatLng(ll);
    circle.setLatLng(ll);
    circle.setRadius(newRad);
    if (recenter) {
      var zoom = newRad <= 1000 ? 15 : (newRad <= 3000 ? 13 : (newRad <= 8000 ? 12 : 11));
      map.setView(ll, zoom);
    }
  };

  window.addEventListener('resize', function() {
    if (map) map.invalidateSize(true);
  });

  if (document.readyState === 'complete') {
    initMap();
  } else {
    window.addEventListener('load', initMap);
  }
</script>
</body>
</html>
""".trimIndent()
}
