package com.example.orangecaramelbanking.ui.dialog

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.ui.customer.CustomerDetailsActivity

class CreateAccountDialog(
    private val accountType: String,
    private val customerName: String,
    private val customerId: String, // THÊM: customerId
    private val onCreateClick: (Map<String, Any>) -> Unit
) : DialogFragment() {

    // THÊM: Interface để giao tiếp với Activity
    interface OnPlanSelectedListener {
        fun onShowSelectPlanDialog(customerId: String, initialBalance: Double)
    }

    private var planSelectedListener: OnPlanSelectedListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Lắng nghe từ Activity
        parentFragmentManager.setFragmentResultListener("select_plan", this) { requestKey, bundle ->
            if (requestKey == "select_plan") {
                val planId = bundle.getString("planId")
                val initialBalance = bundle.getDouble("initialBalance")
                // Xử lý khi plan được chọn
                if (planId != null) {
                    // Gọi callback với thông tin plan
                    val accountData = mutableMapOf<String, Any>()
                    accountData["planId"] = planId
                    accountData["initialBalance"] = initialBalance
                    accountData["needSelectPlan"] = true
                    onCreateClick(accountData)
                }
            }
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val inflater = LayoutInflater.from(requireContext())

        // Với SAVING account, sử dụng dialog đặc biệt
        if (accountType == "SAVING") {
            // Trả về một dialog đơn giản chỉ để lấy initial balance
            // Sau đó sẽ mở dialog chọn plan
            val view = inflater.inflate(R.layout.dialog_simple_deposit, null)

            return AlertDialog.Builder(requireContext())
                .setView(view)
                .setTitle("Create Saving Account for $customerName")
                .setPositiveButton("Next") { _, _ ->
                    val etDeposit = view.findViewById<EditText>(R.id.etDepositAmount)
                    val depositAmount = etDeposit.text.toString().toDoubleOrNull() ?: 0.0

                    if (depositAmount <= 0) {
                        // Hiển thị lỗi
                        return@setPositiveButton
                    }

                    // Gửi result để Activity mở dialog chọn plan
                    val result = Bundle().apply {
                        putString("customerId", customerId)
                        putDouble("initialBalance", depositAmount)
                    }
                    parentFragmentManager.setFragmentResult("show_select_plan", result)

                    // Đóng dialog hiện tại
                    dismiss()
                }
                .setNegativeButton("Cancel", null)
                .create()
        }

        // ... rest của code cho CHECKING và MORTGAGE (giữ nguyên)
        val layoutRes = when (accountType) {
            "CHECKING" -> R.layout.dialog_create_checking_account
            "MORTGAGE" -> R.layout.dialog_create_mortgage_account
            else -> R.layout.dialog_create_checking_account
        }

        val view = inflater.inflate(layoutRes, null)

        // Thiết lập title
        view.findViewById<TextView>(R.id.txtDialogTitle).text =
            "Create $accountType Account for $customerName"

        return AlertDialog.Builder(requireContext())
            .setView(view)
            .setPositiveButton("Create") { _, _ ->
                val accountData = collectAccountData(view)
                onCreateClick(accountData)
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .create()
    }

    private fun collectAccountData(view: android.view.View): Map<String, Any> {
        val accountData = mutableMapOf<String, Any>()

        when (accountType) {
            "CHECKING" -> {
                val etInitialBalance = view.findViewById<EditText>(R.id.etInitialBalance)
                val etOverdraftLimit = view.findViewById<EditText>(R.id.etOverdraftLimit)
                val etMonthlyFee = view.findViewById<EditText>(R.id.etMonthlyFee)
                val etDailyLimit = view.findViewById<EditText>(R.id.etDailyLimit)

                accountData["initialBalance"] = etInitialBalance.text.toString().toDoubleOrNull() ?: 0.0
                accountData["overdraftLimit"] = etOverdraftLimit.text.toString().toDoubleOrNull() ?: 1000.0
                accountData["monthlyFee"] = etMonthlyFee.text.toString().toDoubleOrNull() ?: 0.0
                accountData["dailyLimit"] = etDailyLimit.text.toString().toDoubleOrNull() ?: 5000.0
                accountData["branchCode"] = "HCM001"
                accountData["transactionCount"] = 0
            }
            "MORTGAGE" -> {
                val etLoanAmount = view.findViewById<EditText>(R.id.etLoanAmount)
                val etInterestRate = view.findViewById<EditText>(R.id.etInterestRate)
                val etLoanTerm = view.findViewById<EditText>(R.id.etLoanTerm)
                val etPropertyValue = view.findViewById<EditText>(R.id.etPropertyValue)
                val etPropertyAddress = view.findViewById<EditText>(R.id.etPropertyAddress)

                val interestRatePercent = etInterestRate.text.toString().toDoubleOrNull() ?: 8.0
                accountData["interestRate"] = interestRatePercent / 100.0

                val loanAmount = etLoanAmount.text.toString().toDoubleOrNull() ?: 0.0
                accountData["loanAmount"] = loanAmount
                accountData["loanTerm"] = etLoanTerm.text.toString().toIntOrNull() ?: 360
                accountData["propertyValue"] = etPropertyValue.text.toString().toDoubleOrNull() ?: 0.0
                accountData["propertyAddress"] = etPropertyAddress.text.toString().takeIf { it.isNotEmpty() } ?: "Not specified"
                accountData["collateralDescription"] = "Residential Property"
                accountData["loanRemain"] = loanAmount
                accountData["balance"] = -loanAmount
            }
            // KHÔNG CẦN case SAVING ở đây nữa vì đã xử lý riêng
        }

        return accountData
    }
}