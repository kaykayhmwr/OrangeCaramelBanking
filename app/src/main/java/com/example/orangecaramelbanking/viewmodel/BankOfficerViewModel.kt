package com.example.orangecaramelbanking.viewmodel.bankofficer

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.orangecaramelbanking.data.model.BankOfficer
import com.example.orangecaramelbanking.data.repository.BankOfficerRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class BankOfficerViewModel : ViewModel() {

    private val repository = BankOfficerRepository()
    private val auth = FirebaseAuth.getInstance()

    private val _officerName = MutableLiveData<String>()
    val officerName: LiveData<String> = _officerName

    private val _totalCustomers = MutableLiveData<Int>(0)
    val totalCustomers: LiveData<Int> = _totalCustomers

    private val _pendingEkyc = MutableLiveData<Int>(0)
    val pendingEkyc: LiveData<Int> = _pendingEkyc

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    fun loadOfficerInfo() {
        viewModelScope.launch {
            val currentUserId = auth.currentUser?.uid
            if (currentUserId != null) {
                repository.getOfficerInfo(currentUserId,
                    onSuccess = { officer ->
                        _officerName.value = officer.fullName ?: "Bank Officer"
                        loadDashboardStats()
                    },
                    onError = { error ->
                        _errorMessage.value = error
                    }
                )
            } else {
                _errorMessage.value = "User not logged in"
            }
        }
    }

    private fun loadDashboardStats() {
        viewModelScope.launch {
            repository.getTotalCustomers(
                onSuccess = { count ->
                    _totalCustomers.value = count
                },
                onError = { error ->
                    _errorMessage.value = error
                }
            )

            repository.getPendingEkycCount(
                onSuccess = { count ->
                    _pendingEkyc.value = count
                },
                onError = { error ->
                    _errorMessage.value = error
                }
            )
        }
    }

    fun logout() {
        auth.signOut()
    }
}