package com.example.orangecaramelbanking.ui.customer

import android.R.attr.description
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.TransferOtherBankSuccessBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class TransferOtherBankSuccessActivity : AppCompatActivity() {

    private lateinit var binding: TransferOtherBankSuccessBinding
    private lateinit var firestore: FirebaseFirestore

    private var transactionId: String = ""
    private var amount: Long = 0
    private var fee: Long = 0
    private var totalAmount: Long = 0
    private var receiverName: String = ""
    private var bankName: String = ""
    private var receiverAccount: String = ""
    // Thêm vào đầu class
    private val HARDCODED_BANK_CODE = "NCB"
    private val HARDCODED_BANK_NAME = "Ngân hàng Quốc dân (NCB)"
    private val HARDCODED_RECEIVER_ACCOUNT = "9704198526191432198"
    private val HARDCODED_RECEIVER_NAME = "NGUYEN VAN A"

    companion object {
        private const val TAG = "OtherBankSuccess"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = TransferOtherBankSuccessBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()

        // Get transaction data
        transactionId = intent.getStringExtra("transactionId") ?: ""
        amount = intent.getLongExtra("amount", 0)
        fee = intent.getLongExtra("fee", 0)
        totalAmount = intent.getLongExtra("totalAmount", 0)
        receiverName = intent.getStringExtra("receiverName") ?: ""
        bankName = intent.getStringExtra("bankName") ?: ""
        receiverAccount = intent.getStringExtra("receiverAccount") ?: ""

        if (transactionId.isEmpty()) {
            Toast.makeText(this, "Invalid transaction data", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        loadTransactionDetails()
        setupListeners()
    }

    private fun setupUI() {
        binding.txtSuccessAmount.text = formatCurrency(amount)
        binding.txtBankName.text = HARDCODED_BANK_NAME
        binding.txtTransactionId.text = transactionId
        binding.txtSuccessReceiver.text = HARDCODED_RECEIVER_NAME

        // Show fee and total
        binding.txtFeeAmount.text = formatCurrency(fee)
        binding.txtTotalAmount.text = formatCurrency(totalAmount)

        binding.layoutFee.visibility = View.VISIBLE
        binding.layoutTotal.visibility = View.VISIBLE

        // Current date and time
        val dateFormat = SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.US)
        binding.txtSuccessDate.text = dateFormat.format(Date())

        // Account number (masked)
        if (HARDCODED_RECEIVER_ACCOUNT.isNotEmpty() && HARDCODED_RECEIVER_ACCOUNT.length >= 4) {
            binding.txtAccountNumber.text = "**** ${HARDCODED_RECEIVER_ACCOUNT.substring(HARDCODED_RECEIVER_ACCOUNT.length - 4)}"
        } else {
            binding.txtAccountNumber.text = "**** ----"
        }

        binding.txtVnpayReference.visibility = View.VISIBLE
        binding.txtStatus.text = "Processing via VNPay"
        binding.txtStatus.setTextColor(resources.getColor(com.example.orangecaramelbanking.R.color.orange))

    }

    private fun loadTransactionDetails() {
        firestore.collection("interbankTransactions").document(transactionId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val dbAmount = document.getLong("amount") ?: amount
                    val dbFee = document.getLong("fee") ?: fee
                    val dbTotal = document.getLong("totalAmount") ?: totalAmount
                    val dbReceiverName = document.getString("receiverName") ?: receiverName
                    val dbBankName = document.getString("bankName") ?: bankName
                    val timestamp = document.getLong("timestamp") ?: System.currentTimeMillis()
                    val vnpayStatus = document.getString("vnpayStatus") ?: "PENDING"
                    val vnpayReference = document.getString("vnpayReference") ?: ""

                    binding.txtSuccessAmount.text = formatCurrency(dbAmount)
                    binding.txtSuccessReceiver.text = dbReceiverName
                    binding.txtBankName.text = dbBankName
                    binding.txtFeeAmount.text = formatCurrency(dbFee)
                    binding.txtTotalAmount.text = formatCurrency(dbTotal)

                    // Show VNPay reference if available
                    if (vnpayReference.isNotEmpty()) {
                        binding.txtVnpayReference.text = "VNPay Ref: $vnpayReference"
                        binding.txtVnpayReference.visibility = View.VISIBLE
                    }

                    // Show VNPay status
                    binding.txtStatus.text = when (vnpayStatus) {
                        "SUCCESS" -> "Transaction Successful"
                        "PENDING" -> "Processing with VNPay"
                        "FAILED" -> "VNPay Processing Failed"
                        else -> "Completed"
                    }

                    val dateFormat = SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.US)
                    binding.txtSuccessDate.text = dateFormat.format(Date(timestamp))
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Could not load transaction details", Toast.LENGTH_SHORT).show()
            }
    }

    private fun setupListeners() {
        binding.btnBackToHome.setOnClickListener {
            val intent = Intent(this, CustomerDashboardActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
            startActivity(intent)
            finish()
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
}
