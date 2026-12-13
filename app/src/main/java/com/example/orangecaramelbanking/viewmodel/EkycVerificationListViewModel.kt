package com.example.orangecaramelbanking.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import kotlinx.coroutines.launch

class EkycVerificationListViewModel : ViewModel() {

    private val repository = BankOfficerRepository()

    private val _pendingCustomers = MutableLiveData<List<Customer>>()
    val pendingCustomers: LiveData<List<Customer>> = _pendingCustomers

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    fun loadPendingEkycCustomers() {
        _isLoading.value = true

        viewModelScope.launch {
            repository.getCustomersFromCustomerCollection(
                onSuccess = { allCustomers ->
                    val pending = allCustomers.filter { customer ->
                        customer.ekycStatus == "PENDING_VERIFICATION"
                    }
                    _pendingCustomers.value = pending
                    _isLoading.value = false
                },
                onError = { error ->
                    // Handle error
                    _isLoading.value = false
                }
            )
        }
    }
}