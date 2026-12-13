package com.example.orangecaramelbanking.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val TAG = "AuthRepository"

    fun login(
        email: String,
        password: String,
        onSuccess: (userRole: String) -> Unit,
        onError: (String) -> Unit
    ) {
        Log.d(TAG, "Login attempt for: $email")

        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { authResult ->
                val userId = authResult.user?.uid
                Log.d(TAG, "Auth success! UserId: $userId")

                if (userId == null) {
                    onError("Authentication failed - no user ID")
                    return@addOnSuccessListener
                }

                // CHỈ kiểm tra trong collection "user"
                checkUserCollection(userId, onSuccess, onError)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Auth failed: ${e.message}")
                onError(e.message ?: "Login failed")
            }
    }

    private fun checkUserCollection(
        userId: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        Log.d(TAG, "Checking user collection for userId: $userId")

        db.collection("user")
            .document(userId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    Log.d(TAG, "User document exists")
                    Log.d(TAG, "Document data: ${document.data}")

                    // Lấy role từ document
                    val role = getRoleFromUserDocument(document)
                    Log.d(TAG, "User role determined: $role")

                    onSuccess(role)
                } else {
                    Log.e(TAG, "User document NOT FOUND for userId: $userId")
                    onError("Account not registered. Please contact bank officer.")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error checking user collection: ${e.message}")
                onError("Database error: ${e.message}")
            }
    }

    private fun getRoleFromUserDocument(document: com.google.firebase.firestore.DocumentSnapshot): String {
        // Cách 1: Lấy từ field "role" trực tiếp
        val roleField = document.getString("role")
        if (!roleField.isNullOrEmpty()) {
            return roleField.uppercase()
        }

        // Cách 2: Đoán role từ các field khác
        val data = document.data ?: return "CUSTOMER"

        return when {
            // Nếu có các field của bank officer
            data.containsKey("department") ||
                    data.containsKey("branchId") ||
                    data.containsKey("position") -> "BANK_OFFICER"

            // Nếu có các field của customer
            data.containsKey("accountNumber") ||
                    data.containsKey("stk") ||
                    data.containsKey("ekycStatus") -> "CUSTOMER"

            // Mặc định
            else -> "CUSTOMER"
        }
    }

    // Hàm debug để xem tất cả users trong collection "user"
    fun debugAllUsers() {
        db.collection("user")
            .get()
            .addOnSuccessListener { querySnapshot ->
                Log.d(TAG, "=== ALL USERS IN 'user' COLLECTION ===")
                for (document in querySnapshot.documents) {
                    Log.d(TAG, "Document ID: ${document.id}")
                    Log.d(TAG, "Data: ${document.data}")
                    Log.d(TAG, "---")
                }
                Log.d(TAG, "Total users: ${querySnapshot.size()}")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting all users: ${e.message}")
            }
    }
}