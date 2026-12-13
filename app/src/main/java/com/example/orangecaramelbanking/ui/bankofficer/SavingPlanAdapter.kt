package com.example.orangecaramelbanking.ui.bankofficer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.data.model.SavingPlan
import java.text.DecimalFormat

class SavingPlanAdapter(
    private val onPlanClick: (SavingPlan) -> Unit,
    private val onRateClick: (SavingPlan) -> Unit
) : ListAdapter<SavingPlan, SavingPlanAdapter.SavingPlanViewHolder>(SavingPlanDiffCallback()) {

    private val decimalFormat = DecimalFormat("#,###")

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SavingPlanViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_saving_plan, parent, false)
        return SavingPlanViewHolder(view, onPlanClick, onRateClick, decimalFormat)
    }

    override fun onBindViewHolder(holder: SavingPlanViewHolder, position: Int) {
        val savingPlan = getItem(position)
        holder.bind(savingPlan)
    }

    class SavingPlanViewHolder(
        itemView: View,
        private val onPlanClick: (SavingPlan) -> Unit,
        private val onRateClick: (SavingPlan) -> Unit,
        private val decimalFormat: DecimalFormat
    ) : RecyclerView.ViewHolder(itemView) {

        private val txtPlanName: TextView = itemView.findViewById(R.id.txtPlanName)
        private val txtStatus: TextView = itemView.findViewById(R.id.txtStatus)
        private val txtPlanCode: TextView = itemView.findViewById(R.id.txtPlanCode)
        private val txtTerm: TextView = itemView.findViewById(R.id.txtTerm)
        private val txtInterestRate: TextView = itemView.findViewById(R.id.txtInterestRate)
        private val txtDepositRange: TextView = itemView.findViewById(R.id.txtDepositRange)
        private val btnViewDetails: Button = itemView.findViewById(R.id.btnViewDetails)
        private val btnUpdateRate: Button = itemView.findViewById(R.id.btnUpdateRate)

        fun bind(plan: SavingPlan) {
            txtPlanName.text = plan.planName
            txtPlanCode.text = plan.planCode
            txtTerm.text = "Kỳ hạn: ${plan.getFormattedTerm()}"
            txtInterestRate.text = "Lãi suất: ${plan.getFormattedInterestRate()}"

            // Format deposit range
            val minDeposit = if (plan.minimumDeposit >= 1_000_000) {
                "${plan.minimumDeposit.toInt() / 1_000_000}M"
            } else {
                "${plan.minimumDeposit.toInt() / 1_000}K"
            }

            val maxDeposit = if (plan.maximumDeposit > 0) {
                if (plan.maximumDeposit >= 1_000_000) {
                    " - ${plan.maximumDeposit.toInt() / 1_000_000}M"
                } else {
                    " - ${plan.maximumDeposit.toInt() / 1_000}K"
                }
            } else {
                " - Không giới hạn"
            }

            txtDepositRange.text = "Số tiền: $minDeposit$maxDeposit"

            // Set status
            txtStatus.text = plan.status
            when (plan.status) {
                "ACTIVE" -> {
                    txtStatus.setTextColor(itemView.context.getColor(R.color.white))
                    txtStatus.background = itemView.context.getDrawable(R.drawable.bg_status_active)
                }
                "INACTIVE" -> {
                    txtStatus.setTextColor(itemView.context.getColor(R.color.white))
                    txtStatus.background = itemView.context.getDrawable(R.drawable.bg_status_inactive)
                }
                "PROMOTIONAL" -> {
                    txtStatus.setTextColor(itemView.context.getColor(R.color.white))
                    txtStatus.background = itemView.context.getDrawable(R.drawable.bg_status_promotional)
                }
            }

            // Set click listeners
            btnViewDetails.setOnClickListener {
                onPlanClick(plan)
            }

            btnUpdateRate.setOnClickListener {
                onRateClick(plan)
            }

            // Whole card click
            itemView.setOnClickListener {
                onPlanClick(plan)
            }
        }
    }

    class SavingPlanDiffCallback : DiffUtil.ItemCallback<SavingPlan>() {
        override fun areItemsTheSame(oldItem: SavingPlan, newItem: SavingPlan): Boolean {
            return oldItem.planId == newItem.planId
        }

        override fun areContentsTheSame(oldItem: SavingPlan, newItem: SavingPlan): Boolean {
            return oldItem == newItem
        }
    }
}