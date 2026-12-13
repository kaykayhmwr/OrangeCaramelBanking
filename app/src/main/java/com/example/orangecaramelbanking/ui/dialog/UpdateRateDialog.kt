package com.example.orangecaramelbanking.ui.dialog

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import com.example.orangecaramelbanking.R

class UpdateRateDialog(
    private val currentRate: Double,
    private val planName: String,
    private val onUpdateClick: (newRate: Double, reason: String) -> Unit
) : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val inflater = LayoutInflater.from(requireContext())
        val view = inflater.inflate(R.layout.dialog_update_rate, null)

        // Setup UI
        view.findViewById<TextView>(R.id.txtPlanName).text = planName
        view.findViewById<TextView>(R.id.txtCurrentRate).text =
            String.format("Lãi suất hiện tại: %.2f%%", currentRate)

        val etNewRate = view.findViewById<EditText>(R.id.etNewRate)
        val etReason = view.findViewById<EditText>(R.id.etReason)

        // Set current rate as placeholder
        etNewRate.hint = String.format("%.2f", currentRate)

        return AlertDialog.Builder(requireContext())
            .setView(view)
            .setTitle("Cập nhật Lãi suất")
            .setPositiveButton("Cập nhật") { _, _ ->
                val newRateText = etNewRate.text.toString().trim()
                val reason = etReason.text.toString().trim()

                if (newRateText.isEmpty()) {
                    return@setPositiveButton
                }

                val newRate = newRateText.toDoubleOrNull()
                if (newRate != null && newRate > 0 && newRate <= 100) {
                    onUpdateClick(newRate, reason)
                }
            }
            .setNegativeButton("Hủy") { dialog, _ ->
                dialog.dismiss()
            }
            .create()
    }
}