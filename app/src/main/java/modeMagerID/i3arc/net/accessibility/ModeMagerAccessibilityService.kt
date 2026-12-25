package modeMagerID.i3arc.net.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.app.NotificationCompat
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random
import modeMagerID.i3arc.net.MainActivity
import modeMagerID.i3arc.net.auth.AuthManager
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.data.AppSettings
import modeMagerID.i3arc.net.data.Order
import modeMagerID.i3arc.net.data.OrderStatus
import modeMagerID.i3arc.net.data.OrderType
import modeMagerID.i3arc.net.filter.OrderFilterEngine
import modeMagerID.i3arc.net.filter.ScreenOrder
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.formatMeters
import modeMagerID.i3arc.net.ui.components.formatRupiah

private const val INDRIVE_PACKAGE = "sinet.startup.inDriver"
private const val MAPS_PACKAGE = "com.google.android.apps.maps"
private const val EVENT_DELAY_MS = 100L
private const val ORDER_RETRY_MS = 310L
private const val ORDER_WATCH_MS = 22000L
private const val CLICK_WINDOW_MS = 10000L
private const val RECORD_COOLDOWN_MS = 30000L
private const val SKIP_COOLDOWN_MS = 7000L
private const val DUMP_INTERVAL_MS = 4000L
private const val DEBUG_DUMP_INTERVAL_MS = 850L
private const val WARNING_COOLDOWN_DURATION_MS = 300_000L
private const val KEEP_ALIVE_CHANNEL = "modemager_keep_alive"
private const val KEEP_ALIVE_NOTIF_ID = 1001

class ModeMagerAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var instance: WeakReference<ModeMagerAccessibilityService>? = null

        fun launchSplitScreenInDriveMaps(context: Context): Boolean {
            val appCtx = context.applicationContext
            val inDriveIntent = appCtx.packageManager.getLaunchIntentForPackage(INDRIVE_PACKAGE)
                ?: return false
            inDriveIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appCtx.startActivity(inDriveIntent)

            val service = instance?.get()
            if (service == null) {
                Toast.makeText(
                    appCtx,
                    "Aksesibilitas belum aktif, membuka mode normal",
                    Toast.LENGTH_SHORT
                ).show()
                return true
            }

            service.startSplitScreenSequence(appCtx)
            return true
        }
    }

    private fun isInDriveInSplitHalf(): Boolean {
        val dm = resources.displayMetrics
        val wins = findInDriveWindows()
        if (wins.isEmpty()) return false
        return wins[0].bounds.height() < (dm.heightPixels * 0.72f).toInt()
    }

    private fun launchMapsAdjacent(appCtx: Context) {
        try {
            val mapsIntent = appCtx.packageManager.getLaunchIntentForPackage(MAPS_PACKAGE)
            if (mapsIntent != null) {
                mapsIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
                )
                appCtx.startActivity(mapsIntent)
            } else {
                Toast.makeText(appCtx, "Google Maps belum terpasang", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
        }
    }

    private fun startSplitScreenSequence(appCtx: Context) {
        val startAt = SystemClock.elapsedRealtime()

        fun waitForSplitAndOpenMaps(splitStartAt: Long) {
            if (isInDriveInSplitHalf()) {
                handler.postDelayed({ launchMapsAdjacent(appCtx) }, 260L)
                return
            }
            if (SystemClock.elapsedRealtime() - splitStartAt >= 2400L) {
                launchMapsAdjacent(appCtx)
                return
            }
            handler.postDelayed({ waitForSplitAndOpenMaps(splitStartAt) }, 110L)
        }

        fun waitForInDriveWindow() {
            val wins = findInDriveWindows()
            if (wins.isNotEmpty()) {
                handler.postDelayed({
                    try {
                        if (isInDriveInSplitHalf()) {
                            launchMapsAdjacent(appCtx)
                            return@postDelayed
                        }
                        val splitOk = performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                        if (!splitOk) {
                            Toast.makeText(
                                appCtx,
                                "Perangkat tidak mendukung splitscreen otomatis, gunakan Mode Normal",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@postDelayed
                        }
                        waitForSplitAndOpenMaps(SystemClock.elapsedRealtime())
                    } catch (_: Exception) {
                    }
                }, 240L)
                return
            }
            if (SystemClock.elapsedRealtime() - startAt >= 3200L) {
                Toast.makeText(
                    appCtx,
                    "inDrive belum siap untuk splitscreen, coba lagi",
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            handler.postDelayed({ waitForInDriveWindow() }, 120L)
        }

        handler.postDelayed({ waitForInDriveWindow() }, 280L)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pending = false
    private var lastDumpAt = 0L
    private var lastDebugDumpAt = 0L
    private var nextAllowedAt = 0L

    private var urgent = false
    private var lastOrderSeenAt = 0L
    private var orderFirstSeenAt = 0L

    private var lastClickedListOrder: ScreenOrder? = null
    private var lastClickedListAt = 0L

    private var lastPassedListOrder: ScreenOrder? = null
    private var lastPassedListAt = 0L

    private var scheduledActionKey: String? = null
    private var scheduledActionAt = 0L
    private var lastWarningHandledAt = 0L

    private var refreshScheduled = false
    private var lastRefreshAt = 0L
    private var refreshCountSinceBreak = 0
    private var nextRefreshBreakAt = Random.nextInt(12, 19)

    private var lastSkipActionAt = 0L
    private var skipBurstGapMs = 0L

    private var lastInDriveEventAt = 0L
    private var lastMapsMotorDoneAt = 0L
    private var lastMapsExitAt = 0L
    private var lastMapsMotorTabAt = 0L
    private var lastMapsStartAt = 0L
    private var mapsPending = false

    private val mapsTask = Runnable {
        mapsPending = false
        try {
            processMapsScreen()
        } catch (_: Exception) {
        }
    }

    private class ClickState(var first: Long, var last: Long, var count: Int)
    private val clickStates = HashMap<String, ClickState>()
    private val recorded = HashMap<String, Long>()
    private val skipped = HashMap<String, Long>()

    private data class WindowEntry(
        val root: AccessibilityNodeInfo,
        val bounds: Rect
    )

    private val task: Runnable = object : Runnable {
        override fun run() {
            pending = false
            val start = SystemClock.elapsedRealtime()
            if (start < nextAllowedAt) {
                pending = true
                handler.postDelayed(this, nextAllowedAt - start)
                return
            }
            urgent = false
            try {
                processScreen(forceDebugImmediate = false)
            } catch (_: Exception) {
            }
            val cost = SystemClock.elapsedRealtime() - start
            if (cost > 150L && !urgent) {
                nextAllowedAt = SystemClock.elapsedRealtime() + minOf(cost * 2, 350L)
            }
        }
    }

    private val autoRefreshRunnable = object : Runnable {
        override fun run() {
            refreshScheduled = false
            val s = AppRepository.settings
            if (!AuthManager.isAuthorized || !AppRepository.monitoring || !s.autoRefreshOrder) return
            if (AppRepository.remainingCooldownSec() > 0) return

            val winEntries = findInDriveWindows()
            if (winEntries.isEmpty()) return

            val dm = resources.displayMetrics
            val allItems = ArrayList<NodeItem>()
            for (entry in winEntries) {
                NodeReader.collect(entry.root, allItems, dm.widthPixels, dm.heightPixels, includeOffscreen = false)
            }

            if (detectAntiBotWarning(allItems) != null) return
            if (findAcceptButton(allItems) != null) return
            if (findSubmitOfferButton(allItems) != null) return

            val roots = winEntries.map { it.root }
            val primaryWinBounds = winEntries[0].bounds
            val cards = collectOrderCards(roots, allItems)

            if (isTransportRequestScreen(allItems, cards)) {
                performPullToRefresh(primaryWinBounds, humanize = s.humanizeInput)
                lastRefreshAt = SystemClock.elapsedRealtime()
                scheduleAutoRefresh()
            } else {
                cancelAutoRefresh()
            }
        }
    }

    private fun scheduleAutoRefresh() {
        if (refreshScheduled) return
        val s = AppRepository.settings
        if (!AuthManager.isAuthorized || !AppRepository.monitoring || !s.autoRefreshOrder) return
        refreshCountSinceBreak++
        val delayMs = if (s.humanizeInput && refreshCountSinceBreak >= nextRefreshBreakAt) {
            refreshCountSinceBreak = 0
            nextRefreshBreakAt = Random.nextInt(12, 19)
            Random.nextLong(2400L, 3501L)
        } else {
            Random.nextLong(1000L, 2001L)
        }
        refreshScheduled = true
        handler.postDelayed(autoRefreshRunnable, delayMs)
    }

    private fun cancelAutoRefresh() {
        if (refreshScheduled) {
            handler.removeCallbacks(autoRefreshRunnable)
            refreshScheduled = false
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = WeakReference(this)
        AppRepository.init(applicationContext)
        AuthManager.init(applicationContext)
        AppRepository.updateServiceConnected(true)
        startKeepAlive()
        if (AuthManager.isAuthorized && AppRepository.settings.floatingPanel && AppRepository.monitoring) {
            FloatingPanel.show(applicationContext)
        }
    }

    private fun startKeepAlive() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    NotificationChannel(KEEP_ALIVE_CHANNEL, "ModeMager aktif", NotificationManager.IMPORTANCE_MIN)
                )
            }
            val open = PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(this, KEEP_ALIVE_CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setContentTitle("ModeMager aktif")
                .setContentText("Siap membaca layar inDrive")
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setContentIntent(open)
                .build()
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(KEEP_ALIVE_NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(KEEP_ALIVE_NOTIF_ID, n)
            }
        } catch (_: Exception) {
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        AppRepository.updateServiceConnected(false)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()
        if (pkg == MAPS_PACKAGE) {
            if (!AuthManager.isAuthorized || !AppRepository.settings.autoMotorNav) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastInDriveEventAt > 12_000L) return
            if (now - lastMapsMotorDoneAt < 18_000L) return
            if (!mapsPending) {
                mapsPending = true
                handler.postDelayed(mapsTask, 180L)
            }
            return
        }
        if (pkg != INDRIVE_PACKAGE) return
        lastInDriveEventAt = SystemClock.elapsedRealtime()
        if (!AuthManager.isAuthorized) {
            cancelAutoRefresh()
            return
        }
        val type = event.eventType
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            type == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            handler.removeCallbacks(task)
            pending = false
            nextAllowedAt = 0L
            try {
                processScreen(forceDebugImmediate = true)
            } catch (_: Exception) {
            }
            return
        }
        if (!pending) {
            pending = true
            handler.postDelayed(task, EVENT_DELAY_MS)
        }
    }

    private fun findMapsWindows(): List<WindowEntry> {
        val dm = resources.displayMetrics
        val fullScreen = Rect(0, 0, dm.widthPixels, dm.heightPixels)
        val winList = try {
            windows.filter { it.root?.packageName?.toString() == MAPS_PACKAGE }
                .sortedWith(
                    compareByDescending<android.view.accessibility.AccessibilityWindowInfo> { it.isActive }
                        .thenByDescending { it.isFocused }
                        .thenByDescending { it.layer }
                )
        } catch (_: Exception) {
            emptyList()
        }
        val out = ArrayList<WindowEntry>()
        for (w in winList) {
            val r = w.root ?: continue
            val wb = Rect()
            w.getBoundsInScreen(wb)
            if (wb.width() <= 0 || wb.height() <= 0) r.getBoundsInScreen(wb)
            val safeBounds = if (wb.width() > 0 && wb.height() > 0) wb else fullScreen
            out.add(WindowEntry(r, safeBounds))
        }
        return out
    }

    private fun processMapsScreen() {
        val s = AppRepository.settings
        if (!AuthManager.isAuthorized || !s.autoMotorNav) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastInDriveEventAt > 12_000L) return
        if (now - lastMapsMotorDoneAt < 18_000L) return

        val mapWindows = findMapsWindows()
        if (mapWindows.isEmpty()) return

        val dm = resources.displayMetrics
        val items = ArrayList<NodeItem>()
        for (entry in mapWindows) {
            NodeReader.collect(entry.root, items, dm.widthPixels, dm.heightPixels, includeOffscreen = false)
        }
        if (items.isEmpty()) return
        val winBounds = mapWindows[0].bounds

        val motorItem = items.firstOrNull { item ->
            val low = item.text.trim().lowercase()
            (low.contains("sepeda motor") ||
                low.contains("motorcycle") ||
                low.contains("two-wheeler") ||
                low.contains("two wheeler") ||
                (low.contains("motor") && !low.contains("mobil"))) &&
                !low.contains("tutup") &&
                !low.contains("keluar")
        }

        val startBtn = items.firstOrNull { item ->
            val low = item.text.trim().lowercase()
            low == "mulai" ||
                low == "start" ||
                low.startsWith("mulai navigasi") ||
                low.startsWith("start navigation")
        }

        if (motorItem != null) {
            val targetNode = findClickableAncestor(motorItem.node) ?: motorItem.node
            val low = motorItem.text.trim().lowercase()
            val alreadySelected = targetNode.isSelected ||
                motorItem.node.isSelected ||
                low.contains("dipilih") ||
                low.contains("selected")

            if (!alreadySelected && now - lastMapsMotorTabAt >= 1400L) {
                lastMapsMotorTabAt = now
                performTap(targetNode, motorItem.bounds, winBounds, motorItem.isVisible, humanize = s.humanizeInput)
                if (!mapsPending) {
                    mapsPending = true
                    handler.postDelayed(mapsTask, 450L)
                }
                return
            }

            if (alreadySelected || (now - lastMapsMotorTabAt in 350L..3200L)) {
                if (startBtn != null && now - lastMapsStartAt >= 2500L) {
                    lastMapsStartAt = now
                    lastMapsMotorDoneAt = now
                    val startTarget = findClickableAncestor(startBtn.node) ?: startBtn.node
                    performTap(startTarget, startBtn.bounds, winBounds, startBtn.isVisible, humanize = s.humanizeInput)
                    return
                }
            }
            return
        }

        val inActiveNavigation = startBtn == null && items.any { item ->
            val low = item.text.trim().lowercase()
            item.viewId.contains("nav_", ignoreCase = true) ||
                item.viewId.contains("navigation", ignoreCase = true) ||
                low.contains("keluar") ||
                low.contains("tutup navigasi") ||
                low.contains("exit navigation") ||
                low.contains("close navigation")
        }

        if (inActiveNavigation && now - lastMapsExitAt >= 2500L) {
            val exitBtn = items.firstOrNull { item ->
                val low = item.text.trim().lowercase()
                low == "keluar" ||
                    low == "exit" ||
                    low.contains("tutup navigasi") ||
                    low.contains("exit navigation") ||
                    low.contains("close navigation") ||
                    item.viewId.contains("dismiss_nav", ignoreCase = true) ||
                    item.viewId.contains("exit_navigation", ignoreCase = true)
            }
            if (exitBtn != null) {
                lastMapsExitAt = now
                val exitTarget = findClickableAncestor(exitBtn.node) ?: exitBtn.node
                performTap(exitTarget, exitBtn.bounds, winBounds, exitBtn.isVisible, humanize = s.humanizeInput)
                if (!mapsPending) {
                    mapsPending = true
                    handler.postDelayed(mapsTask, 500L)
                }
            }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        handler.removeCallbacksAndMessages(null)
        AppRepository.updateServiceConnected(false)
        try {
            stopForeground(true)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private fun findInDriveWindows(): List<WindowEntry> {
        val dm = resources.displayMetrics
        val fullScreen = Rect(0, 0, dm.widthPixels, dm.heightPixels)
        val winList = try {
            windows.filter { it.root?.packageName?.toString() == INDRIVE_PACKAGE }
                .sortedWith(
                    compareByDescending<android.view.accessibility.AccessibilityWindowInfo> { it.isActive }
                        .thenByDescending { it.isFocused }
                        .thenByDescending { it.layer }
                )
        } catch (_: Exception) {
            emptyList()
        }
        val out = ArrayList<WindowEntry>()
        for (w in winList) {
            val r = w.root ?: continue
            val wb = Rect()
            w.getBoundsInScreen(wb)
            if (wb.width() <= 0 || wb.height() <= 0) {
                r.getBoundsInScreen(wb)
            }
            val safeBounds = if (wb.width() > 0 && wb.height() > 0) wb else fullScreen
            out.add(WindowEntry(r, safeBounds))
        }
        val activeRoot = rootInActiveWindow
        if (activeRoot != null && activeRoot.packageName?.toString() == INDRIVE_PACKAGE) {
            if (out.none { it.root == activeRoot }) {
                val rb = Rect()
                activeRoot.getBoundsInScreen(rb)
                val safeBounds = if (rb.width() > 0 && rb.height() > 0) rb else fullScreen
                out.add(0, WindowEntry(activeRoot, safeBounds))
            }
        }
        return out
    }

    private fun detectAntiBotWarning(items: List<NodeItem>): NodeItem? {
        val joined = items.joinToString(" ") { it.text }.lowercase()
        val isWarning = joined.contains("tindakan terakhir anda tidak berhasil") ||
            joined.contains("nonaktifkan pengeklik otomatis") ||
            joined.contains("tunggu selama 5 menit") ||
            joined.contains("last action was unsuccessful") ||
            joined.contains("disable auto-clickers")
        if (!isWarning) return null

        return items.firstOrNull { item ->
            val low = item.text.trim().lowercase()
            low == "tutup" || low == "close" || low == "ok" || low == "mengerti"
        }
    }

    private fun hasActiveAcceptedOrder(items: List<NodeItem>): Boolean {
        for (item in items) {
            val vid = item.viewId.lowercase()
            if (vid.contains("arrived") ||
                vid.contains("start_ride") ||
                vid.contains("finish_ride") ||
                vid.contains("complete_order") ||
                vid.contains("active_order") ||
                vid.contains("ride_in_progress") ||
                vid.contains("navigator_btn") ||
                vid.contains("navigation_btn")
            ) {
                return true
            }
            val low = item.text.trim().lowercase()
            if (low.isEmpty() || low.length > 80) continue
            if (low.contains("saya sudah sampai") ||
                low.contains("saya telah tiba") ||
                low.contains("sudah sampai") ||
                low.contains("mulai perjalanan") ||
                low.contains("akhiri perjalanan") ||
                low.contains("selesaikan pesanan") ||
                low.contains("selesaikan perjalanan") ||
                low.contains("batalkan pesanan") ||
                low.contains("batalkan perjalanan") ||
                low.contains("batalkan order") ||
                low.contains("hubungi penumpang") ||
                low.contains("telepon penumpang") ||
                low.contains("chat penumpang") ||
                low.contains("menuju lokasi jemput") ||
                low.contains("menuju titik jemput") ||
                low.contains("menuju tujuan") ||
                low.contains("dalam perjalanan") ||
                low.contains("i'm here") ||
                low.contains("i have arrived") ||
                low.contains("start ride") ||
                low.contains("finish ride") ||
                low.contains("complete ride") ||
                low.contains("complete order") ||
                low.contains("cancel ride") ||
                low.contains("cancel order") ||
                low.contains("call passenger")
            ) {
                return true
            }
        }
        return false
    }

    private fun isTransportRequestScreen(items: List<NodeItem>, cards: List<OrderCard>): Boolean {
        if (cards.isEmpty()) return false
        if (hasActiveAcceptedOrder(items)) return false

        for (item in items) {
            val vid = item.viewId.lowercase()
            if (vid.contains("item_order_container") ||
                vid.contains("order_list") ||
                vid.contains("orders_recycler")
            ) {
                return true
            }
            val low = item.text.trim().lowercase()
            if (low.contains("permintaan transportasi") ||
                low.contains("permintaan order") ||
                low.contains("daftar permintaan") ||
                low.contains("ride requests") ||
                low.contains("transport requests")
            ) {
                return true
            }
        }

        return cards.any { card ->
            card.items.any { OrderParser.isExplicitPickupDistance(it.text) } &&
                card.items.any { OrderParser.isPriceText(it.text) }
        }
    }

    private fun isOrderListScreen(roots: List<AccessibilityNodeInfo>, items: List<NodeItem>): Boolean {
        if (hasActiveAcceptedOrder(items)) return false
        val joined = items.joinToString(" ") { it.text }.lowercase()
        return joined.contains("permintaan transportasi") ||
            joined.contains("permintaan order") ||
            joined.contains("daftar permintaan") ||
            joined.contains("ride requests") ||
            joined.contains("transport requests") ||
            items.any {
                it.viewId.contains("order_list", ignoreCase = true) ||
                    it.viewId.contains("orders_recycler", ignoreCase = true) ||
                    it.viewId.contains("item_order", ignoreCase = true)
            }
    }

    private fun performPullToRefresh(winBounds: Rect, humanize: Boolean): Boolean {
        val w = winBounds.width()
        val h = winBounds.height()
        if (w < 120 || h < 240) return false

        val startX = winBounds.left + (if (humanize) w * Random.nextDouble(0.42, 0.58).toFloat() else w * 0.50f)
        val endX = (startX + (if (humanize) Random.nextDouble(-16.0, 16.0).toFloat() else 0f))
            .coerceIn((winBounds.left + 20).toFloat(), (winBounds.right - 20).toFloat())
        val startY = winBounds.top + (if (humanize) h * Random.nextDouble(0.28, 0.36).toFloat() else h * 0.31f)
        val endY = winBounds.top + (if (humanize) h * Random.nextDouble(0.68, 0.78).toFloat() else h * 0.73f)
        val midX = (startX + endX) * 0.5f + (if (humanize) Random.nextDouble(-10.0, 10.0).toFloat() else 0f)
        val midY = (startY + endY) * 0.5f
        val duration = if (humanize) Random.nextLong(240L, 360L) else 260L

        val path = Path()
        path.moveTo(startX, startY)
        path.quadTo(midX, midY, endX, endY)
        val stroke = GestureDescription.StrokeDescription(path, 0, duration)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun processScreen(forceDebugImmediate: Boolean) {
        if (!AuthManager.isAuthorized) {
            cancelAutoRefresh()
            return
        }
        val winEntries = findInDriveWindows()
        if (winEntries.isEmpty()) {
            cancelAutoRefresh()
            return
        }
        val roots = winEntries.map { it.root }
        val primaryWinBounds = winEntries[0].bounds
        val now = SystemClock.elapsedRealtime()
        val s = AppRepository.settings
        val debugEnabled = s.debugMode && AuthManager.isLord
        val dm = resources.displayMetrics
        val debugTrace = if (debugEnabled) StringBuilder() else null

        val allItems = ArrayList<NodeItem>()
        for (entry in winEntries) {
            NodeReader.collect(entry.root, allItems, dm.widthPixels, dm.heightPixels, includeOffscreen = false)
        }

        val warningCloseBtn = detectAntiBotWarning(allItems)
        if (warningCloseBtn != null) {
            cancelAutoRefresh()
            if (now - lastWarningHandledAt > 5000L) {
                lastWarningHandledAt = now
                if (s.autoCooldownOnWarning) {
                    AppRepository.triggerAntiDetectCooldown(WARNING_COOLDOWN_DURATION_MS)
                }
                debugTrace?.apply {
                    append("[ANTI-DETEKSI] Peringatan inDrive terdeteksi! Cooldown 5 menit diaktifkan.\n")
                }
                val closeDelay = if (s.humanizeInput) Random.nextLong(420L, 780L) else 250L
                handler.postDelayed({
                    try {
                        val target = findClickableAncestor(warningCloseBtn.node) ?: warningCloseBtn.node
                        performTap(target, warningCloseBtn.bounds, primaryWinBounds, isVisible = true, humanize = s.humanizeInput)
                    } catch (_: Exception) {
                    }
                }, closeDelay)
            }
            if (debugEnabled) {
                lastDebugDumpAt = now
                val report = buildDebugReport(roots, allItems, s, debugTrace?.toString() ?: "")
                AppRepository.updateDebugDump(report, isOrderScreen = true)
            }
            return
        }

        val cooldownSec = AppRepository.remainingCooldownSec()
        if (cooldownSec > 0) {
            cancelAutoRefresh()
            if (debugEnabled && (forceDebugImmediate || now - lastDebugDumpAt > DEBUG_DUMP_INTERVAL_MS)) {
                lastDebugDumpAt = now
                val report = buildDebugReport(
                    roots, allItems, s,
                    "[ANTI-DETEKSI COOLDOWN] Sisa ${cooldownSec} detik, klik otomatis ditahan sementara.\n"
                )
                AppRepository.updateDebugDump(report, isOrderScreen = false)
            }
            return
        }

        var hasOrderContent = false
        val anyAcceptBtn = findAcceptButton(allItems)

        if (AppRepository.monitoring) {
            var handledAny = false
            var needsRetry = false
            var onDetailWindow = false

            for (entry in winEntries) {
                val windowItemsFull = ArrayList<NodeItem>()
                NodeReader.collect(entry.root, windowItemsFull, dm.widthPixels, dm.heightPixels, includeOffscreen = true)
                if (windowItemsFull.isEmpty()) continue

                val acceptBtn = findAcceptButton(windowItemsFull)
                if (acceptBtn != null) {
                    cancelAutoRefresh()
                    handledAny = true
                    onDetailWindow = true
                    hasOrderContent = true
                    val texts = windowItemsFull.map { it.text }
                    val type = detectType(texts)
                    needsRetry = handleDetail(
                        windowItems = windowItemsFull,
                        allItems = allItems,
                        texts = texts,
                        button = acceptBtn,
                        winBounds = entry.bounds,
                        type = type,
                        s = s,
                        debugTrace = debugTrace
                    )
                    break
                }
            }

            if (!onDetailWindow) {
                val listResult = handleList(roots, allItems, primaryWinBounds, s, debugTrace)
                handledAny = listResult.first
                needsRetry = listResult.second
                if (handledAny) hasOrderContent = true

                if (s.autoRefreshOrder && handledAny) {
                    scheduleAutoRefresh()
                } else {
                    cancelAutoRefresh()
                }
            }

            if (handledAny) {
                urgent = true
                nextAllowedAt = 0L
                if (now - lastOrderSeenAt > 3000L) orderFirstSeenAt = now
                lastOrderSeenAt = now
                if (needsRetry && now - orderFirstSeenAt < ORDER_WATCH_MS && !pending) {
                    pending = true
                    val jitterRetry = if (s.humanizeInput) Random.nextLong(250L, 400L) else ORDER_RETRY_MS
                    handler.postDelayed(task, jitterRetry)
                }
            }
        } else {
            cancelAutoRefresh()
            if (debugEnabled) {
                val texts = allItems.map { it.text }
                val dist = OrderParser.findPickupDistanceM(allItems)
                val price = extractBasePrice(allItems, anyAcceptBtn)
                val rating = extractRating(allItems, texts)
                if (anyAcceptBtn != null || dist != null || price != null) {
                    hasOrderContent = true
                    debugTrace?.apply {
                        append("[PREVIEW MONITOR OFF] price=").append(price)
                        append(" distM=").append(dist)
                        append(" rating=").append(rating)
                        append(" acceptBtn=").append(anyAcceptBtn?.text)
                        append('\n')
                    }
                }
            }
        }

        if (!hasOrderContent && debugEnabled) {
            val joined = allItems.joinToString(" ") { it.text }.lowercase()
            if (anyAcceptBtn != null ||
                joined.contains("tawarkan") ||
                joined.contains("batalkan") ||
                joined.contains("jemput") ||
                joined.contains("tunai") ||
                joined.contains("qris")
            ) {
                hasOrderContent = true
            }
        }

        if (debugEnabled && (forceDebugImmediate || hasOrderContent || now - lastDebugDumpAt > DEBUG_DUMP_INTERVAL_MS)) {
            lastDebugDumpAt = now
            val report = buildDebugReport(roots, allItems, s, debugTrace?.toString() ?: "")
            AppRepository.updateDebugDump(report, isOrderScreen = hasOrderContent)
        }

        if (now - lastDumpAt > DUMP_INTERVAL_MS) {
            lastDumpAt = now
            AppRepository.updateDump(NodeReader.dump(roots[0]))
        }
    }

    private fun buildDebugReport(
        roots: List<AccessibilityNodeInfo>,
        allItems: List<NodeItem>,
        s: AppSettings,
        trace: String
    ): String {
        val sb = StringBuilder()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        sb.append("=== MODEMAGER DEBUG REPORT ===\n")
        sb.append("Waktu: ").append(time).append('\n')
        sb.append("Monitor: ").append(if (AppRepository.monitoring) "ON" else "OFF")
            .append(" | Service: ").append(if (AppRepository.serviceConnected) "CONNECTED" else "DISCONNECTED")
            .append(" | Pulang: ").append(if (s.homeModeActive) "ON" else "OFF")
            .append(" | Windows: ").append(roots.size).append('\n')
        sb.append("Aksi: Terima=").append(s.autoAuction)
            .append(", TawarMax=").append(s.autoOfferHighest)
            .append(", Kurir=").append(s.autoCourier)
            .append(", Skip=").append(s.autoSkipOrder)
            .append(", Refresh=").append(s.autoRefreshOrder).append('\n')
        sb.append("Filter: Harga=").append(if (s.priceFilter) "${s.minPrice}-${s.maxPrice}" else "OFF")
            .append(", Jarak=").append(if (s.distanceFilter) "<=${s.maxDistanceM}m" else "OFF")
            .append(", Rating=").append(if (s.ratingFilter) ">=${s.minRating}" else "OFF")
            .append(", MapWL=").append(if (s.mapWhitelist.enabled) "${s.mapWhitelist.radiusM}m" else "OFF")
            .append(", MapBL=").append(if (s.mapBlacklist.enabled) "${s.mapBlacklist.radiusM}m" else "OFF")
            .append('\n')
        if (trace.isNotBlank()) {
            sb.append("\n=== TRACE PARSER & FILTER ===\n")
            sb.append(trace.trimEnd()).append('\n')
        }
        sb.append("\n=== FLAT ITEMS (${allItems.size}) ===\n")
        allItems.take(90).forEachIndexed { idx, item ->
            sb.append(idx).append(". ")
            if (item.viewId.isNotEmpty()) sb.append('#').append(item.viewId).append(' ')
            sb.append('"').append(item.text.replace('\n', ' ')).append("\" ")
                .append(item.bounds.left).append(',').append(item.bounds.top)
                .append('-').append(item.bounds.right).append(',').append(item.bounds.bottom)
                .append('\n')
        }
        sb.append('\n')
        sb.append(NodeReader.dumpDetailed(roots))
        return sb.toString()
    }

    private fun findAcceptButton(items: List<NodeItem>): NodeItem? {
        for (item in items) {
            val idMatch = item.viewId.contains("accept", ignoreCase = true) &&
                !item.viewId.contains("cashless", ignoreCase = true)
            if (OrderParser.isAcceptButtonText(item.text) || idMatch) {
                val clickableParent = findClickableAncestor(item.node)
                if (clickableParent != null) {
                    val combined = NodeReader.combinedSubtreeText(clickableParent)
                    val rect = Rect()
                    clickableParent.getBoundsInScreen(rect)
                    val bestRect = if (rect.width() > 0 && rect.height() > 0) rect else item.bounds
                    val bestText = if (combined.isNotBlank()) combined else item.text
                    if (!bestText.contains("accept qris", ignoreCase = true)) {
                        return NodeItem(
                            clickableParent,
                            bestText,
                            bestRect,
                            NodeReader.shortViewId(clickableParent),
                            clickableParent.isVisibleToUser && item.isVisible
                        )
                    }
                } else if (OrderParser.isAcceptButtonText(item.text)) {
                    return item
                }
            }
        }
        return null
    }

    private fun findSubmitOfferButton(items: List<NodeItem>): NodeItem? {
        for (item in items) {
            if (OrderParser.isSubmitOfferButtonText(item.text)) {
                val clickableParent = findClickableAncestor(item.node)
                if (clickableParent != null) {
                    val combined = NodeReader.combinedSubtreeText(clickableParent)
                    val rect = Rect()
                    clickableParent.getBoundsInScreen(rect)
                    val bestRect = if (rect.width() > 0 && rect.height() > 0) rect else item.bounds
                    val bestText = if (combined.isNotBlank()) combined else item.text
                    return NodeItem(
                        clickableParent,
                        bestText,
                        bestRect,
                        NodeReader.shortViewId(clickableParent),
                        clickableParent.isVisibleToUser && item.isVisible
                    )
                }
                return item
            }
        }
        return null
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = node
        var up = 0
        while (cur != null && up < 10) {
            if (cur.isClickable && cur.isEnabled) return cur
            cur = cur.parent
            up++
        }
        return null
    }

    private fun detectType(texts: List<String>): OrderType {
        val joined = texts.joinToString(" ").lowercase()
        return when {
            joined.contains("kurir") ||
                joined.contains("pengiriman") ||
                joined.contains("antar barang") ||
                joined.contains("courier") ||
                joined.contains("delivery") -> OrderType.COURIER
            else -> OrderType.TRANSPORT
        }
    }

    private fun extractBasePrice(items: List<NodeItem>, acceptBtn: NodeItem?): Int? {
        val byId = items.firstOrNull { item ->
            (item.viewId.contains("stage_price", ignoreCase = true) ||
                item.viewId.contains("order_price", ignoreCase = true)) &&
                OrderParser.parsePriceRp(item.text) != null
        }?.let { OrderParser.parsePriceRp(it.text) }
        if (byId != null) return byId
        if (acceptBtn != null) {
            val fromBtn = OrderParser.parsePriceRp(acceptBtn.text)
            if (fromBtn != null) return fromBtn
        }
        val standalone = items.filter { OrderParser.isPriceText(it.text) }
            .mapNotNull { OrderParser.parsePriceRp(it.text) }
        return standalone.minOrNull()
    }

    private fun extractRating(items: List<NodeItem>, texts: List<String>): Pair<Double, Int>? {
        val ratingNode = items.firstOrNull {
            it.viewId.contains("textview_rating", ignoreCase = true) &&
                !it.viewId.contains("rides_done", ignoreCase = true)
        }
        val ridesNode = items.firstOrNull { it.viewId.contains("rides_done", ignoreCase = true) }
        if (ratingNode != null) {
            val r = ratingNode.text.replace(',', '.').toDoubleOrNull()
            val c = ridesNode?.text?.filter { it.isDigit() }?.toIntOrNull() ?: 0
            if (r != null && r in 0.0..5.0) return Pair(r, c)
        }
        return OrderParser.parseRating(texts.joinToString(" "))
    }

    private fun evaluateOrder(order: ScreenOrder, s: AppSettings): Pair<OrderStatus, String> {
        if (s.distanceFilter) {
            val dist = order.pickupDistanceM
            if (dist == null) {
                return Pair(OrderStatus.UNREADABLE, "Filter jarak aktif, jarak jemput tidak terbaca")
            }
            if (dist > s.maxDistanceM) {
                return Pair(
                    OrderStatus.REJECTED,
                    "Jarak " + formatMeters(dist) + " melebihi batas " + formatMeters(s.maxDistanceM)
                )
            }
        }
        val decision = OrderFilterEngine.shouldProcessOrder(order, s)
        return Pair(decision.status, decision.reason)
    }

    private fun scheduleHumanTap(
        actionKey: String,
        node: AccessibilityNodeInfo,
        bounds: Rect,
        winBounds: Rect,
        isVisible: Boolean,
        s: AppSettings,
        minDelayMs: Long,
        maxDelayMs: Long,
        followUp: (() -> Unit)? = null
    ): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (scheduledActionKey == actionKey && now - scheduledActionAt < 900L) {
            return true
        }
        scheduledActionKey = actionKey
        scheduledActionAt = now
        val delay = if (s.humanizeInput) Random.nextLong(minDelayMs, maxDelayMs + 1) else 35L
        handler.postDelayed({
            try {
                if (AuthManager.isAuthorized && AppRepository.monitoring && AppRepository.remainingCooldownSec() == 0) {
                    performTap(node, bounds, winBounds, isVisible, humanize = s.humanizeInput)
                    followUp?.invoke()
                }
            } catch (_: Exception) {
            }
        }, delay)
        return true
    }

    private fun isFastPathMatch(order: ScreenOrder): Boolean {
        val cached = lastPassedListOrder ?: return false
        if (SystemClock.elapsedRealtime() - lastPassedListAt > 6000L) return false
        if (order.priceRp != null && cached.priceRp != null && order.priceRp != cached.priceRp) return false
        if (order.pickupDistanceM != null && cached.pickupDistanceM != null && order.pickupDistanceM != cached.pickupDistanceM) {
            return false
        }
        val d1 = order.destinationText.trim()
        val d2 = cached.destinationText.trim()
        if (d1.isNotEmpty() && d2.isNotEmpty() &&
            !d1.equals(d2, ignoreCase = true) &&
            !d1.contains(d2, ignoreCase = true) &&
            !d2.contains(d1, ignoreCase = true)
        ) {
            return false
        }
        val priceMatch = order.priceRp != null && order.priceRp == cached.priceRp
        val destMatch = d1.isNotEmpty() && d2.isNotEmpty()
        return priceMatch || destMatch
    }

    private fun handleDetail(
        windowItems: List<NodeItem>,
        allItems: List<NodeItem>,
        texts: List<String>,
        button: NodeItem,
        winBounds: Rect,
        type: OrderType,
        s: AppSettings,
        debugTrace: StringBuilder?
    ): Boolean {
        val price = extractBasePrice(windowItems, button) ?: extractBasePrice(allItems, button)
        val rating = extractRating(windowItems, texts)
            ?: extractRating(allItems, allItems.map { it.text })

        var distance = OrderParser.findPickupDistanceM(windowItems)
            ?: OrderParser.findPickupDistanceM(allItems)
        if (distance == null) {
            val cached = lastClickedListOrder
            if (cached != null &&
                SystemClock.elapsedRealtime() - lastClickedListAt < 10000L &&
                (cached.priceRp == price || price == null)
            ) {
                distance = cached.pickupDistanceM
            }
        }

        val destination = AddressExtractor.destination(windowItems, button.bounds.top).ifBlank {
            AddressExtractor.destination(allItems, button.bounds.top)
        }
        val order = ScreenOrder(
            price, distance, rating?.first, rating?.second, type, texts.joinToString(" "),
            destinationText = destination
        )
        val eval = evaluateOrder(order, s)
        val fastPathMatched = eval.first != OrderStatus.REJECTED && isFastPathMatch(order)
        if (eval.first == OrderStatus.REJECTED) {
            lastPassedListOrder = null
        }
        val status = if (eval.first == OrderStatus.UNREADABLE && fastPathMatched) {
            OrderStatus.PASSED
        } else {
            eval.first
        }
        var reason = if (eval.first == OrderStatus.UNREADABLE && fastPathMatched) {
            "Fast-Path: lolos dari daftar"
        } else {
            eval.second
        }
        val sig = signature(order)
        var needsRetry = status == OrderStatus.UNREADABLE

        val detailCooldown = if (s.humanizeInput) Random.nextLong(1150L, 1650L) else 650L
        val offerCooldown = if (s.humanizeInput) Random.nextLong(1250L, 1750L) else 850L
        val tapMinMs = if (fastPathMatched) 65L else 175L
        val tapMaxMs = if (fastPathMatched) 140L else 335L

        if (status == OrderStatus.PASSED) {
            val useOfferHighest = OrderFilterEngine.isOfferHighestAllowed(s) && price != null && price >= 10_000
            val useNormalAccept = OrderFilterEngine.isAuctionAllowed(s) ||
                (OrderFilterEngine.isOfferHighestAllowed(s) && !useOfferHighest)
            if (useOfferHighest) {
                val submitOfferBtn = findSubmitOfferButton(windowItems) ?: findSubmitOfferButton(allItems)
                val offer = findHighestOffer(windowItems, price, button)
                    ?: findHighestOffer(allItems, price, button)

                if (offer != null) {
                    val gate = clickGate("tawar|" + sig, offerCooldown, maxAttempts = 3)
                    if (gate.first == 0) {
                        val offerPrice = OrderParser.parsePriceRp(offer.text) ?: 0
                        val clickableChip = findClickableAncestor(offer.node) ?: offer.node
                        val followUp: (() -> Unit)? = if (submitOfferBtn != null) {
                            {
                                val step2Delay = when {
                                    fastPathMatched && s.humanizeInput -> Random.nextLong(95L, 175L)
                                    fastPathMatched -> 75L
                                    s.humanizeInput -> Random.nextLong(190L, 340L)
                                    else -> 150L
                                }
                                handler.postDelayed({
                                    try {
                                        performTap(
                                            submitOfferBtn.node,
                                            submitOfferBtn.bounds,
                                            winBounds,
                                            submitOfferBtn.isVisible,
                                            humanize = s.humanizeInput
                                        )
                                    } catch (_: Exception) {
                                    }
                                }, step2Delay)
                            }
                        } else null

                        scheduleHumanTap(
                            actionKey = "tawar|" + sig + "|" + gate.second,
                            node = clickableChip,
                            bounds = offer.bounds,
                            winBounds = winBounds,
                            isVisible = offer.isVisible,
                            s = s,
                            minDelayMs = tapMinMs,
                            maxDelayMs = tapMaxMs,
                            followUp = followUp
                        )
                        reason = (if (fastPathMatched) "Fast-Path, t" else "Lolos, t") +
                            "awaran tertinggi " + formatRupiah(offerPrice) + " diklik"
                        needsRetry = true
                    } else if (gate.first == 1) {
                        needsRetry = true
                    } else {
                        needsRetry = false
                    }
                } else if (submitOfferBtn != null) {
                    val gate = clickGate("tawar_sub|" + sig, offerCooldown, maxAttempts = 2)
                    if (gate.first == 0) {
                        scheduleHumanTap(
                            actionKey = "tawar_sub|" + sig + "|" + gate.second,
                            node = submitOfferBtn.node,
                            bounds = submitOfferBtn.bounds,
                            winBounds = winBounds,
                            isVisible = submitOfferBtn.isVisible,
                            s = s,
                            minDelayMs = tapMinMs,
                            maxDelayMs = tapMaxMs
                        )
                        reason = if (fastPathMatched) "Fast-Path, tombol Tawarkan diklik" else "Lolos, tombol Tawarkan diklik"
                        needsRetry = true
                    } else {
                        needsRetry = gate.first == 1
                    }
                } else {
                    val scrollGate = clickGate("scroll_offer|" + sig, 900L, maxAttempts = 2)
                    if (scrollGate.first == 0) {
                        autoScrollDetailSheet(button.node, winBounds, s.humanizeInput)
                        reason = "Menggulir panel tawaran..."
                    } else {
                        reason = "Lolos, tombol tawaran tertinggi belum terlihat"
                    }
                    needsRetry = true
                }
            } else if (useNormalAccept) {
                val gate = clickGate("terima|" + sig, detailCooldown, maxAttempts = 3)
                if (gate.first == 0) {
                    scheduleHumanTap(
                        actionKey = "terima|" + sig + "|" + gate.second,
                        node = button.node,
                        bounds = button.bounds,
                        winBounds = winBounds,
                        isVisible = button.isVisible,
                        s = s,
                        minDelayMs = tapMinMs,
                        maxDelayMs = tapMaxMs
                    )
                    reason = if (fastPathMatched) "Fast-Path, Terima diklik otomatis" else "Lolos, Terima diklik otomatis"
                    needsRetry = true
                } else if (gate.first == 1) {
                    needsRetry = true
                } else {
                    needsRetry = false
                }
            } else {
                reason = "Lolos (Auto Terima dan Auto Tawar OFF, klik manual)"
            }
        }

        debugTrace?.apply {
            append("[DETAIL] btn=\"").append(button.text)
            append("\" price=").append(price)
            append(" distM=").append(distance)
            append(" rating=").append(rating)
            append(" dest=\"").append(destination).append('"')
            append(" -> ").append(status).append(": ").append(reason)
            append('\n')
        }

        record(sig, order, status, reason + destinationNote(order, s))
        return needsRetry
    }

    private fun findHighestOffer(all: List<NodeItem>, primary: Int?, acceptBtn: NodeItem?): NodeItem? {
        val header = all.firstOrNull {
            it.text.contains("Tawarkan ongkos", ignoreCase = true) ||
                it.text.contains("Tawarkan harga", ignoreCase = true) ||
                it.text.contains("Tawarkan tarif", ignoreCase = true) ||
                it.text.contains("Naikkan", ignoreCase = true) ||
                it.text.contains("Offer your fare", ignoreCase = true)
        }
        val candidates = all.filter { item ->
            if (acceptBtn != null && item.bounds == acceptBtn.bounds && item.text == acceptBtn.text) {
                return@filter false
            }
            val v = OrderParser.parsePriceRp(item.text)
            OrderParser.isPriceText(item.text) &&
                v != null &&
                (primary == null || v > primary) &&
                (header == null || header.bounds.bottom <= 0 || item.bounds.bottom <= 0 || item.bounds.top >= header.bounds.bottom - 12)
        }
        return candidates.maxWithOrNull(
            compareBy<NodeItem>({ OrderParser.parsePriceRp(it.text) ?: 0 }, { it.bounds.right })
        )
    }

    private class OrderCard(
        val containerNode: AccessibilityNodeInfo,
        val bounds: Rect,
        val items: List<NodeItem>,
        val texts: List<String>
    )

    private fun collectOrderCards(roots: List<AccessibilityNodeInfo>, allItems: List<NodeItem>): List<OrderCard> {
        val dm = resources.displayMetrics
        val cards = ArrayList<OrderCard>()
        val seenBounds = HashSet<String>()

        fun walkContainers(n: AccessibilityNodeInfo, depth: Int) {
            if (depth > 35 || cards.size >= 25) return
            val vid = NodeReader.shortViewId(n)
            if (vid == "item_order_container") {
                val r = Rect()
                n.getBoundsInScreen(r)
                val key = "${r.left},${r.top},${r.right},${r.bottom}"
                if (r.width() > 0 && r.height() > 40 && !seenBounds.contains(key)) {
                    val items = ArrayList<NodeItem>()
                    NodeReader.collect(n, items, dm.widthPixels, dm.heightPixels)
                    if (items.isNotEmpty()) {
                        seenBounds.add(key)
                        cards.add(OrderCard(n, r, items, items.map { it.text }))
                    }
                }
                return
            }
            for (i in 0 until n.childCount) {
                val c = n.getChild(i) ?: continue
                walkContainers(c, depth + 1)
            }
        }
        for (r in roots) {
            walkContainers(r, 0)
        }

        val distanceAnchors = allItems.filter { OrderParser.isPickupDistanceText(it.text) }
        val anchors = if (distanceAnchors.isNotEmpty()) {
            distanceAnchors
        } else {
            allItems.filter { OrderParser.isPriceText(it.text) }
        }

        for (anchor in anchors) {
            val alreadyCovered = cards.any { c ->
                anchor.bounds.centerY() in c.bounds.top..c.bounds.bottom
            }
            if (alreadyCovered) continue

            val row = rowInfo(anchor.node)
            val rb = row.bounds ?: anchor.bounds
            val key = "${rb.left},${rb.top},${rb.right},${rb.bottom}"
            if (!seenBounds.contains(key) && row.items.isNotEmpty()) {
                seenBounds.add(key)
                cards.add(OrderCard(row.containerNode, rb, row.items, row.texts))
            }
        }

        return cards.sortedBy { it.bounds.top }
    }

    private fun handleList(
        roots: List<AccessibilityNodeInfo>,
        all: List<NodeItem>,
        winBounds: Rect,
        s: AppSettings,
        debugTrace: StringBuilder?
    ): Pair<Boolean, Boolean> {
        val cards = collectOrderCards(roots, all)
        if (cards.isEmpty() || !isTransportRequestScreen(all, cards)) return Pair(false, false)

        val winH = winBounds.height().coerceAtLeast(300)
        val safeListTop = winBounds.top + (winH * 0.085f).toInt()
        val safeListBottom = winBounds.bottom - (winH * 0.095f).toInt()

        var clickedOne = false
        var needsRetry = false
        val rowCooldown = if (s.humanizeInput) Random.nextLong(1150L, 1650L) else 850L

        for ((idx, card) in cards.withIndex()) {
            val rowTexts = card.texts
            val rowBounds = card.bounds
            val type = detectType(rowTexts)
            val price = extractBasePrice(card.items, null)
            val rating = extractRating(card.items, rowTexts)
            val distance = OrderParser.findPickupDistanceM(card.items)

            val order = ScreenOrder(
                price, distance, rating?.first, rating?.second, type, rowTexts.joinToString(" "),
                destinationText = AddressExtractor.destination(card.items)
            )
            val eval = evaluateOrder(order, s)
            val status = eval.first
            var reason = eval.second
            val sig = signature(order)

            if (status == OrderStatus.UNREADABLE) {
                needsRetry = true
            } else if (status == OrderStatus.PASSED && !clickedOne) {
                cancelAutoRefresh()
                val inlineOfferMode = OrderFilterEngine.isOfferHighestAllowed(s) && price != null && price >= 10_000
                val inlineNormalMode = OrderFilterEngine.isAuctionAllowed(s) ||
                    (OrderFilterEngine.isOfferHighestAllowed(s) && !inlineOfferMode)
                val inlineOffer = if (inlineOfferMode) findHighestOffer(card.items, price, null) else null
                val inlineSubmitOffer = if (inlineOfferMode) findSubmitOfferButton(card.items) else null
                val inlineAccept = if (inlineNormalMode) {
                    findAcceptButton(card.items)
                } else {
                    null
                }
                val gate = clickGate("row|" + sig, rowCooldown, maxAttempts = 2)
                if (gate.first == 0) {
                    val nowPassed = SystemClock.elapsedRealtime()
                    lastClickedListOrder = order
                    lastClickedListAt = nowPassed
                    lastPassedListOrder = order
                    lastPassedListAt = nowPassed

                    if (inlineOffer != null && inlineSubmitOffer != null) {
                        val offerPrice = OrderParser.parsePriceRp(inlineOffer.text) ?: 0
                        val clickableChip = findClickableAncestor(inlineOffer.node) ?: inlineOffer.node
                        val step2Delay = if (s.humanizeInput) Random.nextLong(110L, 195L) else 80L
                        scheduleHumanTap(
                            actionKey = "row_offer|" + sig + "|" + gate.second,
                            node = clickableChip,
                            bounds = inlineOffer.bounds,
                            winBounds = winBounds,
                            isVisible = inlineOffer.isVisible,
                            s = s,
                            minDelayMs = 85L,
                            maxDelayMs = 175L,
                            followUp = {
                                handler.postDelayed({
                                    try {
                                        performTap(
                                            inlineSubmitOffer.node,
                                            inlineSubmitOffer.bounds,
                                            winBounds,
                                            inlineSubmitOffer.isVisible,
                                            humanize = s.humanizeInput
                                        )
                                    } catch (_: Exception) {
                                    }
                                }, step2Delay)
                            }
                        )
                        reason = "Inline: tawaran tertinggi " + formatRupiah(offerPrice) + " diklik dari daftar"
                    } else {
                        val targetNode = inlineAccept?.node ?: findInfoClickTarget(card)
                        val targetBounds = inlineAccept?.bounds ?: safeCardTapBounds(rowBounds, safeListTop, safeListBottom, winBounds)
                        scheduleHumanTap(
                            actionKey = "row|" + sig + "|" + gate.second,
                            node = targetNode,
                            bounds = targetBounds,
                            winBounds = winBounds,
                            isVisible = true,
                            s = s,
                            minDelayMs = if (inlineAccept != null) 85L else 110L,
                            maxDelayMs = if (inlineAccept != null) 180L else 220L
                        )
                        reason = if (inlineAccept != null) {
                            "Lolos, Terima diklik langsung dari daftar"
                        } else {
                            "Lolos, order dibuka otomatis (Fast-Path)"
                        }
                    }
                    clickedOne = true
                    needsRetry = true
                } else if (gate.first == 1) {
                    needsRetry = true
                }
            } else if (status == OrderStatus.REJECTED && s.autoSkipOrder) {
                val nowSkip = SystemClock.elapsedRealtime()
                val skipReady = !s.humanizeInput || (nowSkip - lastSkipActionAt >= skipBurstGapMs)
                if (!skipReady) {
                    needsRetry = true
                } else {
                    val hideBtn = card.items.firstOrNull {
                        it.viewId.contains("options_container_hide", ignoreCase = true) ||
                            it.text.equals("Sembunyikan", ignoreCase = true)
                    }
                    if (hideBtn != null && hideBtn.bounds.left < winBounds.right) {
                        lastSkipActionAt = nowSkip
                        skipBurstGapMs = if (s.humanizeInput) Random.nextLong(420L, 780L) else 0L
                        scheduleHumanTap(
                            actionKey = "hide|" + sig,
                            node = hideBtn.node,
                            bounds = hideBtn.bounds,
                            winBounds = winBounds,
                            isVisible = hideBtn.isVisible,
                            s = s,
                            minDelayMs = 200L,
                            maxDelayMs = 380L
                        )
                        reason += " (disembunyikan)"
                    } else if (rowBounds.centerY() in safeListTop..safeListBottom && canSkip("skip|" + sig)) {
                        lastSkipActionAt = nowSkip
                        skipBurstGapMs = if (s.humanizeInput) Random.nextLong(420L, 780L) else 0L
                        val swipeDelay = if (s.humanizeInput) Random.nextLong(220L, 410L) else 60L
                        handler.postDelayed({
                            try {
                                if (AuthManager.isAuthorized && AppRepository.monitoring && AppRepository.remainingCooldownSec() == 0) {
                                    swipeRight(rowBounds, winBounds, humanize = s.humanizeInput)
                                }
                            } catch (_: Exception) {
                            }
                        }, swipeDelay)
                        reason += " (order di-skip otomatis)"
                    }
                }
            }

            debugTrace?.apply {
                append("[LIST #").append(idx).append("] bounds=").append(rowBounds.top).append('-').append(rowBounds.bottom)
                append(" price=").append(price)
                append(" distM=").append(distance)
                append(" rating=").append(rating)
                append(" dest=\"").append(order.destinationText).append('"')
                append(" -> ").append(status).append(": ").append(reason)
                append('\n')
            }

            record(sig, order, status, reason + destinationNote(order, s))
        }
        return Pair(true, needsRetry)
    }

    private fun findInfoClickTarget(card: OrderCard): AccessibilityNodeInfo {
        val infoNode = card.items.firstOrNull {
            it.viewId == "item_order_container_info" ||
                it.viewId == "info_textview_stage_price_view" ||
                it.viewId == "order_info_textview_to_addresses"
        }?.node
        return infoNode ?: card.containerNode
    }

    private fun safeCardTapBounds(row: Rect, safeTop: Int, safeBottom: Int, winBounds: Rect): Rect {
        val w = winBounds.width()
        val left = maxOf(row.left, winBounds.left + (w * 0.16f).toInt())
        val right = minOf(row.right, winBounds.left + (w * 0.88f).toInt())
        val top = row.top.coerceIn(safeTop, (safeBottom - 10).coerceAtLeast(safeTop))
        val bottom = row.bottom.coerceIn(top + 10, safeBottom.coerceAtLeast(top + 10))
        return Rect(left, top, maxOf(left + 10, right), bottom)
    }

    private class RowData(
        val texts: List<String>,
        val bounds: Rect?,
        val items: List<NodeItem>,
        val containerNode: AccessibilityNodeInfo
    )

    private fun rowInfo(start: AccessibilityNodeInfo): RowData {
        var bestTexts = NodeReader.subtreeTexts(start)
        var bestNode: AccessibilityNodeInfo = start
        var cur = start.parent
        var up = 0
        while (cur != null && up < 12) {
            val vid = NodeReader.shortViewId(cur)
            if (vid == "item_order_container") {
                bestTexts = NodeReader.subtreeTexts(cur)
                bestNode = cur
                break
            }
            val t = NodeReader.subtreeTexts(cur)
            val distCount = t.count { OrderParser.isPickupDistanceText(it) }
            val priceCount = t.count { OrderParser.isPriceText(it) }
            if (distCount > 1 || priceCount > 1) break
            bestTexts = t
            bestNode = cur
            cur = cur.parent
            up++
        }
        val dm = resources.displayMetrics
        val items = ArrayList<NodeItem>()
        NodeReader.collect(bestNode, items, dm.widthPixels, dm.heightPixels)
        if (items.isEmpty()) return RowData(bestTexts, null, items, bestNode)
        val rect = Rect(items[0].bounds)
        for (i in 1 until items.size) rect.union(items[i].bounds)
        return RowData(bestTexts, rect, items, bestNode)
    }

    private fun destinationNote(o: ScreenOrder, s: AppSettings): String {
        val anyLocationFilter = s.addressFilter ||
            s.addressBlacklistFilter ||
            s.mapWhitelist.enabled ||
            s.mapBlacklist.enabled ||
            s.homeModeActive
        if (!anyLocationFilter) return ""
        return if (o.destinationText.isBlank()) " [tujuan: tidak terbaca]"
        else " [tujuan: " + o.destinationText.take(40) + "]"
    }

    private fun signature(o: ScreenOrder): String =
        "" + o.priceRp + "|" + o.pickupDistanceM + "|" + o.rating + "|" + o.reviews

    private fun clickGate(key: String, cooldownMs: Long, maxAttempts: Int): Pair<Int, Int> {
        val now = SystemClock.elapsedRealtime()
        if (clickStates.size > 200) clickStates.clear()
        var st = clickStates[key]
        if (st != null && now - st.first > CLICK_WINDOW_MS) st = null
        if (st == null) {
            clickStates[key] = ClickState(now, now, 1)
            return Pair(0, 1)
        }
        if (st.count >= maxAttempts) return Pair(2, st.count)
        if (now - st.last < cooldownMs) return Pair(1, st.count)
        st.last = now
        st.count++
        return Pair(0, st.count)
    }

    private fun canSkip(key: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (skipped.size > 200) skipped.clear()
        val last = skipped[key]
        if (last != null && now - last < SKIP_COOLDOWN_MS) return false
        skipped[key] = now
        return true
    }

    private fun swipeRight(bounds: Rect, winBounds: Rect, humanize: Boolean): Boolean {
        if (bounds.height() <= 0) return false
        val w = winBounds.width().toFloat()
        val baseY = bounds.exactCenterY().coerceIn((winBounds.top + 16).toFloat(), (winBounds.bottom - 16).toFloat())
        val startX = winBounds.left + (if (humanize) w * Random.nextDouble(0.13, 0.21).toFloat() else w * 0.14f)
        val endX = winBounds.left + (if (humanize) w * Random.nextDouble(0.80, 0.89).toFloat() else w * 0.86f)
        val midX = (startX + endX) * 0.5f
        val arcY = (if (humanize) baseY + Random.nextDouble(-14.0, 14.0).toFloat() else baseY)
            .coerceIn((winBounds.top + 12).toFloat(), (winBounds.bottom - 12).toFloat())
        val endY = (if (humanize) baseY + Random.nextDouble(-8.0, 8.0).toFloat() else baseY)
            .coerceIn((winBounds.top + 12).toFloat(), (winBounds.bottom - 12).toFloat())
        val duration = if (humanize) Random.nextLong(190L, 295L) else 200L

        val path = Path()
        path.moveTo(startX, baseY)
        path.quadTo(midX, arcY, endX, endY)
        val stroke = GestureDescription.StrokeDescription(path, 0, duration)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun autoScrollDetailSheet(anchorNode: AccessibilityNodeInfo, winBounds: Rect, humanize: Boolean): Boolean {
        var cur: AccessibilityNodeInfo? = anchorNode
        var up = 0
        while (cur != null && up < 12) {
            if (cur.isScrollable) {
                if (cur.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) return true
            }
            cur = cur.parent
            up++
        }
        val h = winBounds.height()
        if (h < 220) return false
        val x = winBounds.exactCenterX() + (if (humanize) Random.nextDouble(-24.0, 24.0).toFloat() else 0f)
        val startY = (winBounds.top + h * 0.72f).coerceIn((winBounds.top + 20).toFloat(), (winBounds.bottom - 16).toFloat())
        val endY = (winBounds.top + h * 0.28f).coerceIn((winBounds.top + 20).toFloat(), (winBounds.bottom - 16).toFloat())
        val path = Path()
        path.moveTo(x, startY)
        path.lineTo(x, endY)
        val stroke = GestureDescription.StrokeDescription(path, 0, if (humanize) Random.nextLong(160L, 230L) else 180L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun record(sig: String, o: ScreenOrder, status: OrderStatus, reason: String) {
        val now = SystemClock.elapsedRealtime()
        if (recorded.size > 200) recorded.clear()
        val last = recorded[sig]
        if (last != null && now - last < RECORD_COOLDOWN_MS) return
        recorded[sig] = now
        AppRepository.addOrder(
            Order(
                id = System.nanoTime(),
                timeMillis = System.currentTimeMillis(),
                priceRp = o.priceRp,
                pickupDistanceM = o.pickupDistanceM,
                rating = o.rating,
                type = o.type,
                status = status,
                reason = reason
            )
        )
    }

    private fun performTap(
        node: AccessibilityNodeInfo,
        fallbackBounds: Rect?,
        winBounds: Rect,
        isVisible: Boolean,
        humanize: Boolean
    ): Boolean {
        val r = Rect()
        node.getBoundsInScreen(r)
        val target = if (fallbackBounds != null && fallbackBounds.width() > 0 && fallbackBounds.height() > 0) {
            fallbackBounds
        } else if (r.width() > 0 && r.height() > 0) {
            r
        } else {
            val clicked = fallbackAccessibilityClick(node)
            autoScrollDetailSheet(node, winBounds, humanize)
            return clicked
        }

        val cyRaw = target.exactCenterY()
        val clippedOrOffscreen = !isVisible ||
            target.height() <= 4 ||
            cyRaw >= (winBounds.bottom - 8) ||
            cyRaw <= (winBounds.top + 8)

        if (clippedOrOffscreen) {
            val clicked = fallbackAccessibilityClick(node)
            autoScrollDetailSheet(node, winBounds, humanize)
            if (clicked) return true
        }

        val minX = (winBounds.left + 6).toFloat()
        val maxX = (winBounds.right - 6).coerceAtLeast(winBounds.left + 10).toFloat()
        val minY = (winBounds.top + 6).toFloat()
        val maxY = (winBounds.bottom - 8).coerceAtLeast(winBounds.top + 10).toFloat()

        val cx = target.exactCenterX().coerceIn(minX, maxX)
        val cy = cyRaw.coerceIn(minY, maxY)

        val tapX: Float
        val tapY: Float
        val driftX: Float
        val driftY: Float
        val durationMs: Long

        if (humanize) {
            val maxJitterX = (target.width() * 0.24f).coerceAtMost(42f)
            val maxJitterY = (target.height() * 0.20f).coerceAtMost(18f)
            val normX = ((Random.nextFloat() + Random.nextFloat()) - 1f) * maxJitterX
            val normY = ((Random.nextFloat() + Random.nextFloat()) - 1f) * maxJitterY
            tapX = (cx + normX).coerceIn(minX, maxX)
            tapY = (cy + normY).coerceIn(minY, maxY)
            driftX = (tapX + Random.nextDouble(-2.5, 2.5).toFloat()).coerceIn(minX, maxX)
            driftY = (tapY + Random.nextDouble(-2.0, 2.0).toFloat()).coerceIn(minY, maxY)
            durationMs = Random.nextLong(48L, 108L)
        } else {
            tapX = cx
            tapY = cy
            driftX = tapX
            driftY = tapY
            durationMs = 55L
        }

        val path = Path()
        path.moveTo(tapX, tapY)
        if (driftX != tapX || driftY != tapY) {
            path.lineTo(driftX, driftY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        if (dispatchGesture(gesture, null, null)) {
            return true
        }
        return fallbackAccessibilityClick(node)
    }

    private fun fallbackAccessibilityClick(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var up = 0
        while (cur != null && up < 12) {
            if (cur.isClickable && cur.isEnabled) {
                if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            cur = cur.parent
            up++
        }
        return false
    }
}
