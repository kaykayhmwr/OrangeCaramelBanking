package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.CustomerDashboardBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.Locale
import androidx.activity.viewModels
import com.example.orangecaramelbanking.ui.maps.MapsActivity
import com.example.orangecaramelbanking.viewmodel.CustomerDashboardViewModel
class CustomerDashboardActivity : AppCompatActivity() {
    private lateinit var binding: CustomerDashboardBinding
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private val viewModel: CustomerDashboardViewModel by viewModels()

    companion object {
        private const val TAG = "CustomerDashboard"
        const val EXTRA_ACCOUNT_TYPE = "extra_account_type"
        const val EXTRA_ACCOUNT_ID = "extra_account_id"
        const val EXTRA_ACCOUNT_NUMBER = "extra_account_number"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = CustomerDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Khởi tạo Firebase instances
        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        val currentUser = auth.currentUser
        val userId = currentUser?.uid ?: ""
        val userEmail = currentUser?.email ?: ""

        Log.d(TAG, "=== CUSTOMER DASHBOARD START ===")
        Log.d(TAG, "User ID: $userId")
        Log.d(TAG, "User Email: $userEmail")

        loadUserData(userId, userEmail)
        loadAccounts(userId)
        setupClickListeners()
        setupUI()
    }

    private fun setupUI() {
        // Profile button
        binding.btnProfile.setOnClickListener {
            val intent = Intent(this, CustomerProfileActivity::class.java)
            startActivity(intent)
        }

        // Nút View History
        binding.btnViewHistory.setOnClickListener {
            val intent = Intent(this, TransactionHistoryActivity::class.java)
            startActivity(intent)
        }
    }

