package com.example.orangecaramelbanking.data.repository

import com.google.firebase.firestore.FirebaseFirestore

class UserRepository {

    private val db = FirebaseFirestore.getInstance()

    fun isBiometricEnabled(
        userId: String,
        callback: (Boolean) -> Unit
    ) {
        db.collection("user")
            .document(userId)
            .get()
            .addOnSuccessListener { doc ->
                val enabled = doc.getBoolean("biometricEnabled") ?: false
                callback(enabled)
            }
            .addOnFailureListener {
                callback(false)
            }
    }
}
