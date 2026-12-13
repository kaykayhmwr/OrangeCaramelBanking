package com.example.orangecaramelbanking.ui.customer

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.Toast
import com.example.orangecaramelbanking.databinding.ActivityGeneralPaymentBinding
import java.util.*

abstract class GeneralPaymentActivity : BaseUtilityPaymentActivity() {

    protected lateinit var binding: ActivityGeneralPaymentBinding
    protected abstract val serviceTitle: String
    protected abstract val serviceDescription: String
    protected abstract val serviceIconResId: Int
    protected abstract val serviceColorResId: Int

    companion object {
        private const val TAG = "GeneralPayment"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGeneralPaymentBinding.inflate(layoutInflater)
        setContentView(binding.root)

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
        // Set service info
        binding.txtTitle.text = serviceTitle
        binding.txtServiceName.text = serviceTitle
        binding.txtServiceDescription.text = serviceDescription
        binding.imgServiceIcon.setImageResource(serviceIconResId)
        binding.layoutServiceInfo.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(
                resources.getColor(serviceColorResId)
            )
        )
        binding.layoutServiceInfo.visibility = View.VISIBLE

        binding.btnBack.setOnClickListener {
            finish()
        }

        // Setup listeners
        setupTextWatchers()

        // Continue button
        binding.btnContinue.setOnClickListener {
            if (validateForm()) {
                proceedToPayment()
            }
        }

        // Initially disable continue button
        binding.btnContinue.isEnabled = false
    }

    private fun setupTextWatchers() {
        binding.etOrderId.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateInputs()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.etDescription.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateInputs()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.etAmount.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateAndShowFee()
                validateInputs()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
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
            hideFeeInfo()
        }
    }

    private fun hideFeeInfo() {
        binding.layoutFee.visibility = View.GONE
        binding.layoutTotal.visibility = View.GONE
    }

    private fun validateInputs() {
        val orderId = binding.etOrderId.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()
        val amountText = binding.etAmount.text.toString().trim()
        val (isAmountValid, _) = validateAmount(amountText)

        val allValid = orderId.isNotEmpty() &&
                description.isNotEmpty() &&
                isAmountValid

        binding.btnContinue.isEnabled = allValid

        Log.d(TAG, "Validation - OrderID: ${orderId.isNotEmpty()}, Desc: ${description.isNotEmpty()}, Amount: $isAmountValid")
    }

    private fun validateForm(): Boolean {
        val orderId = binding.etOrderId.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()
        val amountText = binding.etAmount.text.toString().trim()

        if (orderId.isEmpty()) {
            Toast.makeText(this, "Please enter Order/Booking ID", Toast.LENGTH_SHORT).show()
            return false
        }

        if (description.isEmpty()) {
            Toast.makeText(this, "Please enter description", Toast.LENGTH_SHORT).show()
            return false
        }

        val (isValid, _) = validateAmount(amountText)
        return isValid
    }

    protected fun proceedToPayment() {
        val orderId = binding.etOrderId.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()
        val amountText = binding.etAmount.text.toString().trim()

        try {
            val amount = amountText.toLong()
            val fullDescription = "$serviceTitle - $description (ID: $orderId)"

            val extraData = mapOf(
                "orderId" to orderId,
                "serviceType" to utilityType.name
            )

            proceedToOtp(
                amount = amount,
                description = fullDescription,
                customerCode = orderId,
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