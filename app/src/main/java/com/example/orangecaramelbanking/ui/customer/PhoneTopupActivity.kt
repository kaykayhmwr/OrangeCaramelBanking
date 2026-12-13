package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.Toast
import com.example.orangecaramelbanking.databinding.ActivityPhoneTopupBinding
import java.util.*

class PhoneTopupActivity : BaseUtilityPaymentActivity() {

    private lateinit var binding: ActivityPhoneTopupBinding

    private var selectedAmount: Long = 0
    private var selectedNetwork: String = ""
    private var phoneNumber: String = ""

    companion object {
        private const val TAG = "PhoneTopup"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPhoneTopupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        utilityType = UtilityType.PHONE_TOPUP
        providerName = "Mobile Network Top-up"

        setupUI()
    }

    override fun onAccountLoaded() {
        binding.txtBalance.text = "Balance: ${formatCurrency(fromAccountBalance)}"
        if (fromAccountNumber.isNotEmpty() && fromAccountNumber.length >= 4) {
            val last4Digits = fromAccountNumber.substring(fromAccountNumber.length - 4)
            binding.txtAccountNumber.text = "**** $last4Digits"
        }
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        // Setup phone number listener - SIMPLE validation
        binding.etPhoneNumber.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateInputs()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Setup network radio buttons - FIXED to allow only one selection
        binding.radioViettel.setOnClickListener {
            selectedNetwork = "Viettel"
            binding.radioVinaphone.isChecked = false
            binding.radioMobifone.isChecked = false
            validateInputs()
        }

        binding.radioVinaphone.setOnClickListener {
            selectedNetwork = "Vinaphone"
            binding.radioViettel.isChecked = false
            binding.radioMobifone.isChecked = false
            validateInputs()
        }

        binding.radioMobifone.setOnClickListener {
            selectedNetwork = "Mobifone"
            binding.radioViettel.isChecked = false
            binding.radioVinaphone.isChecked = false
            validateInputs()
        }

        // Setup amount selection - SIMPLE without custom
        setupAmountSelection()

        // Continue button
        binding.btnContinue.setOnClickListener {
            if (validateForm()) {
                proceedToPayment()
            }
        }

        // Initially disable continue button
        binding.btnContinue.isEnabled = false
    }

    private fun setupAmountSelection() {
        // Hide custom amount section
        binding.tilCustomAmount.visibility = View.GONE
        //binding.cardCustomAmount.visibility = View.GONE

        // Define amount buttons and values
        val amountButtons = mapOf(
            binding.cardAmount30 to 30000L,  // 30,000 VND
            binding.cardAmount50 to 50000L,  // 50,000 VND
            binding.cardAmount100 to 100000L, // 100,000 VND
            binding.cardAmount200 to 200000L, // 200,000 VND
            binding.cardAmount500 to 500000L  // 500,000 VND
        )

        // Reset all cards initially
        resetAmountCards()

        amountButtons.forEach { (card, amount) ->
            card.setOnClickListener {
                // Reset all cards
                resetAmountCards()

                // Highlight selected card
                card.setCardBackgroundColor(resources.getColor(com.example.orangecaramelbanking.R.color.primary_color))
                selectedAmount = amount

                // Show fee and total
                validateAndShowFee()
                validateInputs()
            }
        }
    }

    private fun resetAmountCards() {
        val cards = listOf(
            binding.cardAmount30,
            binding.cardAmount50,
            binding.cardAmount100,
            binding.cardAmount200,
            binding.cardAmount500
        )

        cards.forEach { card ->1
            card.setCardBackgroundColor(resources.getColor(com.example.orangecaramelbanking.R.color.card_background))
        }
    }

    private fun validatePhoneNumber(): Boolean {
        phoneNumber = binding.etPhoneNumber.text.toString().trim()
        if (phoneNumber.length != 10) {
            return false
        }
        return true
    }

    private fun validateAndShowFee() {
        if (selectedAmount > 0) {
            val fee = calculateUtilityFee(selectedAmount)
            val total = selectedAmount + fee

            binding.txtFeeAmount.text = formatCurrency(fee)
            binding.txtTotalAmount.text = formatCurrency(total)

            binding.layoutFee.visibility = View.VISIBLE
            binding.layoutTotal.visibility = View.VISIBLE
        } else {
            hideFeeInfo()
        }
    }

    private fun hideFeeInfo() {
        binding.layoutFee.visibility = View.GONE
        binding.layoutTotal.visibility = View.GONE
    }

    private fun validateInputs() {
        val phoneValid = validatePhoneNumber()
        val networkSelected = selectedNetwork.isNotEmpty()
        val amountSelected = selectedAmount > 0

        Log.d(TAG, "Validation - Phone: $phoneValid, Network: $networkSelected, Amount: $amountSelected")
        Log.d(TAG, "Phone: $phoneNumber, Network: $selectedNetwork, Amount: $selectedAmount")

        binding.btnContinue.isEnabled = phoneValid && networkSelected && amountSelected
    }

    private fun validateForm(): Boolean {
        // Validate phone number
        if (!validatePhoneNumber()) {
            Toast.makeText(this, "Enter valid phone number", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validate network selection
        if (selectedNetwork.isEmpty()) {
            Toast.makeText(this, "Choose provider", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validate amount selection
        if (selectedAmount <= 0) {
            Toast.makeText(this, "Choose amount", Toast.LENGTH_SHORT).show()
            return false
        }

        // Validate balance
        val fee = calculateUtilityFee(selectedAmount)
        val totalAmount = selectedAmount + fee

        if (totalAmount > fromAccountBalance) {
            Toast.makeText(this, "Balance is not enough", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

    private fun proceedToPayment() {
        val description = "Deposit $selectedNetwork for $phoneNumber"

        val extraData = mapOf(
            "phoneNumber" to phoneNumber,
            "network" to selectedNetwork,
            "serviceType" to "MOBILE_TOPUP",
            "topupAmount" to selectedAmount.toString()
        )

        proceedToOtp(
            amount = selectedAmount,
            description = description,
            customerCode = phoneNumber,
            extraData = extraData
        )
    }

    override fun showAmountError(message: String) {
        binding.txtError.text = message
        binding.txtError.visibility = View.VISIBLE
    }

    override fun clearAmountError() {
        binding.txtError.text = ""
        binding.txtError.visibility = View.GONE
    }
}