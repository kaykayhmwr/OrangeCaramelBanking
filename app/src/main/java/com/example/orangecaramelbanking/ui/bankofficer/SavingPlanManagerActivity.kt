package com.example.orangecaramelbanking.ui.bankofficer

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.orangecaramelbanking.data.model.SavingPlan
import com.example.orangecaramelbanking.databinding.ActivitySavingPlanManagerBinding
import com.example.orangecaramelbanking.ui.bankofficer.SavingPlanAdapter
import com.example.orangecaramelbanking.ui.dialog.UpdateRateDialog
import com.example.orangecaramelbanking.viewmodel.bankofficer.SavingPlanViewModel

class SavingPlanManagerActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySavingPlanManagerBinding
    private lateinit var viewModel: SavingPlanViewModel
    private lateinit var planAdapter: SavingPlanAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySavingPlanManagerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[SavingPlanViewModel::class.java]

        setupUI()
        setupObservers()
        loadData()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnCreatePlan.setOnClickListener {
            val intent = Intent(this, CreateSavingPlanActivity::class.java)
            startActivity(intent)
        }
        // THÊM: Nút tạo mẫu
        binding.btnCreateSamplePlans.setOnClickListener {
            showCreateSampleDialog()
        }

        // Setup RecyclerView
        planAdapter = SavingPlanAdapter(
            onPlanClick = { plan ->
                openPlanDetails(plan)
            },
            onRateClick = { plan ->
                showUpdateRateDialog(plan)
            }
        )

        binding.recyclerSavingPlans.layoutManager = LinearLayoutManager(this)
        binding.recyclerSavingPlans.adapter = planAdapter

        // Refresh
        binding.swipeRefresh.setOnRefreshListener {
            loadData()
        }
    }

    // THÊM: Hàm hiển thị dialog tạo mẫu
    private fun showCreateSampleDialog() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Tạo gói mẫu")
            .setMessage("Bạn muốn tạo 3 gói tiết kiệm mẫu?")
            .setPositiveButton("Tạo") { _, _ ->
                createSampleSavingPlans()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
    // THÊM: Hàm kiểm tra gói đã tồn tại
    private fun checkIfPlanExists(planCode: String): Boolean {
        viewModel.savingPlans.value?.forEach { plan ->
            if (plan.planCode == planCode) {
                return true
            }
        }
        return false
    }

    // THÊM: Hàm tạo gói mẫu
    private fun createSampleSavingPlans() {
        val samplePlans = listOf(
            SavingPlan(
                planName = "Gói 3 tháng ngắn hạn",
                planCode = "SAVING_3M",
                termMonths = 3,
                interestRate = 0.055,
                minimumDeposit = 1000000.0,
                maximumDeposit = 500000000.0,
                withdrawalAllowed = false,
                earlyWithdrawalPenalty = 0.5,
                interestPayoutFrequency = "AT_MATURITY",
                compoundFrequency = "MONTHLY",
                description = "Gói tiết kiệm ngắn hạn 3 tháng",
                benefits = listOf("Linh hoạt", "Lãi suất ổn định"),
                status = "ACTIVE",
                targetCustomerType = "GENERAL"
            ),
            SavingPlan(
                planName = "Gói 6 tháng cơ bản",
                planCode = "SAVING_6M",
                termMonths = 6,
                interestRate = 0.065,
                minimumDeposit = 1000000.0,
                maximumDeposit = 1000000000.0,
                withdrawalAllowed = true,
                earlyWithdrawalPenalty = 0.3,
                interestPayoutFrequency = "AT_MATURITY",
                compoundFrequency = "MONTHLY",
                description = "Gói tiết kiệm 6 tháng phổ biến",
                benefits = listOf("Được rút trước hạn", "Lãi suất cao"),
                status = "ACTIVE",
                targetCustomerType = "GENERAL"
            ),
            SavingPlan(
                planName = "Gói 12 tháng dài hạn",
                planCode = "SAVING_12M",
                termMonths = 12,
                interestRate = 0.075,
                minimumDeposit = 5000000.0,
                maximumDeposit = 0.0,
                withdrawalAllowed = false,
                earlyWithdrawalPenalty = 0.7,
                interestPayoutFrequency = "MONTHLY",
                compoundFrequency = "MONTHLY",
                description = "Gói tiết kiệm dài hạn 1 năm",
                benefits = listOf("Lãi suất cao nhất", "Nhận lãi hàng tháng"),
                status = "ACTIVE",
                targetCustomerType = "GENERAL"
            )
        )

        // Kiểm tra trùng lặp
        val existingPlans = viewModel.savingPlans.value ?: emptyList()
        val existingCodes = existingPlans.map { it.planCode }.toSet()

        val plansToCreate = samplePlans.filter { !existingCodes.contains(it.planCode) }

        if (plansToCreate.isEmpty()) {
            Toast.makeText(this, "Tất cả gói mẫu đã tồn tại!", Toast.LENGTH_SHORT).show()
            return
        }
        if (plansToCreate.size < samplePlans.size) {
            val duplicateCount = samplePlans.size - plansToCreate.size
            Toast.makeText(this, "$duplicateCount gói đã tồn tại, chỉ tạo ${plansToCreate.size} gói mới", Toast.LENGTH_SHORT).show()
        }
        // Gọi ViewModel để tạo
        // LƯU Ý: Bạn cần thêm hàm createSamplePlans vào SavingPlanViewModel trước
        viewModel.createSamplePlans(samplePlans)
    }

    private fun setupObservers() {
        viewModel.savingPlans.observe(this) { plans ->
            planAdapter.submitList(plans)
            binding.swipeRefresh.isRefreshing = false

            if (plans.isEmpty()) {
                binding.txtNoPlans.visibility = android.view.View.VISIBLE
                binding.recyclerSavingPlans.visibility = android.view.View.GONE
            } else {
                binding.txtNoPlans.visibility = android.view.View.GONE
                binding.recyclerSavingPlans.visibility = android.view.View.VISIBLE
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
        viewModel.loadAllSavingPlans()
    }

    private fun openPlanDetails(plan: SavingPlan) {
        val intent = Intent(this, SavingPlanDetailActivity::class.java)
        intent.putExtra("PLAN_ID", plan.planId)
        startActivity(intent)
    }

    private fun showUpdateRateDialog(plan: SavingPlan) {
        // Tạo dialog để cập nhật lãi suất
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

    override fun onResume() {
        super.onResume()
        loadData()
    }
}