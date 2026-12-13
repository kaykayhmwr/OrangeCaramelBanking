package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.databinding.ActivitySavingDepositBinding
import com.example.orangecaramelbanking.utils.OtpGenerator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.*

class SavingDepositActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySavingDepositBinding
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var currentUserId: String

    private var savingAccountId: String = ""
    private var savingAccountNumber: String = ""
    private var savingBalance: Long = 0
    private var checkingAccountId: String = ""
    private var checkingAccountNumber: String = ""
    private var checkingBalance: Long = 0
    private var faceIdDialog: FaceIdDialogFragment? = null

    companion object {
        private const val TAG = "SavingDeposit"
        private const val MIN_AMOUNT = 10000L
        private const val MAX_AMOUNT = 1000000000L
        const val HIGH_VALUE_THRESHOLD = 5000000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySavingDepositBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        currentUserId = auth.currentUser?.uid ?: ""

        if (currentUserId.isEmpty()) {
            Toast.makeText(this, "Please login again", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        savingAccountId = intent.getStringExtra("savingAccountId") ?: ""
        savingAccountNumber = intent.getStringExtra("savingAccountNumber") ?: ""

        if (savingAccountId.isEmpty()) {
            Toast.makeText(this, "Invalid saving account", Toast.LENGTH_SHORT).show()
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

        // Hiển thị thông tin saving account
        if (savingAccountNumber.isNotEmpty() && savingAccountNumber.length >= 4) {
            val last4Digits = savingAccountNumber.substring(savingAccountNumber.length - 4)
            binding.txtSavingAccount.text = "Saving Account: **** $last4Digits"
        }
    }

    private fun loadAccounts() {
        // Load saving account details
        firestore.collection("savingAccount").document(savingAccountId)
            .get()
            .addOnSuccessListener { savingDoc ->
                if (savingDoc.exists()) {
                    savingBalance = savingDoc.getLong("balance") ?: 0L
                    binding.txtSavingBalance.text = "Current Balance: ${formatCurrency(savingBalance)}"

                    // Load checking account
                    loadCheckingAccount()
                } else {
                    Toast.makeText(this, "Saving account not found", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading saving account", e)
                Toast.makeText(this, "Error loading account", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun loadCheckingAccount() {
        // Tìm checking account của user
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

    private fun setupListeners() {
        binding.etAmount.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateAmount()
            }
            override fun afterTextChanged(s: Editable?) {
                checkFormValidity()
            }
        })

        binding.btnContinue.setOnClickListener {
            if (validateForm()) {
                proceedToOtp()
            }
        }
    }

    private fun validateAmount(): Boolean {
        val amountText = binding.etAmount.text.toString().trim()
        val txtAmountError = binding.root.findViewById<TextView>(R.id.txtAmountError)

        if (amountText.isEmpty()) {
            txtAmountError.text = "Please enter amount"
            txtAmountError.visibility = View.VISIBLE
            return false
        }

        try {
            val amount = amountText.toLong()

            if (amount < MIN_AMOUNT) {
                txtAmountError.text = "Minimum deposit is ${formatCurrency(MIN_AMOUNT)}"
                txtAmountError.visibility = View.VISIBLE
                return false
            }

            if (amount > MAX_AMOUNT) {
                txtAmountError.text = "Maximum deposit is ${formatCurrency(MAX_AMOUNT)}"
                txtAmountError.visibility = View.VISIBLE
                return false
            }

            if (amount > checkingBalance) {
                txtAmountError.text = "Insufficient balance in checking account"
                txtAmountError.visibility = View.VISIBLE
                return false
            }

            txtAmountError.visibility = View.GONE
            return true

        } catch (e: NumberFormatException) {
            txtAmountError.text = "Invalid amount"
            txtAmountError.visibility = View.VISIBLE
            return false
        }
    }

    private fun checkFormValidity() {
        val amountValid = validateAmount()
        binding.btnContinue.isEnabled = amountValid
    }

    private fun validateForm(): Boolean {
        return validateAmount() && checkingAccountId.isNotEmpty() && savingAccountId.isNotEmpty()
    }

//    private fun proceedToOtp() {
//        val amountText = binding.etAmount.text.toString().trim()
//        val description = "Deposit to Saving Account"
//
//        try {
//            val amount = amountText.toLong()
//            val otpCode = OtpGenerator.generateOtp()
//            val transactionId = "SAV_DEP_${System.currentTimeMillis()}"
//
//            Log.d(TAG, "Generated OTP: $otpCode, Transaction ID: $transactionId")
//
//            // Prepare transaction data
//            val transactionData = hashMapOf(
//                "senderId" to currentUserId,
//                "senderAccountId" to checkingAccountId,
//                "senderAccount" to checkingAccountNumber,
//                "receiverId" to currentUserId,
//                "receiverAccountId" to savingAccountId,
//                "receiverAccount" to savingAccountNumber,
//                "receiverName" to "Saving Account",
//                "amount" to amount,
//                "description" to description,
//                "timestamp" to System.currentTimeMillis(),
//                "status" to "PENDING_OTP",
//                "type" to "SAVING_DEPOSIT",
//                "transactionId" to transactionId,
//                "otpCode" to otpCode,
//                "otpExpiry" to System.currentTimeMillis() + (2 * 60 * 1000)
//            )
//
//            // Save pending transaction
//            firestore.collection("transactions")
//                .document(transactionId)
//                .set(transactionData)
//                .addOnSuccessListener {
//                    Toast.makeText(
//                        this,
//                        "OTP: $otpCode\nValid for 2 minutes",
//                        Toast.LENGTH_LONG
//                    ).show()
//
//                    navigateToOtpScreen(
//                        transactionId = transactionId,
//                        otpCode = otpCode,
//                        amount = amount,
//                        description = description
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
//            putExtra("receiverName", "Saving Account")
//            putExtra("receiverAccount", savingAccountNumber)
//            putExtra("description", description)
//            putExtra("email", userEmail)
//            putExtra("otpCode", otpCode)
//        }
//        startActivity(intent)
//        finish()
//    }

    private fun proceedToOtp() {
        val amountText = binding.etAmount.text.toString().trim()
        val description = "Deposit to Saving Account"

        try {
            val amount = amountText.toLong()

            // Kiểm tra nếu là giao dịch giá trị cao (≥ 5 triệu)
            if (amount >= HIGH_VALUE_THRESHOLD) {
                // Kiểm tra xem customer đã đăng ký Face ID chưa
                checkFaceIdRegistration(amount, description)
            } else {
                // Giao dịch giá trị thấp, dùng OTP bình thường
                proceedWithNormalOtp(amount, description)
            }

        } catch (e: NumberFormatException) {
            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
        }
    }

    // Thêm hàm kiểm tra Face ID registration
    private fun checkFaceIdRegistration(
        amount: Long,
        description: String
    ) {
        val userId = auth.currentUser?.uid ?: ""

        firestore.collection("customer").document(userId)
            .get()
            .addOnSuccessListener { document ->
                val faceImageUrl = document.getString("faceImageUrl") ?: ""
                val ekycStatus = document.getString("ekycStatus") ?: ""

                if (faceImageUrl.isNotEmpty() && ekycStatus == "VERIFIED") {
                    // Customer đã đăng ký Face ID, show Face ID dialog
                    showFaceIdDialog(amount, description)
                } else {
                    // Chưa đăng ký Face ID, hỏi người dùng
                    showFaceIdNotRegisteredDialog(amount, description)
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error checking Face ID registration", e)
                // Fallback to normal OTP
                proceedWithNormalOtp(amount, description)
            }
    }

    // Thêm hàm hiển thị Face ID dialog
    private fun showFaceIdDialog(
        amount: Long,
        description: String
    ) {
        Log.d(TAG, "DEBUG: showFaceIdDialog called with amount=$amount")
        val dialog = FaceIdDialogFragment.newInstance(
            amount = amount,
            receiverName = "Saving Account",
            receiverAccount = savingAccountNumber,
            description = description,
            senderAccountId = checkingAccountId,
            receiverAccountId = savingAccountId,
            senderAccountNumber = checkingAccountNumber,
            receiverUserId = currentUserId,
            transactionType = "SAVING_DEPOSIT"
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
                        this@SavingDepositActivity,
                        "Face ID xác thực thành công!\nOTP: $otpCode",
                        Toast.LENGTH_LONG
                    ).show()

                    // Điều hướng ngay lập tức
                    navigateToOtpScreen(
                        transactionId = transactionId,
                        otpCode = otpCode,
                        amount = amount,
                        description = description,
                        faceVerified = true
                    )
                }
            }

            override fun onFaceIdFailed(error: String) {
                Log.d(TAG, "DEBUG: onFaceIdFailed: $error")
                runOnUiThread {
                    Toast.makeText(
                        this@SavingDepositActivity,
                        "$error\nSử dụng OTP thay thế",
                        Toast.LENGTH_SHORT
                    ).show()

                    proceedWithNormalOtp(amount, description)
                }
            }

            override fun onFaceIdCancelled() {
                Log.d(TAG, "DEBUG: onFaceIdCancelled")
                runOnUiThread {
                    Toast.makeText(
                        this@SavingDepositActivity,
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
            proceedWithNormalOtp(amount, description)
        }
    }

    // Thêm hàm hiển thị thông báo chưa đăng ký Face ID
    private fun showFaceIdNotRegisteredDialog(
        amount: Long,
        description: String
    ) {
        android.app.AlertDialog.Builder(this)
            .setPositiveButton("Tiếp tục với OTP") { dialog, _ ->
                dialog.dismiss()
                proceedWithNormalOtp(amount, description)
            }
            .setNegativeButton("Hủy") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    // Thêm hàm xử lý OTP bình thường (tách riêng)
    private fun proceedWithNormalOtp(
        amount: Long,
        description: String
    ) {
        val otpCode = OtpGenerator.generateOtp()
        val transactionId = "SAV_DEP_${System.currentTimeMillis()}"

        Log.d(TAG, "Generated OTP: $otpCode, Transaction ID: $transactionId")

        // Prepare transaction data
        val transactionData = hashMapOf(
            "senderId" to currentUserId,
            "senderAccountId" to checkingAccountId,
            "senderAccount" to checkingAccountNumber,
            "receiverId" to currentUserId,
            "receiverAccountId" to savingAccountId,
            "receiverAccount" to savingAccountNumber,
            "receiverName" to "Saving Account",
            "amount" to amount,
            "description" to description,
            "timestamp" to System.currentTimeMillis(),
            "status" to "PENDING_OTP",
            "type" to "SAVING_DEPOSIT",
            "transactionId" to transactionId,
            "otpCode" to otpCode,
            "otpExpiry" to System.currentTimeMillis() + (2 * 60 * 1000),
            "faceVerified" to false,
            "highValue" to (amount >= HIGH_VALUE_THRESHOLD)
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
                    amount = amount,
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
            putExtra("receiverName", "Saving Account")
            putExtra("receiverAccount", savingAccountNumber)
            putExtra("description", description)
            putExtra("email", userEmail)
            putExtra("otpCode", otpCode)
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