package com.example.orangecaramelbanking.viewmodel.bankofficer

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import kotlinx.coroutines.launch

class CreateCustomerViewModel : ViewModel() {

    private val repository = BankOfficerRepository()

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _successMessage = MutableLiveData<String>()
    val successMessage: LiveData<String> = _successMessage

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    fun createCustomer(
        email: String,
        password: String,
        fullName: String,
        phoneNumber: String = "",
        dateOfBirth: String = "",
        address: String = "",
        identityCard: String = "",
        initialBalance: Double = 0.0
    ) {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.createCustomerAccount(
                email = email,
                password = password,
                fullName = fullName,
                phoneNumber = phoneNumber,
                dateOfBirth = dateOfBirth,
                address = address,
                identityCard = identityCard,
                initialBalance = initialBalance,
                onSuccess = { customerId ->
                    _isLoading.value = false
                    _successMessage.value = "Customer account created successfully!\nAccount ID: $customerId"
                },
                onError = { error ->
                    _isLoading.value = false
                    _errorMessage.value = error
                }
            )
        }
    }
}