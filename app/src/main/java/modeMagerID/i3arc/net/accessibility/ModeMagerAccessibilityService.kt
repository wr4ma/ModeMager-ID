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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import modeMagerID.i3arc.net.filter.TextMatch
import androidx.core.app.NotificationCompat
import modeMagerID.i3arc.net.MainActivity
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.data.AppSettings
import modeMagerID.i3arc.net.data.FinanceReading
import modeMagerID.i3arc.net.data.Order
import modeMagerID.i3arc.net.data.OrderStatus
import modeMagerID.i3arc.net.data.OrderType
import modeMagerID.i3arc.net.filter.OrderFilterEngine
import modeMagerID.i3arc.net.filter.ScreenOrder
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.formatRupiah

private const val INDRIVE_PACKAGE = "sinet.startup.inDriver"
private const val EVENT_DELAY_MS = 200L
private const val DETAIL_CLICK_COOLDOWN_MS = 1500L
private const val OFFER_CLICK_COOLDOWN_MS = 3500L
private const val ROW_CLICK_COOLDOWN_MS = 3000L
private const val CLICK_WINDOW_MS = 12000L
private const val ORDER_RETRY_MS = 350L
private const val ORDER_WATCH_MS = 25000L
private const val RECORD_COOLDOWN_MS = 30000L
private const val SKIP_COOLDOWN_MS = 8000L
private const val FINANCE_INTERVAL_MS = 3000L
private const val FINANCE_TICK_MS = 5000L
private const val DUMP_INTERVAL_MS = 4000L
private const val FULL_SCAN_INTERVAL_MS = 6000L
private const val KEEP_ALIVE_CHANNEL = "modemager_keep_alive"
private const val KEEP_ALIVE_NOTIF_ID = 1001

class ModeMagerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var pending = false
    private var lastDumpAt = 0L
    private var lastFinanceAt = 0L
    private var lastFullScanAt = 0L
    private var nextAllowedAt = 0L
    private var tickScheduled = false

    private var urgent = false
    private var lastOrderSeenAt = 0L
    private var orderFirstSeenAt = 0L

    private class ClickState(var first: Long, var last: Long, var count: Int)
    private val clickStates = HashMap<String, ClickState>()
    private val recorded = HashMap<String, Long>()
    private val skipped = HashMap<String, Long>()

    private val task: Runnable = object : Runnable {
        override fun run() {
            pending = false
            val start = SystemClock.elapsedRealtime()
            if (start < nextAllowedAt) {
                // Pembacaan sebelumnya berat: tunda agar inDrive tidak tertahan (mis. loading tak selesai).
                pending = true
                handler.postDelayed(this, nextAllowedAt - start)
                return
            }
            urgent = false
            try {
                processScreen()
            } catch (e: Exception) {
                // Fail-safe: jika ada kesalahan, tidak ada tindakan.
            }
            val cost = SystemClock.elapsedRealtime() - start
            // Rem hanya untuk layar non-order (mis. Performa); layar order tidak boleh ditunda.
            if (cost > 150L && !urgent) {
                nextAllowedAt = SystemClock.elapsedRealtime() + minOf(cost * 2, 500L)
            }
        }
    }

    // Pembacaan berkala selama inDrive terbuka, supaya layar yang diam (tanpa event) tetap diperbarui.
    private val tick: Runnable = Runnable {
        tickScheduled = false
        task.run()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppRepository.init(applicationContext)
        AppRepository.updateServiceConnected(true)
        startKeepAlive()
        // Pulihkan panel melayang bila sesi monitoring sebelumnya masih ON
        // (mis. proses aplikasi sempat dimatikan sistem lalu service tersambung lagi).
        if (AppRepository.settings.floatingPanel && AppRepository.monitoring) {
            FloatingPanel.show(applicationContext)
        }
    }

    // Notifikasi foreground ringan: membuat proses jauh lebih sulit dimatikan MIUI saat
    // aplikasi ditutup / RAM dibersihkan. (Force-stop tetap menonaktifkan service, lihat Pengaturan.)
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
        } catch (e: Exception) {
            // Gagal membuat notifikasi tidak boleh menghentikan service.
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        AppRepository.updateServiceConnected(false)
        return super.onUnbind(intent)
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
        handler.removeCallbacks(tick)
        AppRepository.updateServiceConnected(false)
        try {
            stopForeground(true)
        } catch (e: Exception) {
            // abaikan
        }
        super.onDestroy()
    }

    // Semua jendela inDrive (layar utama + dialog/lelang yang bisa berupa jendela terpisah).
    private fun findInDriveRoots(): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        for (w in windows) {
            val r = w.root ?: continue
            if (r.packageName?.toString() == INDRIVE_PACKAGE) out.add(r)
        }
        if (out.isEmpty()) {
            val r = rootInActiveWindow
            if (r != null && r.packageName?.toString() == INDRIVE_PACKAGE) out.add(r)
        }
        return out
    }

    private fun processScreen() {
        val roots = findInDriveRoots()
        if (roots.isEmpty()) return
        val root = roots[0]
        val now = SystemClock.elapsedRealtime()
        val s = AppRepository.settings

        // 1) PRIORITAS: order (lelang / daftar). Dikerjakan lebih dulu, sebelum dump & saldo.
        if (AppRepository.monitoring) {
            val all = ArrayList<NodeItem>()
            for (r in roots) NodeReader.collect(r, all)

            val texts = all.map { it.text }
            val type = detectType(texts)
            val button = all.firstOrNull { it.text.startsWith("Terima dengan harga", ignoreCase = true) }

            val onOrderScreen: Boolean
            val needsRetry: Boolean
            if (button != null) {
                onOrderScreen = true
                needsRetry = handleDetail(all, texts, button, type, s)
            } else {
                val list = handleList(all, type, s)
                onOrderScreen = list.first
                needsRetry = list.second
            }

            if (onOrderScreen) {
                urgent = true
                nextAllowedAt = 0L
                if (now - lastOrderSeenAt > 3000L) orderFirstSeenAt = now
                lastOrderSeenAt = now
                // Layar order sering terisi bertahap: baca ulang cepat sampai klik berhasil
                // (atau batas waktu habis), tidak hanya menunggu event berikutnya dari inDrive.
                if (needsRetry && now - orderFirstSeenAt < ORDER_WATCH_MS && !pending) {
                    pending = true
                    handler.postDelayed(task, ORDER_RETRY_MS)
                }
                // Layar lelang: fokus ke klik, tunda dump & saldo.
                if (button != null) return
            }
        }

        // 2) Tidak mendesak: dump Node Inspector dan saldo/pendapatan.
        if (now - lastDumpAt > DUMP_INTERVAL_MS) {
            lastDumpAt = now
            AppRepository.updateDump(NodeReader.dump(root))
        }
        if (s.showFinance && !tickScheduled) {
            tickScheduled = true
            handler.postDelayed(tick, FINANCE_TICK_MS)
        }
        val sinceFinance = now - lastFinanceAt
        val needFinance = s.showFinance && sinceFinance > FINANCE_INTERVAL_MS
        if (s.showFinance && !needFinance && !pending) {
            // Terlalu cepat sejak pembacaan terakhir: jadwalkan satu pembacaan ulang.
            pending = true
            handler.postDelayed(task, FINANCE_INTERVAL_MS - sinceFinance + 100)
        }
        if (needFinance) {
            lastFinanceAt = now
            scanFinance(root, s)
        }
    }

    // Satu bacaan saldo/pendapatan beserta ukuran grup tempat ia ditemukan (grup kecil = lebih meyakinkan).
    private class FinanceCandidate(val reading: FinanceReading, val groupSize: Int)

    // Baca saldo & pendapatan untuk panel melayang (jalan walau monitoring OFF).
    // Alur: 1) cari NODE LABEL yang benar-benar label, 2) baca nominal hanya di grup kecil
    // satu induk dengan label itu, 3) pilih bacaan paling meyakinkan (grup terkecil).
    private fun scanFinance(root: AccessibilityNodeInfo, s: AppSettings) {
        val dm = resources.displayMetrics
        val balanceKeys = FinanceParser.keywordList(s.balanceKeywords)
        val earningsKeys = FinanceParser.keywordList(s.earningsKeywords)

        val labels = ArrayList<Pair<AccessibilityNodeInfo, Boolean>>() // (node, true = saldo)
        var mode = "cepat"

        // 1a) cara hemat: pencarian teks oleh sistem
        fun findByApi(keys: List<String>, isBalance: Boolean) {
            for (key in keys) {
                val hits = root.findAccessibilityNodeInfosByText(key) ?: continue
                for (hit in hits.take(6)) {
                    val text = FinanceParser.normalize(NodeReader.textOf(hit))
                    if (FinanceParser.isLabel(text, keys)) labels.add(Pair(hit, isBalance))
                }
            }
        }
        findByApi(balanceKeys, true)
        findByApi(earningsKeys, false)

        // 1b) cadangan: telusuri layar (paling sering tiap 6 detik) bila pencarian sistem kosong
        var scanned = 0
        if (labels.isEmpty()) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastFullScanAt < FULL_SCAN_INTERVAL_MS) return
            lastFullScanAt = now
            mode = "penuh"
            val items = ArrayList<NodeItem>()
            NodeReader.collectOnScreen(root, items, dm.widthPixels, dm.heightPixels)
            scanned = items.size
            for (item in items) {
                val text = FinanceParser.normalize(item.text)
                if (FinanceParser.isLabel(text, balanceKeys)) labels.add(Pair(item.node, true))
                else if (FinanceParser.isLabel(text, earningsKeys)) labels.add(Pair(item.node, false))
            }
        }

        // 2) + 3) baca nominal di sekitar tiap label, ambil yang terbaik per jenis
        var bestBalance: FinanceCandidate? = null
        var bestEarnings: FinanceCandidate? = null
        for (entry in labels.take(10)) {
            val cand = readAroundLabel(entry.first, dm.density, dm.widthPixels, dm.heightPixels) ?: continue
            if (entry.second) {
                if (isBetter(cand, bestBalance)) bestBalance = cand
            } else {
                if (isBetter(cand, bestEarnings)) bestEarnings = cand
            }
        }
        AppRepository.updateFinance(bestBalance?.reading, bestEarnings?.reading)

        // Diagnosa singkat yang tampil di Node Inspector.
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        AppRepository.updateFinanceDebug(
            time + " | mode " + mode + (if (scanned > 0) " (" + scanned + " teks)" else "") +
                " | label " + labels.size +
                " | saldo=" + describe(bestBalance) + " | pendapatan=" + describe(bestEarnings)
        )
    }

    private fun describe(c: FinanceCandidate?): String =
        if (c == null) "x" else c.reading.amount.toString() + " [" + c.reading.label + ", grup " + c.groupSize + "]"

    private fun isBetter(c: FinanceCandidate, old: FinanceCandidate?): Boolean =
        old == null || c.groupSize < old.groupSize ||
            (c.groupSize == old.groupSize && c.reading.label.length < old.reading.label.length)

    // Naik maksimal 3 tingkat dari label; di tiap tingkat baca grup (subtree) kecil dan cari nominal
    // yang menempel pada label. Berhenti jika grup terlalu besar (berisi bagian layar lain).
    private fun readAroundLabel(label: AccessibilityNodeInfo, density: Float, screenW: Int, screenH: Int): FinanceCandidate? {
        val labelRect = Rect()
        label.getBoundsInScreen(labelRect)
        var group: AccessibilityNodeInfo = label
        for (level in 1..3) {
            val parent = group.parent ?: break
            group = parent
            val items = ArrayList<NodeItem>()
            NodeReader.collectOnScreen(group, items, screenW, screenH, 0, 30)
            if (items.size >= 30) break
            val sorted = items.sortedWith(compareBy({ it.bounds.top }, { it.bounds.left }))
            val fin = sorted.map { FinanceItem(FinanceParser.normalize(it.text), it.bounds) }
            val idx = fin.indexOfFirst { it.bounds == labelRect }
            if (idx < 0) continue
            val amount = FinanceParser.amountFor(fin, idx, density) ?: continue
            return FinanceCandidate(FinanceReading(FinanceParser.cleanLabel(fin[idx].text), amount), fin.size)
        }
        return null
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
    // Mengembalikan true jika perlu dibaca ulang segera (data belum lengkap / klik belum terbukti berhasil).
    private fun handleDetail(
        all: List<NodeItem>,
        texts: List<String>,
        button: NodeItem,
        type: OrderType,
        s: AppSettings
    ): Boolean {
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

        val destination = AddressExtractor.destination(all, button.bounds.top)
        val order = ScreenOrder(
            price, distance, rating?.first, rating?.second, type, texts.joinToString(" "),
            destinationText = destination
        )
        val decision = OrderFilterEngine.shouldProcessOrder(order, s)
        val sig = signature(order)
        var reason = decision.reason
        // Data belum terbaca lengkap -> coba lagi sebentar lagi.
        var needsRetry = decision.status == OrderStatus.UNREADABLE

        if (decision.status == OrderStatus.PASSED) {
            if (OrderFilterEngine.isOfferHighestAllowed(s)) {
                val offer = findHighestOffer(all, price)
                if (offer == null) {
                    reason = "Lolos, tombol tawaran tertinggi tidak ditemukan"
                    needsRetry = true
                } else {
                    when (clickGate("tawar|" + sig, OFFER_CLICK_COOLDOWN_MS, 2)) {
                        0 -> {
                            val offerPrice = OrderParser.parsePriceRp(offer.text) ?: 0
                            reason = if (clickNode(offer.node)) {
                                "Lolos, tawaran tertinggi " + formatRupiah(offerPrice) + " diklik"
                            } else {
                                "Lolos, tetapi klik gagal"
                            }
                            needsRetry = true
                        }
                        1 -> needsRetry = true
                        else -> needsRetry = false
                    }
                }
            } else if (OrderFilterEngine.isAuctionAllowed(s)) {
                when (clickGate("terima|" + sig, DETAIL_CLICK_COOLDOWN_MS, 4)) {
                    0 -> {
                        reason = if (clickNode(button.node)) {
                            "Lolos, Terima diklik otomatis"
                        } else {
                            "Lolos, tetapi klik gagal"
                        }
                        needsRetry = true
                    }
                    1 -> needsRetry = true
                    else -> needsRetry = false
                }
            } else {
                reason = "Lolos (Auto Terima dan Auto Tawar OFF, klik manual)"
            }
        }
        record(sig, order, decision.status, reason + destinationNote(order, s))
        return needsRetry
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
    // Mengembalikan Pair(adaBarisOrder, perluBacaUlang).
    private fun handleList(all: List<NodeItem>, type: OrderType, s: AppSettings): Pair<Boolean, Boolean> {
        val distanceItems = all.filter { OrderParser.isPickupDistanceText(it.text) }
        if (distanceItems.isEmpty()) return Pair(false, false)

        var clickedOne = false
        var needsRetry = false
        for (d in distanceItems) {
            if (clickedOne) break // layar sudah berpindah ke detail, hentikan proses baris lain

            val row = rowInfo(d.node)
            val rowTexts = row.first
            val rowBounds = row.second
            val price = rowTexts.firstNotNullOfOrNull {
                if (OrderParser.isPriceText(it)) OrderParser.parsePriceRp(it) else null
            }
            val rating = OrderParser.parseRating(rowTexts.joinToString(" "))
            val distance = OrderParser.parseDistanceM(d.text)

            val order = ScreenOrder(
                price, distance, rating?.first, rating?.second, type, rowTexts.joinToString(" "),
                destinationText = AddressExtractor.destination(row.third)
            )
            val decision = OrderFilterEngine.shouldProcessOrder(order, s)
            val sig = signature(order)
            var reason = decision.reason

            if (decision.status == OrderStatus.PASSED) {
                when (clickGate("row|" + sig, ROW_CLICK_COOLDOWN_MS, 3)) {
                    0 -> {
                        if (clickNode(d.node)) {
                            clickedOne = true
                            reason = "Lolos, order dibuka otomatis"
                        } else {
                            reason = "Lolos, tetapi klik gagal"
                            needsRetry = true
                        }
                    }
                    1 -> needsRetry = true
                    else -> { }
                }
            } else if (decision.status == OrderStatus.REJECTED && s.autoSkipOrder) {
                // Tidak memenuhi kriteria sama sekali -> geser (swipe) ke KANAN agar dilewati.
                if (rowBounds != null && canSkip("skip|" + sig)) {
                    reason = if (swipeRight(rowBounds)) {
                        decision.reason + " (order di-skip otomatis)"
                    } else {
                        decision.reason + " (skip otomatis gagal)"
                    }
                }
            }
            record(sig, order, decision.status, reason + destinationNote(order, s))
        }
        return Pair(true, needsRetry)
    }

    // Naik dari node jarak sampai baris order (berhenti sebelum memuat 2 jarak),
    // sekalian kumpulkan batas (bounds) gabungan baris itu untuk keperluan swipe.
    private fun rowInfo(start: AccessibilityNodeInfo): Triple<List<String>, Rect?, List<NodeItem>> {
        var bestTexts = NodeReader.subtreeTexts(start)
        var bestNode: AccessibilityNodeInfo = start
        var cur = start.parent
        var up = 0
        while (cur != null && up < 8) {
            val t = NodeReader.subtreeTexts(cur)
            if (t.count { OrderParser.isPickupDistanceText(it) } > 1) break
            bestTexts = t
            bestNode = cur
            cur = cur.parent
            up++
        }
        val items = ArrayList<NodeItem>()
        NodeReader.collect(bestNode, items)
        if (items.isEmpty()) return Triple(bestTexts, null, items)
        val rect = Rect(items[0].bounds)
        for (i in 1 until items.size) rect.union(items[i].bounds)
        return Triple(bestTexts, rect, items)
    }

    // Catatan di riwayat: alamat tujuan yang dipakai filter, supaya mudah diperiksa.
    private fun destinationNote(o: ScreenOrder, s: AppSettings): String {
        if (!s.addressFilter && !s.addressBlacklistFilter) return ""
        return if (o.destinationText.isBlank()) " [tujuan: tidak terbaca]"
        else " [tujuan: " + o.destinationText.take(40) + "]"
    }

    private fun signature(o: ScreenOrder): String =
        "" + o.priceRp + "|" + o.pickupDistanceM + "|" + o.rating + "|" + o.reviews

    // 0 = boleh klik sekarang, 1 = masih jeda (coba lagi nanti), 2 = batas percobaan habis.
    // Jeda pendek + batas percobaan: klik yang tidak "kena" bisa diulang cepat, tanpa spam.
    private fun clickGate(key: String, cooldownMs: Long, maxAttempts: Int): Int {
        val now = SystemClock.elapsedRealtime()
        if (clickStates.size > 200) clickStates.clear()
        var st = clickStates[key]
        if (st != null && now - st.first > CLICK_WINDOW_MS) st = null
        if (st == null) {
            clickStates[key] = ClickState(now, now, 1)
            return 0
        }
        if (st.count >= maxAttempts) return 2
        if (now - st.last < cooldownMs) return 1
        st.last = now
        st.count++
        return 0
    }

    private fun canSkip(key: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (skipped.size > 200) skipped.clear()
        val last = skipped[key]
        if (last != null && now - last < SKIP_COOLDOWN_MS) return false
        skipped[key] = now
        return true
    }

    // Swipe dari kiri ke kanan melintasi baris order, meniru gestur "lewati" manual.
    // Titik Y diambil dari tengah baris; X dibentang hampir selebar layar supaya
    // gestur selalu cukup panjang untuk dikenali sebagai swipe.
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
