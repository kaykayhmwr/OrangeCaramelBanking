package com.example.orangecaramelbanking.data.model

import java.io.Serializable

data class Customer(
    val customerId: String = "",
    val email: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val accountNumber: String = "",
    val dateOfBirth: String = "",
    val address: String = "",
    val identityCard: String = "",
    val ekycStatus: String = "NOT_SUBMITTED",
    val faceImageUrl: String = "",
    val idCardFrontUrl: String = "",
    val idCardBackUrl: String = "",
    val selfieWithIdCardUrl: String = "",
    val status: String = "ACTIVE",
    val createdBy: String = "",
    val verifiedBy: String = "",
    val verifiedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) : Serializable