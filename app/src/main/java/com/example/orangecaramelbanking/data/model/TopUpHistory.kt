package com.example.orangecaramelbanking.data.model

data class TopUpHistory(
    val topupId: String = "",
    val userId: String = "",
    val phoneNumber: String = "",
    val amount: Double = 0.0,
    val status: String = "",
    val time: Long = System.currentTimeMillis()
)
