package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.databinding.ActivityMortgageDetailBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class MortgageAccountDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMortgageDetailBinding
    private lateinit var firestore: FirebaseFirestore

    companion object {
        private const val TAG = "MortgageDetail"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMortgageDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // KHỞI TẠO FIRESTORE - QUAN TRỌNG
        firestore = FirebaseFirestore.getInstance()

        val accountId = intent.getStringExtra(CustomerDashboardActivity.EXTRA_ACCOUNT_ID) ?: ""
        val accountNumber = intent.getStringExtra(CustomerDashboardActivity.EXTRA_ACCOUNT_NUMBER) ?: ""

        Log.d(TAG, "Opening mortgage account detail - ID: $accountId")

        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnMakePayment.setOnClickListener {
            Log.d(TAG, "Make Payment button clicked")
            val intent = android.content.Intent(this, MortgagePaymentActivity::class.java).apply {
                putExtra("mortgageAccountId", accountId)
                putExtra("mortgageAccountNumber", accountNumber)
            }
            startActivity(intent)
        }

        if (accountId.isNotEmpty()) {
            loadMortgageAccountDetails(accountId, accountNumber)
        } else {
            Log.e(TAG, "Account ID is empty")
        }
    }

    private fun loadMortgageAccountDetails(accountId: String, accountNumber: String) {
        Log.d(TAG, "Loading mortgage account details for ID: $accountId")

        firestore.collection("mortgageAccount").document(accountId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val data = document.data ?: mapOf()
                    Log.d(TAG, "Mortgage account data: $data")

                    // Hiển thị tất cả thông tin
                    binding.txtAccountNumber.text = accountNumber

                    val loanAmount = document.getLong("loanAmount") ?: 0
                    binding.txtLoanAmount.text = formatCurrency(loanAmount)

                    val loanRemain = document.getLong("loanRemain") ?: loanAmount
                    binding.txtLoanRemain.text = formatCurrency(loanRemain)

                    val monthlyPayment = document.getLong("monthlyPayment") ?: 0
                    binding.txtMonthlyPayment.text = formatCurrency(monthlyPayment)

                    val interestRate = document.getDouble("interestRate") ?: 0.0
                    binding.txtInterestRate.text = "${String.format("%.1f", interestRate * 100)}%"

                    val loanTerm = document.getLong("loanTerm") ?: 0
                    binding.txtLoanTerm.text = "$loanTerm months"

                    val startDate = document.getLong("startDate") ?: 0
                    binding.txtStartDate.text = formatDate(startDate)

                    val endDate = document.getLong("endDate") ?: 0
                    binding.txtEndDate.text = formatDate(endDate)

                    val propertyAddress = document.getString("propertyAddress") ?: "N/A"
                    binding.txtPropertyAddress.text = propertyAddress

                    val collateralDescription = document.getString("collateralDescription") ?: "N/A"
                    binding.txtCollateralDescription.text = collateralDescription

                    val status = document.getString("status") ?: "UNKNOWN"
                    binding.txtStatus.text = status.uppercase()
                    updateStatusColor(status)

                    Log.d(TAG, "✓ Mortgage account details loaded successfully")

                } else {
                    Log.e(TAG, "✗ Mortgage account document not found for ID: $accountId")
                    binding.txtAccountNumber.text = "Account not found"
                }
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "Error loading mortgage account details", exception)
                binding.txtAccountNumber.text = "Error loading"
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
}