package com.example.orangecaramelbanking.ui.customer

data class PaymentUtility(
    val utilityType: UtilityType,
    val provider: String = "",
    val customerCode: String = "", // Mã khách hàng/mã hóa đơn
    val amount: Long = 0,
    val description: String = "",
    val fee: Long = 0,
    val totalAmount: Long = 0,
    val extraData: Map<String, String> = emptyMap()
)

enum class UtilityType {
    ELECTRICITY,      // Hóa đơn điện
    WATER,            // Hóa đơn nước
    PHONE_TOPUP,      // Nạp tiền điện thoại
    FLIGHT_TICKET,    // Vé máy bay
    MOVIE_TICKET,     // Vé xem phim
    HOTEL_BOOKING,    // Đặt khách sạn
    ECOMMERCE,        // Thanh toán e-commerce
    CUSTOM            // Tùy chỉnh
}