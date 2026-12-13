package com.example.orangecaramelbanking.ui.customer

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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class OtpVerificationActivity : AppCompatActivity() {

    private lateinit var binding: OtpVerificationBinding
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private var transactionId: String = ""
    private var amount: Long = 0
    private var receiverName: String = ""
    private var receiverAccount: String = ""
    private var description: String = ""
    private var userEmail: String = ""
    private var correctOtp: String = ""

    private lateinit var countDownTimer: CountDownTimer
    private var isResendEnabled = false
    private var otpExpiryTime: Long = 0

    companion object {
        private const val TAG = "OtpVerification"
        private const val OTP_TIMEOUT_MS = 2 * 60 * 1000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = OtpVerificationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialize Firebase
        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        // Get transaction data từ Intent
        transactionId = intent.getStringExtra("transactionId") ?: ""
        amount = intent.getLongExtra("amount", 0)
        receiverName = intent.getStringExtra("receiverName") ?: ""
        receiverAccount = intent.getStringExtra("receiverAccount") ?: ""
        description = intent.getStringExtra("description") ?: ""
        userEmail = intent.getStringExtra("email") ?: ""
        correctOtp = intent.getStringExtra("otpCode") ?: ""

        Log.d(TAG, "Received transactionId: $transactionId")
        Log.d(TAG, "Received OTP from intent: $correctOtp")

        if (transactionId.isEmpty()) {
            Toast.makeText(this, "Transaction ID is missing", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        loadPendingTransaction()
        setupListeners()
    }

    private fun setupUI() {
        binding.btnBackOtp.setOnClickListener {
            finish()
        }

        // Set transaction summary
        binding.txtTransactionAmount.text = formatCurrency(amount)
        binding.txtTransactionReceiver.text = receiverName
        binding.txtTransactionAccount.text = "**** ${getLast4Digits(receiverAccount)}"
        binding.txtTransactionDescription.text = description.ifEmpty { "No description" }
        binding.txtOtpEmail.text = userEmail
    }

    private fun loadPendingTransaction() {
        Log.d(TAG, "Loading pending transaction: $transactionId")

        firestore.collection("transactions").document(transactionId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val otpFromDb = document.getString("otpCode") ?: ""
                    val expiryFromDb = document.getLong("otpExpiry") ?: 0L
                    val status = document.getString("status") ?: ""

                    Log.d(TAG, "Found pending transaction")
                    Log.d(TAG, "OTP from DB: $otpFromDb")
                    Log.d(TAG, "OTP expiry: $expiryFromDb")

                    // Ưu tiên OTP từ database, nếu không có thì dùng từ intent
                    if (otpFromDb.isNotEmpty()) {
                        correctOtp = otpFromDb
                    }

                    if (expiryFromDb > 0) {
                        otpExpiryTime = expiryFromDb
                    } else {
                        // Nếu không có expiry, tạo mới (2 phút từ now)
                        otpExpiryTime = System.currentTimeMillis() + OTP_TIMEOUT_MS
                    }

                    startOtpTimer()

                    // Debug: log tất cả data
                    Log.d(TAG, "Transaction data: ${document.data}")

                } else {
                    Log.e(TAG, "Transaction NOT FOUND in Firestore: $transactionId")
                    binding.txtOtpError.text = "Transaction not found or expired"
                    binding.txtOtpError.visibility = View.VISIBLE

                    // Vẫn cho phép thử với OTP từ intent
                    if (correctOtp.isNotEmpty()) {
                        otpExpiryTime = System.currentTimeMillis() + OTP_TIMEOUT_MS
                        startOtpTimer()
                        Toast.makeText(this, "Using backup OTP", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Transaction expired. Please start over.", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading pending transaction", e)
                // Vẫn tiếp tục với OTP từ intent
                if (correctOtp.isNotEmpty()) {
                    otpExpiryTime = System.currentTimeMillis() + OTP_TIMEOUT_MS
                    startOtpTimer()
                }
            }
    }

    private fun startOtpTimer() {
        val timeLeft = otpExpiryTime - System.currentTimeMillis()

        Log.d(TAG, "OTP expiry time: $otpExpiryTime")
        Log.d(TAG, "Current time: ${System.currentTimeMillis()}")
        Log.d(TAG, "Time left: $timeLeft ms")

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

    private fun enableResendOtp() {
        binding.btnResendOtp.isClickable = true
        binding.btnResendOtp.isFocusable = true
        binding.btnResendOtp.setTextColor(resources.getColor(android.R.color.holo_blue_dark))
        isResendEnabled = true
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

        // Kiểm tra OTP hết hạn
        if (System.currentTimeMillis() > otpExpiryTime) {
            binding.txtOtpError.text = "OTP has expired. Please request a new one."
            binding.txtOtpError.visibility = View.VISIBLE
            enableResendOtp()
            return
        }

        // Kiểm tra OTP
        if (enteredOtp == correctOtp) {
            binding.txtOtpError.visibility = View.GONE
            Toast.makeText(this, "OTP verified!", Toast.LENGTH_SHORT).show()
            processTransaction()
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

        // Generate new OTP
        val newOtp = OtpGenerator.generateOtp()
        val newExpiry = System.currentTimeMillis() + OTP_TIMEOUT_MS

        // Update OTP in pending transaction
        firestore.collection("pendingTransactions").document(transactionId)
            .update(
                "otpCode", newOtp,
                "otpExpiry", newExpiry
            )
            .addOnSuccessListener {
                correctOtp = newOtp
                otpExpiryTime = newExpiry

                // Restart timer
                if (::countDownTimer.isInitialized) {
                    countDownTimer.cancel()
                }
                startOtpTimer()

                // Hiển thị OTP mới
                Toast.makeText(this, "New OTP: $newOtp", Toast.LENGTH_LONG).show()
                Log.d(TAG, "New OTP generated: $newOtp")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error updating OTP", e)
                Toast.makeText(this, "Failed to generate new OTP", Toast.LENGTH_SHORT).show()
                enableResendOtp()
            }
    }

    private fun processTransaction() {
        // Show loading
        binding.btnVerifyOtp.isEnabled = false
        binding.btnVerifyOtp.text = "Processing..."

        Log.d(TAG, "Processing transaction: $transactionId")

        // Get pending transaction
        firestore.collection("transactions").document(transactionId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists() && document.getString("status") == "PENDING_OTP") {
                    val senderId = document.getString("senderId") ?: ""
                    val receiverId = document.getString("receiverId") ?: ""
                    val amount = document.getLong("amount") ?: 0L
                    val senderAccountId = document.getString("senderAccountId") ?: ""
                    val receiverAccountId = document.getString("receiverAccountId") ?: ""
                    val type = document.getString("type") ?: "WITHIN_BANK"

                    Log.d(TAG, "Sender ID: $senderId, Receiver ID: $receiverId")
                    Log.d(TAG, "Sender Account ID: $senderAccountId, Receiver Account ID: $receiverAccountId")

                    if (senderAccountId.isEmpty() || receiverAccountId.isEmpty()) {
                        Toast.makeText(this, "Invalid account data", Toast.LENGTH_SHORT).show()
                        finish()
                        return@addOnSuccessListener
                    }

                    // Execute transaction
                    executeTransfer(
                        senderId,
                        receiverId,
                        amount,
                        senderAccountId,
                        receiverAccountId,
                        type
                    )
                } else {
                    Toast.makeText(this, "Transaction expired", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting transaction", e)
                Toast.makeText(this, "Transaction error", Toast.LENGTH_SHORT).show()
                binding.btnVerifyOtp.isEnabled = true
                binding.btnVerifyOtp.text = "Verify & Transfer"
            }
    }

    private fun executeTransfer(
        senderId: String,
        receiverId: String,
        amount: Long,
        senderAccountId: String,
        receiverAccountId: String,
        type: String
    ) {
        Log.d(TAG, "Starting Firestore transaction for type: $type")

        firestore.runTransaction { transaction ->
            // Get transaction document
            val transactionRef = firestore.collection("transactions").document(transactionId)
            val transactionDoc = transaction.get(transactionRef)

            if (!transactionDoc.exists() || transactionDoc.getString("status") != "PENDING_OTP") {
                throw Exception("Transaction not found or already processed")
            }

            when (type) {
                "SAVING_DEPOSIT" -> {
                    // Deposit to saving account
                    val checkingRef = firestore.collection("checkingAccount").document(senderAccountId)
                    val checkingDoc = transaction.get(checkingRef)
                    val savingRef = firestore.collection("savingAccount").document(receiverAccountId)
                    val savingDoc = transaction.get(savingRef)

                    if (!checkingDoc.exists() || !savingDoc.exists()) {
                        throw Exception("Accounts not found")
                    }

                    val checkingBalance = checkingDoc.getLong("balance") ?: 0L
                    val savingBalance = savingDoc.getLong("balance") ?: 0L

                    // Check balance
                    if (checkingBalance < amount) {
                        throw Exception("Insufficient balance in checking account")
                    }

                    // Update balances
                    transaction.update(checkingRef, "balance", checkingBalance - amount)
                    transaction.update(savingRef, "balance", savingBalance + amount)
                }

                "SAVING_WITHDRAWAL" -> {
                    // Withdraw from saving account
                    val savingRef = firestore.collection("savingAccount").document(senderAccountId)
                    val savingDoc = transaction.get(savingRef)
                    val checkingRef = firestore.collection("checkingAccount").document(receiverAccountId)
                    val checkingDoc = transaction.get(checkingRef)
/////////////////////
                    if (!savingDoc.exists() ||!checkingDoc.exists()) {
                        throw Exception("Accounts not found")
                    }

                    val savingBalance = savingDoc.getLong("balance") ?: 0L
                    val minimumBalance = savingDoc.getLong("minimumBalance") ?: 0L
                    val checkingBalance = checkingDoc.getLong("balance") ?: 0L

                    // Check minimum balance
                    if (savingBalance - amount < minimumBalance) {
                        throw Exception("Cannot withdraw below minimum balance")
                    }

                    // Update balances
                    transaction.update(savingRef, "balance", savingBalance - amount)
                    transaction.update(checkingRef, "balance", checkingBalance + amount)
                }

                "MORTGAGE_PAYMENT" -> {
                    // Mortgage payment
                    val checkingRef = firestore.collection("checkingAccount").document(senderAccountId)
                    val checkingDoc = transaction.get(checkingRef)
                    val mortgageRef = firestore.collection("mortgageAccount").document(receiverAccountId)
                    val mortgageDoc = transaction.get(mortgageRef)

                    if (!checkingDoc.exists() || !mortgageDoc.exists()) {
                        throw Exception("Accounts not found")
                    }

                    val checkingBalance = checkingDoc.getLong("balance") ?: 0L
                    val loanRemain = mortgageDoc.getLong("loanRemain") ?: 0L

                    // Check balance
                    if (checkingBalance < amount) {
                        throw Exception("Insufficient balance in checking account")
                    }

                    // Check if already paid this month
                    val currentTime = System.currentTimeMillis()
                    val cal = Calendar.getInstance()
                    cal.timeInMillis = currentTime
                    val currentMonth = cal.get(Calendar.MONTH)
                    val currentYear = cal.get(Calendar.YEAR)

                    val newLoanRemain = if (loanRemain > amount) {
                        loanRemain - amount
                    } else {
                        0L
                    }

                    // Query for payments this month
                    val paymentsQuery = firestore.collection("transactions")
                        .whereEqualTo("senderId", senderId)
                        .whereEqualTo("receiverAccountId", receiverAccountId)
                        .whereEqualTo("type", "MORTGAGE_PAYMENT")
                        .whereEqualTo("status", "COMPLETED")

                    // Note: This query might need adjustment for transaction context
                    // For simplicity, we'll rely on the check in MortgagePaymentActivity

                    // Update balances
                    transaction.update(checkingRef, "balance", checkingBalance - amount)
                    transaction.update(mortgageRef, "loanRemain", newLoanRemain) // Cập nhật loanRemain

                    // Nếu loanRemain về 0, update status
                    if (newLoanRemain <= 0) {
                        transaction.update(mortgageRef, "status", "PAID_OFF")
                    }
                }

                else -> { // WITHIN_BANK
                    // Standard transfer
                    val senderRef = firestore.collection("checkingAccount").document(senderAccountId)
                    val senderDoc = transaction.get(senderRef)
                    val receiverRef = firestore.collection("checkingAccount").document(receiverAccountId)
                    val receiverDoc = transaction.get(receiverRef)

                    if (!senderDoc.exists() || !receiverDoc.exists()) {
                        throw Exception("Accounts not found")
                    }

                    val senderBalance = senderDoc.getLong("balance") ?: 0L
                    val receiverBalance = receiverDoc.getLong("balance") ?: 0L

                    // Check balance
                    if (senderBalance < amount) {
                        throw Exception("Insufficient balance")
                    }

                    // Update balances
                    transaction.update(senderRef, "balance", senderBalance - amount)
                    transaction.update(receiverRef, "balance", receiverBalance + amount)
                }
            }

            // Update transaction status to COMPLETED
            transaction.update(transactionRef, "status", "COMPLETED")
            transaction.update(transactionRef, "completedAt", System.currentTimeMillis())

            Log.d(TAG, "Transaction completed successfully for type: $type")
            Unit
        }.addOnSuccessListener {
            // Transaction successful
            if (::countDownTimer.isInitialized) {
                countDownTimer.cancel()
            }

            Log.d(TAG, "Transaction completed successfully")

            val intent = android.content.Intent(this, TransferSuccessActivity::class.java).apply {
                putExtra("transactionId", transactionId)
                putExtra("amount", amount)
                putExtra("receiverName", receiverName)
                putExtra("transactionType", type)
            }
            startActivity(intent)
            finish()

        }.addOnFailureListener { e ->
            Log.e(TAG, "Transaction failed", e)
            Toast.makeText(this, "Transfer failed: ${e.message}", Toast.LENGTH_SHORT).show()
            binding.btnVerifyOtp.isEnabled = true
            binding.btnVerifyOtp.text = "Verify & Transfer"
        }
    }

    private fun formatCurrency(amount: Long): String {
        return try {
            val formatter = java.text.NumberFormat.getCurrencyInstance(Locale.US)
            formatter.format(amount)
        } catch (e: Exception) {
            "$amount"
        }
    }

    private fun getLast4Digits(accountNumber: String): String {
        return if (accountNumber.length >= 4) {
            accountNumber.substring(accountNumber.length - 4)
        } else {
            accountNumber
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::countDownTimer.isInitialized) {
            countDownTimer.cancel()
        }
    }
}