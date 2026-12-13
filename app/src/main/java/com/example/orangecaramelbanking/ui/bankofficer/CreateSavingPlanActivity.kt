package com.example.orangecaramelbanking.ui.bankofficer

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.orangecaramelbanking.databinding.ActivityCreateSavingPlanBinding
import com.example.orangecaramelbanking.data.model.SavingPlan
import com.example.orangecaramelbanking.viewmodel.bankofficer.SavingPlanViewModel
import java.util.Calendar

class CreateSavingPlanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreateSavingPlanBinding
    private lateinit var viewModel: SavingPlanViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateSavingPlanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[SavingPlanViewModel::class.java]

        setupUI()
        setupObservers()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }
        binding.btnCreate.setOnClickListener { createSavingPlan() }
        binding.btnCancel.setOnClickListener { finish() }
    }

    private fun setupObservers() {
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) android.view.View.VISIBLE else android.view.View.GONE
            binding.btnCreate.isEnabled = !isLoading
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

    private fun createSavingPlan() {
        // Get all input values
        val planName = binding.etPlanName.text.toString().trim()
        val planCode = binding.etPlanCode.text.toString().trim()
        val termMonthsText = binding.etTermMonths.text.toString().trim()
        val interestRateText = binding.etInterestRate.text.toString().trim()
        val minDepositText = binding.etMinDeposit.text.toString().trim()
        val maxDepositText = binding.etMaxDeposit.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()

        // Validation
        if (planName.isEmpty() || planCode.isEmpty() || termMonthsText.isEmpty() ||
            interestRateText.isEmpty() || minDepositText.isEmpty()) {
            Toast.makeText(this, "Vui lòng điền đầy đủ thông tin bắt buộc", Toast.LENGTH_SHORT).show()
            return
        }

        val termMonths = termMonthsText.toIntOrNull() ?: 0
        val interestRate = interestRateText.toDoubleOrNull() ?: 0.0
        val minDeposit = minDepositText.toDoubleOrNull() ?: 0.0
        val maxDeposit = maxDepositText.toDoubleOrNull() ?: 0.0

        if (termMonths <= 0) {
            Toast.makeText(this, "Kỳ hạn phải lớn hơn 0", Toast.LENGTH_SHORT).show()
            return
        }

        if (interestRate <= 0 || interestRate > 100) {
            Toast.makeText(this, "Lãi suất phải từ 0.01% đến 100%", Toast.LENGTH_SHORT).show()
            return
        }

        if (minDeposit <= 0) {
            Toast.makeText(this, "Số tiền gửi tối thiểu phải lớn hơn 0", Toast.LENGTH_SHORT).show()
            return
        }

        if (maxDeposit > 0 && maxDeposit < minDeposit) {
            Toast.makeText(this, "Số tiền tối đa phải lớn hơn tối thiểu", Toast.LENGTH_SHORT).show()
            return
        }

        // Create saving plan object
        val savingPlan = SavingPlan(
            planName = planName,
            planCode = planCode,
            termMonths = termMonths,
            interestRate = interestRate / 100.0, // Convert % to decimal
            minimumDeposit = minDeposit,
            maximumDeposit = maxDeposit,
            withdrawalAllowed = binding.swWithdrawalAllowed.isChecked,
            earlyWithdrawalPenalty = if (binding.swWithdrawalAllowed.isChecked) 0.5 else 0.0,
            interestPayoutFrequency = "AT_MATURITY",
            compoundFrequency = "MONTHLY",
            description = description,
            benefits = listOf("Lãi suất cạnh tranh", "An toàn tuyệt đối"),
            status = "ACTIVE",
            effectiveFrom = System.currentTimeMillis(),
            effectiveTo = 0L, // No expiration
            targetCustomerType = "GENERAL"
        )

        viewModel.createSavingPlan(savingPlan)
    }
}