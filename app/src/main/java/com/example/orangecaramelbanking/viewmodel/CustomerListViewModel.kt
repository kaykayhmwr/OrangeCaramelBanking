package com.example.orangecaramelbanking.viewmodel.bankofficer

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import kotlinx.coroutines.launch

class CustomerListViewModel : ViewModel() {

    private val repository = BankOfficerRepository()

    private val _customers = MutableLiveData<List<Customer>>()
    val customers: LiveData<List<Customer>> = _customers

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    fun loadCustomers() {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.getCustomersFromCustomerCollection(
                onSuccess = { customerList ->
                    _customers.value = customerList
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    // Trong CustomerListViewModel.kt - mở rộng search
    fun searchCustomers(query: String) {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.getCustomersFromCustomerCollection(
                onSuccess = { allCustomers ->
                    val filtered = allCustomers.filter { customer ->
                        customer.fullName.contains(query, ignoreCase = true) ||
                                customer.email.contains(query, ignoreCase = true) ||
                                customer.phoneNumber.contains(query, ignoreCase = true) ||
                                customer.accountNumber.contains(query, ignoreCase = true) ||
                                customer.identityCard.contains(
                                    query,
                                    ignoreCase = true
                                ) // THÊM DÒNG NÀY
                    }
                    _customers.value = filtered
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }
}