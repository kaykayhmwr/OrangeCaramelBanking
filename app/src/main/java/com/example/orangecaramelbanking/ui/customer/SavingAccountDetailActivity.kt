package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.databinding.ActivitySavingDetailBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class SavingAccountDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySavingDetailBinding
    private lateinit var firestore: FirebaseFirestore

    companion object {
        private const val TAG = "SavingDetail"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySavingDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // KHỞI TẠO FIRESTORE
        firestore = FirebaseFirestore.getInstance()

        val accountId = intent.getStringExtra(CustomerDashboardActivity.EXTRA_ACCOUNT_ID) ?: ""
        val accountNumber = intent.getStringExtra(CustomerDashboardActivity.EXTRA_ACCOUNT_NUMBER) ?: ""

        Log.d(TAG, "Opening saving account detail - ID: $accountId")
        Log.d(TAG, "Account Number from intent: $accountNumber")

        // Setup click listeners
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnDeposit.setOnClickListener {
            Log.d(TAG, "Deposit button clicked")
            val intent = android.content.Intent(this, SavingDepositActivity::class.java).apply {
                putExtra("savingAccountId", accountId)
                putExtra("savingAccountNumber", accountNumber)
            }
            startActivity(intent)
        }

        binding.btnWithdraw.setOnClickListener {
            Log.d(TAG, "Withdraw button clicked")
            val intent = android.content.Intent(this, SavingWithdrawActivity::class.java).apply {
                putExtra("savingAccountId", accountId)
                putExtra("savingAccountNumber", accountNumber)
            }
            startActivity(intent)
        }

        if (accountId.isNotEmpty()) {
            loadSavingAccountDetails(accountId, accountNumber)
        } else {
            Log.e(TAG, "Account ID is empty")
            binding.txtStatus.text = "NO ACCOUNT"
            updateStatusColor("NO ACCOUNT")
        }
    }

    private fun loadSavingAccountDetails(accountId: String, accountNumber: String) {
        Log.d(TAG, "Loading saving account details for ID: $accountId")

        firestore.collection("savingAccount").document(accountId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val data = document.data ?: mapOf()
                    Log.d(TAG, "Saving account data: $data")

                    // Hiển thị Account Number
                    val dbAccountNumber = document.getString("accountNumber") ?: accountNumber
                    binding.txtAccountNumber.text = dbAccountNumber

                    // Hiển thị Balance
                    val balance = document.getLong("balance") ?: 0
                    binding.txtBalance.text = formatCurrency(balance)

                    // Hiển thị Interest Rate
                    val interestRate = document.getDouble("interestRate") ?: 0.0
                    binding.txtInterestRate.text = "${String.format("%.1f", interestRate * 100)}%"

                    // Hiển thị Term
                    val termMonths = document.getLong("termMonths") ?: 0
                    binding.txtTermMonths.text = "$termMonths months"

                    // Hiển thị Maturity Date
                    val maturityDate = document.getLong("maturityDate") ?: 0
                    binding.txtMaturityDate.text = formatDate(maturityDate)

                    // Hiển thị Minimum Balance
                    val minimumBalance = document.getLong("minimumBalance") ?: 0
                    binding.txtMinimumBalance.text = formatCurrency(minimumBalance)

                    // Hiển thị Interest Accrued
                    val interestAccrued = document.getLong("interestAccrued") ?: 0
                    binding.txtInterestAccrued.text = formatCurrency(interestAccrued)

                    // Hiển thị Compound Frequency
                    val compoundFrequency = document.getString("compoundFrequency") ?: "N/A"
                    binding.txtCompoundFrequency.text = compoundFrequency

                    // QUAN TRỌNG: Lấy Status từ database
                    val status = document.getString("status") ?: "UNKNOWN"
                    Log.d(TAG, "Status from database: $status")

                    // Hiển thị Status lên TextView
                    binding.txtStatus.text = status.uppercase()

                    // Đổi màu status dựa trên giá trị
                    updateStatusColor(status)

                    Log.d(TAG, "✓ Saving account details loaded successfully")

                } else {
                    Log.e(TAG, "✗ Saving account document not found for ID: $accountId")
                    binding.txtAccountNumber.text = "Account not found"
                    binding.txtStatus.text = "NOT FOUND"
                    updateStatusColor("NOT FOUND")
                }
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "Error loading saving account details", exception)
                binding.txtAccountNumber.text = "Error loading"
                binding.txtStatus.text = "ERROR"
                updateStatusColor("ERROR")
            }
    }

    private fun updateStatusColor(status: String) {
        val statusUpper = status.uppercase()

        val color = when (statusUpper) {
            "ACTIVE" -> R.color.green
            "INACTIVE", "SUSPENDED" -> R.color.gray
            "BLOCKED", "CLOSED" -> R.color.red
            "PENDING", "PENDING_APPROVAL" -> R.color.orange
            else -> R.color.text_primary
        }

        binding.txtStatus.setTextColor(ContextCompat.getColor(this, color))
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

    private fun formatDate(timestamp: Long): String {
        return try {
            if (timestamp > 0) {
                val date = Date(timestamp)
                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date)
            } else {
                "N/A"
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error formatting date: $timestamp", e)
            "N/A"
        }
    }
}