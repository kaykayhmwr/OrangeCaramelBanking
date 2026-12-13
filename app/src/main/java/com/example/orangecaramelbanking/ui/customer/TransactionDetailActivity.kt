package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.orangecaramelbanking.databinding.ActivityTransactionDetailBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransactionDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTransactionDetailBinding
    private lateinit var firestore: FirebaseFirestore

    companion object {
        const val EXTRA_TRANSACTION_ID = "transaction_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTransactionDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()

        setupUI()
        loadTransactionDetails()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun loadTransactionDetails() {
        val transactionId = intent.getStringExtra(EXTRA_TRANSACTION_ID)

        if (transactionId.isNullOrEmpty()) {
            Toast.makeText(this, "Transaction not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        firestore.collection("transactions")
            .document(transactionId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    displayTransactionDetails(document.data ?: emptyMap())
                } else {
                    Toast.makeText(this, "Transaction not found", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to load transaction details", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun displayTransactionDetails(data: Map<String, Any>) {
        // Hiển thị các field chung
        binding.txtTransactionId.text = data["transactionId"]?.toString() ?: "N/A"
        binding.txtStatus.text = data["status"]?.toString() ?: "N/A"
        binding.txtType.text = data["type"]?.toString() ?: "N/A"

        // Format timestamp
        val timestamp = data["timestamp"]?.toString()?.toLongOrNull()
        val dateStr = if (timestamp != null) {
            val date = Date(timestamp)
            SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(date)
        } else {
            "N/A"
        }
        binding.txtDate.text = dateStr

        // Format amount
        val amount = data["amount"]?.toString()?.toDoubleOrNull()
        val totalAmount = data["totalAmount"]?.toString()?.toDoubleOrNull()

        binding.txtAmount.text = amount?.let { String.format("%,.0f đ", it) } ?: "N/A"

        if (totalAmount != null && totalAmount != amount) {
            binding.txtTotalAmount.text = String.format("%,.0f đ", totalAmount)
            binding.layoutTotalAmount.visibility = android.view.View.VISIBLE
        } else {
            binding.layoutTotalAmount.visibility = android.view.View.GONE
        }

        // Hiển thị các field khác
        displayFieldIfExists(binding.txtDescription, data["description"])
        displayFieldIfExists(binding.txtSenderId, data["senderId"])
        displayFieldIfExists(binding.txtSenderAccount, data["senderAccount"])
        displayFieldIfExists(binding.txtSenderAccountId, data["senderAccountId"])
        displayFieldIfExists(binding.txtReceiverId, data["receiverId"])
        displayFieldIfExists(binding.txtReceiverAccount, data["receiverAccount"])
        displayFieldIfExists(binding.txtReceiverAccountId, data["receiverAccountId"])
        displayFieldIfExists(binding.txtOrderId, data["orderId"])
        displayFieldIfExists(binding.txtCustomerCode, data["customerCode"])
        displayFieldIfExists(binding.txtProviderName, data["providerName"])
        displayFieldIfExists(binding.txtServiceType, data["serviceType"])
        displayFieldIfExists(binding.txtUtilityType, data["utilityType"])
        displayFieldIfExists(binding.txtFee, data["fee"])
        displayFieldIfExists(binding.txtVnpayReference, data["vnpayReference"])
        displayFieldIfExists(binding.txtVnpayStatus, data["vnplayStatus"])
        displayFieldIfExists(binding.txtUpdatedAt, data["updatedAt"])
    }

    private fun displayFieldIfExists(textView: android.widget.TextView, value: Any?) {
        if (value != null && value.toString().isNotBlank()) {
            textView.text = value.toString()
            textView.visibility = android.view.View.VISIBLE
            textView.parent?.let {
                if (it is android.view.View) it.visibility = android.view.View.VISIBLE
            }
        } else {
            textView.visibility = android.view.View.GONE
            textView.parent?.let {
                if (it is android.view.View) it.visibility = android.view.View.GONE
            }
        }
    }
}