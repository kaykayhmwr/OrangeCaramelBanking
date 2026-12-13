package com.example.orangecaramelbanking.data.model

data class User(
    val email: String = "",
    val phoneNumber: String = "",
    val fullName: String = "",
    val role: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