    private fun loadUserData(userId: String, userEmail: String) {
        if (userId.isEmpty()) {
            Log.e(TAG, "User ID is empty")
            binding.txtCustomerName.text = "Customer"
            return
        }

        Log.d(TAG, "Loading user data from collection 'user' for ID: $userId")

        // Query collection "user" với document ID là userId
        firestore.collection("user").document(userId)
            .get()
            .addOnSuccessListener { document ->
                Log.d(TAG, "User document exists: ${document.exists()}")

                if (document.exists()) {
                    // Lấy tất cả data
                    val data = document.data ?: mapOf()
                    Log.d(TAG, "User document data: $data")

                    // Lấy fullName
                    val fullName = document.getString("fullName") ?: ""

                    if (fullName.isNotEmpty()) {
                        binding.txtCustomerName.text = fullName
                        Log.d(TAG, "✓ User name displayed: $fullName")
                    } else {
                        // Nếu không có fullName, hiển thị email
                        val displayName = if (userEmail.isNotEmpty()) {
                            val namePart = userEmail.substringBefore("@")
                            namePart.replace(".", " ").replace(Regex("[^a-zA-Z ]"), " ")
                                .split(" ").joinToString(" ") { it.capitalize() }
                        } else {
                            "Customer"
                        }
                        binding.txtCustomerName.text = displayName
                        Log.d(TAG, "✗ No fullName found, using: $displayName")
                    }

                    // Lấy eKYC status
                    val ekycStatus = document.getString("ekycStatus") ?: "PENDING_VERIFICATION"
                    updateEkycStatus(ekycStatus)
                    Log.d(TAG, "eKYC Status: $ekycStatus")

                } else {
                    Log.w(TAG, "✗ User document NOT FOUND for ID: $userId")
                    binding.txtCustomerName.text = "Customer"
                }
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "Error loading user data", exception)
                binding.txtCustomerName.text = "Customer"
            }
    }

    private fun loadAccounts(userId: String) {
        if (userId.isEmpty()) {
            Log.w(TAG, "No user ID for loading accounts")
            return
        }

        Log.d(TAG, "Loading accounts for user ID: $userId")
        loadCheckingAccounts(userId)
        loadSavingAccounts(userId)
        loadMortgageAccounts(userId)
    }

    private fun loadCheckingAccounts(userId: String) {
        Log.d(TAG, "Loading checking accounts...")

        // Tìm tất cả checking accounts của user này
        firestore.collection("checkingAccount")
            .whereEqualTo("customerId", userId)
            .whereEqualTo("accountType", "CHECKING")
            .limit(1) // Lấy account đầu tiên (hoặc có thể hiển thị tất cả)
            .get()
            .addOnSuccessListener { querySnapshot ->
                Log.d(TAG, "Found ${querySnapshot.size()} checking accounts")

                if (!querySnapshot.isEmpty) {
                    val document = querySnapshot.documents[0]
                    val data = document.data ?: mapOf()
                    Log.d(TAG, "Checking account data: $data")

                    val balance = document.getLong("balance") ?: 0
                    val accountNumber = document.getString("accountNumber") ?: ""
                    val status = document.getString("status") ?: ""

                    Log.d(TAG, "✓ Checking account - Balance: $balance, Account: '$accountNumber', Status: $status")

                    // Hiển thị số dư
                    binding.txtCheckingBalance.text = formatCurrency(balance)

                    // Hiển thị 4 số cuối accountNumber
                    if (accountNumber.isNotEmpty() && accountNumber.length >= 4) {
                        val last4Digits = accountNumber.substring(accountNumber.length - 4)
                        Log.d(TAG, "Last 4 digits of accountNumber: $last4Digits")

                        try {
                            binding.txtCheckingAccountNumber.text = "**** $last4Digits"
                            Log.d(TAG, "✓ Updated account number display: **** $last4Digits")
                        } catch (e: Exception) {
                            Log.e(TAG, "✗ Error updating txtCheckingAccountNumber: ${e.message}")
                        }
                    }

                    // Update account status color if needed
                    updateAccountStatus(status)

                } else {
                    Log.w(TAG, "✗ No checking account found")
                    binding.txtCheckingBalance.text = "No checking account"
                    binding.btnViewHistory.visibility = View.GONE
                }
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "Error loading checking accounts", exception)
                binding.txtCheckingBalance.text = "Error"
            }
    }

    private fun loadSavingAccounts(userId: String) {
        Log.d(TAG, "Loading saving accounts from 'savingAccount' collection...")
        firestore.collection("savingAccount") // ĐỔI TỪ "checkingAccount" THÀNH "savingAccount"
            .whereEqualTo("customerId", userId)
            .whereEqualTo("accountType", "SAVING")
            .limit(1)
            .get()
            .addOnSuccessListener { querySnapshot ->
                Log.d(TAG, "Found ${querySnapshot.size()} saving accounts")
                if (!querySnapshot.isEmpty) {
                    val document = querySnapshot.documents[0]
                    val balance = document.getLong("balance") ?: 0
                    val accountNumber = document.getString("accountNumber") ?: ""
                    val accountId = document.getString("accountId") ?: ""
                    val interestRate = document.getDouble("interestRate") ?: 0.0

                    binding.txtSavingBalance.text = formatCurrency(balance)
                    binding.txtProfitRate.text = "Profit Rate: ${String.format("%.1f", interestRate)}%"

                    // Lưu accountId vào tag để sử dụng khi click
                    binding.savingAccountCard.tag = accountId
                    binding.savingAccountCard.setOnClickListener {
                        openAccountDetail("SAVING", accountId, accountNumber)
                    }

                    // Hiển thị số tài khoản
                    if (accountNumber.isNotEmpty() && accountNumber.length >= 4) {
                        try {
                            binding.txtSavingAccountNumber.text = "**** ${accountNumber.substring(accountNumber.length - 4)}"
                        } catch (e: Exception) {
                            // Ignore
                        }
                    }

                    Log.d(TAG, "✓ Saving account loaded - ID: $accountId")
                } else {
                    binding.txtSavingBalance.text = "No saving account"
                    binding.txtProfitRate.text = "No saving account"
                    binding.savingAccountCard.setOnClickListener(null)
                    Log.d(TAG, "✗ No saving account found")
                }
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "Error loading saving accounts", exception)
                binding.txtSavingBalance.text = "Error"
                binding.txtProfitRate.text = "Error loading"
            }
    }

    private fun loadMortgageAccounts(userId: String) {
        Log.d(TAG, "Loading mortgage accounts from 'mortgageAccount' collection...")
        firestore.collection("mortgageAccount") // ĐỔI TỪ "checkingAccount" THÀNH "mortgageAccount"
            .whereEqualTo("customerId", userId)
            .whereEqualTo("accountType", "MORTGAGE")
            .limit(1)
            .get()
            .addOnSuccessListener { querySnapshot ->
                Log.d(TAG, "Found ${querySnapshot.size()} mortgage accounts")
                if (!querySnapshot.isEmpty) {
                    val document = querySnapshot.documents[0]
                    val balance = document.getLong("loanAmount") ?: 0
                    val accountNumber = document.getString("accountNumber") ?: ""
                    val accountId = document.getString("accountId") ?: ""
                    val monthlyPayment = document.getLong("monthlyPayment") ?: 0

                    binding.txtMortgageBalance.text = formatCurrency(-balance)
                    binding.txtMonthlyPayment.text = "Monthly Payment: ${formatCurrency(monthlyPayment)}"

                    // Lưu accountId vào tag để sử dụng khi click
                    binding.mortgageAccountCard.tag = accountId
                    binding.mortgageAccountCard.setOnClickListener {
                        openAccountDetail("MORTGAGE", accountId, accountNumber)
                    }

                    // Hiển thị số tài khoản
                    if (accountNumber.isNotEmpty() && accountNumber.length >= 4) {
                        try {
                            binding.txtMortgageAccountNumber.text = "**** ${accountNumber.substring(accountNumber.length - 4)}"
                        } catch (e: Exception) {
                            // Ignore
                        }
                    }

                    Log.d(TAG, "✓ Mortgage account loaded - ID: $accountId")
                } else {
                    binding.txtMortgageBalance.text = "No mortgage account"
                    binding.txtMonthlyPayment.text = "No mortgage account"
                    binding.mortgageAccountCard.setOnClickListener(null)
                    Log.d(TAG, "✗ No mortgage account found")
                }
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "Error loading mortgage accounts", exception)
                binding.txtMortgageBalance.text = "Error"
                binding.txtMonthlyPayment.text = "Error loading"
            }
    }

    private fun openAccountDetail(accountType: String, accountId: String, accountNumber: String) {
        Log.d(TAG, "Opening $accountType detail - ID: $accountId")

        when (accountType) {
            "SAVING" -> {
                val intent = Intent(this, SavingAccountDetailActivity::class.java).apply {
                    putExtra(EXTRA_ACCOUNT_ID, accountId)
                    putExtra(EXTRA_ACCOUNT_NUMBER, accountNumber)
                }
                startActivity(intent)
            }
            "MORTGAGE" -> {
                val intent = Intent(this, MortgageAccountDetailActivity::class.java).apply {
                    putExtra(EXTRA_ACCOUNT_ID, accountId)
                    putExtra(EXTRA_ACCOUNT_NUMBER, accountNumber)
                }
                startActivity(intent)
            }
            else -> {
                Toast.makeText(this, "Account type not supported", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateAccountStatus(status: String) {
        Log.d(TAG, "Account status: $status")
        // Có thể thay đổi màu sắc dựa trên status
        when (status.uppercase()) {
            "ACTIVE" -> {
                // Màu mặc định
            }
            "INACTIVE", "SUSPENDED" -> {
                binding.txtCheckingBalance.setTextColor(resources.getColor(android.R.color.darker_gray))
            }
            "BLOCKED" -> {
                binding.txtCheckingBalance.setTextColor(resources.getColor(android.R.color.holo_red_dark))
            }
        }
    }

    private fun updateEkycStatus(ekycStatus: String) {
        Log.d(TAG, "Updating eKYC UI for status: $ekycStatus")

        when (ekycStatus.uppercase()) {
            "VERIFIED", "APPROVED" -> {
                binding.layoutEnableBiometric.visibility = View.GONE
                Log.d(TAG, "eKYC verified - hiding biometric button")
            }
            "PENDING_VERIFICATION", "PENDING" -> {
                binding.layoutEnableBiometric.visibility = View.VISIBLE
                binding.layoutEnableBiometric.setOnClickListener {
                    Log.d(TAG, "Biometric button clicked")
                    // TODO: Navigate to eKYC verification
                }
                Log.d(TAG, "eKYC pending - showing biometric button")
            }
            "NOT_SUBMITTED" -> {
                binding.layoutEnableBiometric.visibility = View.VISIBLE
                binding.layoutEnableBiometric.setOnClickListener {
                    Log.d(TAG, "Biometric button clicked - eKYC not submitted")
                    // TODO: Navigate to eKYC submission
                }
                Log.d(TAG, "eKYC not submitted - showing biometric button")
            }
            else -> {
                binding.layoutEnableBiometric.visibility = View.VISIBLE
                Log.d(TAG, "Unknown eKYC status: $ekycStatus")
            }
        }
    }

    private fun formatCurrency(amount: Long): String {
        return try {
            val formatter = NumberFormat.getCurrencyInstance(Locale.US)
            formatter.format(amount)
        } catch (e: Exception) {
            Log.e(TAG, "Error formatting currency: $amount", e)
            "$amount"
        }
    }

    private fun formatCurrency(amount: Double): String {
        return try {
            val formatter = NumberFormat.getCurrencyInstance(Locale.US)
            formatter.format(amount)
        } catch (e: Exception) {
            Log.e(TAG, "Error formatting currency: $amount", e)
            "$amount"
        }
    }

    private fun setupClickListeners() {
        // Nút Transfer trong Quick Actions
        binding.layoutTransfer.setOnClickListener {
            showTransferOptions()
        }

        binding.btnLocation.setOnClickListener {
            Log.d(TAG, "Location button clicked - Opening Maps")
            val intent = Intent(this, MapsActivity::class.java)
            startActivity(intent)
        }
        // Nút Pay Bills (đã có trong layout)
        binding.layoutBills.setOnClickListener {
            val intent = Intent(this, UtilitiesPaymentActivity::class.java)
            startActivity(intent)
        }

        // Nút Buy Tickets
        //binding.layoutTickets.setOnClickListener {
            //val intent = Intent(this, UtilitiesPaymentActivity::class.java)
            //startActivity(intent)
        //}

        // Trong setupClickListeners()
        binding.layoutPhone.setOnClickListener {
            // Load account info trước
            val currentUser = auth.currentUser
            val userId = currentUser?.uid ?: ""

            loadAccountForUtility(userId) { accountId, accountNumber, balance, customerName ->
                val intent = Intent(this, PhoneTopupActivity::class.java).apply {
                    putExtra("senderAccountId", accountId)
                    putExtra("senderAccountNumber", accountNumber)
                    putExtra("senderName", customerName)
                }
                startActivity(intent)
            }
        }
    }

    private fun loadAccountForUtility(
        userId: String,
        callback: (String, String, Long, String) -> Unit
    ) {
        firestore.collection("checkingAccount")
            .whereEqualTo("customerId", userId)
            .whereEqualTo("accountType", "CHECKING")
            .limit(1)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    val document = querySnapshot.documents[0]
                    val accountId = document.id
                    val accountNumber = document.getString("accountNumber") ?: ""
                    val balance = document.getLong("balance") ?: 0L
                    val customerName = document.getString("customerName") ?: ""

                    callback(accountId, accountNumber, balance, customerName)
                } else {
                    Toast.makeText(this, "No checking account found", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading account", e)
                Toast.makeText(this, "Error loading account", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showTransferOptions() {
        val options = arrayOf("Within Bank", "To Other Bank", "Cancel")

        android.app.AlertDialog.Builder(this)
            .setTitle("Transfer Money")
            .setItems(options) { dialog, which ->
                when (which) {
                    0 -> {
                        // Within Bank
                        val intent = android.content.Intent(this, TransferWithinBankActivity::class.java)
                        startActivity(intent)
                    }
                    1 -> {
                        // To Other Bank
                        val intent = Intent(this, TransferOtherBankActivity::class.java)
                        startActivity(intent)
                    }
                    // 2 is Cancel
                }
            }
            .show()
    }
}