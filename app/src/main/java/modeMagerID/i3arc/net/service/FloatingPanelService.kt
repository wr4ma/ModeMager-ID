package modeMagerID.i3arc.net.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import kotlin.math.abs
import modeMagerID.i3arc.net.auth.AuthManager
import modeMagerID.i3arc.net.data.AddressTemplates
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.ui.components.formatMeters
import modeMagerID.i3arc.net.ui.components.groupThousands
import modeMagerID.i3arc.net.util.canDrawOverlay
import modeMagerID.i3arc.net.util.isAccessibilityEnabled

object FloatingPanel {
    fun show(context: Context) {
        AppRepository.init(context)
        if (!AuthManager.isAuthorized) return
        if (!canDrawOverlay(context)) return
        try {
            context.startService(Intent(context, FloatingPanelService::class.java))
        } catch (_: Exception) {
        }
    }

    fun hide(context: Context) {
        try {
            context.stopService(Intent(context, FloatingPanelService::class.java))
        } catch (_: Exception) {
        }
    }
}

class FloatingPanelService : Service() {

    private val colorBg = 0xF2060908.toInt()
    private val colorHeaderBg = 0xFF0C1411.toInt()
    private val colorBorder = 0xFF1F382E.toInt()
    private val colorBorderActive = 0xFF00F0FF.toInt()
    private val colorAccent = 0xFFB8F22C.toInt()
    private val colorCyan = 0xFF00F0FF.toInt()
    private val colorSurface2 = 0xFF131D19.toInt()
    private val colorText = 0xFFEAF7F0.toInt()
    private val colorMuted = 0xFF7D968A.toInt()
    private val colorError = 0xFFFF4D6D.toInt()
    private val colorWarn = 0xFFFBBF24.toInt()
    private val colorSuccess = 0xFF00F59B.toInt()
    private val colorDark = 0xFF060908.toInt()

    private var windowManager: WindowManager? = null
    private var panel: LinearLayout? = null
    private var panelBg: GradientDrawable? = null
    private var statusText: TextView? = null
    private var pingText: TextView? = null
    private var featuresText: TextView? = null
    private var batteryText: TextView? = null
    private var collapseBtn: TextView? = null
    private var lastBattery = ""
    private var batteryTicks = 0
    private var lastPingLabel = ""
    private var homeButton: TextView? = null
    private var homeBg: GradientDrawable? = null
    private var toggleButton: TextView? = null
    private var toggleBg: GradientDrawable? = null
    private val handler = Handler(Looper.getMainLooper())
    private var collapsed = false
    private var lastFeatures = ""
    private var lastSettings: modeMagerID.i3arc.net.data.AppSettings? = null
    private var lastStatus = ""

    @Volatile
    private var pingMs: Int? = null

    @Volatile
    private var pingRunning = false
    private var pingThread: Thread? = null

    private val refresh = object : Runnable {
        override fun run() {
            if (!AuthManager.isAuthorized) {
                stopSelf()
                return
            }
            updatePanel()
            handler.postDelayed(this, 1000)
        }
    }

