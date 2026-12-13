package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.ActivityMortgagePaymentBinding
import com.example.orangecaramelbanking.utils.OtpGenerator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.*

class MortgagePaymentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMortgagePaymentBinding
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var currentUserId: String

    private var mortgageAccountId: String = ""
    private var mortgageAccountNumber: String = ""
    private var monthlyPayment: Long = 0
    private var loanRemain: Long = 0
    private var checkingAccountId: String = ""
    private var checkingAccountNumber: String = ""
    private var checkingBalance: Long = 0
    private var lastPaymentDate: Long = 0
    private var faceIdDialog: FaceIdDialogFragment? = null

    companion object {
        private const val TAG = "MortgagePayment"
        const val HIGH_VALUE_THRESHOLD = 5000000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMortgagePaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        currentUserId = auth.currentUser?.uid ?: ""

        mortgageAccountId = intent.getStringExtra("mortgageAccountId") ?: ""
        mortgageAccountNumber = intent.getStringExtra("mortgageAccountNumber") ?: ""

        if (mortgageAccountId.isEmpty()) {
            Toast.makeText(this, "Invalid mortgage account", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        loadAccounts()
        setupListeners()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        if (mortgageAccountNumber.isNotEmpty() && mortgageAccountNumber.length >= 4) {
            val last4Digits = mortgageAccountNumber.substring(mortgageAccountNumber.length - 4)
            binding.txtMortgageAccount.text = "Mortgage: **** $last4Digits"
        }
    }

    private fun loadAccounts() {
        // Load mortgage account details
        firestore.collection("mortgageAccount").document(mortgageAccountId)
            .get()
            .addOnSuccessListener { mortgageDoc ->
                if (mortgageDoc.exists()) {
                    monthlyPayment = mortgageDoc.getDouble("monthlyPayment")?.toLong() ?: 0L
                    loanRemain = mortgageDoc.getLong("loanRemain") ?: 0L

                    binding.txtMonthlyPayment.text = "Monthly Payment: ${formatCurrency(monthlyPayment)}"
                    binding.txtLoanRemain.text = "Remaining Balance: ${formatCurrency(loanRemain)}"

                    // Load checking account
                    loadCheckingAccount()
                    // Check last payment
                    checkLastPayment()
                } else {
                    Toast.makeText(this, "Mortgage account not found", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading mortgage account", e)
                Toast.makeText(this, "Error loading account", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun loadCheckingAccount() {
        firestore.collection("checkingAccount")
            .whereEqualTo("customerId", currentUserId)
            .whereEqualTo("accountType", "CHECKING")
            .limit(1)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    val document = querySnapshot.documents[0]
                    checkingAccountId = document.id
                    checkingAccountNumber = document.getString("accountNumber") ?: ""
                    checkingBalance = document.getLong("balance") ?: 0L

                    binding.txtCheckingBalance.text = "Available: ${formatCurrency(checkingBalance)}"

                    if (checkingAccountNumber.isNotEmpty() && checkingAccountNumber.length >= 4) {
                        val last4Digits = checkingAccountNumber.substring(checkingAccountNumber.length - 4)
                        binding.txtCheckingAccount.text = "From: **** $last4Digits"
                    }
                } else {
                    Toast.makeText(this, "No checking account found", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading checking account", e)
                Toast.makeText(this, "Error loading account", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun checkLastPayment() {
        // Kiểm tra xem tháng này đã thanh toán chưa
        val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)

        firestore.collection("transactions")
            .whereEqualTo("senderId", currentUserId)
            .whereEqualTo("receiverAccount", mortgageAccountNumber)
            .whereEqualTo("type", "MORTGAGE_PAYMENT")
            .get()
            .addOnSuccessListener { querySnapshot ->
                var alreadyPaidThisMonth = false

                for (document in querySnapshot.documents) {
                    val timestamp = document.getLong("timestamp") ?: 0L
                    if (timestamp > 0) {
                        val cal = Calendar.getInstance()
                        cal.timeInMillis = timestamp
                        val paymentMonth = cal.get(Calendar.MONTH)
                        val paymentYear = cal.get(Calendar.YEAR)

                        if (paymentMonth == currentMonth && paymentYear == currentYear) {
                            alreadyPaidThisMonth = true
                            break
                        }
                    }
                }

                if (alreadyPaidThisMonth) {
                    binding.txtStatus.text = "Already paid this month"
                    binding.btnMakePayment.isEnabled = false
                } else {
                    binding.txtStatus.text = "Ready to pay this month"
                    binding.btnMakePayment.isEnabled = checkingBalance >= monthlyPayment

                    // Kiểm tra nếu loanRemain đã về 0
                    if (loanRemain <= 0) {
                        binding.txtStatus.text = "Loan fully paid"
                        binding.btnMakePayment.isEnabled = false
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error checking last payment", e)
                binding.txtStatus.text = "Error checking payment history"
            }
    }

    private fun setupListeners() {
        binding.btnMakePayment.setOnClickListener {
            if (validateForm()) {
                proceedToOtp()
            }
        }
    }

    private fun validateForm(): Boolean {
        if (checkingBalance < monthlyPayment) {
            Toast.makeText(this, "Insufficient balance in checking account", Toast.LENGTH_SHORT).show()
            return false
        }

        if (monthlyPayment <= 0) {
            Toast.makeText(this, "Invalid monthly payment amount", Toast.LENGTH_SHORT).show()
            return false
        }

        if (loanRemain <= 0) {
            Toast.makeText(this, "Loan already fully paid", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

//    private fun proceedToOtp() {
//        val description = "Mortgage Monthly Payment"
//        val otpCode = OtpGenerator.generateOtp()
//        val transactionId = "MORT_PAY_${System.currentTimeMillis()}"
//
//        Log.d(TAG, "Processing mortgage payment: $monthlyPayment")
//
//        // Prepare transaction data
//        val transactionData = hashMapOf(
//            "senderId" to currentUserId,
//            "senderAccountId" to checkingAccountId,
//            "senderAccount" to checkingAccountNumber,
//            "receiverId" to currentUserId, // Bank receives the payment
//            "receiverAccountId" to mortgageAccountId,
//            "receiverAccount" to mortgageAccountNumber,
//            "receiverName" to "Mortgage Account",
//            "amount" to monthlyPayment,
//            "description" to description,
//            "timestamp" to System.currentTimeMillis(),
//            "status" to "PENDING_OTP",
//            "type" to "MORTGAGE_PAYMENT",
//            "transactionId" to transactionId,
//            "otpCode" to otpCode,
//            "otpExpiry" to System.currentTimeMillis() + (2 * 60 * 1000),
//            "loanRemain" to loanRemain
//        )
//
//        // Save pending transaction
//        firestore.collection("transactions")
//            .document(transactionId)
//            .set(transactionData)
//            .addOnSuccessListener {
//                Toast.makeText(
//                    this,
//                    "OTP: $otpCode\nValid for 2 minutes",
//                    Toast.LENGTH_LONG
//                ).show()
//
//                navigateToOtpScreen(
//                    transactionId = transactionId,
//                    otpCode = otpCode,
//                    amount = monthlyPayment,
//                    description = description
//                )
//            }
//            .addOnFailureListener { e ->
//                Log.e(TAG, "Error saving transaction", e)
//                Toast.makeText(this, "Error processing transaction", Toast.LENGTH_SHORT).show()
//            }
//    }
//
//    private fun navigateToOtpScreen(
//        transactionId: String,
//        otpCode: String,
//        amount: Long,
//        description: String
//    ) {
//        val userEmail = auth.currentUser?.email ?: ""
//
//        val intent = android.content.Intent(this, OtpVerificationActivity::class.java).apply {
//            putExtra("transactionId", transactionId)
//            putExtra("amount", amount)
//            putExtra("receiverName", "Mortgage Account")
//            putExtra("receiverAccount", mortgageAccountNumber)
//            putExtra("description", description)
//            putExtra("email", userEmail)
//            putExtra("otpCode", otpCode)
//            putExtra("transactionType", "MORTGAGE_PAYMENT")
//        }
//        startActivity(intent)
//        finish()
//    }
private fun proceedToOtp() {
    val description = "Mortgage Monthly Payment"

    // Kiểm tra nếu là giao dịch giá trị cao (≥ 5 triệu)
    if (monthlyPayment >= HIGH_VALUE_THRESHOLD) {
        // Kiểm tra xem customer đã đăng ký Face ID chưa
        checkFaceIdRegistration(description)
    } else {
        // Giao dịch giá trị thấp, dùng OTP bình thường
        proceedWithNormalOtp(description)
    }
}

    // Thêm hàm kiểm tra Face ID registration
    private fun checkFaceIdRegistration(description: String) {
        val userId = auth.currentUser?.uid ?: ""

        firestore.collection("customer").document(userId)
            .get()
            .addOnSuccessListener { document ->
                val faceImageUrl = document.getString("faceImageUrl") ?: ""
                val ekycStatus = document.getString("ekycStatus") ?: ""

                if (faceImageUrl.isNotEmpty() && ekycStatus == "VERIFIED") {
                    // Customer đã đăng ký Face ID, show Face ID dialog
                    showFaceIdDialog(description)
                } else {
                    // Chưa đăng ký Face ID, hỏi người dùng
                    showFaceIdNotRegisteredDialog(description)
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error checking Face ID registration", e)
                // Fallback to normal OTP
                proceedWithNormalOtp(description)
            }
    }

    // Thêm hàm hiển thị Face ID dialog
    private fun showFaceIdDialog(description: String) {
        Log.d(TAG, "DEBUG: showFaceIdDialog called with amount=$monthlyPayment")
        val dialog = FaceIdDialogFragment.newInstance(
            amount = monthlyPayment,
            receiverName = "Mortgage Account",
            receiverAccount = mortgageAccountNumber,
            description = description,
            senderAccountId = checkingAccountId,
            receiverAccountId = mortgageAccountId,
            senderAccountNumber = checkingAccountNumber,
            receiverUserId = currentUserId,
            transactionType = "MORTGAGE_PAYMENT"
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
                        this@MortgagePaymentActivity,
                        "Face ID xác thực thành công!\nOTP: $otpCode",
                        Toast.LENGTH_LONG
                    ).show()

                    // Điều hướng ngay lập tức
                    navigateToOtpScreen(
                        transactionId = transactionId,
                        otpCode = otpCode,
                        amount = monthlyPayment,
                        description = description,
                        faceVerified = true
                    )
                }
            }

            override fun onFaceIdFailed(error: String) {
                Log.d(TAG, "DEBUG: onFaceIdFailed: $error")
                runOnUiThread {
                    Toast.makeText(
                        this@MortgagePaymentActivity,
                        "$error\nSử dụng OTP thay thế",
                        Toast.LENGTH_SHORT
                    ).show()

                    proceedWithNormalOtp(description)
                }
            }

            override fun onFaceIdCancelled() {
                Log.d(TAG, "DEBUG: onFaceIdCancelled")
                runOnUiThread {
                    Toast.makeText(
                        this@MortgagePaymentActivity,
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
            proceedWithNormalOtp(description)
        }
    }

    // Thêm hàm hiển thị thông báo chưa đăng ký Face ID
    private fun showFaceIdNotRegisteredDialog(description: String) {
        android.app.AlertDialog.Builder(this)
            .setPositiveButton("Tiếp tục với OTP") { dialog, _ ->
                dialog.dismiss()
                proceedWithNormalOtp(description)
            }
            .setNegativeButton("Hủy") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    // Thêm hàm xử lý OTP bình thường (tách riêng)
    private fun proceedWithNormalOtp(description: String) {
        val otpCode = OtpGenerator.generateOtp()
        val transactionId = "MORT_PAY_${System.currentTimeMillis()}"

        Log.d(TAG, "Processing mortgage payment: $monthlyPayment")

        // Prepare transaction data
        val transactionData = hashMapOf(
            "senderId" to currentUserId,
            "senderAccountId" to checkingAccountId,
            "senderAccount" to checkingAccountNumber,
            "receiverId" to currentUserId, // Bank receives the payment
            "receiverAccountId" to mortgageAccountId,
            "receiverAccount" to mortgageAccountNumber,
            "receiverName" to "Mortgage Account",
            "amount" to monthlyPayment,
            "description" to description,
            "timestamp" to System.currentTimeMillis(),
            "status" to "PENDING_OTP",
            "type" to "MORTGAGE_PAYMENT",
            "transactionId" to transactionId,
            "otpCode" to otpCode,
            "otpExpiry" to System.currentTimeMillis() + (2 * 60 * 1000),
            "loanRemain" to loanRemain,
            "faceVerified" to false,
            "highValue" to (monthlyPayment >= HIGH_VALUE_THRESHOLD)
        )

        // Save pending transaction
        firestore.collection("transactions")
            .document(transactionId)
            .set(transactionData)
            .addOnSuccessListener {
                Toast.makeText(
                    this,
                    "OTP: $otpCode\nValid for 2 minutes",
                    Toast.LENGTH_LONG
                ).show()

                navigateToOtpScreen(
                    transactionId = transactionId,
                    otpCode = otpCode,
                    amount = monthlyPayment,
                    description = description,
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
        description: String,
        faceVerified: Boolean
    ) {
        val userEmail = auth.currentUser?.email ?: ""

        val intent = Intent(this, OtpVerificationActivity::class.java).apply {
            putExtra("transactionId", transactionId)
            putExtra("amount", amount)
            putExtra("receiverName", "Mortgage Account")
            putExtra("receiverAccount", mortgageAccountNumber)
            putExtra("description", description)
            putExtra("email", userEmail)
            putExtra("otpCode", otpCode)
            putExtra("transactionType", "MORTGAGE_PAYMENT")
            putExtra("faceVerified", faceVerified)
            putExtra("highValue", amount >= HIGH_VALUE_THRESHOLD)
        }
        startActivity(intent)
        finish()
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
        // Clear reference
        faceIdDialog = null
    }
}