package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.orangecaramelbanking.databinding.ActivityTransactionHistoryBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class TransactionHistoryActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTransactionHistoryBinding
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var adapter: TransactionAdapter

    companion object {
        private const val TAG = "TransactionHistory"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTransactionHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        setupUI()
        loadTransactionHistory()
    }

    private fun setupUI() {
        val currentUser = auth.currentUser
        val userId = currentUser?.uid ?: ""

        // Setup RecyclerView
        adapter = TransactionAdapter(userId)
        binding.recyclerViewTransactions.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewTransactions.adapter = adapter
        // Add click listener
        adapter.onItemClickListener = { transaction ->
            val intent = Intent(this, TransactionDetailActivity::class.java)
            intent.putExtra(TransactionDetailActivity.EXTRA_TRANSACTION_ID, transaction.transactionId)
            startActivity(intent)
        }
        // Back button
        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun loadTransactionHistory() {
        val currentUser = auth.currentUser
        val userId = currentUser?.uid ?: ""

        if (userId.isEmpty()) {
            Log.e(TAG, "User ID is empty")
            return
        }

        Log.d(TAG, "Loading transaction history for user: $userId")

        // Truy vấn tất cả transaction có senderId hoặc receiverId trùng với userId
        firestore.collection("transactions")
            .whereEqualTo("senderId", userId)
            .get()
            .addOnSuccessListener { senderQuery ->
                firestore.collection("transactions")
                    .whereEqualTo("receiverId", userId)
                    .get()
                    .addOnSuccessListener { receiverQuery ->
                        val allTransactions = mutableListOf<Transaction>()

                        for (document in senderQuery.documents) {
                            val transaction = document.toObject(Transaction::class.java)
                            transaction?.let { allTransactions.add(it) }
                        }

                        for (document in receiverQuery.documents) {
                            val transaction = document.toObject(Transaction::class.java)
                            transaction?.let {
                                if (!allTransactions.any { it.transactionId == transaction.transactionId }) {
                                    allTransactions.add(transaction)
                                }
                            }
                        }

                        val sortedTransactions = allTransactions.sortedByDescending { it.timestamp }

                        Log.d(TAG, "Total transactions loaded: ${sortedTransactions.size}")

                        adapter.submitList(sortedTransactions)

                        if (sortedTransactions.isEmpty()) {
                            binding.txtNoTransactions.visibility = View.VISIBLE
                            binding.recyclerViewTransactions.visibility = View.GONE
                        } else {
                            binding.txtNoTransactions.visibility = View.GONE
                            binding.recyclerViewTransactions.visibility = View.VISIBLE
                        }
                    }
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "Error loading transaction history", exception)
            }
    }
}