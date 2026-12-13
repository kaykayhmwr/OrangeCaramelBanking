package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.Toast
import com.example.orangecaramelbanking.databinding.ActivityWaterPaymentBinding
import java.util.*

class WaterPaymentActivity : BaseUtilityPaymentActivity() {

    private lateinit var binding: ActivityWaterPaymentBinding

    companion object {
        private const val TAG = "WaterPayment"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWaterPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        utilityType = UtilityType.WATER
        providerName = "SAWACO - Water Supply Company"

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

        // Setup text watchers
        binding.etCustomerCode.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                checkFormValidity()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.etAmount.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateAndShowFee()
                checkFormValidity()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnContinue.setOnClickListener {
            if (validateForm()) {
                proceedToPayment()
            }
        }
    }

    private fun validateAndShowFee() {
        val amountText = binding.etAmount.text.toString().trim()
        val (isValid, amount) = validateAmount(amountText)

        if (isValid) {
            val fee = calculateUtilityFee(amount)
            val total = amount + fee

            binding.txtFeeAmount.text = formatCurrency(fee)
            binding.txtTotalAmount.text = formatCurrency(total)

            binding.layoutFee.visibility = View.VISIBLE
            binding.layoutTotal.visibility = View.VISIBLE
        } else {
            binding.layoutFee.visibility = View.GONE
            binding.layoutTotal.visibility = View.GONE
        }
    }

    private fun checkFormValidity() {
        val customerCode = binding.etCustomerCode.text.toString().trim()
        val amountText = binding.etAmount.text.toString().trim()
        val (isAmountValid, _) = validateAmount(amountText)

        binding.btnContinue.isEnabled = customerCode.isNotEmpty() && isAmountValid
    }

    private fun validateForm(): Boolean {
        val customerCode = binding.etCustomerCode.text.toString().trim()

        if (customerCode.isEmpty()) {
            Toast.makeText(this, "Please enter water account number", Toast.LENGTH_SHORT).show()
            return false
        }

        val amountText = binding.etAmount.text.toString().trim()
        val (isValid, _) = validateAmount(amountText)

        return isValid
    }

    private fun proceedToPayment() {
        val customerCode = binding.etCustomerCode.text.toString().trim()
        val amountText = binding.etAmount.text.toString().trim()

        try {
            val amount = amountText.toLong()
            val description = "Water bill for $customerCode"

            val extraData = mapOf(
                "customerCode" to customerCode,
                "provider" to "SAWACO",
                "billType" to "WATER",
                "location" to "Ho Chi Minh City"
            )

            proceedToOtp(
                amount = amount,
                description = description,
                customerCode = customerCode,
                extraData = extraData
            )

        } catch (e: NumberFormatException) {
            Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show()
        }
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