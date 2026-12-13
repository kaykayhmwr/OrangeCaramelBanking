package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.OtpVerificationBinding
import com.example.orangecaramelbanking.utils.OtpGenerator
import com.example.orangecaramelbanking.utils.VNPayHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.*

class UtilityOtpVerificationActivity : AppCompatActivity() {

    private lateinit var binding: OtpVerificationBinding
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private var transactionId: String = ""
    private var amount: Long = 0
    private var fee: Long = 0
    private var totalAmount: Long = 0
    private var description: String = ""
    private var utilityType: UtilityType = UtilityType.CUSTOM
    private var providerName: String = ""
    private var customerCode: String = ""
    private var senderAccount: String = ""
    private var senderAccountId: String = ""
    private var userEmail: String = ""
    private var extraData: Map<String, String> = emptyMap()

    private var correctOtp: String = ""
    private lateinit var countDownTimer: CountDownTimer
    private var isResendEnabled = false
    private var otpExpiryTime: Long = 0

    companion object {
        private const val TAG = "UtilityOtpVerification"
        private const val OTP_TIMEOUT_MS = 2 * 60 * 1000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = OtpVerificationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        getTransactionData()

        if (transactionId.isEmpty()) {
            Toast.makeText(this, "Transaction data missing", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        savePendingUtilityTransaction()
        startOtpTimer()
        setupListeners()
    }

    private fun getTransactionData() {
        transactionId = intent.getStringExtra("transactionId") ?: ""
        amount = intent.getLongExtra("amount", 0)
        fee = intent.getLongExtra("fee", 0)
        totalAmount = intent.getLongExtra("totalAmount", 0)
        description = intent.getStringExtra("description") ?: ""
        senderAccount = intent.getStringExtra("senderAccount") ?: ""
        senderAccountId = intent.getStringExtra("senderAccountId") ?: ""
        userEmail = intent.getStringExtra("email") ?: ""

        val utilityTypeStr = intent.getStringExtra("utilityType") ?: "CUSTOM"
        utilityType = try {
            UtilityType.valueOf(utilityTypeStr)
        } catch (e: IllegalArgumentException) {
            UtilityType.CUSTOM
        }

        providerName = intent.getStringExtra("providerName") ?: ""
        customerCode = intent.getStringExtra("customerCode") ?: ""

        @Suppress("UNCHECKED_CAST")
        extraData = intent.getSerializableExtra("extraData") as? Map<String, String> ?: emptyMap()

        correctOtp = OtpGenerator.generateOtp()
        otpExpiryTime = System.currentTimeMillis() + OTP_TIMEOUT_MS

        Log.d(TAG, "Utility payment data loaded")
        Log.d(TAG, "Utility Type: $utilityType, Provider: $providerName")
        Log.d(TAG, "Amount: $amount, Fee: $fee, Total: $totalAmount")
    }

    private fun setupUI() {
        binding.btnBackOtp.setOnClickListener {
            finish()
        }

        // Hiển thị thông tin utility
        binding.txtTransactionAmount.text = formatCurrency(amount)
        binding.txtTransactionReceiver.text = when (utilityType) {
            UtilityType.ELECTRICITY -> "Electricity Bill Payment"
            UtilityType.WATER -> "Water Bill Payment"
            UtilityType.PHONE_TOPUP -> "Phone Top-up"
            UtilityType.FLIGHT_TICKET -> "Flight Ticket Booking"
            UtilityType.MOVIE_TICKET -> "Movie Ticket Purchase"
            UtilityType.HOTEL_BOOKING -> "Hotel Booking"
            UtilityType.ECOMMERCE -> "E-commerce Payment"
            else -> "Utility Payment"
        }

        binding.txtTransactionAccount.text = providerName.ifEmpty { "Service Provider" }
        binding.txtTransactionDescription.text = description.ifEmpty { "Utility Payment" }
        binding.txtOtpEmail.text = userEmail

        // Hiển thị thông tin phí và tổng
        binding.txtFeeLabel.visibility = View.VISIBLE
        binding.txtFeeAmount.visibility = View.VISIBLE
        binding.txtFeeAmount.text = formatCurrency(fee)

        binding.txtTotalLabel.visibility = View.VISIBLE
        binding.txtTotalAmount.visibility = View.VISIBLE
        binding.txtTotalAmount.text = formatCurrency(totalAmount)
    }

    private fun savePendingUtilityTransaction() {
        val currentUser = auth.currentUser
        val senderId = currentUser?.uid ?: ""

        val pendingData = hashMapOf(
            "transactionId" to transactionId,
            "senderId" to senderId,
            "senderAccountId" to senderAccountId,
            "senderAccount" to senderAccount,
            "utilityType" to utilityType.name,
            "providerName" to providerName,
            "customerCode" to customerCode,
            "amount" to amount,
            "fee" to fee,
            "totalAmount" to totalAmount,
            "description" to description,
            "timestamp" to System.currentTimeMillis(),
            "status" to "PENDING_OTP",
            "type" to "UTILITY_PAYMENT",
            "otpCode" to correctOtp,
            "otpExpiry" to otpExpiryTime
        )

        // Thêm extra data nếu có
        if (extraData.isNotEmpty()) {
            pendingData.putAll(extraData)
        }

        firestore.collection("pendingUtilityTransactions")
            .document(transactionId)
            .set(pendingData)
            .addOnSuccessListener {
                Log.d(TAG, "Pending utility transaction saved: $transactionId")
                Toast.makeText(this, "OTP: $correctOtp", Toast.LENGTH_LONG).show()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error saving pending transaction", e)
                Toast.makeText(this, "Error saving transaction", Toast.LENGTH_SHORT).show()
            }
    }

    private fun startOtpTimer() {
        val timeLeft = otpExpiryTime - System.currentTimeMillis()

        if (timeLeft <= 0) {
            binding.txtTimer.text = "00:00"
            enableResendOtp()
            binding.txtOtpError.text = "OTP has expired"
            binding.txtOtpError.visibility = View.VISIBLE
            return
        }

        countDownTimer = object : CountDownTimer(timeLeft, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val minutes = millisUntilFinished / 1000 / 60
                val seconds = (millisUntilFinished / 1000) % 60
                binding.txtTimer.text = String.format("%02d:%02d", minutes, seconds)
            }

            override fun onFinish() {
                binding.txtTimer.text = "00:00"
                enableResendOtp()
                binding.txtOtpError.text = "OTP has expired"
                binding.txtOtpError.visibility = View.VISIBLE
            }
        }.start()
    }

    private fun setupListeners() {
        binding.etOtp.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (s?.length == 6) {
                    binding.tilOtp.error = null
                    binding.txtOtpError.visibility = View.GONE
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnResendOtp.setOnClickListener {
            if (isResendEnabled) {
                resendOtp()
            }
        }

        binding.btnVerifyOtp.setOnClickListener {
            verifyOtp()
        }
    }

    private fun verifyOtp() {
        val enteredOtp = binding.etOtp.text.toString().trim()

        if (enteredOtp.length != 6) {
            binding.tilOtp.error = "Please enter 6-digit OTP"
            return
        }

        if (System.currentTimeMillis() > otpExpiryTime) {
            binding.txtOtpError.text = "OTP has expired. Please request a new one."
            binding.txtOtpError.visibility = View.VISIBLE
            enableResendOtp()
            return
        }

        if (enteredOtp == correctOtp) {
            binding.txtOtpError.visibility = View.GONE
            Toast.makeText(this, "OTP verified!", Toast.LENGTH_SHORT).show()
            processUtilityPayment()
        } else {
            binding.txtOtpError.text = "Invalid OTP. Try again."
            binding.txtOtpError.visibility = View.VISIBLE
        }
    }

    private fun resendOtp() {
        isResendEnabled = false
        binding.btnResendOtp.isClickable = false
        binding.btnResendOtp.isFocusable = false
        binding.btnResendOtp.setTextColor(resources.getColor(android.R.color.darker_gray))

        val newOtp = OtpGenerator.generateOtp()
        val newExpiry = System.currentTimeMillis() + OTP_TIMEOUT_MS

        firestore.collection("pendingUtilityTransactions").document(transactionId)
            .update(
                "otpCode", newOtp,
                "otpExpiry", newExpiry
            )
            .addOnSuccessListener {
                correctOtp = newOtp
                otpExpiryTime = newExpiry

                if (::countDownTimer.isInitialized) {
                    countDownTimer.cancel()
                }
                startOtpTimer()

                Toast.makeText(this, "New OTP: $newOtp", Toast.LENGTH_LONG).show()
                Log.d(TAG, "New OTP generated: $newOtp")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error updating OTP", e)
                Toast.makeText(this, "Failed to generate new OTP", Toast.LENGTH_SHORT).show()
                enableResendOtp()
            }
    }

    private fun enableResendOtp() {
        binding.btnResendOtp.isClickable = true
        binding.btnResendOtp.isFocusable = true
        binding.btnResendOtp.setTextColor(resources.getColor(android.R.color.holo_blue_dark))
        isResendEnabled = true
    }

    private fun processUtilityPayment() {
        binding.btnVerifyOtp.isEnabled = false
        binding.btnVerifyOtp.text = "Processing..."

        Log.d(TAG, "Processing utility payment: $transactionId")

        firestore.runTransaction { transaction ->
            // Get sender account
            val senderRef = firestore.collection("checkingAccount").document(senderAccountId)
            val senderDoc = transaction.get(senderRef)

            if (!senderDoc.exists()) {
                throw Exception("Sender account not found")
            }

            val senderBalance = senderDoc.getLong("balance") ?: 0L

            // Check balance
            if (senderBalance < totalAmount) {
                throw Exception("Insufficient balance")
            }

            val currentUser = auth.currentUser
            val senderId = currentUser?.uid ?: ""

            // Record transaction
            val transactionData = hashMapOf<String, Any>(
                "transactionId" to transactionId,
                "type" to "UTILITY_PAYMENT",  // ← Loại giao dịch mới
                "utilityType" to utilityType.name,  // ← Thêm
                "providerName" to providerName,  // ← Thêm
                "customerCode" to customerCode,  // ← Thêm
                "senderId" to senderId,
                "senderAccountId" to senderAccountId,
                "senderAccount" to senderAccount,
                "utilityType" to utilityType.name,
                "providerName" to providerName,
                "customerCode" to customerCode,
                "amount" to amount,
                "fee" to fee,
                "totalAmount" to totalAmount,
                "description" to description,
                "type" to "UTILITY_PAYMENT",
                "status" to "PENDING_VNPAY",
                "timestamp" to System.currentTimeMillis(),
                "vnpayStatus" to "PENDING",
                "vnpayReference" to ""
            )

            // Thêm extra data
            if (extraData.isNotEmpty()) {
                transactionData.putAll(extraData)
            }

            val transactionRef = firestore.collection("transactions").document(transactionId)
            transaction.set(transactionRef, transactionData)

            // Delete pending transaction
            val pendingRef = firestore.collection("pendingUtilityTransactions").document(transactionId)
            transaction.delete(pendingRef)

            Log.d(TAG, "Utility transaction recorded successfully")

            Unit
        }.addOnSuccessListener {
            if (::countDownTimer.isInitialized) {
                countDownTimer.cancel()
            }

            Log.d(TAG, "Utility payment completed successfully")

            // Gọi VNPay API
            callVNPayApi()

        }.addOnFailureListener { e ->
            Log.e(TAG, "Utility payment failed", e)
            Toast.makeText(this, "Payment failed: ${e.message}", Toast.LENGTH_SHORT).show()
            binding.btnVerifyOtp.isEnabled = true
            binding.btnVerifyOtp.text = "Verify & Pay"
        }
    }

    private fun callVNPayApi() {
        // Tạo payment data cho VNPay
        val paymentData = VNPayHelper.PaymentData(
            amount = amount,
            // Dùng orderInfo đơn giản như interbank
            orderInfo = when (utilityType) {
                UtilityType.ELECTRICITY -> "EVN Elec Bill"
                UtilityType.WATER -> "SAWACO Water Bill"
                else -> "Utility Payment"
            },
            bankCode = "NCB",
            transactionId = transactionId
        )

        // Tạo VNPay URL
        val paymentUrl = VNPayHelper.createPaymentUrl(paymentData)

        Log.d(TAG, "Utility Payment - Using EXACT SAME VNPay call as interbank")
        Log.d(TAG, "OrderInfo: ${paymentData.orderInfo}, BankCode: ${paymentData.bankCode}")

        // Mở WebView để thanh toán
        VNPayHelper.openVNPayPayment(this, paymentUrl)
    }

    private fun formatCurrency(amount: Long): String {
        return try {
            val formatter = NumberFormat.getCurrencyInstance(Locale.US)
            formatter.format(amount)
        } catch (e: Exception) {
            "$amount"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::countDownTimer.isInitialized) {
            countDownTimer.cancel()
        }
    }
}