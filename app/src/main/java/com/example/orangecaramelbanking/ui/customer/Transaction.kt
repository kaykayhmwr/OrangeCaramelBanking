package com.example.orangecaramelbanking.ui.customer

import com.google.firebase.firestore.PropertyName

data class Transaction(
    @PropertyName("transactionId") val transactionId: String = "",
    @PropertyName("type") val type: String = "",
    @PropertyName("utilityType") val utilityType: String? = null,  // ELECTRICITY, WATER, etc.
    @PropertyName("providerName") val providerName: String? = null,
    @PropertyName("customerCode") val customerCode: String? = null,
    @PropertyName("amount") val amount: Long = 0,
    @PropertyName("totalAmount") val totalAmount: Long = 0,
    @PropertyName("fee") val fee: Long = 0,
    @PropertyName("description") val description: String = "",
    @PropertyName("senderAccount") val senderAccount: String = "",
    @PropertyName("receiverAccount") val receiverAccount: String = "",
    @PropertyName("senderName") val senderName: String? = null,
    @PropertyName("receiverName") val receiverName: String? = null,
    @PropertyName("senderId") val senderId: String = "",
    @PropertyName("receiverId") val receiverId: String = "",
    @PropertyName("status") val status: String = "",
    @PropertyName("timestamp") val timestamp: Long = 0,
    @PropertyName("bankCode") val bankCode: String? = null,
    @PropertyName("bankName") val bankName: String? = null,
    @PropertyName("vnpayReference") val vnpayReference: String? = null,
    @PropertyName("vnpayStatus") val vnpayStatus: String? = null
)