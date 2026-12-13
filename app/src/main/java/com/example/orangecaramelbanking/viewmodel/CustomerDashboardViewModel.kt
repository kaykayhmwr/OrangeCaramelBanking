package com.example.orangecaramelbanking.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.model.Account
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class CustomerDashboardViewModel : ViewModel() {

    private val repository = BankOfficerRepository()
    private val auth = FirebaseAuth.getInstance()

    private val _customerName = MutableLiveData<String>()
    val customerName: LiveData<String> = _customerName

    private val _checkingBalance = MutableLiveData<String>()
    val checkingBalance: LiveData<String> = _checkingBalance

    private val _savingBalance = MutableLiveData<String>()
    val savingBalance: LiveData<String> = _savingBalance

    private val _mortgageBalance = MutableLiveData<String>()
    val mortgageBalance: LiveData<String> = _mortgageBalance

    private val _profitRate = MutableLiveData<String>()
    val profitRate: LiveData<String> = _profitRate

    private val _monthlyPayment = MutableLiveData<String>()
    val monthlyPayment: LiveData<String> = _monthlyPayment

    private val _allAccounts = MutableLiveData<List<Account>>()
    val allAccounts: LiveData<List<Account>> = _allAccounts

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    fun loadDashboardData() {
        val customerId = auth.currentUser?.uid ?: return

        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            // Load customer info
            repository.getCustomerDetailsFromCustomerCollection(
                customerId = customerId,
                onSuccess = { customer ->
                    _customerName.value = customer.fullName
                    loadCustomerAccounts(customerId)
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    private fun loadCustomerAccounts(customerId: String) {
        viewModelScope.launch {
            repository.getCustomerAccounts(
                customerId = customerId,
                onSuccess = { accounts ->
                    _allAccounts.value = accounts

                    // Process accounts
                    var checkingBalance = 0.0
                    var savingBalance = 0.0
                    var mortgageBalance = 0.0
                    var profitRate = ""
                    var monthlyPayment = ""

                    accounts.forEach { account ->
                        when (account.accountType) {
                            "CHECKING" -> {
                                checkingBalance = account.balance
                            }
                            "SAVING" -> {
                                savingBalance = account.balance
                                if (account is com.example.orangecaramelbanking.data.model.SavingAccount) {
                                    profitRate = "${(account.interestRate * 100).format(2)}% per month"
                                }
                            }
                            "MORTGAGE" -> {
                                mortgageBalance = account.balance
                                if (account is com.example.orangecaramelbanking.data.model.MortgageAccount) {
                                    monthlyPayment = "$${account.monthlyPayment.format(2)}"
                                }
                            }
                        }
                    }

                    // Format balances
                    _checkingBalance.value = formatCurrency(checkingBalance)
                    _savingBalance.value = formatCurrency(savingBalance)
                    _mortgageBalance.value = formatCurrency(mortgageBalance)
                    _profitRate.value = profitRate
                    _monthlyPayment.value = monthlyPayment

                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    private fun formatCurrency(amount: Double): String {
        return if (amount >= 0) {
            String.format("%,.2f", amount)
        } else {
            String.format("-%,.2f", -amount)
        }
    }

    private fun Double.format(digits: Int) = "%.${digits}f".format(this)
}