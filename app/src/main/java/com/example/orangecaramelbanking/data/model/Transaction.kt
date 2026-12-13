package com.example.orangecaramelbanking.data.model

data class Transaction(
    val transactionId: String = "",
    val accountId: String = "",
    val type: String = "",
    val amount: Double = 0.0,
    val status: String = "",
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
