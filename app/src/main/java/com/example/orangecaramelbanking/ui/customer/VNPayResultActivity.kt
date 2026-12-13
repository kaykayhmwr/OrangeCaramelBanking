package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.ActivityVnpayResultBinding
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class VNPayResultActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVnpayResultBinding
    private lateinit var firestore: FirebaseFirestore
    private var transactionId: String = ""

    companion object {
        private const val TAG = "VNPayResult"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVnpayResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()

        val success = intent.getBooleanExtra("success", false)
        val transactionNo = intent.getStringExtra("transaction_no") ?: ""
        val amount = intent.getStringExtra("amount") ?: ""
        val message = intent.getStringExtra("message") ?: ""

        transactionId = intent.getStringExtra("transaction_id") ?: ""

        setupUI(success, transactionNo, amount, message)
        updateTransactionStatus(success, transactionNo)
    }

    private fun setupUI(success: Boolean, transactionNo: String, amount: String, message: String) {
        if (success) {
            binding.imgResult.setImageResource(android.R.drawable.ic_menu_report_image)
            binding.txtTitle.text = "Thanh toán thành công!"
            binding.txtTitle.setTextColor(resources.getColor(android.R.color.holo_green_dark))
            binding.txtMessage.text = "Mã giao dịch VNPay: $transactionNo\nSố tiền: ${formatAmount(amount)}"
        } else {
            binding.imgResult.setImageResource(android.R.drawable.ic_delete)
            binding.txtTitle.text = "Thanh toán thất bại"
            binding.txtTitle.setTextColor(resources.getColor(android.R.color.holo_red_dark))
            binding.txtMessage.text = message
        }

        binding.btnBackToHome.setOnClickListener {
            val intent = Intent(this, CustomerDashboardActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
            startActivity(intent)
            finish()
        }
    }

    private fun updateTransactionStatus(success: Boolean, vnpTransactionNo: String) {
        if (transactionId.isEmpty()) return

        val status = if (success) "VNPAY_SUCCESS" else "VNPAY_FAILED"
        val status_main = if (success) "COMPLETED" else "FAILED"

        firestore.collection("transactions").document(transactionId)
            .update(
                "vnpayStatus", status,
                "status", status_main,
                "vnpayReference", vnpTransactionNo,
                "updatedAt", System.currentTimeMillis()
            )
            .addOnSuccessListener {
                Log.d(TAG, "Transaction status updated to: $status")
                if (success) {
                    deductFromSenderAccount()
                }
                if (!success) {
                    refundToSender()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error updating transaction status", e)
            }
    }

    private fun deductFromSenderAccount() {
        // Lấy transaction để biết senderAccountId và amount
        firestore.collection("transactions").document(transactionId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val senderAccountId = document.getString("senderAccountId") ?: ""
                    val totalAmount = document.getLong("totalAmount") ?: 0

                    if (senderAccountId.isNotEmpty()) {
                        // Trừ tiền từ tài khoản
                        firestore.collection("checkingAccount").document(senderAccountId)
                            .update("balance", FieldValue.increment(-totalAmount))
                            .addOnSuccessListener {
                                Log.d(TAG, "Amount deducted from sender account")
                            }
                            .addOnFailureListener { e ->
                                Log.e(TAG, "Error deducting amount", e)
                            }
                    }
                }
            }
    }

    private fun refundToSender() {
        Log.d(TAG, "Refunding to sender...")
    }

    private fun formatAmount(amount: String): String {
        return try {
            val amountLong = amount.toLong() / 100 // VNPay trả về * 100
            val formatter = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.US)
            formatter.format(amountLong)
        } catch (e: Exception) {
            "$amount"
        }
    }
}