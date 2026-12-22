package modeMagerID.i3arc.net.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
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
import androidx.compose.runtime.DisposableEffect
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
    var activeProviderIdx by remember { mutableIntStateOf(0) }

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

    fun switchMapLayer(idx: Int) {
        activeProviderIdx = idx
        webViewRef?.evaluateJavascript(
            "if(window.setMapProvider){window.setMapProvider($idx);}",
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

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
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
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            val wv = WebView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                setBackgroundColor(0xFF0B1310.toInt())
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    loadsImagesAutomatically = true
                                    blockNetworkImage = false
                                    blockNetworkLoads = false
                                    allowContentAccess = true
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                    userAgentString =
                                        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"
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

                                        @JavascriptInterface
                                        fun onProviderChanged(idx: Int) {
                                            post {
                                                activeProviderIdx = idx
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

                                    @SuppressLint("WebViewClientOnReceivedSslError")
                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: SslErrorHandler?,
                                        error: SslError?
                                    ) {
                                        handler?.proceed()
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                    }
                                }
                                loadDataWithBaseURL(
                                    "https://wr4ma.my.id/",
                                    buildOpenMapHtml(lat, lng, radiusM, zoneType.hexColor),
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                            webViewRef = wv
                            addView(wv)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Layer switcher pills (OSM / GMAPS / SATELIT)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(Color(0xD9060908), RoundedCornerShape(5.dp))
                        .border(1.dp, c.border, RoundedCornerShape(5.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf("OSM", "GMAPS", "SATELIT").forEachIndexed { idx, label ->
                        val selected = activeProviderIdx == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (selected) zoneAccent else Color.Transparent)
                                .clickable { switchMapLayer(idx) }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color(0xFF060908) else c.textPrimary,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = "Ketuk / geser peta untuk atur titik",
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

private fun buildOpenMapHtml(lat: Double, lng: Double, radiusM: Int, hexColor: String): String {
    return """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<style>
  * { box-sizing: border-box; user-select: none; -webkit-user-select: none; }
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    overflow: hidden; background: #0b1310;
    font-family: monospace;
  }
  #stage {
    position: relative; width: 100%; height: 100%; overflow: hidden;
    background-color: #0b1310;
    background-image:
      linear-gradient(rgba(0, 240, 255, 0.08) 1px, transparent 1px),
      linear-gradient(90deg, rgba(0, 240, 255, 0.08) 1px, transparent 1px);
    background-size: 32px 32px;
    touch-action: none;
  }
  #tiles {
    position: absolute; left: 0; top: 0; width: 100%; height: 100%;
  }
  .tile {
    position: absolute; width: 256px; height: 256px;
    opacity: 0; transition: opacity 0.15s linear;
    pointer-events: none;
  }
  .tile.loaded { opacity: 1; }
  #overlay {
    position: absolute; inset: 0; pointer-events: none;
  }
  #zoomBox {
    position: absolute; left: 8px; top: 8px;
    display: flex; flex-direction: column; gap: 4px; z-index: 20;
  }
  .zbtn {
    width: 30px; height: 30px; border-radius: 5px;
    background: rgba(6, 9, 8, 0.85); color: #00F0FF;
    border: 1px solid #1E3029; font-size: 16px; font-weight: bold;
    display: flex; align-items: center; justify-content: center;
  }
</style>
</head>
<body>
<div id="stage">
  <div id="tiles"></div>
  <svg id="overlay" width="100%" height="100%"></svg>
  <div id="zoomBox">
    <div class="zbtn" id="zIn">+</div>
    <div class="zbtn" id="zOut">-</div>
  </div>
</div>
<script>
  var centerLat = $lat;
  var centerLng = $lng;
  var pinLat = $lat;
  var pinLng = $lng;
  var radiusM = $radiusM;
  var zoom = 14;
  var zoneColor = "$hexColor";

  var providers = [
    {
      name: "OSM",
      url: function(z, x, y) {
        var s = ["a","b","c"][(x + y) % 3];
        return "https://" + s + ".tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png";
      }
    },
    {
      name: "GMAPS",
      url: function(z, x, y) {
        var s = (x + y) & 3;
        return "https://mt" + s + ".google.com/vt/lyrs=m&x=" + x + "&y=" + y + "&z=" + z;
      }
    },
    {
      name: "SATELIT",
      url: function(z, x, y) {
        var s = (x + y) & 3;
        return "https://mt" + s + ".google.com/vt/lyrs=y&x=" + x + "&y=" + y + "&z=" + z;
      }
    }
  ];
  var providerIdx = 0;
  var errorCount = 0;
  var autoSwitched = false;

  var stage = document.getElementById("stage");
  var tilesDiv = document.getElementById("tiles");
  var overlay = document.getElementById("overlay");

  function lngToTileX(lon, z) {
    return (lon + 180) / 360 * Math.pow(2, z);
  }
  function latToTileY(la, z) {
    var rad = la * Math.PI / 180;
    return (1 - Math.log(Math.tan(rad) + 1 / Math.cos(rad)) / Math.PI) / 2 * Math.pow(2, z);
  }
  function tileXToLng(tx, z) {
    return tx / Math.pow(2, z) * 360 - 180;
  }
  function tileYToLat(ty, z) {
    var n = Math.PI - 2 * Math.PI * ty / Math.pow(2, z);
    return 180 / Math.PI * Math.atan(0.5 * (Math.exp(n) - Math.exp(-n)));
  }

  function latLngToScreen(la, lo) {
    var w = stage.clientWidth || 320;
    var h = stage.clientHeight || 275;
    var cx = lngToTileX(centerLng, zoom);
    var cy = latToTileY(centerLat, zoom);
    var px = lngToTileX(lo, zoom);
    var py = latToTileY(la, zoom);
    return {
      x: (w / 2) + (px - cx) * 256,
      y: (h / 2) + (py - cy) * 256
    };
  }

  function screenToLatLng(sx, sy) {
    var w = stage.clientWidth || 320;
    var h = stage.clientHeight || 275;
    var cx = lngToTileX(centerLng, zoom);
    var cy = latToTileY(centerLat, zoom);
    var tx = cx + (sx - w / 2) / 256;
    var ty = cy + (sy - h / 2) / 256;
    return {
      lat: Math.max(-85, Math.min(85, tileYToLat(ty, zoom))),
      lng: tileXToLng(tx, zoom)
    };
  }

  function render() {
    var w = stage.clientWidth || 320;
    var h = stage.clientHeight || 275;
    var cx = lngToTileX(centerLng, zoom);
    var cy = latToTileY(centerLat, zoom);

    var minTx = Math.floor(cx - (w / 2) / 256) - 1;
    var maxTx = Math.floor(cx + (w / 2) / 256) + 1;
    var minTy = Math.floor(cy - (h / 2) / 256) - 1;
    var maxTy = Math.floor(cy + (h / 2) / 256) + 1;
    var maxIndex = Math.pow(2, zoom);

    tilesDiv.innerHTML = "";
    var prov = providers[providerIdx];

    for (var tx = minTx; tx <= maxTx; tx++) {
      for (var ty = minTy; ty <= maxTy; ty++) {
        if (ty < 0 || ty >= maxIndex) continue;
        var wrapX = ((tx % maxIndex) + maxIndex) % maxIndex;
        var left = Math.round((w / 2) + (tx - cx) * 256);
        var top = Math.round((h / 2) + (ty - cy) * 256);

        var img = document.createElement("img");
        img.className = "tile";
        img.style.left = left + "px";
        img.style.top = top + "px";
        img.onload = function() {
          this.classList.add("loaded");
        };
        img.onerror = function() {
          errorCount++;
          if (errorCount >= 4 && !autoSwitched && providerIdx === 0) {
            autoSwitched = true;
            providerIdx = 1;
            if (window.AndroidBridge && window.AndroidBridge.onProviderChanged) {
              AndroidBridge.onProviderChanged(1);
            }
            render();
          }
        };
        img.src = prov.url(zoom, wrapX, ty);
        tilesDiv.appendChild(img);
      }
    }

    var pt = latLngToScreen(pinLat, pinLng);
    var metersPerPx = 156543.03392 * Math.cos(pinLat * Math.PI / 180) / Math.pow(2, zoom);
    var rPx = Math.max(8, radiusM / metersPerPx);

    overlay.innerHTML =
      '<circle cx="' + pt.x + '" cy="' + pt.y + '" r="' + rPx + '" fill="' + zoneColor + '" fill-opacity="0.22" stroke="' + zoneColor + '" stroke-width="2.5" />' +
      '<circle cx="' + pt.x + '" cy="' + pt.y + '" r="11" fill="' + zoneColor + '" fill-opacity="0.38" />' +
      '<circle cx="' + pt.x + '" cy="' + pt.y + '" r="6" fill="' + zoneColor + '" stroke="#060908" stroke-width="2" />';
  }

  var dragging = false;
  var moved = false;
  var lastX = 0, lastY = 0;

  stage.addEventListener("pointerdown", function(e) {
    if (e.target && e.target.classList && e.target.classList.contains("zbtn")) return;
    dragging = true;
    moved = false;
    lastX = e.clientX;
    lastY = e.clientY;
  });

  stage.addEventListener("pointermove", function(e) {
    if (!dragging) return;
    var dx = e.clientX - lastX;
    var dy = e.clientY - lastY;
    if (Math.abs(dx) + Math.abs(dy) > 4) moved = true;
    lastX = e.clientX;
    lastY = e.clientY;
    var w = stage.clientWidth || 320;
    var h = stage.clientHeight || 275;
    var nextCenter = screenToLatLng(w / 2 - dx, h / 2 - dy);
    centerLat = nextCenter.lat;
    centerLng = nextCenter.lng;
    render();
  });

  stage.addEventListener("pointerup", function(e) {
    if (!dragging) return;
    dragging = false;
    if (!moved) {
      var rect = stage.getBoundingClientRect();
      var clicked = screenToLatLng(e.clientX - rect.left, e.clientY - rect.top);
      pinLat = clicked.lat;
      pinLng = clicked.lng;
      render();
      if (window.AndroidBridge) {
        AndroidBridge.onPinMoved(pinLat, pinLng);
      }
    }
  });

  document.getElementById("zIn").onclick = function(e) {
    e.stopPropagation();
    if (zoom < 19) { zoom++; render(); }
  };
  document.getElementById("zOut").onclick = function(e) {
    e.stopPropagation();
    if (zoom > 5) { zoom--; render(); }
  };

  window.setMapProvider = function(idx) {
    providerIdx = idx;
    errorCount = 0;
    render();
  };

  window.updateZone = function(newLat, newLng, newRad, recenter) {
    pinLat = newLat;
    pinLng = newLng;
    radiusM = newRad;
    if (recenter) {
      centerLat = newLat;
      centerLng = newLng;
      zoom = newRad <= 1000 ? 15 : (newRad <= 3000 ? 14 : (newRad <= 8000 ? 12 : 11));
    }
    render();
  };

  setTimeout(render, 60);
  setTimeout(render, 300);
</script>
</body>
</html>
""".trimIndent()
}
