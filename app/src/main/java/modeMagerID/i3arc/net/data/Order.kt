package modeMagerID.i3arc.net.data

enum class OrderType { TRANSPORT, COURIER, UNKNOWN }

enum class OrderStatus { PASSED, REJECTED, UNREADABLE }

data class Order(
    val id: Long,
    val timeMillis: Long,
    val priceRp: Int?,
    val pickupDistanceM: Int?,
    val rating: Double?,
    val type: OrderType,
    val status: OrderStatus,
    val reason: String
)

fun sampleOrders(): List<Order> {
    val now = System.currentTimeMillis()
    val min = 60_000L
    return listOf(
        Order(1, now - 2 * min, 7000, 1500, 4.95, OrderType.TRANSPORT, OrderStatus.REJECTED, "Harga di bawah minimum"),
        Order(2, now - 5 * min, 8000, 1200, 4.90, OrderType.TRANSPORT, OrderStatus.PASSED, "Memenuhi semua filter"),
        Order(3, now - 9 * min, 12500, 2000, 4.80, OrderType.TRANSPORT, OrderStatus.PASSED, "Memenuhi semua filter"),
        Order(4, now - 14 * min, 13500, 900, 5.0, OrderType.TRANSPORT, OrderStatus.REJECTED, "Harga di atas maksimum"),
        Order(5, now - 20 * min, 10000, 2500, 4.90, OrderType.TRANSPORT, OrderStatus.REJECTED, "Jarak jemput terlalu jauh"),
        Order(6, now - 27 * min, 9000, 1000, 4.50, OrderType.TRANSPORT, OrderStatus.REJECTED, "Rating terlalu rendah"),
        Order(7, now - 33 * min, null, 1800, 4.90, OrderType.UNKNOWN, OrderStatus.UNREADABLE, "DATA TIDAK TERBACA")
    )
}
