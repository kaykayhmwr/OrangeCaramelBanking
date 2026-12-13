package com.example.orangecaramelbanking.viewmodel.bankofficer

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.model.SavingPlan
import com.example.orangecaramelbanking.data.model.SavingRateConfig
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class SavingPlanViewModel : ViewModel() {

    private val repository = BankOfficerRepository()
    private val auth = FirebaseAuth.getInstance()
    private val TAG = "SavingPlanViewModel"

    private val _savingPlans = MutableLiveData<List<SavingPlan>>()
    val savingPlans: LiveData<List<SavingPlan>> = _savingPlans

    private val _activePlans = MutableLiveData<List<SavingPlan>>()
    val activePlans: LiveData<List<SavingPlan>> = _activePlans

    private val _selectedPlan = MutableLiveData<SavingPlan?>()
    val selectedPlan: LiveData<SavingPlan?> = _selectedPlan

    private val _rateHistory = MutableLiveData<List<SavingRateConfig>>()
    val rateHistory: LiveData<List<SavingRateConfig>> = _rateHistory

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _successMessage = MutableLiveData<String>()
    val successMessage: LiveData<String> = _successMessage

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    // Lấy tất cả saving plans
    fun loadAllSavingPlans() {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.getAllSavingPlans(
                onSuccess = { plans ->
                    _savingPlans.value = plans
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // Lấy active saving plans (cho customer chọn)
    fun loadActiveSavingPlans() {
        _isLoading.value = true

        viewModelScope.launch {
            repository.getActiveSavingPlans(
                onSuccess = { plans ->
                    _activePlans.value = plans
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // Lấy chi tiết plan
    fun loadSavingPlanDetails(planId: String) {
        _isLoading.value = true

        viewModelScope.launch {
            repository.getSavingPlanById(
                planId = planId,
                onSuccess = { plan ->
                    _selectedPlan.value = plan
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // Lấy lịch sử thay đổi lãi suất
    fun loadRateHistory(planId: String) {
        _isLoading.value = true

        viewModelScope.launch {
            repository.getSavingPlanRateHistory(
                planId = planId,
                onSuccess = { history ->
                    _rateHistory.value = history
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // Cập nhật lãi suất của plan
    fun updatePlanInterestRate(
        planId: String,
        newInterestRatePercent: Double,
        changeReason: String,
        effectiveFrom: Long = System.currentTimeMillis()
    ) {
        _isLoading.value = true
        _errorMessage.value = ""

        val officerId = auth.currentUser?.uid ?: ""
        val officerName = auth.currentUser?.displayName ?: "Bank Officer"

        // Chuyển từ % sang decimal
        val newRateDecimal = newInterestRatePercent / 100.0

        viewModelScope.launch {
            repository.updateSavingPlanInterestRate(
                planId = planId,
                newInterestRate = newRateDecimal,
                changeReason = changeReason,
                officerId = officerId,
                officerName = officerName,
                effectiveFrom = effectiveFrom,
                onSuccess = {
                    _isLoading.value = false
                    _successMessage.value =
                        "Đã cập nhật lãi suất thành ${String.format("%.2f", newInterestRatePercent)}%"

                    // Refresh data
                    loadAllSavingPlans()
                    loadSavingPlanDetails(planId)
                    loadRateHistory(planId)
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // Tạo plan mới
    fun createSavingPlan(savingPlan: SavingPlan) {
        _isLoading.value = true
        _errorMessage.value = ""

        val officerId = auth.currentUser?.uid ?: ""
        // Đảm bảo plan có đầy đủ các field bắt buộc
        val planToCreate = savingPlan.copy(
            createdBy = officerId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            effectiveFrom = System.currentTimeMillis(),
            effectiveTo = null
        )

        viewModelScope.launch {
            repository.createSavingPlan(
                savingPlan = planToCreate,
                onSuccess = { planId ->
                    _isLoading.value = false
                    _successMessage.value = "Đã tạo gói tiết kiệm mới: ${savingPlan.planName}"
                    loadAllSavingPlans()
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // Tạo gói mẫu
    fun createSamplePlans(samplePlans: List<SavingPlan>) {
        _isLoading.value = true
        _errorMessage.value = ""

        val officerId = auth.currentUser?.uid ?: ""

        viewModelScope.launch {
            var createdCount = 0
            val totalPlans = samplePlans.size

            samplePlans.forEach { plan ->
                // Tạo plan với officerId và thời gian hiện tại
                val planWithOfficer = plan.copy(
                    createdBy = officerId,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    effectiveFrom = System.currentTimeMillis(),
                    effectiveTo = null // null = không có thời hạn
                )

                repository.createSavingPlan(
                    savingPlan = planWithOfficer,
                    onSuccess = { planId ->
                        createdCount++
                        Log.d(TAG, "Created sample plan: ${plan.planName} ($createdCount/$totalPlans)")

                        if (createdCount == totalPlans) {
                            _isLoading.value = false
                            _successMessage.value = "Đã tạo $createdCount gói mẫu thành công!"
                            loadAllSavingPlans() // Refresh danh sách
                        }
                    },
                    onError = { error ->
                        _isLoading.value = false
                        _errorMessage.value = "Lỗi tạo gói mẫu: $error"
                    }
                )
            }
        }
    }

    // Tạo các hàm để lấy sample plans
    fun getSamplePlans(): List<SavingPlan> {
        return listOf(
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
    }

    // Hàm để tạo các sample plans mặc định
    fun createDefaultSamplePlans() {
        val samplePlans = getSamplePlans()
        createSamplePlans(samplePlans)
    }
}