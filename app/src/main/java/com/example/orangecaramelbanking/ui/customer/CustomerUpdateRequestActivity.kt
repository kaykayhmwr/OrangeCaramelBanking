package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.ActivityCustomerUpdateRequestBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import java.text.SimpleDateFormat
import java.util.Locale

class CustomerUpdateRequestActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCustomerUpdateRequestBinding
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val repository = BankOfficerRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomerUpdateRequestBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Check if opened from Profile with specific field
        val fieldDisplayName = intent.getStringExtra("field_display_name")
        val fieldKey = intent.getStringExtra("field_key")
        val currentValue = intent.getStringExtra("current_value")

        if (fieldKey != null && currentValue != null) {
            // Auto-select the field and pre-fill current value
            val fieldPosition = when (fieldKey) {
                "fullName" -> 0
                "phoneNumber" -> 1
                "address" -> 2
                "dateOfBirth" -> 3
                "identityCard" -> 4
                else -> 0
            }
            binding.spinnerField.setSelection(fieldPosition)
            binding.etNewValue.setText(currentValue)
            binding.etNewValue.requestFocus()
        }

        setupUI()
    }

    private fun setupUI() {
        // Setup spinner cho field selection
        val fields = arrayOf(
            "Full Name",
            "Phone Number",
            "Address",
            "Date of Birth",
            "Identity Card"
        )

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, fields)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerField.adapter = adapter

        // Load current customer info
        loadCustomerInfo()

        // Submit button
        binding.btnSubmit.setOnClickListener {
            submitRequest()
        }

        // Back button
        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun loadCustomerInfo() {
        val customerId = auth.currentUser?.uid ?: return

        db.collection("customer")
            .document(customerId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    // Set current values
                    binding.etCurrentName.setText(document.getString("fullName") ?: "")
                    binding.etCurrentPhone.setText(document.getString("phoneNumber") ?: "")
                    binding.etCurrentAddress.setText(document.getString("address") ?: "")

                    // Format date of birth if exists
                    val dob = document.getString("dateOfBirth") ?: ""
                    binding.etCurrentDob.setText(dob)

                    binding.etCurrentIdCard.setText(document.getString("identityCard") ?: "")
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load customer info", Toast.LENGTH_SHORT).show()
            }
    }

    private fun submitRequest() {
        val customerId = auth.currentUser?.uid ?: return
        val fieldPosition = binding.spinnerField.selectedItemPosition
        val newValue = binding.etNewValue.text.toString().trim()
        val reason = binding.etReason.text.toString().trim()

        if (newValue.isEmpty()) {
            Toast.makeText(this, "Please enter new value", Toast.LENGTH_SHORT).show()
            return
        }

        if (reason.isEmpty()) {
            Toast.makeText(this, "Please enter reason for update", Toast.LENGTH_SHORT).show()
            return
        }

        val fieldToUpdate = when (fieldPosition) {
            0 -> "fullName"
            1 -> "phoneNumber"
            2 -> "address"
            3 -> "dateOfBirth"
            4 -> "identityCard"
            else -> return
        }

        val oldValue = when (fieldPosition) {
            0 -> binding.etCurrentName.text.toString()
            1 -> binding.etCurrentPhone.text.toString()
            2 -> binding.etCurrentAddress.text.toString()
            3 -> binding.etCurrentDob.text.toString()
            4 -> binding.etCurrentIdCard.text.toString()
            else -> ""
        }

        // Validate new value
        if (oldValue == newValue) {
            Toast.makeText(this, "New value must be different from current value", Toast.LENGTH_SHORT).show()
            return
        }

        // Additional validation based on field type
        when (fieldToUpdate) {
            "phoneNumber" -> {
                if (!newValue.matches(Regex("^[0-9]{10,11}$"))) {
                    Toast.makeText(this, "Please enter a valid phone number", Toast.LENGTH_SHORT).show()
                    return
                }
            }
            "dateOfBirth" -> {
                // Validate date format (dd/MM/yyyy)
                try {
                    val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                    dateFormat.isLenient = false
                    dateFormat.parse(newValue)
                } catch (e: Exception) {
                    Toast.makeText(this, "Please enter date in format dd/MM/yyyy", Toast.LENGTH_SHORT).show()
                    return
                }
            }
            "identityCard" -> {
                if (!newValue.matches(Regex("^[0-9]{9,12}$"))) {
                    Toast.makeText(this, "Please enter a valid identity card number", Toast.LENGTH_SHORT).show()
                    return
                }
            }
        }

        // Show loading
        binding.btnSubmit.isEnabled = false
        binding.btnSubmit.text = "Submitting..."

        // Gọi repository để tạo request
        repository.createUpdateRequest(
            customerId = customerId,
            fieldToUpdate = fieldToUpdate,
            oldValue = oldValue,
            newValue = newValue,
            reason = reason,
            onSuccess = {
                Toast.makeText(this, "Update request submitted successfully!", Toast.LENGTH_SHORT).show()
                finish()
            },
            onError = { error ->
                Toast.makeText(this, "Failed to submit request: $error", Toast.LENGTH_SHORT).show()
                binding.btnSubmit.isEnabled = true
                binding.btnSubmit.text = "Submit Request"
            }
        )
    }
}