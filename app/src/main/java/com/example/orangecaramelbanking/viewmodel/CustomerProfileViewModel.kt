package com.example.orangecaramelbanking.viewmodel.customer

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import kotlinx.coroutines.launch

class CustomerProfileViewModel : ViewModel() {

    private val repository = BankOfficerRepository()

    private val _customerProfile = MutableLiveData<CustomerProfile>()
    val customerProfile: LiveData<CustomerProfile> = _customerProfile

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    fun loadCustomerProfile(customerId: String) {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.getCustomerDetailsFromCustomerCollection(
                customerId = customerId,
                onSuccess = { customer ->
                    val profile = CustomerProfile(
                        fullName = customer.fullName,
                        email = customer.email,
                        phoneNumber = customer.phoneNumber,
                        address = customer.address,
                        dateOfBirth = customer.dateOfBirth,
                        identityCard = customer.identityCard,
                        accountNumber = customer.accountNumber,
                        ekycStatus = customer.ekycStatus
                    )
                    _customerProfile.value = profile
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

data class CustomerProfile(
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val address: String = "",
    val dateOfBirth: String = "",
    val identityCard: String = "",
    val accountNumber: String = "",
    val ekycStatus: String = ""
)