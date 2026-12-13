package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.TransferSuccessBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransferSuccessActivity : AppCompatActivity() {

    private lateinit var binding: TransferSuccessBinding
    private lateinit var firestore: FirebaseFirestore

    private var transactionId: String = ""
    private var amount: Long = 0
    private var receiverName: String = ""

    companion object {
        private const val TAG = "TransferSuccess"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = TransferSuccessBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialize Firebase
        firestore = FirebaseFirestore.getInstance()

        // Get transaction data
        transactionId = intent.getStringExtra("transactionId") ?: ""
        amount = intent.getLongExtra("amount", 0)
        receiverName = intent.getStringExtra("receiverName") ?: ""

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
        // Set basic info
        binding.txtSuccessAmount.text = formatCurrency(amount)
        binding.txtSuccessReceiver.text = receiverName
        binding.txtTransactionId.text = transactionId

        // Current date and time
        val dateFormat = SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.US)
        binding.txtSuccessDate.text = dateFormat.format(Date())
    }

    private fun loadTransactionDetails() {
        firestore.collection("transactions").document(transactionId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    // Update with actual data from database
                    val dbAmount = document.getLong("amount") ?: amount
                    val dbReceiverName = document.getString("receiverName") ?: receiverName
                    val timestamp = document.getLong("timestamp") ?: System.currentTimeMillis()

                    binding.txtSuccessAmount.text = formatCurrency(dbAmount)
                    binding.txtSuccessReceiver.text = dbReceiverName

                    val dateFormat = SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.US)
                    binding.txtSuccessDate.text = dateFormat.format(Date(timestamp))
                }
            }
            .addOnFailureListener { e ->
                // Use the data from intent if database fails
                Toast.makeText(this, "Could not load transaction details", Toast.LENGTH_SHORT).show()
            }
    }

    private fun setupListeners() {
        binding.btnBackToHome.setOnClickListener {
            // Go back to customer dashboard
            val intent = android.content.Intent(this, CustomerDashboardActivity::class.java)
            intent.flags = android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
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