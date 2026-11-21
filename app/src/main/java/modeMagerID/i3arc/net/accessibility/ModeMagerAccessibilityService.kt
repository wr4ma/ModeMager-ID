package modeMagerID.i3arc.net.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.data.AppSettings
import modeMagerID.i3arc.net.data.Order
import modeMagerID.i3arc.net.data.OrderStatus
import modeMagerID.i3arc.net.data.OrderType
import modeMagerID.i3arc.net.filter.OrderFilterEngine
import modeMagerID.i3arc.net.filter.ScreenOrder
import modeMagerID.i3arc.net.ui.components.formatRupiah

private const val INDRIVE_PACKAGE = "sinet.startup.inDriver"
private const val EVENT_DELAY_MS = 300L
private const val CLICK_COOLDOWN_MS = 8000L
private const val RECORD_COOLDOWN_MS = 30000L

class ModeMagerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var pending = false
    private var lastDumpAt = 0L
    private val clicked = HashMap<String, Long>()
    private val recorded = HashMap<String, Long>()

    private val task = Runnable {
        pending = false
        try {
            processScreen()
        } catch (e: Exception) {
            // Fail-safe: jika ada kesalahan, tidak ada tindakan.
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppRepository.init(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.packageName?.toString() != INDRIVE_PACKAGE) return
        if (!pending) {
            pending = true
            handler.postDelayed(task, EVENT_DELAY_MS)
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacks(task)
        super.onDestroy()
    }

    private fun findInDriveRoot(): AccessibilityNodeInfo? {
        for (w in windows) {
            val r = w.root ?: continue
            if (r.packageName?.toString() == INDRIVE_PACKAGE) return r
        }
        val r = rootInActiveWindow
        if (r != null && r.packageName?.toString() == INDRIVE_PACKAGE) return r
        return null
    }

    private fun processScreen() {
        val root = findInDriveRoot() ?: return
        val now = SystemClock.elapsedRealtime()

        if (now - lastDumpAt > 1500) {
            lastDumpAt = now
            AppRepository.updateDump(NodeReader.dump(root))
        }

        if (!AppRepository.monitoring) return

        val s = AppRepository.settings
        val all = ArrayList<NodeItem>()
        NodeReader.collect(root, all)
        val texts = all.map { it.text }
        val type = detectType(texts)

        val button = all.firstOrNull { it.text.startsWith("Terima dengan harga", ignoreCase = true) }
        if (button != null) {
            handleDetail(all, texts, button, type, s)
        } else {
            handleList(all, type, s)
        }
    }

    private fun detectType(texts: List<String>): OrderType {
        val joined = texts.joinToString(" ").lowercase()
        return when {
            joined.contains("kurir") || joined.contains("pengiriman") || joined.contains("antar barang") -> OrderType.COURIER
            joined.contains("permintaan transportasi") -> OrderType.TRANSPORT
            else -> OrderType.UNKNOWN
        }
    }

    // Layar detail / lelangan: ada tombol "Terima dengan harga RpX".
    private fun handleDetail(
        all: List<NodeItem>,
        texts: List<String>,
        button: NodeItem,
        type: OrderType,
        s: AppSettings
    ) {
        var price = OrderParser.parsePriceRp(button.text)

        // Validasi: harga di tombol harus sama dengan salah satu teks harga di layar.
        val standalonePrices = texts.filter { OrderParser.isPriceText(it) }
            .mapNotNull { OrderParser.parsePriceRp(it) }
        if (price != null && standalonePrices.isNotEmpty() && !standalonePrices.contains(price)) {
            price = null
        }

        val distance = texts.firstNotNullOfOrNull {
            if (OrderParser.isPickupDistanceText(it)) OrderParser.parseDistanceM(it) else null
        }
        val rating = OrderParser.parseRating(texts.joinToString(" "))

        val order = ScreenOrder(price, distance, rating?.first, rating?.second, type, texts.joinToString(" "))
        val decision = OrderFilterEngine.shouldProcessOrder(order, s)
        val sig = signature(order)
        var reason = decision.reason

        if (decision.status == OrderStatus.PASSED) {
            if (OrderFilterEngine.isOfferHighestAllowed(s)) {
                val offer = findHighestOffer(all, price)
                if (offer == null) {
                    reason = "Lolos, tombol tawaran tertinggi tidak ditemukan"
                } else if (canClick("tawar|" + sig)) {
                    val offerPrice = OrderParser.parsePriceRp(offer.text) ?: 0
                    reason = if (clickNode(offer.node)) {
                        "Lolos, tawaran tertinggi " + formatRupiah(offerPrice) + " diklik"
                    } else {
                        "Lolos, tetapi klik gagal"
                    }
                }
            } else if (OrderFilterEngine.isAuctionAllowed(s)) {
                if (canClick("terima|" + sig)) {
                    reason = if (clickNode(button.node)) {
                        "Lolos, Terima diklik otomatis"
                    } else {
                        "Lolos, tetapi klik gagal"
                    }
                }
            } else {
                reason = "Lolos (Auto Terima dan Auto Tawar OFF, klik manual)"
            }
        }
        record(sig, order, decision.status, reason)
    }

    // Cari tombol harga tawaran tertinggi (di bawah "Tawarkan ongkos Anda").
    private fun findHighestOffer(all: List<NodeItem>, primary: Int?): NodeItem? {
        val header = all.firstOrNull { it.text.contains("Tawarkan ongkos", ignoreCase = true) }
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

    // Layar daftar: tiap baris order punya teks jarak berawalan "~".
    private fun handleList(all: List<NodeItem>, type: OrderType, s: AppSettings) {
        val distanceItems = all.filter { OrderParser.isPickupDistanceText(it.text) }
        if (distanceItems.isEmpty()) return

        var clickedOne = false
        for (d in distanceItems) {
            val rowTexts = rowTexts(d.node)
            val price = rowTexts.firstNotNullOfOrNull {
                if (OrderParser.isPriceText(it)) OrderParser.parsePriceRp(it) else null
            }
            val rating = OrderParser.parseRating(rowTexts.joinToString(" "))
            val distance = OrderParser.parseDistanceM(d.text)

            val order = ScreenOrder(price, distance, rating?.first, rating?.second, type, rowTexts.joinToString(" "))
            val decision = OrderFilterEngine.shouldProcessOrder(order, s)
            val sig = signature(order)
            var reason = decision.reason

            if (decision.status == OrderStatus.PASSED && !clickedOne) {
                if (canClick("row|" + sig)) {
                    if (clickNode(d.node)) {
                        clickedOne = true
                        reason = "Lolos, order dibuka otomatis"
                    } else {
                        reason = "Lolos, tetapi klik gagal"
                    }
                }
            }
            record(sig, order, decision.status, reason)
        }
    }

    // Naik dari node jarak sampai baris order (berhenti sebelum memuat 2 jarak).
    private fun rowTexts(start: AccessibilityNodeInfo): List<String> {
        var best = NodeReader.subtreeTexts(start)
        var cur = start.parent
        var up = 0
        while (cur != null && up < 8) {
            val t = NodeReader.subtreeTexts(cur)
            if (t.count { OrderParser.isPickupDistanceText(it) } > 1) break
            best = t
            cur = cur.parent
            up++
        }
        return best
    }

    private fun signature(o: ScreenOrder): String =
        "" + o.priceRp + "|" + o.pickupDistanceM + "|" + o.rating + "|" + o.reviews

    private fun canClick(key: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (clicked.size > 200) clicked.clear()
        val last = clicked[key]
        if (last != null && now - last < CLICK_COOLDOWN_MS) return false
        clicked[key] = now
        return true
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

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var up = 0
        while (cur != null && up < 8) {
            if (cur.isClickable && cur.isEnabled) {
                if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            cur = cur.parent
            up++
        }
        // Cadangan: ketuk titik tengah elemen.
        val r = Rect()
        node.getBoundsInScreen(r)
        if (r.width() <= 0 || r.height() <= 0) return false
        val path = Path()
        path.moveTo(r.exactCenterX(), r.exactCenterY())
        val stroke = GestureDescription.StrokeDescription(path, 0, 60)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }
}
