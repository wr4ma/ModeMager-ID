package modeMagerID.i3arc.net.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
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
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import modeMagerID.i3arc.net.MainActivity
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
private const val EVENT_DELAY_MS = 120L
private const val DETAIL_CLICK_COOLDOWN_MS = 900L
private const val OFFER_CLICK_COOLDOWN_MS = 2500L
private const val ROW_CLICK_COOLDOWN_MS = 1800L
private const val CLICK_WINDOW_MS = 12000L
private const val ORDER_RETRY_MS = 280L
private const val ORDER_WATCH_MS = 25000L
private const val RECORD_COOLDOWN_MS = 30000L
private const val SKIP_COOLDOWN_MS = 8000L
private const val DUMP_INTERVAL_MS = 4000L
private const val DEBUG_DUMP_INTERVAL_MS = 900L
private const val KEEP_ALIVE_CHANNEL = "modemager_keep_alive"
private const val KEEP_ALIVE_NOTIF_ID = 1001

class ModeMagerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var pending = false
    private var lastDumpAt = 0L
    private var lastDebugDumpAt = 0L
    private var nextAllowedAt = 0L

    private var urgent = false
    private var lastOrderSeenAt = 0L
    private var orderFirstSeenAt = 0L

    // Simpan order terakhir yang diklik dari daftar sebagai fallback jarak untuk jendela detail.
    private var lastClickedListOrder: ScreenOrder? = null
    private var lastClickedListAt = 0L

    private class ClickState(var first: Long, var last: Long, var count: Int)
    private val clickStates = HashMap<String, ClickState>()
    private val recorded = HashMap<String, Long>()
    private val skipped = HashMap<String, Long>()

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
                processScreen()
            } catch (_: Exception) {
                // Fail-safe
            }
            val cost = SystemClock.elapsedRealtime() - start
            if (cost > 150L && !urgent) {
                nextAllowedAt = SystemClock.elapsedRealtime() + minOf(cost * 2, 400L)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppRepository.init(applicationContext)
        AppRepository.updateServiceConnected(true)
        startKeepAlive()
        if (AppRepository.settings.floatingPanel && AppRepository.monitoring) {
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
        AppRepository.updateServiceConnected(false)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.packageName?.toString() != INDRIVE_PACKAGE) return
        val type = event.eventType
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            type == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            handler.removeCallbacks(task)
            pending = false
            nextAllowedAt = 0L
            task.run()
            return
        }
        if (!pending) {
            pending = true
            handler.postDelayed(task, EVENT_DELAY_MS)
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacks(task)
        AppRepository.updateServiceConnected(false)
        try {
            stopForeground(true)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private fun findInDriveRoots(): List<AccessibilityNodeInfo> {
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
        val out = ArrayList<AccessibilityNodeInfo>()
        for (w in winList) {
            val r = w.root ?: continue
            out.add(r)
        }
        val activeRoot = rootInActiveWindow
        if (activeRoot != null && activeRoot.packageName?.toString() == INDRIVE_PACKAGE) {
            if (out.none { it == activeRoot }) {
                out.add(0, activeRoot)
            }
        }
        return out
    }

    private fun processScreen() {
        val roots = findInDriveRoots()
        if (roots.isEmpty()) return
        val now = SystemClock.elapsedRealtime()
        val s = AppRepository.settings
        val dm = resources.displayMetrics
        val debugTrace = if (s.debugMode) StringBuilder() else null

        val allItems = ArrayList<NodeItem>()
        for (r in roots) {
            NodeReader.collect(r, allItems, dm.widthPixels, dm.heightPixels)
        }

        var hasOrderContent = false

        if (AppRepository.monitoring) {
            var handledAny = false
            var needsRetry = false
            var onDetailWindow = false

            for (r in roots) {
                val windowItems = ArrayList<NodeItem>()
                NodeReader.collect(r, windowItems, dm.widthPixels, dm.heightPixels)
                if (windowItems.isEmpty()) continue

                val texts = windowItems.map { it.text }
                val type = detectType(texts)
                val acceptBtn = findAcceptButton(windowItems)

                if (acceptBtn != null) {
                    handledAny = true
                    onDetailWindow = true
                    hasOrderContent = true
                    needsRetry = handleDetail(windowItems, allItems, texts, acceptBtn, type, s, debugTrace)
                    break
                }
            }

            if (!onDetailWindow) {
                val type = detectType(allItems.map { it.text })
                val listResult = handleList(allItems, type, s, debugTrace)
                handledAny = listResult.first
                needsRetry = listResult.second
                if (handledAny) hasOrderContent = true
            }

            if (handledAny) {
                urgent = true
                nextAllowedAt = 0L
                if (now - lastOrderSeenAt > 3000L) orderFirstSeenAt = now
                lastOrderSeenAt = now
                if (needsRetry && now - orderFirstSeenAt < ORDER_WATCH_MS && !pending) {
                    pending = true
                    handler.postDelayed(task, ORDER_RETRY_MS)
                }
            }
        } else if (s.debugMode) {
            // Meski monitoring OFF, Mode Debug tetap menganalisis layar inDrive agar bisa diinspeksi.
            val texts = allItems.map { it.text }
            val acceptBtn = findAcceptButton(allItems)
            val dist = OrderParser.findPickupDistanceM(allItems)
            val price = texts.firstNotNullOfOrNull { if (OrderParser.isPriceText(it)) OrderParser.parsePriceRp(it) else null }
            val rating = OrderParser.parseRating(texts.joinToString(" "))
            if (acceptBtn != null || dist != null || price != null) {
                hasOrderContent = true
                debugTrace?.apply {
                    append("[PREVIEW MONITOR OFF] price=").append(price)
                    append(" distM=").append(dist)
                    append(" rating=").append(rating)
                    append(" acceptBtn=").append(acceptBtn?.text)
                    append('\n')
                }
            }
        }

        if (s.debugMode && (hasOrderContent || now - lastDebugDumpAt > DEBUG_DUMP_INTERVAL_MS)) {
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
            .append(" | Windows: ").append(roots.size).append('\n')
        sb.append("Aksi: Terima=").append(s.autoAuction)
            .append(", TawarMax=").append(s.autoOfferHighest)
            .append(", Kurir=").append(s.autoCourier)
            .append(", Skip=").append(s.autoSkipOrder).append('\n')
        sb.append("Filter: Harga=").append(if (s.priceFilter) "${s.minPrice}-${s.maxPrice}" else "OFF")
            .append(", Jarak=").append(if (s.distanceFilter) "<=${s.maxDistanceM}m" else "OFF")
            .append(", Rating=").append(if (s.ratingFilter) ">=${s.minRating}" else "OFF")
            .append(", Whitelist=").append(if (s.addressFilter) s.addressKeyword else "OFF")
            .append(", Blacklist=").append(if (s.addressBlacklistFilter) s.addressBlacklist else "OFF")
            .append('\n')
        if (trace.isNotBlank()) {
            sb.append("\n=== TRACE PARSER & FILTER ===\n")
            sb.append(trace.trimEnd()).append('\n')
        }
        sb.append("\n=== FLAT ITEMS (${allItems.size}) ===\n")
        allItems.take(80).forEachIndexed { idx, item ->
            sb.append(idx).append(". \"").append(item.text.replace('\n', ' ')).append("\" ")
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
            if (OrderParser.isAcceptButtonText(item.text)) {
                val clickableParent = findClickableAncestor(item.node)
                if (clickableParent != null) {
                    val combined = NodeReader.combinedSubtreeText(clickableParent)
                    val rect = Rect()
                    clickableParent.getBoundsInScreen(rect)
                    val bestRect = if (rect.width() > 0 && rect.height() > 0) rect else item.bounds
                    val bestText = if (combined.isNotBlank()) combined else item.text
                    return NodeItem(clickableParent, bestText, bestRect)
                }
                return item
            }
        }
        return null
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = node
        var up = 0
        while (cur != null && up < 6) {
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

    // Layar detail / jendela lelangan order.
    private fun handleDetail(
        windowItems: List<NodeItem>,
        allItems: List<NodeItem>,
        texts: List<String>,
        button: NodeItem,
        type: OrderType,
        s: AppSettings,
        debugTrace: StringBuilder?
    ): Boolean {
        val standalonePrices = texts.filter { OrderParser.isPriceText(it) }
            .mapNotNull { OrderParser.parsePriceRp(it) }
        val price = OrderParser.parsePriceRp(button.text) ?: standalonePrices.firstOrNull()

        val rating = OrderParser.parseRating(texts.joinToString(" "))
            ?: OrderParser.parseRating(allItems.joinToString(" ") { it.text })

        var distance = OrderParser.findPickupDistanceM(windowItems)
            ?: OrderParser.findPickupDistanceM(allItems)
        if (distance == null) {
            val cached = lastClickedListOrder
            if (cached != null &&
                SystemClock.elapsedRealtime() - lastClickedListAt < 8000L &&
                cached.priceRp == price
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
        val status = eval.first
        var reason = eval.second
        val sig = signature(order)
        var needsRetry = status == OrderStatus.UNREADABLE

        if (status == OrderStatus.PASSED) {
            if (OrderFilterEngine.isOfferHighestAllowed(s)) {
                val offer = findHighestOffer(windowItems, price)
                if (offer == null) {
                    reason = "Lolos, tombol tawaran tertinggi tidak ditemukan"
                    needsRetry = true
                } else {
                    val gate = clickGate("tawar|" + sig, OFFER_CLICK_COOLDOWN_MS, 4)
                    if (gate.first == 0) {
                        val offerPrice = OrderParser.parsePriceRp(offer.text) ?: 0
                        val clicked = clickNode(offer.node, offer.bounds, forceGesture = gate.second > 1)
                        reason = if (clicked) {
                            "Lolos, tawaran tertinggi " + formatRupiah(offerPrice) + " diklik"
                        } else {
                            "Lolos, tetapi klik gagal"
                        }
                        needsRetry = true
                    } else if (gate.first == 1) {
                        needsRetry = true
                    } else {
                        needsRetry = false
                    }
                }
            } else if (OrderFilterEngine.isAuctionAllowed(s)) {
                val gate = clickGate("terima|" + sig, DETAIL_CLICK_COOLDOWN_MS, 5)
                if (gate.first == 0) {
                    val clicked = clickNode(button.node, button.bounds, forceGesture = gate.second > 1)
                    reason = if (clicked) {
                        "Lolos, Terima diklik otomatis"
                    } else {
                        "Lolos, tetapi klik gagal"
                    }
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

    private fun findHighestOffer(all: List<NodeItem>, primary: Int?): NodeItem? {
        val header = all.firstOrNull {
            it.text.contains("Tawarkan ongkos", ignoreCase = true) ||
                it.text.contains("Tawarkan harga", ignoreCase = true)
        }
        val candidates = all.filter { item ->
            val v = OrderParser.parsePriceRp(item.text)
            OrderParser.isPriceText(item.text) &&
                v != null &&
                (primary == null || v > primary) &&
                (header == null || item.bounds.top >= header.bounds.bottom - 5)
        }
        return candidates.maxWithOrNull(
            compareBy<NodeItem>({ OrderParser.parsePriceRp(it.text) ?: 0 }, { it.bounds.right })
        )
    }

    private enum class AnchorKind { EXPLICIT_DIST, PURE_DIST, PRICE }

    // Layar daftar order.
    private fun handleList(
        all: List<NodeItem>,
        type: OrderType,
        s: AppSettings,
        debugTrace: StringBuilder?
    ): Pair<Boolean, Boolean> {
        val explicitItems = all.filter { OrderParser.isExplicitPickupDistance(it.text) }
        val pureDistItems = if (explicitItems.isEmpty()) {
            all.filter { OrderParser.isPickupDistanceText(it.text) }
        } else {
            emptyList()
        }
        val priceItems = if (explicitItems.isEmpty() && pureDistItems.isEmpty()) {
            all.filter { OrderParser.isPriceText(it.text) }
        } else {
            emptyList()
        }

        val (anchors, kind) = when {
            explicitItems.isNotEmpty() -> Pair(explicitItems, AnchorKind.EXPLICIT_DIST)
            pureDistItems.isNotEmpty() -> Pair(pureDistItems, AnchorKind.PURE_DIST)
            priceItems.isNotEmpty() -> Pair(priceItems, AnchorKind.PRICE)
            else -> return Pair(false, false)
        }

        var clickedOne = false
        var needsRetry = false
        for ((idx, anchor) in anchors.withIndex()) {
            if (clickedOne) break

            val row = rowInfo(anchor.node, kind)
            val rowTexts = row.texts
            val rowBounds = row.bounds
            val price = rowTexts.firstNotNullOfOrNull {
                if (OrderParser.isPriceText(it)) OrderParser.parsePriceRp(it) else null
            }
            val rating = OrderParser.parseRating(rowTexts.joinToString(" "))
            val distance = OrderParser.findPickupDistanceM(row.items)
                ?: if (kind != AnchorKind.PRICE) OrderParser.parseDistanceM(anchor.text) else null

            val order = ScreenOrder(
                price, distance, rating?.first, rating?.second, type, rowTexts.joinToString(" "),
                destinationText = AddressExtractor.destination(row.items)
            )
            val eval = evaluateOrder(order, s)
            val status = eval.first
            var reason = eval.second
            val sig = signature(order)

            if (status == OrderStatus.UNREADABLE) {
                needsRetry = true
            } else if (status == OrderStatus.PASSED) {
                val inlineAccept = if (OrderFilterEngine.isAuctionAllowed(s) && !OrderFilterEngine.isOfferHighestAllowed(s)) {
                    findAcceptButton(row.items)
                } else {
                    null
                }
                val gate = clickGate("row|" + sig, ROW_CLICK_COOLDOWN_MS, 4)
                if (gate.first == 0) {
                    val targetNode = inlineAccept?.node ?: row.containerNode
                    val targetBounds = inlineAccept?.bounds ?: rowBounds ?: anchor.bounds
                    if (clickNode(targetNode, targetBounds, forceGesture = gate.second > 1)) {
                        clickedOne = true
                        needsRetry = true
                        lastClickedListOrder = order
                        lastClickedListAt = SystemClock.elapsedRealtime()
                        reason = if (inlineAccept != null) {
                            "Lolos, Terima diklik langsung dari daftar"
                        } else {
                            "Lolos, order dibuka otomatis"
                        }
                    } else {
                        reason = "Lolos, tetapi klik gagal"
                        needsRetry = true
                    }
                } else if (gate.first == 1) {
                    needsRetry = true
                }
            } else if (status == OrderStatus.REJECTED && s.autoSkipOrder) {
                if (rowBounds != null && canSkip("skip|" + sig)) {
                    reason = if (swipeRight(rowBounds)) {
                        reason + " (order di-skip otomatis)"
                    } else {
                        reason + " (skip otomatis gagal)"
                    }
                }
            }

            debugTrace?.apply {
                append("[LIST #").append(idx).append("] anchor=\"").append(anchor.text)
                append("\" price=").append(price)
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

    private class RowData(
        val texts: List<String>,
        val bounds: Rect?,
        val items: List<NodeItem>,
        val containerNode: AccessibilityNodeInfo
    )

    private fun rowInfo(start: AccessibilityNodeInfo, kind: AnchorKind): RowData {
        var bestTexts = NodeReader.subtreeTexts(start)
        var bestNode: AccessibilityNodeInfo = start
        var cur = start.parent
        var up = 0
        while (cur != null && up < 8) {
            val t = NodeReader.subtreeTexts(cur)
            val anchorCount = when (kind) {
                AnchorKind.EXPLICIT_DIST -> t.count { OrderParser.isExplicitPickupDistance(it) }
                AnchorKind.PURE_DIST -> t.count { OrderParser.isPickupDistanceText(it) }
                AnchorKind.PRICE -> t.count { OrderParser.isPriceText(it) }
            }
            if (anchorCount > 1) break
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
        if (!s.addressFilter && !s.addressBlacklistFilter) return ""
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

    private fun swipeRight(bounds: Rect): Boolean {
        if (bounds.height() <= 0) return false
        val screenW = resources.displayMetrics.widthPixels.toFloat()
        val y = bounds.exactCenterY()
        val startX = screenW * 0.12f
        val endX = screenW * 0.88f
        val path = Path()
        path.moveTo(startX, y)
        path.lineTo(endX, y)
        val stroke = GestureDescription.StrokeDescription(path, 0, 220)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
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

    private fun clickNode(
        node: AccessibilityNodeInfo,
        fallbackBounds: Rect? = null,
        forceGesture: Boolean = false
    ): Boolean {
        if (!forceGesture) {
            var cur: AccessibilityNodeInfo? = node
            var up = 0
            while (cur != null && up < 8) {
                if (cur.isClickable && cur.isEnabled) {
                    if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                }
                cur = cur.parent
                up++
            }
        }
        val r = Rect()
        node.getBoundsInScreen(r)
        val target = if (r.width() > 0 && r.height() > 0) r else (fallbackBounds ?: return false)
        if (target.width() <= 0 || target.height() <= 0) return false

        val dm = resources.displayMetrics
        val cx = target.exactCenterX().coerceIn(2f, (dm.widthPixels - 2).toFloat())
        val cy = target.exactCenterY().coerceIn(2f, (dm.heightPixels - 2).toFloat())

        val path = Path()
        path.moveTo(cx, cy)
        val stroke = GestureDescription.StrokeDescription(path, 0, 55)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }
}
