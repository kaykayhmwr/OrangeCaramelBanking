package com.example.orangecaramelbanking.ui.account

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.data.model.Account
import com.example.orangecaramelbanking.data.model.CheckingAccount
import com.example.orangecaramelbanking.data.model.SavingAccount
import com.example.orangecaramelbanking.data.model.MortgageAccount

class AccountListAdapter(
    private val onItemClick: (Account) -> Unit
) : ListAdapter<Account, AccountListAdapter.AccountViewHolder>(AccountDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AccountViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_account, parent, false)
        return AccountViewHolder(view, onItemClick)
    }

    override fun onBindViewHolder(holder: AccountViewHolder, position: Int) {
        val account = getItem(position)
        holder.bind(account)
    }

    class AccountViewHolder(
        itemView: View,
        private val onItemClick: (Account) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val txtAccountNumber: TextView = itemView.findViewById(R.id.txtAccountNumber)
        private val txtAccountType: TextView = itemView.findViewById(R.id.txtAccountType)
        private val txtBalance: TextView = itemView.findViewById(R.id.txtBalance)
        private val txtAccountInfo: TextView = itemView.findViewById(R.id.txtAccountInfo)
        private val txtStatus: TextView = itemView.findViewById(R.id.txtStatus)

        fun bind(account: Account) {
            txtAccountNumber.text = "Acc: ${account.accountNumber}"
            txtAccountType.text = account.accountType
            txtBalance.text = "$${String.format("%,.2f", account.balance)}"
            txtStatus.text = account.status

            // Set color based on status
            when (account.status) {
                "ACTIVE" -> txtStatus.setTextColor(itemView.context.getColor(R.color.green))
                "INACTIVE" -> txtStatus.setTextColor(itemView.context.getColor(R.color.orange))
                "CLOSED" -> txtStatus.setTextColor(itemView.context.getColor(R.color.red))
            }

            // Set color based on account type
            when (account.accountType) {
                "CHECKING" -> txtAccountType.setTextColor(itemView.context.getColor(R.color.primary_color))
                "SAVING" -> txtAccountType.setTextColor(itemView.context.getColor(R.color.green))
                "MORTGAGE" -> txtAccountType.setTextColor(itemView.context.getColor(R.color.orange))
            }

            // Hiển thị thông tin đặc thù cho từng loại account
            when (account) {
                is CheckingAccount -> {
                    val overdraftInfo = if (account.overdraftLimit > 0)
                        "Overdraft: $${String.format("%,.2f", account.overdraftLimit)}"
                    else "No overdraft"
                    val feeInfo = if (account.monthlyFee > 0)
                        " | Fee: $${String.format("%,.2f", account.monthlyFee)}/month"
                    else ""
                    val limitInfo = " | Daily limit: $${String.format("%,.2f", account.dailyLimit)}"

                    txtAccountInfo.text = "$overdraftInfo$feeInfo$limitInfo"
                }
                is SavingAccount -> {
                    val monthlyInterest = (account.balance * account.interestRate / 12)
                    val interestInfo = "Interest: ${String.format("%.2f", account.interestRate * 100)}%"
                    val termInfo = " | Term: ${account.termMonths} months"
                    val maturityInfo = if (account.maturityDate > 0)
                        " | Matures: ${formatDate(account.maturityDate)}"
                    else ""

                    txtAccountInfo.text = "$interestInfo$termInfo$maturityInfo"
                }
                is MortgageAccount -> {
                    val paymentInfo = "Monthly: $${String.format("%,.2f", account.monthlyPayment)}"
                    val remainingInfo = " | Remaining: $${String.format("%,.2f", account.loanRemain)}"
                    val termInfo = " | Term: ${account.loanTerm} months"

                    txtAccountInfo.text = "$paymentInfo$remainingInfo$termInfo"
                }
                else -> {
                    txtAccountInfo.text = ""
                }
            }

            itemView.setOnClickListener {
                onItemClick(account)
            }
        }

        private fun formatDate(timestamp: Long): String {
            val sdf = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
            return sdf.format(java.util.Date(timestamp))
        }
    }

    class AccountDiffCallback : DiffUtil.ItemCallback<Account>() {
        override fun areItemsTheSame(oldItem: Account, newItem: Account): Boolean {
            return oldItem.accountId == newItem.accountId
        }

        override fun areContentsTheSame(oldItem: Account, newItem: Account): Boolean {
            return oldItem == newItem
        }
    }
}