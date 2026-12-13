package com.example.orangecaramelbanking.ui.customer

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.ActivityVnpayWebviewBinding
import com.example.orangecaramelbanking.utils.VNPayHelper
import com.google.firebase.firestore.FirebaseFirestore

class VNPayWebViewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVnpayWebviewBinding
    private lateinit var firestore: FirebaseFirestore
    private val TAG = "VNPayWebView"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVnpayWebviewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()
        val paymentUrl = intent.getStringExtra("payment_url") ?: ""

        if (paymentUrl.isEmpty()) {
            finish()
            return
        }

        Log.d(TAG, "Loading VNPay URL: $paymentUrl")

        setupWebView(paymentUrl)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView(paymentUrl: String) {
        binding.webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }

        binding.webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                Log.d(TAG, "Loading URL: $url")

                if (url == null) return false

                // Kiểm tra nếu là URL return từ VNPay
                if (url.contains("orangecaramelbanking://vnpay-return") ||
                    url.contains("vnp_ResponseCode")) {

                    Log.d(TAG, "VNPay return URL detected: $url")

                    // Xử lý kết quả VNPay
                    val result = VNPayHelper.handleVNPayReturn(this@VNPayWebViewActivity, url)

                    // Cập nhật transaction status
                    updateTransactionStatus(result, url)

                    // Chuyển đến màn hình kết quả
                    navigateToVNPayResult(result, url)

                    return true
                }

                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                Log.d(TAG, "Page loaded: $url")
            }

            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                super.onReceivedError(view, errorCode, description, failingUrl)
                Log.e(TAG, "WebView error: $errorCode, $description, $failingUrl")

                if (errorCode != -1) {
                    val intent = Intent(this@VNPayWebViewActivity, VNPayResultActivity::class.java).apply {
                        putExtra("success", false)
                        putExtra("message", "Payment error: $description")
                    }
                    startActivity(intent)
                    finish()
                }
            }
        }

        binding.webView.loadUrl(paymentUrl)
    }

    private fun updateTransactionStatus(result: VNPayHelper.PaymentResult, url: String) {
        // Extract transaction ID từ URL
        val transactionId = VNPayHelper.extractTransactionIdFromUrl(url)

        if (transactionId.isEmpty()) {
            Log.e(TAG, "Cannot extract transaction ID from URL")
            return
        }

        val status = if (result.success) "VNPAY_SUCCESS" else "VNPAY_FAILED"

        val updates = hashMapOf<String, Any>(
            "vnpayStatus" to status,
            "vnpayReference" to result.vnpTransactionNo,
            "vnpayResponseCode" to result.vnpResponseCode,
            "updatedAt" to System.currentTimeMillis()
        )

        firestore.collection("interbankTransactions").document(transactionId)
            .update(updates)
            .addOnSuccessListener {
                Log.d(TAG, "Transaction status updated to: $status")

                if (result.success) {
                    // Nếu VNPay thành công, đánh dấu transaction là COMPLETED
                    firestore.collection("interbankTransactions").document(transactionId)
                        .update("status", "COMPLETED")
                        .addOnSuccessListener {
                            Log.d(TAG, "Transaction marked as COMPLETED")

                            deductAmountAfterVNPaySuccess(transactionId)
                        }
                } else {
                    // Nếu thất bại, đánh dấu FAILED
                    firestore.collection("interbankTransactions").document(transactionId)
                        .update("status", "FAILED")
                        .addOnSuccessListener {
                            Log.d(TAG, "Transaction marked as FAILED")
                        }
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error updating transaction status", e)
            }
    }

    private fun deductAmountAfterVNPaySuccess(transactionId: String) {
        firestore.collection("interbankTransactions").document(transactionId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val senderAccountId = document.getString("senderAccountId") ?: ""
                    val totalAmount = document.getLong("totalAmount") ?: 0L

                    if (senderAccountId.isNotEmpty() && totalAmount > 0) {
                        // Trừ tiền từ tài khoản sender
                        firestore.collection("checkingAccount").document(senderAccountId)
                            .get()
                            .addOnSuccessListener { accountDoc ->
                                if (accountDoc.exists()) {
                                    val currentBalance = accountDoc.getLong("balance") ?: 0L
                                    val newBalance = currentBalance - totalAmount

                                    if (newBalance >= 0) {
                                        firestore.collection("checkingAccount").document(senderAccountId)
                                            .update("balance", newBalance)
                                            .addOnSuccessListener {
                                                Log.d(TAG, "Amount deducted after VNPay success: $totalAmount")

                                                // Lưu vào transactions collection chính
                                                saveToMainTransactions(document)
                                            }
                                            .addOnFailureListener { e ->
                                                Log.e(TAG, "Error deducting amount", e)
                                            }
                                    } else {
                                        Log.e(TAG, "Insufficient balance after VNPay success")
                                    }
                                }
                            }
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting transaction for deduction", e)
            }
    }

    private fun saveToMainTransactions(document: com.google.firebase.firestore.DocumentSnapshot) {
        val transactionData = hashMapOf<String, Any>(
            ("transactionId" to document.getString("transactionId") ?: "") as Pair<String, Any>,
            ("senderId" to document.getString("senderId") ?: "") as Pair<String, Any>,
            ("senderName" to document.getString("senderName") ?: "") as Pair<String, Any>,
            ("senderAccountId" to document.getString("senderAccountId") ?: "") as Pair<String, Any>,
            ("senderAccount" to document.getString("senderAccount") ?: "") as Pair<String, Any>,
            ("receiverAccount" to document.getString("receiverAccount") ?: "") as Pair<String, Any>,
            "receiverName" to "",
            ("bankCode" to document.getString("bankCode") ?: "") as Pair<String, Any>,
            ("bankName" to document.getString("bankName") ?: "") as Pair<String, Any>,
            ("amount" to document.getLong("amount") ?: 0L) as Pair<String, Any>,
            ("fee" to document.getLong("fee") ?: 0L) as Pair<String, Any>,
            ("totalAmount" to document.getLong("totalAmount") ?: 0L) as Pair<String, Any>,
            ("description" to document.getString("description") ?: "") as Pair<String, Any>,
            "status" to "COMPLETED",
            ("timestamp" to document.getLong("timestamp") ?: System.currentTimeMillis()) as Pair<String, Any>,
            "type" to "INTERBANK",
            ("vnpayReference" to document.getString("vnpayReference") ?: "") as Pair<String, Any>,
            "vnpayStatus" to "VNPAY_SUCCESS"
        )

        val transactionId = document.getString("transactionId") ?: ""
        firestore.collection("transactions").document(transactionId)
            .set(transactionData)
            .addOnSuccessListener {
                Log.d(TAG, "Transaction saved to main collection")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error saving to main collection", e)
            }
    }

    private fun navigateToVNPayResult(result: VNPayHelper.PaymentResult, url: String) {
        val transactionId = VNPayHelper.extractTransactionIdFromUrl(url)

        val intent = Intent(this, VNPayResultActivity::class.java).apply {
            putExtra("success", result.success)
            putExtra("transaction_no", result.vnpTransactionNo)
            putExtra("amount", result.vnpAmount)
            putExtra("message", result.message)
            putExtra("transaction_id", transactionId)
        }
        startActivity(intent)
        finish()
    }

    fun onBackPressedDispatcher() {
        if (binding.webView.canGoBack()) {
            binding.webView.goBack()
        } else {
            // Nếu người dùng bấm back khi đang thanh toán, coi như hủy
            val intent = Intent(this, VNPayResultActivity::class.java).apply {
                putExtra("success", false)
                putExtra("message", "Payment cancelled by user")
            }
            startActivity(intent)
            finish()
        }
    }
}