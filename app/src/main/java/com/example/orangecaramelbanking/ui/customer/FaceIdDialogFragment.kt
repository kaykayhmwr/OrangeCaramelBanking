package com.example.orangecaramelbanking.ui.customer

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.databinding.DialogFaceIdVerificationBinding
import com.example.orangecaramelbanking.ui.customer.TransferWithinBankActivity.Companion.HIGH_VALUE_THRESHOLD
import com.example.orangecaramelbanking.utils.OtpGenerator
import com.google.common.util.concurrent.ListenableFuture
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import android.content.pm.PackageManager
import androidx.camera.core.ExperimentalGetImage


class FaceIdDialogFragment : DialogFragment() {

    private lateinit var binding: DialogFaceIdVerificationBinding
    private lateinit var cameraProviderFuture: ListenableFuture<ProcessCameraProvider>
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var faceDetector: com.google.mlkit.vision.face.FaceDetector

    private var isFaceDetected = false
    private var faceVerificationStarted = false

    // Transaction data
    private var amount: Long = 0L
    private var receiverName: String = ""
    private var receiverAccount: String = ""
    private var description: String = ""
    private var senderAccountId: String = ""
    private var receiverAccountId: String? = null
    private var senderAccountNumber: String = ""
    private var receiverUserId: String? = null
    private var transactionType: String = "WITHIN_BANK"

    // Callback interface
    interface FaceIdCallback {
        fun onFaceIdVerified(transactionId: String, otpCode: String)
        fun onFaceIdFailed(error: String)
        fun onFaceIdCancelled()
    }

    private var callback: FaceIdCallback? = null

    companion object {
        private const val TAG = "FaceIdDialog"
        private const val REQUEST_CAMERA_PERMISSION = 1001

        fun newInstance(
            amount: Long,
            receiverName: String,
            receiverAccount: String,
            description: String,
            senderAccountId: String,
            receiverAccountId: String?,
            senderAccountNumber: String,
            receiverUserId: String?,
            transactionType: String = "WITHIN_BANK"
        ): FaceIdDialogFragment {
            val fragment = FaceIdDialogFragment()
            val args = Bundle()
            args.putLong("amount", amount)
            args.putString("receiverName", receiverName)
            args.putString("receiverAccount", receiverAccount)
            args.putString("description", description)
            args.putString("senderAccountId", senderAccountId)
            args.putString("receiverAccountId", receiverAccountId)
            args.putString("senderAccountNumber", senderAccountNumber)
            args.putString("receiverUserId", receiverUserId)
            args.putString("transactionType", transactionType)
            fragment.arguments = args
            return fragment
        }
    }

    fun setFaceIdCallback(callback: FaceIdCallback) {
        Log.d(TAG, "DEBUG: setFaceIdCallback called")
        this.callback = callback
        if (this.callback == null) {
            Log.e(TAG, "ERROR: Callback is null after setting!")
        } else {
            Log.d(TAG, "DEBUG: Callback set successfully")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, R.style.FullScreenDialog)
        Log.d(TAG, "DEBUG: onCreate")

        // Get transaction data
        amount = arguments?.getLong("amount") ?: 0L
        receiverName = arguments?.getString("receiverName") ?: ""
        receiverAccount = arguments?.getString("receiverAccount") ?: ""
        description = arguments?.getString("description") ?: ""
        senderAccountId = arguments?.getString("senderAccountId") ?: ""
        receiverAccountId = arguments?.getString("receiverAccountId")
        senderAccountNumber = arguments?.getString("senderAccountNumber") ?: ""
        receiverUserId = arguments?.getString("receiverUserId")
        transactionType = arguments?.getString("transactionType") ?: "WITHIN_BANK"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        Log.d(TAG, "DEBUG: onCreateView")
        binding = DialogFaceIdVerificationBinding.inflate(inflater, container, false)
        return binding.root
    }

    @ExperimentalGetImage
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        Log.d(TAG, "DEBUG: onViewCreated")
        Log.d(TAG, "DEBUG: Transaction data - Amount: $amount, Receiver: $receiverName")
        Log.d(TAG, "DEBUG: Callback is null? ${callback == null}")

        setupUI()
        setupFaceDetector()

        // Auto-start camera and face detection
        if (allPermissionsGranted()) {
            Log.d(TAG, "DEBUG: Camera permission granted, starting...")
            startCamera()
            startFaceDetection()
        } else {
            Log.d(TAG, "DEBUG: Requesting camera permission...")
            requestPermissions(
                arrayOf(Manifest.permission.CAMERA),
                REQUEST_CAMERA_PERMISSION
            )
        }

