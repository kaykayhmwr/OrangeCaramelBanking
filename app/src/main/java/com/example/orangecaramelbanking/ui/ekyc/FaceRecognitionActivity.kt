package com.example.orangecaramelbanking.ui.ekyc

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.orangecaramelbanking.databinding.ActivityFaceRecognitionBinding
import com.google.common.util.concurrent.ListenableFuture
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class FaceRecognitionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFaceRecognitionBinding
    private lateinit var cameraProviderFuture: ListenableFuture<ProcessCameraProvider>
    private lateinit var cameraExecutor: ExecutorService
    private var imageCapture: ImageCapture? = null
    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private var customerId: String? = null

    companion object {
        private const val TAG = "FaceRecognition"
        private const val REQUEST_CAMERA_PERMISSION = 100
        private const val FILENAME_FORMAT = "yyyy-MM-dd-HH-mm-ss-SSS"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFaceRecognitionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // NHẬN customerId từ intent
        customerId = intent.getStringExtra("customerId")
        if (customerId == null) {
            Toast.makeText(this, "Customer ID is required", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Check camera permissions
        if (allPermissionsGranted()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this,
                REQUIRED_PERMISSIONS,
                REQUEST_CAMERA_PERMISSION
            )
        }

        setupUI()
        cameraExecutor = Executors.newSingleThreadExecutor()
    }

    private fun setupUI() {
        binding.btnCapture.setOnClickListener {
            takePhoto()
        }

        binding.btnRetake.setOnClickListener {
            binding.previewView.visibility = android.view.View.VISIBLE
            binding.capturedImage.visibility = android.view.View.GONE
            binding.btnCapture.isEnabled = true
            binding.btnRetake.isEnabled = false
            binding.btnSubmit.isEnabled = false
        }

        binding.btnSubmit.setOnClickListener {
            uploadFaceImage()
        }

        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(baseContext, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun startCamera() {
        cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(binding.previewView.surfaceProvider)
                }

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this, cameraSelector, preview, imageCapture
                )
            } catch (exc: Exception) {
                Log.e(TAG, "Use case binding failed", exc)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val imageCapture = imageCapture ?: return

        // Create time-stamped output file
        val photoFile = File(
            filesDir,
            SimpleDateFormat(FILENAME_FORMAT, Locale.US)
                .format(System.currentTimeMillis()) + ".jpg"
        )

        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val bitmap = android.graphics.BitmapFactory.decodeFile(photoFile.absolutePath)

                    // Flip horizontally for front camera
                    val matrix = Matrix()
                    matrix.postScale(-1f, 1f)
                    val flippedBitmap = Bitmap.createBitmap(
                        bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
                    )

                    runOnUiThread {
                        showCapturedImage(flippedBitmap)
                    }

                    // Clean up
                    photoFile.delete()
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Photo capture failed: ${exception.message}", exception)
                    runOnUiThread {
                        Toast.makeText(
                            this@FaceRecognitionActivity,
                            "Photo capture failed: ${exception.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        )
    }

    private fun showCapturedImage(bitmap: Bitmap) {
        binding.capturedImage.setImageBitmap(bitmap)
        binding.previewView.visibility = android.view.View.GONE
        binding.capturedImage.visibility = android.view.View.VISIBLE
        binding.btnCapture.isEnabled = false
        binding.btnRetake.isEnabled = true
        binding.btnSubmit.isEnabled = true
    }

    private fun uploadFaceImage() {
        val userId = customerId ?: run {
            Toast.makeText(this, "Customer ID logged in", Toast.LENGTH_SHORT).show()
            return
        }

        val bitmap = (binding.capturedImage.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
            ?: run {
                Toast.makeText(this, "No image captured", Toast.LENGTH_SHORT).show()
                return
            }

        binding.progressBar.visibility = android.view.View.VISIBLE
        binding.btnSubmit.isEnabled = false

        // Run upload in background thread
        Thread {
            try {
                // Convert bitmap to byte array
                val byteArrayOutputStream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream)
                val imageData = byteArrayOutputStream.toByteArray()

                // Create unique filename
                val timestamp = System.currentTimeMillis()
                val filename = "face_${timestamp}.jpg"

                // Upload to Firebase Storage
                val storageRef = storage.reference
                    .child("ekyc/face_images/$userId/$filename")

                val uploadTask = storageRef.putBytes(imageData)

                uploadTask.addOnSuccessListener { taskSnapshot ->
                    // Get download URL
                    storageRef.downloadUrl.addOnSuccessListener { uri ->
                        val downloadUrl = uri.toString()
                        updateEkycStatus(userId, downloadUrl)
                    }.addOnFailureListener { e ->
                        runOnUiThread {
                            binding.progressBar.visibility = android.view.View.GONE
                            binding.btnSubmit.isEnabled = true
                            Toast.makeText(
                                this@FaceRecognitionActivity,
                                "Failed to get download URL: ${e.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }.addOnFailureListener { e ->
                    runOnUiThread {
                        binding.progressBar.visibility = android.view.View.GONE
                        binding.btnSubmit.isEnabled = true
                        Toast.makeText(
                            this@FaceRecognitionActivity,
                            "Upload failed: ${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }.addOnProgressListener { taskSnapshot ->
                    // You can show progress here if needed
                    val progress = (100.0 * taskSnapshot.bytesTransferred / taskSnapshot.totalByteCount)
                    Log.d(TAG, "Upload is $progress% done")
                }

            } catch (e: Exception) {
                runOnUiThread {
                    binding.progressBar.visibility = android.view.View.GONE
                    binding.btnSubmit.isEnabled = true
                    Toast.makeText(
                        this@FaceRecognitionActivity,
                        "Error: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }

    private fun updateEkycStatus(userId: String, imageUrl: String) {
        val updates = hashMapOf<String, Any>(
            "faceImageUrl" to imageUrl,
            "ekycStatus" to "PENDING_VERIFICATION",
            "updatedAt" to System.currentTimeMillis()
        )

        // Update customer collection
        db.collection("customer").document(userId)
            .update(updates)
            .addOnSuccessListener {
                // Update user collection
                db.collection("user").document(userId)
                    .update(updates)
                    .addOnSuccessListener {
                        runOnUiThread {
                            binding.progressBar.visibility = android.view.View.GONE
                            Toast.makeText(
                                this,
                                "Face image uploaded successfully! Waiting for verification.",
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                        }
                    }
                    .addOnFailureListener { e ->
                        runOnUiThread {
                            binding.progressBar.visibility = android.view.View.GONE
                            binding.btnSubmit.isEnabled = true
                            Toast.makeText(
                                this,
                                "Failed to update user: ${e.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
            }
            .addOnFailureListener { e ->
                runOnUiThread {
                    binding.progressBar.visibility = android.view.View.GONE
                    binding.btnSubmit.isEnabled = true
                    Toast.makeText(
                        this,
                        "Failed to update customer: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (allPermissionsGranted()) {
                startCamera()
            } else {
                Toast.makeText(
                    this,
                    "Camera permissions not granted",
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }

    private val REQUIRED_PERMISSIONS = arrayOf(
        Manifest.permission.CAMERA
    )
}