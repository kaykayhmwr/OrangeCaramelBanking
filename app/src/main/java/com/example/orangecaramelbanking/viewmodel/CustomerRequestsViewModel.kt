package com.example.orangecaramelbanking.viewmodel.bankofficer

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.model.CustomerUpdateRequest
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class CustomerRequestsViewModel : ViewModel() {

    private val repository = BankOfficerRepository()
    private val auth = FirebaseAuth.getInstance()

    private val _requests = MutableLiveData<List<CustomerUpdateRequest>>()
    val requests: LiveData<List<CustomerUpdateRequest>> = _requests

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _successMessage = MutableLiveData<String>()
    val successMessage: LiveData<String> = _successMessage

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    fun loadPendingRequests() {
        _isLoading.value = true
        _errorMessage.value = ""

        viewModelScope.launch {
            repository.getPendingUpdateRequests(
                onSuccess = { requestsList ->
                    _requests.value = requestsList
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    fun approveRequest(requestId: String) {
        _isLoading.value = true
        _errorMessage.value = ""

        val officerId = auth.currentUser?.uid ?: ""

        viewModelScope.launch {
            repository.processUpdateRequest(
                requestId = requestId,
                officerId = officerId,
                isApproved = true,
                notes = "Request approved by bank officer",
                onSuccess = {
                    _successMessage.value = "Request approved successfully"
                    _isLoading.value = false
                },
                onError = { error ->
                    _errorMessage.value = error
                    _isLoading.value = false
                }
            )
        }
    }

    fun rejectRequest(requestId: String, reason: String) {
        _isLoading.value = true
        _errorMessage.value = ""

        val officerId = auth.currentUser?.uid ?: ""

        viewModelScope.launch {
            repository.processUpdateRequest(
                requestId = requestId,
                officerId = officerId,
                isApproved = false,
                notes = reason,
                onSuccess = {
                    _successMessage.value = "Request rejected"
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