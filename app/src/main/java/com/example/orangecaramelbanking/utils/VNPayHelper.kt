package com.example.orangecaramelbanking.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.orangecaramelbanking.ui.customer.VNPayWebViewActivity
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.*
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object VNPayHelper {

    private const val TAG = "VNPayHelper"

    // Sandbox credentials
    private const val VNP_TMN_CODE = "XYFCNRGH"
    private const val VNP_HASH_SECRET = "73HVJIJG2YOMVUKIRXKB2C8DDA2QD6NK"
    private const val VNP_URL = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html"
    private const val VNP_RETURN_URL = "orangecaramelbanking://vnpay-return" // Deep link

    // Thêm scheme để phân tích URL đúng
    private const val VNP_RETURN_SCHEME = "orangecaramelbanking"
    private const val VNP_RETURN_HOST = "vnpay-return"

    data class PaymentData(
        val amount: Long,
        val orderInfo: String,
        val orderType: String = "billpayment",
        val bankCode: String = "",
        val locale: String = "vn",
        val transactionId: String
    )

    data class PaymentResult(
        val success: Boolean,
        val vnpResponseCode: String,
        val vnpTransactionNo: String,
        val vnpAmount: String,
        val vnpOrderInfo: String,
        val vnpPayDate: String,
        val message: String
    )

    fun createPaymentUrl(paymentData: PaymentData): String {
        val parameters = mutableMapOf<String, String>()

        parameters["vnp_Version"] = "2.1.0"
        parameters["vnp_Command"] = "pay"
        parameters["vnp_TmnCode"] = VNP_TMN_CODE
        parameters["vnp_Amount"] = (paymentData.amount * 100).toString()
        parameters["vnp_BankCode"] = paymentData.bankCode
        parameters["vnp_CreateDate"] = getCurrentDateTime()
        parameters["vnp_CurrCode"] = "VND"
        parameters["vnp_IpAddr"] = "192.168.1.1"
        parameters["vnp_Locale"] = paymentData.locale
        parameters["vnp_OrderInfo"] = paymentData.orderInfo
        parameters["vnp_OrderType"] = paymentData.orderType
        parameters["vnp_ReturnUrl"] = VNP_RETURN_URL
        parameters["vnp_TxnRef"] = paymentData.transactionId

        val sortedParams = parameters.toSortedMap()
        val queryString = StringBuilder()

        for ((key, value) in sortedParams) {
            if (queryString.isNotEmpty()) {
                queryString.append("&")
            }
            queryString.append(URLEncoder.encode(key, "UTF-8"))
            queryString.append("=")
            queryString.append(URLEncoder.encode(value, "UTF-8"))
        }

        val secureHash = hmacSHA512(VNP_HASH_SECRET, queryString.toString())
        val paymentUrl = "$VNP_URL?$queryString&vnp_SecureHash=$secureHash"

        Log.d(TAG, "VNPay URL created: $paymentUrl")
        return paymentUrl
    }

    fun validateVNPayResponse(params: Map<String, String>): PaymentResult {
        try {
            val vnpResponseCode = params["vnp_ResponseCode"] ?: ""
            val vnpTransactionNo = params["vnp_TransactionNo"] ?: ""
            val vnpAmount = params["vnp_Amount"] ?: ""
            val vnpOrderInfo = params["vnp_OrderInfo"] ?: ""
            val vnpPayDate = params["vnp_PayDate"] ?: ""
            val vnpSecureHash = params["vnp_SecureHash"] ?: ""

            // Loại bỏ tham số secure hash để tính lại
            val sortedParams = params.filter { it.key.startsWith("vnp_") && it.key != "vnp_SecureHash" }
                .toSortedMap()

            val queryString = StringBuilder()
            for ((key, value) in sortedParams) {
                if (queryString.isNotEmpty()) {
                    queryString.append("&")
                }
                queryString.append(URLEncoder.encode(key, "UTF-8"))
                queryString.append("=")
                queryString.append(URLEncoder.encode(value, "UTF-8"))
            }

            val calculatedHash = hmacSHA512(VNP_HASH_SECRET, queryString.toString())

            val isValid = calculatedHash == vnpSecureHash
            val isSuccess = vnpResponseCode == "00" && isValid

            val message = when (vnpResponseCode) {
                "00" -> "Giao dịch thành công"
                "07" -> "Giao dịch bị nghi ngờ gian lận"
                "09" -> "Thẻ/Tài khoản chưa đăng ký dịch vụ InternetBanking"
                "10" -> "Xác thực thông tin thẻ/tài khoản không đúng quá 3 lần"
                "11" -> "Đã hết hạn chờ thanh toán. Xin quý khách vui lòng thực hiện lại giao dịch."
                "12" -> "Thẻ/Tài khoản bị khóa"
                "13" -> "Sai mật khẩu xác thực"
                "24" -> "Khách hàng hủy giao dịch"
                "51" -> "Tài khoản không đủ số dư"
                "65" -> "Tài khoản vượt quá hạn mức giao dịch trong ngày"
                "75" -> "Ngân hàng thanh toán đang bảo trì"
                "79" -> "Sai mật khẩu thanh toán quá số lần quy định"
                "99" -> "Lỗi khác"
                else -> "Giao dịch thất bại"
            }

            return PaymentResult(
                success = isSuccess,
                vnpResponseCode = vnpResponseCode,
                vnpTransactionNo = vnpTransactionNo,
                vnpAmount = vnpAmount,
                vnpOrderInfo = vnpOrderInfo,
                vnpPayDate = vnpPayDate,
                message = message
            )

        } catch (e: Exception) {
            Log.e(TAG, "Error validating VNPay response", e)
            return PaymentResult(
                success = false,
                vnpResponseCode = "",
                vnpTransactionNo = "",
                vnpAmount = "",
                vnpOrderInfo = "",
                vnpPayDate = "",
                message = "Lỗi xác thực: ${e.message}"
            )
        }
    }

    fun openVNPayPayment(context: Context, paymentUrl: String) {
        val intent = Intent(context, VNPayWebViewActivity::class.java).apply {
            putExtra("payment_url", paymentUrl)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    // Cập nhật hàm xử lý deep link
    fun handleVNPayReturn(context: Context, url: String?): PaymentResult {
        if (url.isNullOrEmpty()) {
            return PaymentResult(
                success = false,
                vnpResponseCode = "",
                vnpTransactionNo = "",
                vnpAmount = "",
                vnpOrderInfo = "",
                vnpPayDate = "",
                message = "Không có dữ liệu trả về"
            )
        }

        Log.d(TAG, "Processing VNPay return URL: $url")

        try {
            val uri = Uri.parse(url)

            // Kiểm tra xem có phải deep link của chúng ta không
            if (uri.scheme == VNP_RETURN_SCHEME && uri.host == VNP_RETURN_HOST) {
                // Lấy query string từ fragment hoặc query
                val query = uri.query ?: uri.fragment ?: ""

                // Parse query string
                val params = parseQueryString(query)

                Log.d(TAG, "Parsed VNPay params: $params")

                return validateVNPayResponse(params)
            }

            // Nếu không phải deep link của chúng ta, có thể là URL redirect thông thường
            if (url.contains("vnp_ResponseCode")) {
                // Trích xuất query string từ URL
                val queryStart = url.indexOf("?")
                if (queryStart != -1) {
                    val query = url.substring(queryStart + 1)
                    val params = parseQueryString(query)

                    Log.d(TAG, "Parsed VNPay params from redirect URL: $params")

                    return validateVNPayResponse(params)
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error parsing VNPay return URL", e)
        }

        return PaymentResult(
            success = false,
            vnpResponseCode = "",
            vnpTransactionNo = "",
            vnpAmount = "",
            vnpOrderInfo = "",
            vnpPayDate = "",
            message = "URL không hợp lệ"
        )
    }

    // Thêm hàm để extract transaction ID từ URL
    fun extractTransactionIdFromUrl(url: String): String {
        return try {
            val uri = Uri.parse(url)
            val query = uri.query ?: uri.fragment ?: ""
            val params = parseQueryString(query)
            params["vnp_TxnRef"] ?: ""
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting transaction ID from URL", e)
            ""
        }
    }

    private fun getCurrentDateTime(): String {
        val sdf = SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault())
        return sdf.format(Date())
    }

    private fun hmacSHA512(key: String, data: String): String {
        val HMAC_SHA512 = "HmacSHA512"
        val mac = Mac.getInstance(HMAC_SHA512)
        val secretKey = SecretKeySpec(key.toByteArray(), HMAC_SHA512)
        mac.init(secretKey)
        val bytes = mac.doFinal(data.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun parseQueryString(query: String): Map<String, String> {
        val params = mutableMapOf<String, String>()

        if (query.isEmpty()) return params

        try {
            // URL decode trước khi phân tích
            val decodedQuery = URLDecoder.decode(query, "UTF-8")
            val pairs = decodedQuery.split("&")

            for (pair in pairs) {
                val keyValue = pair.split("=")
                if (keyValue.size == 2) {
                    params[keyValue[0]] = keyValue[1]
                } else if (keyValue.size == 1) {
                    params[keyValue[0]] = ""
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing query string: $query", e)
        }

        return params
    }
}