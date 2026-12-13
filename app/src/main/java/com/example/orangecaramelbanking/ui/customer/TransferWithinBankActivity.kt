package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.TransferWithinBankBinding
import com.example.orangecaramelbanking.utils.OtpGenerator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

class TransferWithinBankActivity : AppCompatActivity() {

    private lateinit var binding: TransferWithinBankBinding
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var currentUserId: String

    // Transaction data
    private var fromAccountBalance: Long = 0
    private var fromAccountNumber: String = ""
    private var fromAccountId: String = "" // Document ID của checking account
    private var receiverUserId: String? = null
    private var receiverAccountId: String? = null // Document ID của receiver checking account
    private var receiverName: String = ""
    private var faceIdDialog: FaceIdDialogFragment? = null

    companion object {
        private const val TAG = "TransferWithinBank"
        private const val MIN_TRANSFER_AMOUNT = 10000L
        private const val MAX_TRANSFER_AMOUNT = 1000000000L
        const val HIGH_VALUE_THRESHOLD = 5000000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = TransferWithinBankBinding.inflate(layoutInflater)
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
    }

    private fun loadSenderAccount() {
        // Tìm checking account của user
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
        // Account number input listener
        binding.etAccountNumber.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateAccountNumber()
            }

            override fun afterTextChanged(s: Editable?) {
                checkFormValidity()
            }
        })

        // Amount input listener
        binding.etAmount.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateAmount()
            }

            override fun afterTextChanged(s: Editable?) {
                checkFormValidity()
            }
        })

        // Continue button
        binding.btnContinue.setOnClickListener {
            if (validateForm()) {
                proceedToOtp()
            }
        }
    }

    private fun validateAccountNumber() {
        val accountNumber = binding.etAccountNumber.text.toString().trim()

        if (accountNumber.isEmpty()) {
            hideReceiverInfo()
            return
        }

        if (accountNumber == fromAccountNumber) {
            showError("Cannot transfer to your own account")
            hideReceiverInfo()
            return
        }

        // Clear previous error
        binding.tilAccountNumber.error = null
        binding.txtError.visibility = View.GONE

        // Tìm account theo accountNumber
        findAccountByNumber(accountNumber)
    }

    private fun findAccountByNumber(accountNumber: String) {
        // Tìm account với accountNumber
        firestore.collection("checkingAccount")
            .whereEqualTo("accountNumber", accountNumber)
            .whereEqualTo("accountType", "CHECKING")
            .limit(1)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    val document = querySnapshot.documents[0]
                    receiverAccountId = document.id
                    receiverUserId = document.getString("customerId") ?: ""

                    if (receiverUserId!!.isNotEmpty()) {
                        loadReceiverUserInfo(receiverUserId!!)
                    } else {
                        showError("Account holder not found")
                        hideReceiverInfo()
                    }
                } else {
                    showError("Account number not found")
                    hideReceiverInfo()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error finding account by accountNumber", e)
                showError("Error validating account")
                hideReceiverInfo()
            }
    }

    private fun loadReceiverUserInfo(userId: String) {
        // Get user info
        firestore.collection("user").document(userId)
            .get()
            .addOnSuccessListener { userDoc ->
                if (userDoc.exists()) {
                    receiverName = userDoc.getString("fullName") ?: "Unknown"
                    showReceiverInfo(receiverName)
                    binding.tilAccountNumber.error = null
                    Log.d(TAG, "Receiver found: $receiverName (User ID: $userId, Account ID: $receiverAccountId)")
                } else {
                    showError("Account holder not found")
                    hideReceiverInfo()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading receiver user info", e)
                showError("Error loading receiver info")
                hideReceiverInfo()
            }
    }

    private fun validateAmount(): Boolean {
        val amountText = binding.etAmount.text.toString().trim()

        if (amountText.isEmpty()) {
            binding.tilAmount.error = "Please enter amount"
            return false
        }

        try {
            val amount = amountText.toLong()

            if (amount < MIN_TRANSFER_AMOUNT) {
                binding.tilAmount.error = "Minimum transfer is ${formatCurrency(MIN_TRANSFER_AMOUNT)}"
                return false
            }

            if (amount > MAX_TRANSFER_AMOUNT) {
                binding.tilAmount.error = "Maximum transfer is ${formatCurrency(MAX_TRANSFER_AMOUNT)}"
                return false
            }

            if (amount > fromAccountBalance) {
                binding.tilAmount.error = "Insufficient balance"
                return false
            }

            binding.tilAmount.error = null
            return true

        } catch (e: NumberFormatException) {
            binding.tilAmount.error = "Invalid amount"
            return false
        }
    }

    private fun checkFormValidity() {
        val accountNumberValid = binding.etAccountNumber.text.toString().trim().isNotEmpty() &&
                binding.layoutReceiverInfo.visibility == View.VISIBLE
        val amountValid = validateAmount()

        binding.btnContinue.isEnabled = accountNumberValid && amountValid
    }

    private fun validateForm(): Boolean {
        val accountNumberValid = receiverUserId != null && receiverName.isNotEmpty() && receiverAccountId != null
        val amountValid = validateAmount()

        if (!accountNumberValid) {
            Toast.makeText(this, "Please enter valid account number", Toast.LENGTH_SHORT).show()
            return false
        }

        if (!amountValid) {
            return false
        }

        return true
    }

//    private fun proceedToOtp() {
//        val amountText = binding.etAmount.text.toString().trim()
//        val description = binding.etDescription.text.toString().trim()
//        val receiverAccount = binding.etAccountNumber.text.toString().trim()
//
//        try {
//            val amount = amountText.toLong()
//            val otpCode = OtpGenerator.generateOtp() // Generate OTP
//            val transactionId = generateTransactionId() // TẠO transactionId Ở ĐÂY - LƯU VÀO BIẾN
//
//            Log.d(TAG, "Generated OTP: $otpCode, Transaction ID: $transactionId")
//
//            // Prepare transaction data
//            val transactionData = hashMapOf(
//                "senderId" to currentUserId,
//                "senderAccountId" to fromAccountId,
//                "senderAccount" to fromAccountNumber,
//                "receiverId" to receiverUserId,
//                "receiverAccountId" to receiverAccountId,
//                "receiverAccount" to receiverAccount,
//                "receiverName" to receiverName,
//                "amount" to amount,
//                "description" to description,
//                "timestamp" to System.currentTimeMillis(),
//                "status" to "PENDING_OTP",
//                "type" to "WITHIN_BANK",
//                "transactionId" to transactionId, // Dùng biến transactionId
//                "otpCode" to otpCode,
//                "otpExpiry" to System.currentTimeMillis() + (2 * 60 * 1000)
//            )
//
//            Log.d(TAG, "Saving pending transaction to Firestore: $transactionId")
//
//            // Save transaction temporarily (pending OTP)
//            firestore.collection("transactions")
//                .document(transactionId) // Dùng transactionId làm document ID
//                .set(transactionData)
//                .addOnSuccessListener {
//                    Log.d(TAG, "Pending transaction saved successfully")
//                    debugCheckPendingTransaction(transactionId)
//
//                    Toast.makeText(
//                        this,
//                        "OTP: $otpCode\nValid for 2 minutes",
//                        Toast.LENGTH_LONG
//                    ).show()
//
//                    navigateToOtpScreen(
//                        transactionId = transactionId,
//                        otpCode = otpCode,
//                        amount = amount
//                    )
//                }
//                .addOnFailureListener { e ->
//                    Log.e(TAG, "Error saving transaction", e)
//                    Toast.makeText(this, "Error processing transaction", Toast.LENGTH_SHORT).show()
//                }
//
//        } catch (e: NumberFormatException) {
//            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
//        }
//    }

//    private fun navigateToOtpScreen(
//        transactionId: String,
//        otpCode: String,
//        amount: Long
//    ) {
//        val description = binding.etDescription.text.toString().trim()
//        val receiverAccount = binding.etAccountNumber.text.toString().trim()
//        val userEmail = auth.currentUser?.email ?: ""
//
//        Log.d(TAG, "Navigating to OTP with transactionId: $transactionId, OTP: $otpCode, Amount: $amount")
//
//        val intent = android.content.Intent(this, OtpVerificationActivity::class.java).apply {
//            putExtra("transactionId", transactionId) // Dùng transactionId đã nhận
//            putExtra("amount", amount)               // Dùng amount đã nhận
//            putExtra("receiverName", receiverName)
//            putExtra("receiverAccount", receiverAccount)
//            putExtra("description", description)
//            putExtra("email", userEmail)
//            putExtra("otpCode", otpCode)             // Dùng otpCode đã nhận
//        }
//        startActivity(intent)
//        finish()
//    }
private fun proceedToOtp() {
    val amountText = binding.etAmount.text.toString().trim()
    val description = binding.etDescription.text.toString().trim()
    val receiverAccount = binding.etAccountNumber.text.toString().trim()

    try {
        val amount = amountText.toLong()

        // Kiểm tra nếu là giao dịch giá trị cao (≥ 5 triệu)
        if (amount >= HIGH_VALUE_THRESHOLD) {
            // Kiểm tra xem customer đã đăng ký Face ID chưa
            checkFaceIdRegistration(amount, description, receiverAccount)
        } else {
            // Giao dịch giá trị thấp, dùng OTP bình thường
            proceedWithNormalOtp(amount, description, receiverAccount)
        }

    } catch (e: NumberFormatException) {
        Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
    }
}

    // Thêm hàm kiểm tra Face ID registration
    private fun checkFaceIdRegistration(
        amount: Long,
        description: String,
        receiverAccount: String
    ) {
        val userId = auth.currentUser?.uid ?: ""

        firestore.collection("customer").document(userId)
            .get()
            .addOnSuccessListener { document ->
                val faceImageUrl = document.getString("faceImageUrl") ?: ""
                val ekycStatus = document.getString("ekycStatus") ?: ""

                if (faceImageUrl.isNotEmpty() && ekycStatus == "VERIFIED") {
                    // Customer đã đăng ký Face ID, show Face ID dialog
                    showFaceIdDialog(amount, description, receiverAccount)
                } else {
                    // Chưa đăng ký Face ID, hỏi người dùng
                    showFaceIdNotRegisteredDialog(amount, description, receiverAccount)
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error checking Face ID registration", e)
                // Fallback to normal OTP
                proceedWithNormalOtp(amount, description, receiverAccount)
            }
    }

    // Thêm hàm hiển thị Face ID dialog
    private fun showFaceIdDialog(
        amount: Long,
        description: String,
        receiverAccount: String
    ) {
        Log.d(TAG, "DEBUG: showFaceIdDialog called with amount=$amount")
        val dialog = FaceIdDialogFragment.newInstance(
            amount = amount,
            receiverName = receiverName,
            receiverAccount = receiverAccount,
            description = description,
            senderAccountId = fromAccountId,
            receiverAccountId = receiverAccountId,
            senderAccountNumber = fromAccountNumber,
            receiverUserId = receiverUserId,
            transactionType = "WITHIN_BANK"
        )

        // Lưu reference
        faceIdDialog = dialog

        dialog.setFaceIdCallback(object : FaceIdDialogFragment.FaceIdCallback {
            override fun onFaceIdVerified(transactionId: String, otpCode: String) {
                Log.d(TAG, "DEBUG: onFaceIdVerified callback FIRED!")
                Log.d(TAG, "DEBUG: transactionId=$transactionId, otpCode=$otpCode")

                runOnUiThread {
                    // Hiển thị OTP
                    Toast.makeText(
                        this@TransferWithinBankActivity,
                        "Face ID xác thực thành công!\nOTP: $otpCode",
                        Toast.LENGTH_LONG
                    ).show()

                    // Điều hướng ngay lập tức
                    navigateToOtpScreen(
                        transactionId = transactionId,
                        otpCode = otpCode,
                        amount = amount,
                        faceVerified = true
                    )
                }
            }

            override fun onFaceIdFailed(error: String) {
                Log.d(TAG, "DEBUG: onFaceIdFailed: $error")
                runOnUiThread {
                    Toast.makeText(
                        this@TransferWithinBankActivity,
                        "$error\nSử dụng OTP thay thế",
                        Toast.LENGTH_SHORT
                    ).show()

                    proceedWithNormalOtp(amount, description, receiverAccount)
                }
            }

            override fun onFaceIdCancelled() {
                Log.d(TAG, "DEBUG: onFaceIdCancelled")
                runOnUiThread {
                    Toast.makeText(
                        this@TransferWithinBankActivity,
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
            proceedWithNormalOtp(amount, description, receiverAccount)
        }
    }

    // Thêm hàm hiển thị thông báo chưa đăng ký Face ID
    private fun showFaceIdNotRegisteredDialog(
        amount: Long,
        description: String,
        receiverAccount: String
    ) {
        android.app.AlertDialog.Builder(this)
            .setTitle("Chưa đăng ký Face ID")
            .setMessage("Giao dịch trên 5 triệu VND yêu cầu xác thực Face ID.\n\nBạn chưa đăng ký Face ID. Vui lòng liên hệ nhân viên ngân hàng để đăng ký hoặc tiếp tục với phương thức xác thực khác?")
            .setPositiveButton("Tiếp tục với OTP") { dialog, _ ->
                dialog.dismiss()
                proceedWithNormalOtp(amount, description, receiverAccount)
            }
            .setNegativeButton("Hủy") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    // Thêm hàm xử lý OTP bình thường (tách riêng)
    private fun proceedWithNormalOtp(
        amount: Long,
        description: String,
        receiverAccount: String
    ) {
        val otpCode = OtpGenerator.generateOtp()
        val transactionId = generateTransactionId()

        val transactionData = hashMapOf(
            "transactionId" to transactionId,
            "senderId" to currentUserId,
            "senderAccountId" to fromAccountId,
            "senderAccount" to fromAccountNumber,
            "receiverId" to receiverUserId,
            "receiverAccountId" to receiverAccountId,
            "receiverAccount" to receiverAccount,
            "receiverName" to receiverName,
            "amount" to amount,
            "description" to description,
            "timestamp" to System.currentTimeMillis(),
            "status" to "PENDING_OTP",
            "type" to "WITHIN_BANK",
            "otpCode" to otpCode,
            "otpExpiry" to System.currentTimeMillis() + (2 * 60 * 1000),
            "faceVerified" to false,
            "highValue" to (amount >= HIGH_VALUE_THRESHOLD)
        )

        firestore.collection("transactions")
            .document(transactionId)
            .set(transactionData)
            .addOnSuccessListener {
                Log.d(TAG, "Normal transaction saved")

                Toast.makeText(
                    this,
                    "OTP: $otpCode\nValid for 2 minutes",
                    Toast.LENGTH_LONG
                ).show()

                navigateToOtpScreen(
                    transactionId = transactionId,
                    otpCode = otpCode,
                    amount = amount,
                    faceVerified = false
                )
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error saving transaction", e)
                Toast.makeText(this, "Error processing transaction", Toast.LENGTH_SHORT).show()
            }
    }

    // Sửa hàm navigateToOtpScreen để thêm tham số faceVerified
    private fun navigateToOtpScreen(
        transactionId: String,
        otpCode: String,
        amount: Long,
        faceVerified: Boolean
    ) {
        val description = binding.etDescription.text.toString().trim()
        val receiverAccount = binding.etAccountNumber.text.toString().trim()
        val userEmail = auth.currentUser?.email ?: ""

        Log.d(TAG, "Navigating to OTP with transactionId: $transactionId, OTP: $otpCode, Amount: $amount")

        val intent = Intent(this, OtpVerificationActivity::class.java).apply {
            putExtra("transactionId", transactionId)
            putExtra("amount", amount)
            putExtra("receiverName", receiverName)
            putExtra("receiverAccount", receiverAccount)
            putExtra("description", description)
            putExtra("email", userEmail)
            putExtra("otpCode", otpCode)
            putExtra("faceVerified", faceVerified)
            putExtra("highValue", amount >= HIGH_VALUE_THRESHOLD)
        }
        startActivity(intent)
        finish()
    }

    private fun debugCheckPendingTransaction(transactionId: String) {
        firestore.collection("pendingTransactions").document(transactionId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    Log.d(TAG, "✅ DEBUG: Pending transaction EXISTS in Firestore")
                    Log.d(TAG, "✅ Transaction data: ${document.data}")
                } else {
                    Log.e(TAG, "❌ DEBUG: Pending transaction NOT FOUND in Firestore")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ DEBUG: Error checking pending transaction", e)
            }
    }

    private fun showReceiverInfo(name: String) {
        binding.layoutReceiverInfo.visibility = View.VISIBLE
        binding.txtReceiverName.text = name
        binding.txtError.visibility = View.GONE
    }

    private fun hideReceiverInfo() {
        binding.layoutReceiverInfo.visibility = View.GONE
        receiverUserId = null
        receiverAccountId = null
        receiverName = ""
    }

    private fun showError(message: String) {
        binding.txtError.text = message
        binding.txtError.visibility = View.VISIBLE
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
        return "TRX${UUID.randomUUID().toString().substring(0, 8).uppercase()}"
    }
    override fun onDestroy() {
        super.onDestroy()
        // Clear reference
        faceIdDialog = null
    }
}