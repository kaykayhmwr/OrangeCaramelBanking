package com.example.orangecaramelbanking.data.repository

import android.net.Uri
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await

class EkycRepository {

    private val db = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()

    suspend fun uploadFaceImage(userId: String, imageUri: Uri) {
        val ref = storage.reference
            .child("ekyc/$userId/face.jpg")

        ref.putFile(imageUri).await()
        val url = ref.downloadUrl.await().toString()

        db.collection("customer")
            .document(userId)
            .set(
                mapOf(
                    "faceImageUrl" to url,
                    "ekycStatus" to "PENDING",
                    "createdAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            ).await()
    }
}
