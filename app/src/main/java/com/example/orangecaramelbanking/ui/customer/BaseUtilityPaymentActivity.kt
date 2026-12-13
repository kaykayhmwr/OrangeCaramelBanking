package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.utils.OtpGenerator
import com.example.orangecaramelbanking.utils.VNPayHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.*

abstract class BaseUtilityPaymentActivity : AppCompatActivity() {

    protected lateinit var firestore: FirebaseFirestore
    protected lateinit var auth: FirebaseAuth

    protected var fromAccountId: String = ""
    protected var fromAccountNumber: String = ""
    protected var fromAccountBalance: Long = 0
    protected var senderName: String = ""
    protected var utilityType: UtilityType = UtilityType.CUSTOM
    protected var providerName: String = ""

    // Face ID dialog reference
    protected var faceIdDialog: FaceIdDialogFragment? = null

    companion object {
        private const val TAG = "BaseUtilityPayment"
        private const val MIN_AMOUNT = 10000L
        private const val MAX_AMOUNT = 100000000L
        const val HIGH_VALUE_THRESHOLD = 5000000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        fromAccountId = intent.getStringExtra("senderAccountId") ?: ""
        fromAccountNumber = intent.getStringExtra("senderAccountNumber") ?: ""
        senderName = intent.getStringExtra("senderName") ?: ""

        if (fromAccountId.isEmpty()) {
            Toast.makeText(this, "Account information missing", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadAccountBalance()
    }

    private fun loadAccountBalance() {
        firestore.collection("checkingAccount").document(fromAccountId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    fromAccountBalance = document.getLong("balance") ?: 0L
                    onAccountLoaded()
                } else {
                    Toast.makeText(this, "Account not found", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading account balance", e)
                Toast.makeText(this, "Error loading account", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    abstract fun onAccountLoaded()

    protected fun validateAmount(amountText: String): Pair<Boolean, Long> {
        if (amountText.isEmpty()) return Pair(false, 0L)

        try {
            val amount = amountText.toLong()

            if (amount < MIN_AMOUNT) {
                showAmountError("Minimum amount is ${formatCurrency(MIN_AMOUNT)}")
                return Pair(false, 0L)
            }

            if (amount > MAX_AMOUNT) {
                showAmountError("Maximum amount is ${formatCurrency(MAX_AMOUNT)}")
                return Pair(false, 0L)
            }

            if (amount > fromAccountBalance) {
                showAmountError("Insufficient balance")
                return Pair(false, 0L)
            }

            clearAmountError()
            return Pair(true, amount)

        } catch (e: NumberFormatException) {
            showAmountError("Invalid amount")
            return Pair(false, 0L)
        }
    }

    protected fun calculateUtilityFee(amount: Long): Long {
        // Phí cho dịch vụ utilities: 1.5% hoặc tối thiểu 2000 VND
        val feePercentage = (amount * 0.015).toLong()
        return maxOf(feePercentage, 2000L)
    }

    protected fun proceedToOtp(
        amount: Long,
        description: String,
        customerCode: String = "",
        extraData: Map<String, String> = emptyMap()
    ) {
        val fee = calculateUtilityFee(amount)
        val totalAmount = amount + fee

        // Kiểm tra nếu là giao dịch giá trị cao (≥ 5 triệu)
        if (amount >= HIGH_VALUE_THRESHOLD) {
            // Kiểm tra Face ID registration trước
            checkFaceIdRegistration(
                amount = amount,
                description = description,
                customerCode = customerCode,
                extraData = extraData,
                fee = fee,
                totalAmount = totalAmount
            )
        } else {
            // Giao dịch giá trị thấp, chuyển sang OTP bình thường
            navigateToOtpScreen(
                amount = amount,
                description = description,
                customerCode = customerCode,
                extraData = extraData,
                fee = fee,
                totalAmount = totalAmount
            )
        }
    }

    // Hàm kiểm tra Face ID registration
    private fun checkFaceIdRegistration(
        amount: Long,
        description: String,
        customerCode: String,
        extraData: Map<String, String>,
        fee: Long,
        totalAmount: Long
    ) {
        val userId = auth.currentUser?.uid ?: ""

        firestore.collection("customer").document(userId)
            .get()
            .addOnSuccessListener { document ->
                val faceImageUrl = document.getString("faceImageUrl") ?: ""
                val ekycStatus = document.getString("ekycStatus") ?: ""

                if (faceImageUrl.isNotEmpty() && ekycStatus == "VERIFIED") {
                    // Customer đã đăng ký Face ID, show Face ID dialog
                    showFaceIdDialog(
                        amount = amount,
                        description = description,
                        customerCode = customerCode,
                        extraData = extraData,
                        fee = fee,
                        totalAmount = totalAmount
                    )
                } else {
                    // Chưa đăng ký Face ID, hỏi người dùng
                    showFaceIdNotRegisteredDialog(
                        amount = amount,
                        description = description,
                        customerCode = customerCode,
                        extraData = extraData,
                        fee = fee,
                        totalAmount = totalAmount
                    )
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error checking Face ID registration", e)
                // Fallback to normal OTP
                navigateToOtpScreen(
                    amount = amount,
                    description = description,
                    customerCode = customerCode,
                    extraData = extraData,
                    fee = fee,
                    totalAmount = totalAmount
                )
            }
    }

    // Hàm hiển thị Face ID dialog
    private fun showFaceIdDialog(
        amount: Long,
        description: String,
        customerCode: String,
        extraData: Map<String, String>,
        fee: Long,
        totalAmount: Long
    ) {
        Log.d(TAG, "DEBUG: showFaceIdDialog called for utility payment")

        val dialog = FaceIdDialogFragment.newInstance(
            amount = amount,
            receiverName = providerName,
            receiverAccount = customerCode,
            description = description,
            senderAccountId = fromAccountId,
            receiverAccountId = null,
            senderAccountNumber = fromAccountNumber,
            receiverUserId = null,
            transactionType = "UTILITY_PAYMENT"
        )

        // Lưu reference
        faceIdDialog = dialog

        dialog.setFaceIdCallback(object : FaceIdDialogFragment.FaceIdCallback {
            override fun onFaceIdVerified(transactionId: String, otpCode: String) {
                Log.d(TAG, "DEBUG: Face ID verified for utility payment")
                Log.d(TAG, "DEBUG: transactionId=$transactionId")

                runOnUiThread {
                    // Face ID xác thực thành công, gọi VNPay ngay lập tức
                    Toast.makeText(
                        this@BaseUtilityPaymentActivity,
                        "Face ID xác thực thành công!",
                        Toast.LENGTH_SHORT
                    ).show()

                    // Gọi VNPay với transaction ID từ Face ID
                    callVNPayForUtility(
                        amount = amount,
                        description = description,
                        customerCode = customerCode,
                        extraData = extraData,
                        fee = fee,
                        totalAmount = totalAmount,
                        faceVerified = true,
                        transactionId = transactionId
                    )
                }
            }

            override fun onFaceIdFailed(error: String) {
                Log.d(TAG, "DEBUG: Face ID failed: $error")
                runOnUiThread {
                    Toast.makeText(
                        this@BaseUtilityPaymentActivity,
                        "$error\nTiếp tục với OTP verification",
                        Toast.LENGTH_SHORT
                    ).show()

                    // Fallback to normal OTP
                    navigateToOtpScreen(
                        amount = amount,
                        description = description,
                        customerCode = customerCode,
                        extraData = extraData,
                        fee = fee,
                        totalAmount = totalAmount
                    )
                }
            }

            override fun onFaceIdCancelled() {
                Log.d(TAG, "DEBUG: Face ID cancelled")
                runOnUiThread {
                    Toast.makeText(
                        this@BaseUtilityPaymentActivity,
                        "Đã hủy xác thực Face ID",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })

        Log.d(TAG, "DEBUG: Showing Face ID dialog...")
        try {
            dialog.show(supportFragmentManager, "FaceIdDialog")
        } catch (e: Exception) {
            Log.e(TAG, "Error showing Face ID dialog", e)
            Toast.makeText(this, "Lỗi hiển thị Face ID", Toast.LENGTH_SHORT).show()
            navigateToOtpScreen(
                amount = amount,
                description = description,
                customerCode = customerCode,
                extraData = extraData,
                fee = fee,
                totalAmount = totalAmount
            )
        }
    }

    // Hàm hiển thị thông báo chưa đăng ký Face ID
    private fun showFaceIdNotRegisteredDialog(
        amount: Long,
        description: String,
        customerCode: String,
        extraData: Map<String, String>,
        fee: Long,
        totalAmount: Long
    ) {
        AlertDialog.Builder(this)
            .setTitle("Chưa đăng ký Face ID")
            .setMessage("Bạn chưa đăng ký Face ID cho giao dịch giá trị cao (≥ 5 triệu VND).\nBạn muốn tiếp tục với xác thực OTP?")
            .setPositiveButton("Tiếp tục với OTP") { dialog, _ ->
                dialog.dismiss()
                navigateToOtpScreen(
                    amount = amount,
                    description = description,
                    customerCode = customerCode,
                    extraData = extraData,
                    fee = fee,
                    totalAmount = totalAmount
                )
            }
            .setNegativeButton("Hủy") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    // Hàm gọi VNPay cho utility payment (sau khi Face ID verified)
    private fun callVNPayForUtility(
        amount: Long,
        description: String,
        customerCode: String,
        extraData: Map<String, String>,
        fee: Long,
        totalAmount: Long,
        faceVerified: Boolean,
        transactionId: String
    ) {
        // Lưu transaction vào Firestore
        saveUtilityTransactionBeforeVNPay(
            transactionId = transactionId,
            amount = amount,
            description = description,
            customerCode = customerCode,
            extraData = extraData,
            fee = fee,
            totalAmount = totalAmount,
            faceVerified = faceVerified
        )

        // Tạo order info cho utility
        val orderInfo = when (utilityType) {
            UtilityType.ELECTRICITY -> "EVN Electricity Bill - $customerCode"
            UtilityType.WATER -> "SAWACO Water Bill - $customerCode"
            UtilityType.PHONE_TOPUP -> "Mobile Top-up - $customerCode"
            UtilityType.FLIGHT_TICKET -> "Flight Ticket - $description"
            UtilityType.MOVIE_TICKET -> "Movie Ticket - $description"
            UtilityType.HOTEL_BOOKING -> "Hotel Booking - $description"
            UtilityType.ECOMMERCE -> "E-commerce Payment - $description"
            else -> "Utility Payment - $description"
        }

        // Tạo payment data cho VNPay
        val paymentData = VNPayHelper.PaymentData(
            amount = amount,
            orderInfo = orderInfo,
            orderType = "billpayment",
            bankCode = "NCB",
            locale = "vn",
            transactionId = transactionId
        )

        // Tạo VNPay URL
        val paymentUrl = VNPayHelper.createPaymentUrl(paymentData)

        // Mở VNPay WebView
        VNPayHelper.openVNPayPayment(this, paymentUrl)
    }

    // Hàm lưu transaction utility trước khi gọi VNPay
    private fun saveUtilityTransactionBeforeVNPay(
        transactionId: String,
        amount: Long,
        description: String,
        customerCode: String,
        extraData: Map<String, String>,
        fee: Long,
        totalAmount: Long,
        faceVerified: Boolean
    ) {
        val currentUser = auth.currentUser
        val senderId = currentUser?.uid ?: ""
        val userEmail = currentUser?.email ?: ""

        val transactionData = hashMapOf<String, Any>(
            "transactionId" to transactionId,
            "senderId" to senderId,
            "senderAccountId" to fromAccountId,
            "senderAccount" to fromAccountNumber,
            "senderName" to senderName,
            "utilityType" to utilityType.name,
            "providerName" to providerName,
            "customerCode" to customerCode,
            "amount" to amount,
            "fee" to fee,
            "totalAmount" to totalAmount,
            "description" to description,
            "timestamp" to System.currentTimeMillis(),
            "status" to "PENDING_VNPAY",
            "type" to "UTILITY_PAYMENT",
            "faceVerified" to faceVerified,
            "highValue" to (amount >= HIGH_VALUE_THRESHOLD),
            "paymentGateway" to "VNPAY",
            "email" to userEmail
        )

        // Thêm extra data nếu có
        if (extraData.isNotEmpty()) {
            transactionData.putAll(extraData)
        }

        // Lưu vào transactions collection (tương tự interbankTransactions)
        firestore.collection("transactions")
            .document(transactionId)
            .set(transactionData)
            .addOnSuccessListener {
                Log.d(TAG, "Utility transaction saved before VNPay: $transactionId")

                // Cũng lưu vào interbankTransactions để VNPayWebViewActivity xử lý
                firestore.collection("interbankTransactions")
                    .document(transactionId)
                    .set(transactionData)
                    .addOnSuccessListener {
                        Log.d(TAG, "Also saved to interbankTransactions: $transactionId")
                    }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error saving utility transaction", e)
            }
    }

    // Hàm điều hướng đến OTP screen (cho giao dịch giá trị thấp hoặc fallback)
    private fun navigateToOtpScreen(
        amount: Long,
        description: String,
        customerCode: String,
        extraData: Map<String, String>,
        fee: Long,
        totalAmount: Long
    ) {
        val transactionId = generateUtilityTransactionId()
        val userEmail = auth.currentUser?.email ?: ""

        val intent = Intent(this, UtilityOtpVerificationActivity::class.java).apply {
            putExtra("transactionId", transactionId)
            putExtra("amount", amount)
            putExtra("fee", fee)
            putExtra("totalAmount", totalAmount)
            putExtra("description", description)
            putExtra("utilityType", utilityType.name)
            putExtra("providerName", providerName)
            putExtra("customerCode", customerCode)
            putExtra("senderAccount", fromAccountNumber)
            putExtra("senderAccountId", fromAccountId)
            putExtra("senderName", senderName)
            putExtra("email", userEmail)

            if (extraData.isNotEmpty()) {
                putExtra("extraData", HashMap(extraData))
            }
        }
        startActivity(intent)
    }

    protected abstract fun showAmountError(message: String)
    protected abstract fun clearAmountError()


    protected fun generateUtilityTransactionId(): String {
        return "TRX_UTIL_${UUID.randomUUID().toString().substring(0, 8).uppercase()}"
    }

    protected fun formatCurrency(amount: Long): String {
        return try {
            val formatter = NumberFormat.getCurrencyInstance(Locale.US)
            formatter.format(amount)
        } catch (e: Exception) {
            "$amount"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Clear reference
        faceIdDialog = null
    }
}