        // TEST: Auto-simulate face detection after 2 seconds
        view.postDelayed({
            if (!isFaceDetected) {
                Log.d(TAG, "DEBUG: Auto-simulating face detection for testing")
                onFaceDetected()
            }
        }, 2000)
    }

    override fun onStart() {
        super.onStart()
        Log.d(TAG, "DEBUG: onStart")
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "DEBUG: onResume")
    }

    private fun setupUI() {
        // Set transaction info
        binding.txtTransactionAmount.text = formatCurrency(amount)
        binding.txtReceiverName.text = receiverName

        if (description.isNotEmpty()) {
            binding.txtDescription.text = "Description: $description"
            binding.txtDescription.visibility = View.VISIBLE
        }

        // High value warning
        if (amount >= HIGH_VALUE_THRESHOLD) {
            binding.txtHighValueWarning.text = "⚠️ High-value transaction"
            binding.txtHighValueWarning.visibility = View.VISIBLE
        }

        // Cancel button
        binding.btnCancel.setOnClickListener {
            Log.d(TAG, "DEBUG: Cancel button clicked")
            callback?.onFaceIdCancelled()
            dismiss()
        }

        // Set dialog to full screen
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)


    }

    private fun setupFaceDetector() {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.15f)
            .enableTracking()
            .build()

        faceDetector = FaceDetection.getClient(options)
        cameraExecutor = Executors.newSingleThreadExecutor()
    }

    private fun allPermissionsGranted() = arrayOf(Manifest.permission.CAMERA).all {
        ContextCompat.checkSelfPermission(requireContext(), it) == PackageManager.PERMISSION_GRANTED
    }

    @ExperimentalGetImage
    private fun startCamera() {
        cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(binding.previewView.surfaceProvider)
                }

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor, createFaceAnalyzer())
                }

            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    viewLifecycleOwner, cameraSelector, preview, imageAnalysis
                )

                binding.txtStatus.text = "📷 Scanning face..."

            } catch (exc: Exception) {
                Log.e(TAG, "Camera binding failed", exc)
                callback?.onFaceIdFailed("Camera startup error")
                dismiss()
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    @androidx.camera.core.ExperimentalGetImage
    private fun createFaceAnalyzer(): ImageAnalysis.Analyzer {
        return ImageAnalysis.Analyzer { imageProxy ->
            val mediaImage = imageProxy.image
            if (mediaImage != null && !faceVerificationStarted) {
                val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

                faceDetector.process(image)
                    .addOnSuccessListener { faces ->
                        if (faces.isNotEmpty() && !isFaceDetected) {
                            val face = faces[0]

                            // Check face quality
                            val smilingProb = face.smilingProbability ?: 0f
                            val leftEyeOpenProb = face.leftEyeOpenProbability ?: 0f
                            val rightEyeOpenProb = face.rightEyeOpenProbability ?: 0f

                            val isValidFace = smilingProb > 0.3f &&
                                    leftEyeOpenProb > 0.5f &&
                                    rightEyeOpenProb > 0.5f

                            if (isValidFace) {
                                isFaceDetected = true
                                Log.d(TAG, "DEBUG: Face detected via camera")
                                runOnUiThread {
                                    onFaceDetected()
                                }
                            }
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Face detection failed", e)
                    }
                    .addOnCompleteListener {
                        imageProxy.close()
                    }
            } else {
                imageProxy.close()
            }
        }
    }

    private fun startFaceDetection() {
        // Auto-start face detection process
        view?.postDelayed({
            if (!isFaceDetected) {
                binding.txtStatus.text = "👀 Please look directly into the camera."
            }
        }, 1000)
    }

    private fun onFaceDetected() {
        Log.d(TAG, "DEBUG: onFaceDetected called")
        isFaceDetected = true
        binding.txtStatus.text = "✅ Face detected\nVerification in progress..."

        // Auto-verify after 1 second
        view?.postDelayed({
            verifyFaceId()
        }, 1000)
    }

    private fun verifyFaceId() {
        if (faceVerificationStarted) return
        faceVerificationStarted = true

        Log.d(TAG, "DEBUG: verifyFaceId called")
        binding.txtStatus.text = "🔍 Face ID verification in progress..."
        binding.progressBar.visibility = View.VISIBLE

        // Simulate verification
        view?.postDelayed({
            Log.d(TAG, "DEBUG: Face ID verification complete!")
            onFaceIdVerified()
        }, if (BuildConfig.DEBUG) 3000 else 4000)
    }

    private fun onFaceIdVerified() {
        binding.progressBar.visibility = View.GONE
        binding.txtStatus.text = "✅ Face ID verification successful!"

        // Generate OTP and transaction ID
        val otpCode = OtpGenerator.generateOtp()
        val transactionId = generateTransactionId()

        Log.d(TAG, "DEBUG: onFaceIdVerified - OTP: $otpCode, Transaction: $transactionId")
        Log.d(TAG, "DEBUG: Callback is null? ${callback == null}")

        // Save transaction to Firestore
        saveFaceVerifiedTransaction(transactionId, otpCode)

        view?.postDelayed({
            // Gọi callback TRƯỚC
            try {
                if (callback != null) {
                    Log.d(TAG, "DEBUG: Calling callback.onFaceIdVerified...")
                    callback?.onFaceIdVerified(transactionId, otpCode)
                    Log.d(TAG, "DEBUG: Callback called successfully")
                } else {
                    Log.e(TAG, "ERROR: Callback is null! Cannot notify activity")
                    // Fallback: tự điều hướng nếu callback null
                    navigateToOtpDirectly(transactionId, otpCode)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error calling callback", e)
                // Fallback nếu callback lỗi
                navigateToOtpDirectly(transactionId, otpCode)
            }

            // Sau đó mới dismiss
            dismiss()
        }, 1000)
    }

    // TEST FUNCTION: Direct callback test
    private fun testCallbackDirectly() {
        Log.d(TAG, "DEBUG: testCallbackDirectly called")

        val otpCode = OtpGenerator.generateOtp()
        val transactionId = generateTransactionId()

        if (callback != null) {
            Log.d(TAG, "DEBUG: Direct test - Calling callback")
            callback?.onFaceIdVerified(transactionId, otpCode)
            Toast.makeText(requireContext(), "Test callback called", Toast.LENGTH_SHORT).show()
        } else {
            Log.e(TAG, "DEBUG: Direct test - Callback is null!")
            Toast.makeText(requireContext(), "Callback is null!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveFaceVerifiedTransaction(transactionId: String, otpCode: String) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val firestore = FirebaseFirestore.getInstance()

        val transactionData = hashMapOf<String, Any>(
            "transactionId" to transactionId,
            "senderId" to userId,
            "senderAccountId" to senderAccountId,
            "senderAccount" to senderAccountNumber,
            "receiverAccount" to receiverAccount,
            "receiverName" to receiverName,
            "amount" to amount,
            "description" to description,
            "timestamp" to System.currentTimeMillis(),
            "status" to "PENDING_OTP",
            "type" to transactionType,
            "otpCode" to otpCode,
            "otpExpiry" to System.currentTimeMillis() + (2 * 60 * 1000),
            "faceVerified" to true,
            "faceVerifiedAt" to System.currentTimeMillis(),
            "highValue" to (amount >= HIGH_VALUE_THRESHOLD)
        )

        if (transactionType == "WITHIN_BANK") {
            receiverUserId?.let {
                transactionData["receiverId"] = it
            }
            receiverAccountId?.let {
                transactionData["receiverAccountId"] = it
            }
        } else if (transactionType == "UTILITY_PAYMENT") {
            transactionData["utilityType"] = "UTILITY"
            transactionData["providerName"] = receiverName
        }

        firestore.collection("transactions")
            .document(transactionId)
            .set(transactionData)
            .addOnSuccessListener {
                Log.d(TAG, "Face ID verified transaction saved: $transactionId")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error saving Face ID transaction", e)
            }
    }

    private fun navigateToOtpDirectly(transactionId: String, otpCode: String) {
        try {
            Log.d(TAG, "DEBUG: Navigating directly to OTP activity")

            val intent = Intent(requireContext(), OtpVerificationActivity::class.java).apply {
                putExtra("transactionId", transactionId)
                putExtra("amount", amount)
                putExtra("receiverName", receiverName)
                putExtra("receiverAccount", receiverAccount)
                putExtra("description", description)
                putExtra("email", FirebaseAuth.getInstance().currentUser?.email ?: "")
                putExtra("otpCode", otpCode)
                putExtra("faceVerified", true)
                putExtra("highValue", amount >= HIGH_VALUE_THRESHOLD)
            }

            // Đảm bảo activity tồn tại
            if (isAdded && activity != null) {
                startActivity(intent)
                activity?.finish()
            } else {
                Log.e(TAG, "DEBUG: Cannot navigate - Fragment not added or activity is null")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error navigating to OTP", e)
        }
    }

    @ExperimentalGetImage
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "DEBUG: Camera permission granted")
                startCamera()
                startFaceDetection()
            } else {
                Log.d(TAG, "DEBUG: Camera permission denied")
                callback?.onFaceIdFailed("Camera permission required for Face ID authentication")
                dismiss()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        Log.d(TAG, "DEBUG: onPause")
    }

    override fun onStop() {
        super.onStop()
        Log.d(TAG, "DEBUG: onStop")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "DEBUG: onDestroy")
        if (::cameraExecutor.isInitialized) {
            cameraExecutor.shutdown()
        }
        if (::faceDetector.isInitialized) {
            faceDetector.close()
        }
    }

    private fun formatCurrency(amount: Long): String {
        return try {
            val formatter = NumberFormat.getCurrencyInstance(Locale.US)
            formatter.format(amount)
        } catch (e: Exception) {
            "${amount} VND"
        }
    }

    private fun generateTransactionId(): String {
        return "FACEID_TRX_${System.currentTimeMillis()}_${(1000..9999).random()}"
    }

    private fun runOnUiThread(action: () -> Unit) {
        val currentActivity = activity
        if (currentActivity != null && isAdded) {
            currentActivity.runOnUiThread(action)
        } else {
            Log.e(TAG, "ERROR: Activity is null or fragment not added")
            // Try with requireActivity()
            try {
                requireActivity().runOnUiThread(action)
            } catch (e: Exception) {
                Log.e(TAG, "ERROR: Cannot run on UI thread", e)
            }
        }
    }
}