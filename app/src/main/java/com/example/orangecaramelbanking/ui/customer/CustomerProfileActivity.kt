package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.orangecaramelbanking.databinding.ActivityCustomerProfileBinding
import com.example.orangecaramelbanking.ui.ekyc.FaceRecognitionActivity
import com.example.orangecaramelbanking.viewmodel.customer.CustomerProfileViewModel
import com.google.firebase.auth.FirebaseAuth

class CustomerProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCustomerProfileBinding
    private lateinit var viewModel: CustomerProfileViewModel
    private val auth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomerProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[CustomerProfileViewModel::class.java]

        setupUI()
        setupObservers()
        loadCustomerProfile()
    }

    private fun setupUI() {
        // Back button
        binding.btnBack.setOnClickListener {
            finish()
        }

        // Change Password button - CHỈ ĐƯỢC PHÉP
        binding.btnChangePassword.setOnClickListener {
            val intent = Intent(this, ChangePasswordActivity::class.java)
            startActivity(intent)
        }

        // CÁC NÚT CHỈNH SỬA KHÁC ĐÃ BỊ VÔ HIỆU HÓA
        // Customer chỉ có thể xem thông tin, không thể tự sửa
        // Muốn sửa phải tạo yêu cầu
        binding.btnEditName.setOnClickListener {
            // Không làm gì cả, hoặc hiển thị thông báo
            Toast.makeText(this, "Vui lòng tạo yêu cầu cập nhật thông tin", Toast.LENGTH_SHORT).show()
        }

        binding.btnEditPhone.setOnClickListener {
            Toast.makeText(this, "Vui lòng tạo yêu cầu cập nhật thông tin", Toast.LENGTH_SHORT).show()
        }

        binding.btnEditAddress.setOnClickListener {
            Toast.makeText(this, "Vui lòng tạo yêu cầu cập nhật thông tin", Toast.LENGTH_SHORT).show()
        }

        binding.btnEditDob.setOnClickListener {
            Toast.makeText(this, "Vui lòng tạo yêu cầu cập nhật thông tin", Toast.LENGTH_SHORT).show()
        }

        binding.btnEditIdCard.setOnClickListener {
            Toast.makeText(this, "Vui lòng tạo yêu cầu cập nhật thông tin", Toast.LENGTH_SHORT).show()
        }

        // Nút tạo yêu cầu cập nhật thông tin
        binding.btnRequestUpdate.setOnClickListener {
            val intent = Intent(this, CustomerUpdateRequestActivity::class.java)
            startActivity(intent)
        }

        // eKYC Button
        binding.btnEkyc.setOnClickListener {
            val customerId = auth.currentUser?.uid ?: return@setOnClickListener

            // Check eKYC status
            viewModel.customerProfile.value?.let { profile ->
                when (profile.ekycStatus) {
                    "VERIFIED" -> {
                        Toast.makeText(this, "eKYC already verified", Toast.LENGTH_SHORT).show()
                    }
                    "PENDING_VERIFICATION" -> {
                        Toast.makeText(this, "eKYC is pending verification", Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        // Start face recognition
                        val intent = Intent(this, FaceRecognitionActivity::class.java)
                        intent.putExtra("customerId", customerId)
                        startActivity(intent)
                    }
                }
            }
        }

        // Logout
        binding.btnLogout.setOnClickListener {
            auth.signOut()
            finishAffinity()
            // Quay về màn hình login
            val intent = Intent(this, com.example.orangecaramelbanking.ui.auth.LoginActivity::class.java)
            startActivity(intent)
        }
    }

    private fun setupObservers() {
        viewModel.customerProfile.observe(this) { profile ->
            profile?.let {
                binding.txtFullName.text = it.fullName
                binding.txtEmail.text = it.email
                binding.txtPhone.text = it.phoneNumber
                binding.txtAddress.text = it.address
                binding.txtDob.text = it.dateOfBirth
                binding.txtIdCard.text = it.identityCard
                binding.txtAccountNumber.text = it.accountNumber
                binding.txtEkycStatus.text = "eKYC Status: ${it.ekycStatus}"

                // Thay đổi màu theo trạng thái eKYC
                when (it.ekycStatus) {
                    "VERIFIED" -> binding.txtEkycStatus.setTextColor(getColor(android.R.color.holo_green_dark))
                    "PENDING_VERIFICATION" -> binding.txtEkycStatus.setTextColor(getColor(android.R.color.holo_orange_dark))
                    "NOT_SUBMITTED" -> binding.txtEkycStatus.setTextColor(getColor(android.R.color.holo_red_dark))
                    else -> binding.txtEkycStatus.setTextColor(getColor(android.R.color.darker_gray))
                }
            }
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) android.view.View.VISIBLE else android.view.View.GONE
        }

        viewModel.errorMessage.observe(this) { error ->
            if (error.isNotEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadCustomerProfile() {
        val customerId = auth.currentUser?.uid ?: return
        viewModel.loadCustomerProfile(customerId)
    }
}