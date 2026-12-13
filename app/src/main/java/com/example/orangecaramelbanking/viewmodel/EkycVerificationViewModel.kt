package com.example.orangecaramelbanking.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import kotlinx.coroutines.launch

class EkycVerificationViewModel : ViewModel() {

    private val repository = BankOfficerRepository()

    private val _customer = MutableLiveData<Customer>()
    val customer: LiveData<Customer> = _customer

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _successMessage = MutableLiveData<String>()
    val successMessage: LiveData<String> = _successMessage

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    fun loadCustomerDetails(customerId: String) {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.getCustomerDetailsFromCustomerCollection(
                customerId = customerId,
                onSuccess = { customer ->
                    _customer.value = customer
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    fun approveEkyc(customerId: String, officerId: String) {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.verifyEkyc(
                customerId = customerId,
                officerId = officerId,
                onSuccess = {
                    _successMessage.value = "eKYC approved successfully"
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    fun rejectEkyc(customerId: String) {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            val updates = hashMapOf<String, Any>(
                "ekycStatus" to "REJECTED",
                "updatedAt" to System.currentTimeMillis()
            )

            // Update customer collection
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("customer")
                .document(customerId)
                .update(updates)
                .addOnSuccessListener {
                    // Update user collection
                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        .collection("user")
                        .document(customerId)
                        .update(updates)
                        .addOnSuccessListener {
                            _successMessage.value = "eKYC rejected"
                            _isLoading.value = false
                        }
                        .addOnFailureListener { e ->
                            _errorMessage.value = "Failed to update user: ${e.message}"
                            _isLoading.value = false
                        }
                }
                .addOnFailureListener { e ->
                    _errorMessage.value = "Failed to update customer: ${e.message}"
                    _isLoading.value = false
                }
        }
    }
}