package com.example.orangecaramelbanking.ui.bankofficer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.data.model.SavingRateConfig
import java.text.SimpleDateFormat
import java.util.Locale

class SavingRateHistoryAdapter :
    ListAdapter<SavingRateConfig, SavingRateHistoryAdapter.RateHistoryViewHolder>(RateHistoryDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RateHistoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_rate_history, parent, false)
        return RateHistoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: RateHistoryViewHolder, position: Int) {
        val rateConfig = getItem(position)
        holder.bind(rateConfig)
    }

    class RateHistoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val txtOldRate: TextView = itemView.findViewById(R.id.txtOldRate)
        private val txtNewRate: TextView = itemView.findViewById(R.id.txtNewRate)
        private val txtRateChange: TextView = itemView.findViewById(R.id.txtRateChange)
        private val txtEffectiveDate: TextView = itemView.findViewById(R.id.txtEffectiveDate)
        private val txtChangedBy: TextView = itemView.findViewById(R.id.txtChangedBy)
        private val txtReason: TextView = itemView.findViewById(R.id.txtReason)

        fun bind(rateConfig: SavingRateConfig) {
            txtOldRate.text = String.format("Lãi suất cũ: %.2f%%", rateConfig.oldInterestRate * 100)
            txtNewRate.text = String.format("Lãi suất mới: %.2f%%", rateConfig.newInterestRate * 100)
            txtRateChange.text = "Thay đổi: ${rateConfig.getFormattedChange()}"

            // Format effective date
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            txtEffectiveDate.text = "Áp dụng từ: ${sdf.format(java.util.Date(rateConfig.effectiveFrom))}"

            txtChangedBy.text = "Cập nhật bởi: ${rateConfig.officerName}"
            txtReason.text = "Lý do: ${rateConfig.changeReason}"

            // Set color for rate change
            val change = rateConfig.getRateChange()
            if (change > 0) {
                txtRateChange.setTextColor(itemView.context.getColor(R.color.green))
            } else if (change < 0) {
                txtRateChange.setTextColor(itemView.context.getColor(R.color.red))
            } else {
                txtRateChange.setTextColor(itemView.context.getColor(R.color.gray))
            }
        }
    }

    class RateHistoryDiffCallback : DiffUtil.ItemCallback<SavingRateConfig>() {
        override fun areItemsTheSame(oldItem: SavingRateConfig, newItem: SavingRateConfig): Boolean {
            return oldItem.configId == newItem.configId
        }

        override fun areContentsTheSame(oldItem: SavingRateConfig, newItem: SavingRateConfig): Boolean {
            return oldItem == newItem
        }
    }
}