    private fun startPingLoop() {
        if (pingRunning) return
        pingRunning = true
        pingThread = Thread {
            while (pingRunning) {
                val measured = measureTcpPingMs("1.1.1.1", 443)
                    ?: measureTcpPingMs("8.8.8.8", 53)
                pingMs = measured
                handler.post {
                    if (panel != null) updatePanel()
                }
                try {
                    Thread.sleep(3500L)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun stopPingLoop() {
        pingRunning = false
        try {
            pingThread?.interrupt()
        } catch (_: Exception) {
        }
        pingThread = null
    }

    private fun measureTcpPingMs(host: String, port: Int): Int? {
        return try {
            Socket().use { socket ->
                val start = SystemClock.elapsedRealtime()
                socket.connect(InetSocketAddress(host, port), 1500)
                (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(1)
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AppRepository.init(applicationContext)
        if (!AuthManager.isAuthorized || !canDrawOverlay(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (panel == null) createPanel()
        startPingLoop()
        return START_NOT_STICKY
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun roundedBg(color: Int, radiusDp: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(radiusDp).toFloat()
        return g
    }

    private fun closeFloatingPanel() {
        stopPingLoop()
        handler.removeCallbacks(refresh)
        try {
            panel?.let { windowManager?.removeViewImmediate(it) }
        } catch (_: Exception) {
            try {
                panel?.let { windowManager?.removeView(it) }
            } catch (_: Exception) {
            }
        }
        panel = null
        stopSelf()
    }

    private fun createPanel() {
        AppRepository.init(applicationContext)
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(9), dp(7), dp(9), dp(9))
        val bg = roundedBg(colorBg, 8)
        bg.setStroke(dp(1), colorBorder)
        root.background = bg
        panelBg = bg

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val headerBg = roundedBg(colorHeaderBg, 5)
        header.background = headerBg
        header.setPadding(dp(6), dp(2), dp(2), dp(2))

        val dragArea = LinearLayout(this)
        dragArea.orientation = LinearLayout.HORIZONTAL
        dragArea.gravity = Gravity.CENTER_VERTICAL
        dragArea.setPadding(0, dp(4), dp(4), dp(4))

        val prompt = TextView(this)
        prompt.text = ">_"
        prompt.setTextColor(colorCyan)
        prompt.textSize = 10f
        prompt.typeface = Typeface.MONOSPACE
        prompt.setTypeface(prompt.typeface, Typeface.BOLD)
        dragArea.addView(prompt)

        val title = TextView(this)
        title.text = " MODEMAGER"
        title.setTextColor(colorAccent)
        title.textSize = 10.5f
        title.typeface = Typeface.MONOSPACE
        title.setTypeface(title.typeface, Typeface.BOLD)
        dragArea.addView(title)

        val battery = TextView(this)
        battery.textSize = 9.5f
        battery.setTextColor(colorMuted)
        battery.typeface = Typeface.MONOSPACE
        battery.setTypeface(battery.typeface, Typeface.BOLD)
        val batteryLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        batteryLp.leftMargin = dp(5)
        dragArea.addView(battery, batteryLp)
        batteryText = battery

        header.addView(dragArea, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val minBtn = TextView(this)
        minBtn.text = "−"
        minBtn.gravity = Gravity.CENTER
        minBtn.setTextColor(colorCyan)
        minBtn.textSize = 13f
        minBtn.typeface = Typeface.MONOSPACE
        minBtn.setTypeface(minBtn.typeface, Typeface.BOLD)
        minBtn.minWidth = dp(28)
        minBtn.minHeight = dp(28)
        val minBg = roundedBg(colorSurface2, 4)
        minBg.setStroke(dp(1), colorBorder)
        minBtn.background = minBg
        minBtn.setOnClickListener {
            collapsed = !collapsed
            updatePanel(force = true)
        }
        val minLp = LinearLayout.LayoutParams(dp(28), dp(28))
        minLp.rightMargin = dp(4)
        header.addView(minBtn, minLp)
        collapseBtn = minBtn

        val close = TextView(this)
        close.text = "✕"
        close.gravity = Gravity.CENTER
        close.setTextColor(colorError)
        close.textSize = 12f
        close.typeface = Typeface.MONOSPACE
        close.setTypeface(close.typeface, Typeface.BOLD)
        close.minWidth = dp(30)
        close.minHeight = dp(28)
        val closeBg = roundedBg(0x28FF4D6D, 4)
        closeBg.setStroke(dp(1), colorError)
        close.background = closeBg
        close.setOnClickListener { closeFloatingPanel() }
        header.addView(close, LinearLayout.LayoutParams(dp(30), dp(28)))

        root.addView(header)

        val statusRow = LinearLayout(this)
        statusRow.orientation = LinearLayout.HORIZONTAL
        statusRow.gravity = Gravity.CENTER_VERTICAL
        statusRow.setPadding(dp(2), dp(5), dp(2), dp(2))

        val status = TextView(this)
        status.textSize = 10f
        status.typeface = Typeface.MONOSPACE
        status.setTypeface(status.typeface, Typeface.BOLD)
        statusRow.addView(status, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        statusText = status

        val ping = TextView(this)
        ping.text = "--ms"
        ping.textSize = 9.5f
        ping.typeface = Typeface.MONOSPACE
        ping.setTypeface(ping.typeface, Typeface.BOLD)
        ping.setTextColor(colorMuted)
        val pingLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        pingLp.leftMargin = dp(6)
        statusRow.addView(ping, pingLp)
        pingText = ping

        root.addView(statusRow)

        val features = TextView(this)
        features.textSize = 9.5f
        features.typeface = Typeface.MONOSPACE
        features.setTextColor(colorText)
        features.setPadding(dp(2), dp(2), dp(2), dp(6))
        root.addView(features)
        featuresText = features

        val homeBtn = TextView(this)
        homeBtn.gravity = Gravity.CENTER
        homeBtn.textSize = 9.5f
        homeBtn.typeface = Typeface.MONOSPACE
        homeBtn.setTypeface(homeBtn.typeface, Typeface.BOLD)
        homeBtn.setPadding(dp(6), dp(6), dp(6), dp(6))
        val hb = roundedBg(colorSurface2, 5)
        hb.setStroke(dp(1), colorBorder)
        homeBtn.background = hb
        homeBg = hb
        homeBtn.setOnClickListener {
            val toggled = AppRepository.toggleHomeMode()
            if (!toggled) {
                Toast.makeText(
                    applicationContext,
                    "Set titik Basecamp Pulang di aplikasi ModeMager dulu",
                    Toast.LENGTH_SHORT
                ).show()
            }
            updatePanel(force = true)
        }
        val homeLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        homeLp.bottomMargin = dp(5)
        root.addView(homeBtn, homeLp)
        homeButton = homeBtn

        val toggle = TextView(this)
        toggle.gravity = Gravity.CENTER
        toggle.textSize = 11f
        toggle.typeface = Typeface.MONOSPACE
        toggle.setTypeface(toggle.typeface, Typeface.BOLD)
        toggle.setPadding(dp(8), dp(7), dp(8), dp(7))
        val tb = roundedBg(colorAccent, 6)
        toggle.background = tb
        toggleBg = tb
        toggle.setOnClickListener {
            if (!AuthManager.isAuthorized) {
                Toast.makeText(applicationContext, "Silakan login di ModeMager dulu", Toast.LENGTH_SHORT).show()
                closeFloatingPanel()
                return@setOnClickListener
            }
            if (AppRepository.remainingCooldownSec() > 0) {
                AppRepository.clearAntiDetectCooldown()
            } else if (AppRepository.monitoring) {
                AppRepository.updateMonitoring(false)
            } else if (isAccessibilityEnabled(this)) {
                AppRepository.updateMonitoring(true)
            }
            updatePanel(force = true)
        }
        root.addView(toggle, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        toggleButton = toggle

        val panelWidth = minOf(dp(196), resources.displayMetrics.widthPixels - dp(16))
        val p = WindowManager.LayoutParams(
            panelWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        p.gravity = Gravity.TOP or Gravity.START
        p.x = dp(8)
        p.y = dp(80)

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        dragArea.setOnTouchListener { _: View, event: MotionEvent ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = p.x
                    startY = p.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(event.rawX - touchX) + abs(event.rawY - touchY)
                    if (moved < dp(8)) {
                        collapsed = !collapsed
                        updatePanel(force = true)
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    p.x = startX + (event.rawX - touchX).toInt()
                    p.y = startY + (event.rawY - touchY).toInt()
                    try {
                        wm.updateViewLayout(root, p)
                    } catch (_: Exception) {
                    }
                    true
                }
                else -> false
            }
        }

        wm.addView(root, p)
        panel = root
        updatePanel(force = true)
        handler.postDelayed(refresh, 1000)
    }

    private fun readBattery(): Pair<Int, Boolean>? {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return Pair(level * 100 / scale, charging)
    }

    private fun updatePanel(force: Boolean = false) {
        if (force || batteryTicks <= 0) {
            batteryTicks = 15
            val bat = readBattery()
            val batStr = if (bat == null) "" else (if (bat.second) "+" else "") + bat.first + "%"
            if (force || batStr != lastBattery) {
                lastBattery = batStr
                batteryText?.text = batStr
                batteryText?.setTextColor(
                    when {
                        bat == null -> colorMuted
                        bat.second -> colorSuccess
                        bat.first <= 15 -> colorError
                        else -> colorCyan
                    }
                )
            }
        } else {
            batteryTicks--
        }

        val s = AppRepository.settings
        val on = AppRepository.monitoring && AuthManager.isAuthorized
        val connected = AppRepository.serviceConnected
        val cooldownSec = AppRepository.remainingCooldownSec()

        val status = when {
            !connected -> "■ SYS:OFFLINE"
            cooldownSec > 0 -> {
                val m = cooldownSec / 60
                val sec = cooldownSec % 60
                String.format(Locale.US, "❚❚ JEDA %d:%02d", m, sec)
            }
            on -> "▶ SYS:ONLINE"
            else -> "■ STANDBY"
        }

        val featuresStr = if (!force && s === lastSettings) {
            lastFeatures
        } else {
            lastSettings = s
            val features = ArrayList<String>()
            if (s.humanizeInput) features.add("Anti-Deteksi")
            if (s.autoAuction) {
                features.add(if (s.autoOfferHighest) "Auto Terima: Max" else "Auto Terima: Normal")
            }
            if (s.autoCourier) features.add(if (s.courierOfferHighest) "Auto Kurir: Max" else "Auto Kurir")
            if (s.autoSkipOrder) features.add("Auto Skip")
            if (s.autoRefreshOrder) features.add("Auto Refresh")
            if (s.priceFilter) features.add(groupThousands(s.minPrice) + "-" + groupThousands(s.maxPrice))
            if (s.distanceFilter) features.add("≤" + formatMeters(s.maxDistanceM))
            if (s.ratingFilter) {
                val revSuffix = if (s.minReviews > 0) " (${s.minReviews}+)" else ""
                features.add("★≥" + String.format(Locale.US, "%.2f", s.minRating) + revSuffix)
            }
            if (s.homeModeActive && s.homeZone.configured) {
                features.add("PULANG ≤" + formatMeters(s.homeZone.radiusM))
            } else if (s.mapWhitelist.enabled && s.mapWhitelist.configured) {
                features.add("WL:Map " + formatMeters(s.mapWhitelist.radiusM))
            }
            if (s.mapBlacklist.enabled && s.mapBlacklist.configured) {
                features.add("BL:Map " + formatMeters(s.mapBlacklist.radiusM))
            }
            if (!s.homeModeActive && s.addressFilter && s.addressKeyword.isNotBlank()) {
                features.add("WL:" + AddressTemplates.count(s.addressKeyword))
            }
            if (s.addressBlacklistFilter && s.addressBlacklist.isNotBlank()) {
                features.add("BL:" + AddressTemplates.count(s.addressBlacklist))
            }
            if (s.debugMode && AuthManager.isLord) features.add("Debug")
            if (features.isEmpty()) {
                "// NO ACTIVE FILTER"
            } else {
                features.joinToString("\n") { "[✓] " + it }
            }
        }

        if (force || status != lastStatus) {
            lastStatus = status
            statusText?.text = status
            statusText?.setTextColor(
                when {
                    !connected -> colorError
                    cooldownSec > 0 -> colorWarn
                    on -> colorSuccess
                    else -> colorMuted
                }
            )
            panelBg?.setStroke(dp(1), if (on && connected && cooldownSec == 0) colorBorderActive else colorBorder)
        }
        val currentPing = pingMs
        val pingLabel = if (currentPing != null) "${currentPing}ms" else "OFFLINE"
        if (force || pingLabel != lastPingLabel) {
            lastPingLabel = pingLabel
            pingText?.text = pingLabel
            pingText?.setTextColor(
                when {
                    currentPing == null -> colorError
                    currentPing < 80 -> colorSuccess
                    currentPing <= 180 -> colorWarn
                    else -> colorError
                }
            )
        }
        if (force || featuresStr != lastFeatures) {
            lastFeatures = featuresStr
            featuresText?.text = featuresStr
        }

        collapseBtn?.text = if (collapsed) "+" else "−"
        featuresText?.visibility = if (collapsed) View.GONE else View.VISIBLE
        homeButton?.visibility = if (collapsed) View.GONE else View.VISIBLE

        if (s.homeModeActive && s.homeZone.configured) {
            homeButton?.text = "[ PULANG: ON ]"
            homeButton?.setTextColor(colorDark)
            homeBg?.setColor(colorCyan)
            homeBg?.setStroke(dp(1), colorCyan)
        } else {
            homeButton?.text = "[ PULANG: OFF ]"
            homeButton?.setTextColor(if (s.homeZone.configured) colorCyan else colorMuted)
            homeBg?.setColor(colorSurface2)
            homeBg?.setStroke(dp(1), colorBorder)
        }

        when {
            cooldownSec > 0 -> {
                toggleButton?.text = "[ LANJUT ]"
                toggleButton?.setTextColor(colorDark)
                toggleBg?.setColor(colorWarn)
            }
            on -> {
                toggleButton?.text = "[ STOP ]"
                toggleButton?.setTextColor(colorText)
                toggleBg?.setColor(colorError)
            }
            else -> {
                toggleButton?.text = "[ START ]"
                toggleButton?.setTextColor(colorDark)
                toggleBg?.setColor(colorAccent)
            }
        }
    }

    override fun onDestroy() {
        stopPingLoop()
        handler.removeCallbacks(refresh)
        try {
            panel?.let { windowManager?.removeViewImmediate(it) }
        } catch (_: Exception) {
            try {
                panel?.let { windowManager?.removeView(it) }
            } catch (_: Exception) {
            }
        }
        panel = null
        super.onDestroy()
    }
}
