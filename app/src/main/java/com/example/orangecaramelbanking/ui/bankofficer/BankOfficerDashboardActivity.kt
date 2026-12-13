package com.example.orangecaramelbanking.ui.bankofficer

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.databinding.ActivityBankOfficerDashboardBinding
import com.example.orangecaramelbanking.ui.customer.CreateCustomerActivity
import com.example.orangecaramelbanking.ui.customer.CustomerListActivity
import com.example.orangecaramelbanking.ui.customer.CustomerRequestsActivity
import com.example.orangecaramelbanking.ui.ekyc.EkycVerificationListActivity
import com.example.orangecaramelbanking.viewmodel.bankofficer.BankOfficerViewModel

class BankOfficerDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBankOfficerDashboardBinding
    private val viewModel: BankOfficerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBankOfficerDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        loadOfficerInfo()
    }

    private fun setupUI() {
        // Set welcome message
        viewModel.officerName.observe(this) { name ->
            binding.txtWelcome.text = "Welcome, $name!"
        }

        // Create Customer Account
        binding.btnCreateCustomer.setOnClickListener {
            startActivity(Intent(this, CreateCustomerActivity::class.java))
        }

        // View All Customers
        binding.btnViewCustomers.setOnClickListener {
            startActivity(Intent(this, CustomerListActivity::class.java))
        }

        // Verify eKYC Requests
        binding.btnVerifyEkyc.setOnClickListener {
            startActivity(Intent(this, EkycVerificationListActivity::class.java))
        }

        // Thêm nút View Customer Requests
        binding.btnViewRequests.setOnClickListener {
            startActivity(Intent(this, CustomerRequestsActivity::class.java))
        }

        binding.btnManageSavingPlans.setOnClickListener {
            startActivity(Intent(this, SavingPlanManagerActivity::class.java))
        }

        // Logout
        binding.btnLogout.setOnClickListener {
            viewModel.logout()
            finish()
        }
    }

    private fun loadOfficerInfo() {
        viewModel.loadOfficerInfo()
    }
}