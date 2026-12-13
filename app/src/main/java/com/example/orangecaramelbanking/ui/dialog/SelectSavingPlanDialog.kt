package com.example.orangecaramelbanking.ui.dialog

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.data.model.SavingPlan

class SelectSavingPlanDialog(
    private val customerId: String,
    private val customerName: String,
    private val savingPlans: List<SavingPlan>,
    private val onCreateClick: (selectedPlanId: String, initialBalance: Double) -> Unit
) : DialogFragment() {

    private var selectedPlan: SavingPlan? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val inflater = LayoutInflater.from(requireContext())
        val view = inflater.inflate(R.layout.dialog_select_saving_plan, null)

        // Setup UI
        view.findViewById<TextView>(R.id.txtCustomerName).text = "Customer: $customerName"
        val etInitialBalance = view.findViewById<EditText>(R.id.etInitialBalance)
        val btnSelectPlan = view.findViewById<Button>(R.id.btnSelectPlan)
        val cardPlanInfo = view.findViewById<androidx.cardview.widget.CardView>(R.id.cardPlanInfo)
        val txtSelectedPlanName = view.findViewById<TextView>(R.id.txtSelectedPlanName)
        val txtPlanTerm = view.findViewById<TextView>(R.id.txtPlanTerm)
        val txtPlanInterestRate = view.findViewById<TextView>(R.id.txtPlanInterestRate)
        val txtMinDeposit = view.findViewById<TextView>(R.id.txtMinDeposit)
        val txtErrorMessage = view.findViewById<TextView>(R.id.txtErrorMessage)

        // Nút chọn plan
        btnSelectPlan.setOnClickListener {
            if (savingPlans.isEmpty()) {
                Toast.makeText(requireContext(), "No saving plans available", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val planNames = savingPlans.map { "${it.planName} (${it.getFormattedTerm()}, ${it.getFormattedInterestRate()})" }.toTypedArray()

            AlertDialog.Builder(requireContext())
                .setTitle("Select Saving Plan")
                .setItems(planNames) { _, which ->
                    selectedPlan = savingPlans[which]

                    // Hiển thị thông tin plan đã chọn
                    cardPlanInfo.visibility = android.view.View.VISIBLE
                    txtSelectedPlanName.text = "Selected: ${selectedPlan!!.planName}"
                    txtPlanTerm.text = selectedPlan!!.getFormattedTerm()
                    txtPlanInterestRate.text = selectedPlan!!.getFormattedInterestRate()
                    txtMinDeposit.text = String.format("%,.0f VND", selectedPlan!!.minimumDeposit)

                    // Validate deposit amount
                    validateDeposit(etInitialBalance, selectedPlan!!, txtErrorMessage)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        // Validate khi người dùng nhập số tiền
        etInitialBalance.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus && selectedPlan != null) {
                validateDeposit(etInitialBalance, selectedPlan!!, txtErrorMessage)
            }
        }

        return AlertDialog.Builder(requireContext())
            .setView(view)
            .setPositiveButton("Create Account") { _, _ ->
                val balanceText = etInitialBalance.text.toString().trim()

                if (balanceText.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter deposit amount", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val initialBalance = balanceText.toDoubleOrNull() ?: 0.0

                if (selectedPlan == null) {
                    Toast.makeText(requireContext(), "Please select a saving plan", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                // Kiểm tra validation
                if (initialBalance < selectedPlan!!.minimumDeposit) {
                    Toast.makeText(requireContext(),
                        "Minimum deposit is ${String.format("%,.0f", selectedPlan!!.minimumDeposit)} VND",
                        Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }

                if (selectedPlan!!.maximumDeposit > 0 && initialBalance > selectedPlan!!.maximumDeposit) {
                    Toast.makeText(requireContext(),
                        "Maximum deposit is ${String.format("%,.0f", selectedPlan!!.maximumDeposit)} VND",
                        Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }

                // Gọi callback để tạo account
                onCreateClick(selectedPlan!!.planId, initialBalance)
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .create()
    }

    private fun validateDeposit(
        etInitialBalance: EditText,
        plan: SavingPlan,
        txtErrorMessage: TextView
    ) {
        val balanceText = etInitialBalance.text.toString().trim()

        if (balanceText.isEmpty()) {
            txtErrorMessage.visibility = android.view.View.GONE
            return
        }

        val initialBalance = balanceText.toDoubleOrNull() ?: 0.0

        if (initialBalance < plan.minimumDeposit) {
            txtErrorMessage.text = "Minimum deposit: ${String.format("%,.0f", plan.minimumDeposit)} VND"
            txtErrorMessage.visibility = android.view.View.VISIBLE
        } else if (plan.maximumDeposit > 0 && initialBalance > plan.maximumDeposit) {
            txtErrorMessage.text = "Maximum deposit: ${String.format("%,.0f", plan.maximumDeposit)} VND"
            txtErrorMessage.visibility = android.view.View.VISIBLE
        } else {
            txtErrorMessage.visibility = android.view.View.GONE
        }
    }
}