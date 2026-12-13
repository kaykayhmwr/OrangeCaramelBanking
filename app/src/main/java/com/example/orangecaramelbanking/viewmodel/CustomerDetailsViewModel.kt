package com.example.orangecaramelbanking.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.model.Account
import com.example.orangecaramelbanking.data.model.SavingPlan
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import kotlinx.coroutines.launch
import java.util.Calendar
import android.util.Log
import com.google.firebase.auth.FirebaseAuth

class CustomerDetailsViewModel : ViewModel() {

    private val repository = BankOfficerRepository()
    private val auth = FirebaseAuth.getInstance()
    private val _customerAccounts = MutableLiveData<List<Account>>()
    val customerAccounts: LiveData<List<Account>> = _customerAccounts

    // THÊM: LiveData cho saving plans
    private val _savingPlans = MutableLiveData<List<SavingPlan>>()
    val savingPlans: LiveData<List<SavingPlan>> = _savingPlans

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    private val _accountCreated = MutableLiveData<String>()
    val accountCreated: LiveData<String> = _accountCreated

    // THÊM: LiveData cho eKYC verification
    private val _ekycVerified = MutableLiveData<String>()
    val ekycVerified: LiveData<String> = _ekycVerified

    // THÊM: Hàm verify eKYC
    fun verifyEkyc(customerId: String) {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            val officerId = auth.currentUser?.uid ?: ""
            repository.verifyEkyc(
                customerId = customerId,
                officerId = officerId,
                onSuccess = {
                    _isLoading.value = false
                    _ekycVerified.value = "eKYC verified successfully!"
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // Load tất cả accounts của customer
    fun loadCustomerAccounts(customerId: String) {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.getCustomerAccounts(
                customerId,
                onSuccess = { accounts ->
                    _customerAccounts.value = accounts
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // THÊM: Load các saving plans đang active
//    fun loadActiveSavingPlans() {
//        _isLoading.value = true
//        _errorMessage.value = ""
//
//        viewModelScope.launch {
//            repository.getActiveSavingPlans(
//                onSuccess = { plans ->
//                    _savingPlans.value = plans
//                    _isLoading.value = false
//                },
//                onError = { error ->
//                    _errorMessage.value = error
//                    _isLoading.value = false
//                }
//            )
//        }
//    }
    // THÊM: Load các saving plans đang active
    fun loadActiveSavingPlans() {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.getActiveSavingPlans(
                onSuccess = { plans ->
                    _savingPlans.value = plans
                    _isLoading.value = false
                    Log.d("CustomerDetailsVM", "Loaded ${plans.size} active saving plans")
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                    Log.e("CustomerDetailsVM", "Error loading saving plans: $error")
                }
            )
        }
    }

    // Tạo Checking Account (giữ nguyên)
    fun createCheckingAccount(
        customerId: String,
        initialBalance: Double = 0.0,
        overdraftLimit: Double = 1000.0,
        monthlyFee: Double = 0.0,
        dailyLimit: Double = 5000.0,
        branchCode: String = "HCM001"
    ) {
        _isLoading.value = true
        _errorMessage.value = ""

        val accountData = hashMapOf<String, Any>(
            "balance" to initialBalance,
            "overdraftLimit" to overdraftLimit,
            "monthlyFee" to monthlyFee,
            "dailyLimit" to dailyLimit,
            "branchCode" to branchCode,
            "transactionCount" to 0
        )

        viewModelScope.launch {
            repository.createAccount(
                customerId,
                "CHECKING",
                accountData,
                onSuccess = { accountNumber ->
                    _isLoading.value = false
                    _accountCreated.value = "Checking account $accountNumber created successfully!"
                    loadCustomerAccounts(customerId) // Reload accounts
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // SỬA HOÀN TOÀN: Tạo Saving Account với Plan (thay vì tự nhập thông số)
    fun createSavingAccountWithPlan(
        customerId: String,
        planId: String,
        initialBalance: Double = 0.0,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            // 1. Lấy thông tin plan từ repository
            repository.getSavingPlanById(planId,
                onSuccess = { plan ->
                    // 2. Kiểm tra validation
                    if (initialBalance < plan.minimumDeposit) {
                        _errorMessage.value = "Minimum deposit is ${plan.minimumDeposit}"
                        _isLoading.value = false
                        return@getSavingPlanById
                    }

                    if (plan.maximumDeposit > 0 && initialBalance > plan.maximumDeposit) {
                        _errorMessage.value = "Maximum deposit is ${plan.maximumDeposit}"
                        _isLoading.value = false
                        return@getSavingPlanById
                    }

                    // 3. Tính maturity date
                    val calendar = Calendar.getInstance()
                    calendar.timeInMillis = System.currentTimeMillis()
                    calendar.add(Calendar.MONTH, plan.termMonths)
                    val maturityDate = calendar.timeInMillis

                    // 4. Tính expected interest
                    val expectedInterest = initialBalance * plan.interestRate * (plan.termMonths / 12.0)

                    // 5. Tạo account data với thông tin từ plan
                    val accountData = hashMapOf<String, Any>(
                        "balance" to initialBalance,
                        "planId" to planId,
                        "planCode" to plan.planCode,
                        "interestRate" to plan.interestRate,
                        "minimumBalance" to plan.minimumDeposit,
                        "termMonths" to plan.termMonths,
                        "maturityDate" to maturityDate,
                        "compoundFrequency" to plan.compoundFrequency,
                        "interestPayoutFrequency" to plan.interestPayoutFrequency,
                        "interestAccrued" to 0.0,
                        "startDate" to System.currentTimeMillis(),
                        "expectedInterest" to expectedInterest,
                        "lastInterestCalculation" to System.currentTimeMillis(),
                        "earlyWithdrawalPenalty" to plan.earlyWithdrawalPenalty,
                        "withdrawalAllowed" to plan.withdrawalAllowed
                    )

                    // 6. Tạo saving account
                    repository.createAccount(
                        customerId,
                        "SAVING",
                        accountData,
                        onSuccess = { accountNumber ->
                            _isLoading.value = false
                            _accountCreated.value = "Saving account $accountNumber created successfully with plan: ${plan.planName}"
                            loadCustomerAccounts(customerId) // Reload accounts
                            onSuccess(accountNumber)
                        },
                        onError = { error ->
                            _errorMessage.value = error
                            _isLoading.value = false
                            onError(error)
                        }
                    )
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                    onError(error)
                }
            )
        }
    }

    // GIỮ LẠI: Tạo Mortgage Account (giữ nguyên)
    fun createMortgageAccount(
        customerId: String,
        loanAmount: Double,
        interestRate: Double = 0.08,
        loanTerm: Int = 360,
        propertyValue: Double,
        propertyAddress: String,
        collateralDescription: String = "Residential Property"
    ) {
        _isLoading.value = true
        _errorMessage.value = ""

        // Tính toán monthly payment
        val monthlyRate = interestRate / 12
        val power = Math.pow(1 + monthlyRate, loanTerm.toDouble())
        val monthlyPayment = if (power > 1) {
            loanAmount * monthlyRate * power / (power - 1)
        } else {
            loanAmount / loanTerm // Fallback calculation
        }

        // Tính endDate
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = System.currentTimeMillis()
        calendar.add(Calendar.MONTH, loanTerm)
        val endDate = calendar.timeInMillis

        val accountData = hashMapOf<String, Any>(
            "loanAmount" to loanAmount,
            "interestRate" to interestRate,
            "loanTerm" to loanTerm,
            "monthlyPayment" to monthlyPayment,
            "loanRemain" to loanAmount,
            "propertyValue" to propertyValue,
            "propertyAddress" to propertyAddress,
            "collateralDescription" to collateralDescription,
            "startDate" to System.currentTimeMillis(),
            "endDate" to endDate,
            "balance" to -loanAmount // Mortgage có số dư âm
        )

        viewModelScope.launch {
            repository.createAccount(
                customerId,
                "MORTGAGE",
                accountData,
                onSuccess = { accountNumber ->
                    _isLoading.value = false
                    _accountCreated.value = "Mortgage account $accountNumber created successfully!"
                    loadCustomerAccounts(customerId) // Reload accounts
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }
}