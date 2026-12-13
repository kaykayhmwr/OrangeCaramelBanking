package com.example.orangecaramelbanking.data.model

import java.io.Serializable

data class CustomerUpdateRequest(
    val requestId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val fieldToUpdate: String = "", // "fullName", "phoneNumber", "address", etc.
    val oldValue: String = "",
    val newValue: String = "",
    val reason: String = "",
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val submittedAt: Long = System.currentTimeMillis(),
    val reviewedBy: String = "", // officerId
    val reviewedAt: Long = 0L,
    val notes: String = ""
) : Serializable