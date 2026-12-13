package com.example.orangecaramelbanking.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.ui.customer.CustomerDashboardActivity
import com.example.orangecaramelbanking.ui.bankofficer.BankOfficerDashboardActivity
import com.example.orangecaramelbanking.viewmodel.AuthViewModel

class LoginActivity : AppCompatActivity() {

    private val viewModel by viewModels<AuthViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val email = findViewById<EditText>(R.id.edtEmail)
        val password = findViewById<EditText>(R.id.edtPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)

        btnLogin.setOnClickListener {
            Log.d("LoginActivity", "Login button clicked")

            val emailText = email.text.toString()
            val passwordText = password.text.toString()

            if (emailText.isEmpty() || passwordText.isEmpty()) {
                Toast.makeText(this, "Please enter email and password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            viewModel.login(
                emailText,
                passwordText,
                onSuccess = { userRole ->
                    Log.d("LoginActivity", "Login success! Role: $userRole")

                    // TEST: Hiển thị role trong Toast
                    Toast.makeText(this, "Role: $userRole", Toast.LENGTH_SHORT).show()

                    when (userRole.uppercase()) {
                        "BANK_OFFICER" -> {
                            Log.d("LoginActivity", "Redirecting to Bank Officer Dashboard")
                            startActivity(Intent(this, BankOfficerDashboardActivity::class.java))
                        }

                        else -> {
                            Log.d("LoginActivity", "Redirecting to Customer Dashboard")
                            startActivity(Intent(this, CustomerDashboardActivity::class.java))
                        }
                    }
                    finish()
                },
                onError = { errorMessage ->
                    Log.e("LoginActivity", "Login error: $errorMessage")
                    Toast.makeText(this, "Error: $errorMessage", Toast.LENGTH_LONG).show()
                }
            )
        }
    }
}