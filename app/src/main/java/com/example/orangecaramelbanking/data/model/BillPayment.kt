package com.example.orangecaramelbanking.data.model

data class BillPayment(
    val billId: String = "",
    val userId: String = "",
    val provider: String = "",
    val amount: Double = 0.0,
    val month: String = "",
    val status: String = "",
    val paidAt: Long = System.currentTimeMillis()
)
