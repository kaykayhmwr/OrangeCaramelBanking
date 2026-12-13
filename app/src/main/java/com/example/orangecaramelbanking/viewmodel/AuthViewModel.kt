package com.example.orangecaramelbanking.viewmodel

import androidx.lifecycle.ViewModel
import com.example.orangecaramelbanking.data.repository.AuthRepository

class AuthViewModel : ViewModel() {

    private val repo = AuthRepository()

    fun login(
        email: String,
        password: String,
        onSuccess: (userRole: String) -> Unit,  // Thêm tham số role
        onError: (String) -> Unit
    ) {
        repo.login(email, password, onSuccess, onError)
    }
}