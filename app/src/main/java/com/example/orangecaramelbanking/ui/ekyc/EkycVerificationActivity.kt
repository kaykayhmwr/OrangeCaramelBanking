package com.example.orangecaramelbanking.ui.ekyc

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.bumptech.glide.Glide
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.databinding.ActivityEkycVerificationBinding
import com.example.orangecaramelbanking.viewmodel.EkycVerificationViewModel
import com.google.firebase.auth.FirebaseAuth

class EkycVerificationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEkycVerificationBinding
    private lateinit var viewModel: EkycVerificationViewModel
    private val auth = FirebaseAuth.getInstance()
    private var customer: Customer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEkycVerificationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[EkycVerificationViewModel::class.java]

        val customerId = intent.getStringExtra("customerId") ?: return
        loadCustomerData(customerId)
        setupUI()
        setupObservers()
    }

    private fun loadCustomerData(customerId: String) {
        viewModel.loadCustomerDetails(customerId)
    }

    private fun setupUI() {
        binding.btnApprove.setOnClickListener {
            customer?.let { customer ->
                approveEkyc(customer.customerId)
            }
        }

        binding.btnReject.setOnClickListener {
            customer?.let { customer ->
                rejectEkyc(customer.customerId)
            }
        }

        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun setupObservers() {
        viewModel.customer.observe(this) { customer ->
            this.customer = customer
            displayCustomerInfo(customer)
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) android.view.View.VISIBLE else android.view.View.GONE
        }

        viewModel.successMessage.observe(this) { message ->
            if (message.isNotEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        viewModel.errorMessage.observe(this) { error ->
            if (error.isNotEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun displayCustomerInfo(customer: Customer) {
        binding.txtCustomerName.text = customer.fullName
        binding.txtCustomerId.text = "Customer ID: ${customer.customerId}"
        binding.txtEmail.text = "Email: ${customer.email}"
        binding.txtPhone.text = "Phone: ${customer.phoneNumber}"
        binding.txtIdCard.text = "ID Card: ${customer.identityCard}"
        binding.txtEkycStatus.text = "Status: ${customer.ekycStatus}"

        // Load face image
        if (customer.faceImageUrl.isNotEmpty()) {
            Glide.with(this)
                .load(customer.faceImageUrl)
                .placeholder(android.R.drawable.ic_menu_camera)
                .into(binding.imgFace)
        }

        // Load ID card images if available
        if (customer.idCardFrontUrl.isNotEmpty()) {
            Glide.with(this)
                .load(customer.idCardFrontUrl)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .into(binding.imgIdFront)
        }

        if (customer.idCardBackUrl.isNotEmpty()) {
            Glide.with(this)
                .load(customer.idCardBackUrl)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .into(binding.imgIdBack)
        }
    }

    private fun approveEkyc(customerId: String) {
        val officerId = auth.currentUser?.uid ?: return
        viewModel.approveEkyc(customerId, officerId)
    }

    private fun rejectEkyc(customerId: String) {
        viewModel.rejectEkyc(customerId)
    }
}