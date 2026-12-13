package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.TransferOtherBankBinding
import com.example.orangecaramelbanking.utils.VNPayHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

class TransferOtherBankActivity : AppCompatActivity() {

    private lateinit var binding: TransferOtherBankBinding
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var currentUserId: String

    // Sender account data
    private var fromAccountBalance: Long = 0
    private var fromAccountNumber: String = ""
    private var fromAccountId: String = ""
    private var senderName: String = ""

    // Hardcoded receiver information
    private val HARDCODED_BANK_CODE = "NCB"
    private val HARDCODED_BANK_NAME = "Ngân hàng Quốc dân (NCB)"
    private val HARDCODED_RECEIVER_ACCOUNT = "9704198526191432198"
    private val HARDCODED_RECEIVER_NAME = "NGUYEN VAN A"

    // Face ID dialog reference
    private var faceIdDialog: FaceIdDialogFragment? = null

    companion object {
        private const val TAG = "TransferOtherBank"
        private const val MIN_TRANSFER_AMOUNT = 10000L
        private const val MAX_TRANSFER_AMOUNT = 100000000L
        const val HIGH_VALUE_THRESHOLD = 5000000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = TransferOtherBankBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialize Firebase
        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        currentUserId = auth.currentUser?.uid ?: ""

        if (currentUserId.isEmpty()) {
            Toast.makeText(this, "Please login again", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        loadSenderAccount()
        setupListeners()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        // Ẩn các trường không cần thiết
        binding.layoutBankSelection.visibility = View.GONE
        binding.layoutAccountNumber.visibility = View.GONE
        binding.layoutReceiverName.visibility = View.GONE

        // Hiển thị thông tin hardcoded
        showHardcodedInfo()
    }

    private fun showHardcodedInfo() {
        // Tạo một CardView hoặc TextView để hiển thị thông tin hardcoded
        val hardcodedInfo = """
            💳 Transfer Information:
            
            Bank: $HARDCODED_BANK_NAME
            Account: **** ${HARDCODED_RECEIVER_ACCOUNT.takeLast(4)}
            Name: $HARDCODED_RECEIVER_NAME
            
            ⚠️ This is a demo transfer
        """.trimIndent()

        Log.d(TAG, "Hardcoded info: Bank=$HARDCODED_BANK_NAME, Account=****${HARDCODED_RECEIVER_ACCOUNT.takeLast(4)}, Name=$HARDCODED_RECEIVER_NAME")
    }

    private fun loadSenderAccount() {
        firestore.collection("checkingAccount")
            .whereEqualTo("customerId", currentUserId)
            .whereEqualTo("accountType", "CHECKING")
            .limit(1)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    val document = querySnapshot.documents[0]
                    fromAccountId = document.id
                    fromAccountBalance = document.getLong("balance") ?: 0L
                    fromAccountNumber = document.getString("accountNumber") ?: ""
                    senderName = document.getString("customerName") ?: ""

                    // Update UI
                    binding.txtFromAccountBalance.text = "Balance: ${formatCurrency(fromAccountBalance)}"
                    if (fromAccountNumber.isNotEmpty() && fromAccountNumber.length >= 4) {
                        val last4Digits = fromAccountNumber.substring(fromAccountNumber.length - 4)
                        binding.txtFromAccountNumber.text = "**** $last4Digits"
                    } else {
                        binding.txtFromAccountNumber.text = "**** ----"
                    }

                    binding.txtFromAccountType.text = "Checking Account"

                    Log.d(TAG, "Sender account loaded: ID=$fromAccountId, Number=$fromAccountNumber, Balance=$fromAccountBalance")

                } else {
                    Toast.makeText(this, "No checking account found", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading account", e)
                Toast.makeText(this, "Error loading account", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun setupListeners() {
        // Chỉ cần listener cho Amount và Description
        binding.etAmount.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateAmount()
            }
            override fun afterTextChanged(s: Editable?) {
                checkFormValidity()
            }
        })

        // Description có thể optional
        binding.etDescription.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                checkFormValidity()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Continue button
        binding.btnContinue.setOnClickListener {
            if (validateForm()) {
                processTransaction()
            }
        }
    }

    private fun validateAmount(): Boolean {
        val amountText = binding.etAmount.text.toString().trim()

        if (amountText.isEmpty()) {
            hideFeeInfo()
            return false
        }

        try {
            val amount = amountText.toLong()

            // Kiểm tra số tiền tối thiểu
            if (amount < MIN_TRANSFER_AMOUNT) {
                showError("Minimum transfer amount is ${formatCurrency(MIN_TRANSFER_AMOUNT)}")
                hideFeeInfo()
                return false
            }

            // Kiểm tra số tiền tối đa
            if (amount > MAX_TRANSFER_AMOUNT) {
                showError("Maximum transfer amount is ${formatCurrency(MAX_TRANSFER_AMOUNT)}")
                hideFeeInfo()
                return false
            }

            // Kiểm tra số dư
            if (amount > fromAccountBalance) {
                showError("Insufficient balance")
                hideFeeInfo()
                return false
            }

            // Tính phí chuyển khoản (0.1% hoặc tối thiểu 3,000 VND)
            val fee = calculateTransferFee(amount)
            val totalAmount = amount + fee

            if (totalAmount > fromAccountBalance) {
                showError("Insufficient balance including fee")
                hideFeeInfo()
                return false
            }

            // Hiển thị thông tin phí
            showFeeInfo(amount, fee, totalAmount)
            clearError()
            return true

        } catch (e: NumberFormatException) {
            showError("Invalid amount")
            hideFeeInfo()
            return false
        }
    }

    private fun calculateTransferFee(amount: Long): Long {
        // Phí liên ngân hàng: 0.1% của số tiền, tối thiểu 3000 VND
        val feePercentage = (amount * 0.001).toLong()
        return maxOf(feePercentage, 3000L)
    }

    private fun showFeeInfo(amount: Long, fee: Long, totalAmount: Long) {
        binding.txtFeeInfo.text = "Transfer fee: ${formatCurrency(fee)}"
        binding.txtFeeInfo.visibility = View.VISIBLE
        binding.txtTotalAmount.text = "Total: ${formatCurrency(totalAmount)}"
        binding.txtTotalAmount.visibility = View.VISIBLE
    }

    private fun hideFeeInfo() {
        binding.txtFeeInfo.visibility = View.GONE
        binding.txtTotalAmount.visibility = View.GONE
    }

    private fun showError(message: String) {
        binding.txtError.text = message
        binding.txtError.visibility = View.VISIBLE
    }

    private fun clearError() {
        binding.txtError.text = ""
        binding.txtError.visibility = View.GONE
    }

    private fun checkFormValidity() {
        val amountValid = validateAmount()
        binding.btnContinue.isEnabled = amountValid
    }

    private fun validateForm(): Boolean {
        return validateAmount()
    }

//    private fun proceedToOtp() {
//        val amountText = binding.etAmount.text.toString().trim()
//        val description = binding.etDescription.text.toString().trim()
//
//        try {
//            val amount = amountText.toLong()
//            val fee = calculateTransferFee(amount)
//            val totalAmount = amount + fee
//
//            // Generate transaction data
//            val transactionId = generateTransactionId()
//
//            // Chuyển sang màn hình OTP với thông tin hardcoded
//            navigateToOtpScreen(
//                transactionId = transactionId,
//                amount = amount,
//                fee = fee,
//                totalAmount = totalAmount,
//                description = description
//            )
//
//        } catch (e: NumberFormatException) {
//            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
//        }
//    }
//
//    private fun navigateToOtpScreen(
//        transactionId: String,
//        amount: Long,
//        fee: Long,
//        totalAmount: Long,
//        description: String
//    ) {
//        val userEmail = auth.currentUser?.email ?: ""
//
//        Log.d(TAG, "Navigating to OTP for interbank transfer")
//        Log.d(TAG, "Hardcoded Bank: $HARDCODED_BANK_NAME ($HARDCODED_BANK_CODE)")
//        Log.d(TAG, "Hardcoded Receiver: $HARDCODED_RECEIVER_NAME - $HARDCODED_RECEIVER_ACCOUNT")
//        Log.d(TAG, "Amount: $amount, Fee: $fee, Total: $totalAmount")
//
//        val intent = Intent(this, OtpVerificationOtherBankActivity::class.java).apply {
//            putExtra("transactionId", transactionId)
//            putExtra("amount", amount)
//            putExtra("fee", fee)
//            putExtra("totalAmount", totalAmount)
//            putExtra("receiverAccount", HARDCODED_RECEIVER_ACCOUNT)
//            putExtra("receiverName", HARDCODED_RECEIVER_NAME)
//            putExtra("bankCode", HARDCODED_BANK_CODE)
//            putExtra("bankName", HARDCODED_BANK_NAME)
//            putExtra("description", description)
//            putExtra("senderAccount", fromAccountNumber)
//            putExtra("senderAccountId", fromAccountId)
//            putExtra("senderName", senderName)
//            putExtra("email", userEmail)
//        }
//        startActivity(intent)
//    }
private fun processTransaction() {
    val amountText = binding.etAmount.text.toString().trim()
    val description = binding.etDescription.text.toString().trim()

    try {
        val amount = amountText.toLong()
        val fee = calculateTransferFee(amount)
        val totalAmount = amount + fee

        // Kiểm tra nếu là giao dịch giá trị cao (≥ 5 triệu)
        if (amount >= HIGH_VALUE_THRESHOLD) {
            // Kiểm tra xem customer đã đăng ký Face ID chưa
            checkFaceIdRegistration(amount, description, fee, totalAmount)
        } else {
            // Giao dịch giá trị thấp, gọi VNPay trực tiếp
            callVNPay(amount, description, fee, totalAmount, faceVerified = false)
        }

    } catch (e: NumberFormatException) {
        Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
    }
}

    // Thêm hàm kiểm tra Face ID registration
    private fun checkFaceIdRegistration(
        amount: Long,
        description: String,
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
                    showFaceIdDialog(amount, description, fee, totalAmount)
                } else {
                    // Chưa đăng ký Face ID, hỏi người dùng
                    showFaceIdNotRegisteredDialog(amount, description, fee, totalAmount)
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error checking Face ID registration", e)
                // Fallback to direct VNPay
                callVNPay(amount, description, fee, totalAmount, faceVerified = false)
            }
    }

    // Thêm hàm hiển thị Face ID dialog
    private fun showFaceIdDialog(
        amount: Long,
        description: String,
        fee: Long,
        totalAmount: Long
    ) {
        Log.d(TAG, "DEBUG: showFaceIdDialog called with amount=$amount")
        val dialog = FaceIdDialogFragment.newInstance(
            amount = amount,
            receiverName = HARDCODED_RECEIVER_NAME,
            receiverAccount = HARDCODED_RECEIVER_ACCOUNT,
            description = description,
            senderAccountId = fromAccountId,
            receiverAccountId = null,
            senderAccountNumber = fromAccountNumber,
            receiverUserId = null,
            transactionType = "INTERBANK"
        )

        // Lưu reference
        faceIdDialog = dialog

        dialog.setFaceIdCallback(object : FaceIdDialogFragment.FaceIdCallback {
            override fun onFaceIdVerified(transactionId: String, otpCode: String) {
                Log.d(TAG, "DEBUG: onFaceIdVerified callback FIRED!")
                Log.d(TAG, "DEBUG: transactionId=$transactionId")

                runOnUiThread {
                    // Face ID xác thực thành công, gọi VNPay ngay lập tức
                    Toast.makeText(
                        this@TransferOtherBankActivity,
                        "Face ID xác thực thành công!",
                        Toast.LENGTH_SHORT
                    ).show()

                    // Gọi VNPay với transaction ID từ Face ID
                    callVNPay(amount, description, fee, totalAmount,
                        faceVerified = true, transactionId = transactionId)
                }
            }

            override fun onFaceIdFailed(error: String) {
                Log.d(TAG, "DEBUG: onFaceIdFailed: $error")
                runOnUiThread {
                    Toast.makeText(
                        this@TransferOtherBankActivity,
                        "$error\nTiếp tục với VNPay",
                        Toast.LENGTH_SHORT
                    ).show()

                    callVNPay(amount, description, fee, totalAmount, faceVerified = false)
                }
            }

            override fun onFaceIdCancelled() {
                Log.d(TAG, "DEBUG: onFaceIdCancelled")
                runOnUiThread {
                    Toast.makeText(
                        this@TransferOtherBankActivity,
                        "Đã hủy xác thực Face ID",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })

        Log.d(TAG, "DEBUG: Showing dialog...")
        try {
            dialog.show(supportFragmentManager, "FaceIdDialog")
        } catch (e: Exception) {
            Log.e(TAG, "Error showing dialog", e)
            Toast.makeText(this, "Lỗi hiển thị Face ID", Toast.LENGTH_SHORT).show()
            callVNPay(amount, description, fee, totalAmount, faceVerified = false)
        }
    }

    // Thêm hàm hiển thị thông báo chưa đăng ký Face ID
    private fun showFaceIdNotRegisteredDialog(
        amount: Long,
        description: String,
        fee: Long,
        totalAmount: Long
    ) {
        android.app.AlertDialog.Builder(this)
            .setPositiveButton("Tiếp tục với VNPay") { dialog, _ ->
                dialog.dismiss()
                callVNPay(amount, description, fee, totalAmount, faceVerified = false)
            }
            .setNegativeButton("Hủy") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    // Hàm gọi VNPay
    private fun callVNPay(
        amount: Long,
        description: String,
        fee: Long,
        totalAmount: Long,
        faceVerified: Boolean,
        transactionId: String? = null
    ) {
        // Tạo transaction ID nếu không có từ Face ID
        val finalTransactionId = transactionId ?: generateTransactionId()

        // Lưu transaction vào Firestore
        saveTransactionBeforeVNPay(
            transactionId = finalTransactionId,
            amount = amount,
            description = description,
            fee = fee,
            totalAmount = totalAmount,
            faceVerified = faceVerified
        )

        // Tạo order info
        val orderInfo = if (description.isNotEmpty()) {
            "Chuyển khoản liên ngân hàng: $description"
        } else {
            "Chuyển khoản đến $HARDCODED_RECEIVER_NAME"
        }

        // Tạo payment data cho VNPay
        val paymentData = VNPayHelper.PaymentData(
            amount = amount,
            orderInfo = orderInfo,
            orderType = "other",
            bankCode = HARDCODED_BANK_CODE,
            locale = "vn",
            transactionId = finalTransactionId
        )

        // Tạo VNPay URL
        val paymentUrl = VNPayHelper.createPaymentUrl(paymentData)

        // Mở VNPay WebView
        VNPayHelper.openVNPayPayment(this, paymentUrl)
    }

    private fun saveTransactionBeforeVNPay(
        transactionId: String,
        amount: Long,
        description: String,
        fee: Long,
        totalAmount: Long,
        faceVerified: Boolean
    ) {
        val transactionData = hashMapOf<String, Any>(
            "transactionId" to transactionId,
            "senderId" to currentUserId,
            "senderAccountId" to fromAccountId,
            "senderAccount" to fromAccountNumber,
            "senderName" to senderName,
            "receiverAccount" to HARDCODED_RECEIVER_ACCOUNT,
            "receiverName" to HARDCODED_RECEIVER_NAME,
            "bankCode" to HARDCODED_BANK_CODE,
            "bankName" to HARDCODED_BANK_NAME,
            "amount" to amount,
            "fee" to fee,
            "totalAmount" to totalAmount,
            "description" to description,
            "timestamp" to System.currentTimeMillis(),
            "status" to "PENDING_VNPAY",
            "type" to "INTERBANK",
            "faceVerified" to faceVerified,
            "highValue" to (amount >= HIGH_VALUE_THRESHOLD),
            "paymentGateway" to "VNPAY"
        )

        // Lưu vào interbankTransactions (theo VNPayWebViewActivity)
        firestore.collection("interbankTransactions")
            .document(transactionId)
            .set(transactionData)
            .addOnSuccessListener {
                Log.d(TAG, "Transaction saved to interbankTransactions: $transactionId")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error saving transaction", e)
            }
    }

    private fun formatCurrency(amount: Long): String {
        return try {
            val formatter = NumberFormat.getCurrencyInstance(Locale.US)
            formatter.format(amount)
        } catch (e: Exception) {
            "$amount"
        }
    }

    private fun generateTransactionId(): String {
        return "TRX_IB_${UUID.randomUUID().toString().substring(0, 8).uppercase()}"
    }
    override fun onDestroy() {
        super.onDestroy()
        // Clear reference
        faceIdDialog = null
    }
}