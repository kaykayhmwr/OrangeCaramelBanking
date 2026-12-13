package com.example.orangecaramelbanking.ui.bankofficer

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.orangecaramelbanking.data.model.SavingPlan
import com.example.orangecaramelbanking.databinding.ActivitySavingPlanDetailBinding
import com.example.orangecaramelbanking.ui.bankofficer.SavingRateHistoryAdapter
import com.example.orangecaramelbanking.ui.dialog.UpdateRateDialog
import com.example.orangecaramelbanking.viewmodel.bankofficer.SavingPlanViewModel

class SavingPlanDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySavingPlanDetailBinding
    private lateinit var viewModel: SavingPlanViewModel
    private lateinit var historyAdapter: SavingRateHistoryAdapter

    private var planId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySavingPlanDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        planId = intent.getStringExtra("PLAN_ID") ?: ""
        if (planId.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy gói tiết kiệm", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        viewModel = ViewModelProvider(this)[SavingPlanViewModel::class.java]

        setupUI()
        setupObservers()
        loadData()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnUpdateRate.setOnClickListener {
            viewModel.selectedPlan.value?.let { plan ->
                val dialog = UpdateRateDialog(
                    currentRate = plan.interestRate * 100,
                    planName = plan.planName,
                    onUpdateClick = { newRate, reason ->
                        viewModel.updatePlanInterestRate(
                            planId = plan.planId,
                            newInterestRatePercent = newRate,
                            changeReason = reason
                        )
                    }
                )
                dialog.show(supportFragmentManager, "UpdateRateDialog")
            }
        }

        // Setup history adapter
        historyAdapter = SavingRateHistoryAdapter()
        binding.recyclerRateHistory.layoutManager = LinearLayoutManager(this)
        binding.recyclerRateHistory.adapter = historyAdapter

        binding.swipeRefresh.setOnRefreshListener {
            loadData()
        }
    }

    private fun setupObservers() {
        viewModel.selectedPlan.observe(this) { plan ->
            plan?.let {
                binding.txtPlanName.text = it.planName
                binding.txtPlanCode.text = it.planCode
                binding.txtTerm.text = "Kỳ hạn: ${it.getFormattedTerm()}"
                binding.txtInterestRate.text = "Lãi suất: ${it.getFormattedInterestRate()}"
                binding.txtMinDeposit.text = "Số tiền tối thiểu: ${formatCurrency(it.minimumDeposit)}"
                binding.txtMaxDeposit.text = "Số tiền tối đa: ${
                    if (it.maximumDeposit > 0) formatCurrency(it.maximumDeposit) else "Không giới hạn"
                }"
                binding.txtWithdrawalAllowed.text = "Rút trước hạn: ${
                    if (it.withdrawalAllowed) "Cho phép (phí ${it.earlyWithdrawalPenalty * 100}%)" else "Không cho phép"
                }"
                binding.txtDescription.text = it.description
                binding.txtStatus.text = it.status
                binding.txtCreatedAt.text = "Ngày tạo: ${it.getFormattedCreatedAt()}"
            }
            binding.swipeRefresh.isRefreshing = false
        }

        viewModel.rateHistory.observe(this) { history ->
            historyAdapter.submitList(history)

            if (history.isEmpty()) {
                binding.txtNoHistory.visibility = android.view.View.VISIBLE
                binding.recyclerRateHistory.visibility = android.view.View.GONE
            } else {
                binding.txtNoHistory.visibility = android.view.View.GONE
                binding.recyclerRateHistory.visibility = android.view.View.VISIBLE
            }
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) android.view.View.VISIBLE else android.view.View.GONE
        }

        viewModel.successMessage.observe(this) { message ->
            if (message.isNotEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            }
        }

        viewModel.errorMessage.observe(this) { error ->
            if (error.isNotEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun loadData() {
        viewModel.loadSavingPlanDetails(planId)
        viewModel.loadRateHistory(planId)
    }

    private fun formatCurrency(amount: Double): String {
        return if (amount >= 1_000_000) {
            "${(amount / 1_000_000).toInt()} triệu"
        } else if (amount >= 1_000) {
            "${(amount / 1_000).toInt()} nghìn"
        } else {
            "${amount.toInt()} VND"
        }
    }

    private fun SavingPlan.getFormattedCreatedAt(): String {
        val sdf = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(this.createdAt))
    }
}