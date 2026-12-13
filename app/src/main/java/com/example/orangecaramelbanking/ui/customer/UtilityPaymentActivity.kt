package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.example.orangecaramelbanking.databinding.ActivityUtilitiesPaymentBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.*

class UtilitiesPaymentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUtilitiesPaymentBinding
    private lateinit var firestore: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var adapter: UtilitiesAdapter
    private var fromAccountId: String = ""
    private var fromAccountNumber: String = ""
    private var fromAccountBalance: Long = 0
    private var senderName: String = ""

    companion object {
        private const val TAG = "UtilitiesPayment"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUtilitiesPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firestore = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        setupUI()
        loadSenderAccount()
        setupUtilitiesList()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun loadSenderAccount() {
        val currentUserId = auth.currentUser?.uid ?: ""

        firestore.collection("checkingAccount")
            .whereEqualTo("customerId", currentUserId)
            .whereEqualTo("accountType", "CHECKING")
            .limit(1)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    val document = querySnapshot.documents[0]
                    fromAccountId = document.id
                    fromAccountBalance = document.getLong("balance") ?: 0L
                    fromAccountNumber = document.getString("accountNumber") ?: ""
                    senderName = document.getString("customerName") ?: ""

                    binding.txtBalance.text = "Balance: ${formatCurrency(fromAccountBalance)}"
                    if (fromAccountNumber.isNotEmpty() && fromAccountNumber.length >= 4) {
                        val last4Digits = fromAccountNumber.substring(fromAccountNumber.length - 4)
                        binding.txtAccountNumber.text = "**** $last4Digits"
                    }

                    Log.d(TAG, "Sender account loaded")
                } else {
                    Toast.makeText(this, "No checking account found", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error loading account", e)
                Toast.makeText(this, "Error loading account", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun setupUtilitiesList() {
        val utilitiesList = listOf(
            UtilityItem("💡", "Electricity", "Pay electricity bill", UtilityType.ELECTRICITY),
            UtilityItem("💧", "Water", "Pay water bill", UtilityType.WATER),
            //UtilityItem("📱", "Phone Top-up", "Mobile recharge", UtilityType.PHONE_TOPUP),
            UtilityItem("✈️", "Flight Ticket", "Book flight tickets", UtilityType.FLIGHT_TICKET),
            UtilityItem("🎬", "Movie Ticket", "Buy movie tickets", UtilityType.MOVIE_TICKET),
            UtilityItem("🏨", "Hotel", "Book hotel rooms", UtilityType.HOTEL_BOOKING),
            UtilityItem("🛒", "E-commerce", "Online shopping", UtilityType.ECOMMERCE)
        )

        adapter = UtilitiesAdapter(utilitiesList) { utilityItem ->
            when (utilityItem.utilityType) {
                UtilityType.ELECTRICITY -> openElectricityPayment()
                UtilityType.WATER -> openWaterPayment()
                UtilityType.PHONE_TOPUP -> openPhoneTopup()
                UtilityType.FLIGHT_TICKET -> openFlightTicket()
                UtilityType.MOVIE_TICKET -> openMovieTicket()
                UtilityType.HOTEL_BOOKING -> openHotelBooking()
                UtilityType.ECOMMERCE -> openEcommerce()
                else -> Toast.makeText(this, "Coming soon", Toast.LENGTH_SHORT).show()
            }
        }

        binding.recyclerViewUtilities.layoutManager = GridLayoutManager(this, 3)
        binding.recyclerViewUtilities.adapter = adapter
    }

    private fun openElectricityPayment() {
        val intent = Intent(this, ElectricityPaymentActivity::class.java).apply {
            putExtra("senderAccountId", fromAccountId)
            putExtra("senderAccountNumber", fromAccountNumber)
            putExtra("senderName", senderName)
        }
        startActivity(intent)
    }

    private fun openWaterPayment() {
        val intent = Intent(this, WaterPaymentActivity::class.java).apply {
            putExtra("senderAccountId", fromAccountId)
            putExtra("senderAccountNumber", fromAccountNumber)
            putExtra("senderName", senderName)
        }
        startActivity(intent)
    }

    private fun openPhoneTopup() {
        val intent = Intent(this, PhoneTopupActivity::class.java).apply {
            putExtra("senderAccountId", fromAccountId)
            putExtra("senderAccountNumber", fromAccountNumber)
            putExtra("senderName", senderName)
        }
        startActivity(intent)
    }

    private fun openFlightTicket() {
        val intent = Intent(this, FlightTicketActivity::class.java).apply {
            putExtra("senderAccountId", fromAccountId)
            putExtra("senderAccountNumber", fromAccountNumber)
            putExtra("senderName", senderName)
        }
        startActivity(intent)
    }

    private fun openMovieTicket() {
        val intent = Intent(this, MovieTicketActivity::class.java).apply {
            putExtra("senderAccountId", fromAccountId)
            putExtra("senderAccountNumber", fromAccountNumber)
            putExtra("senderName", senderName)
        }
        startActivity(intent)
    }

    private fun openHotelBooking() {
        val intent = Intent(this, HotelBookingActivity::class.java).apply {
            putExtra("senderAccountId", fromAccountId)
            putExtra("senderAccountNumber", fromAccountNumber)
            putExtra("senderName", senderName)
        }
        startActivity(intent)
    }

    private fun openEcommerce() {
        val intent = Intent(this, EcommercePaymentActivity::class.java).apply {
            putExtra("senderAccountId", fromAccountId)
            putExtra("senderAccountNumber", fromAccountNumber)
            putExtra("senderName", senderName)
        }
        startActivity(intent)
    }

    private fun formatCurrency(amount: Long): String {
        return try {
            val formatter = NumberFormat.getCurrencyInstance(Locale.US)
            formatter.format(amount)
        } catch (e: Exception) {
            "$amount"
        }
    }
}