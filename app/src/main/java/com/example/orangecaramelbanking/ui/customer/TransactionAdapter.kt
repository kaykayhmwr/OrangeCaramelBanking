package com.example.orangecaramelbanking.ui.customer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.orangecaramelbanking.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransactionAdapter(
    private val currentUserId: String
) : ListAdapter<Transaction, TransactionAdapter.TransactionViewHolder>(TransactionDiffCallback()) {

    // Thêm interface cho click listener
    var onItemClickListener: ((Transaction) -> Unit)? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_transaction, parent, false)
        return TransactionViewHolder(view)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        holder.bind(getItem(position), currentUserId)
    }

    inner class TransactionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val txtAmount: TextView = itemView.findViewById(R.id.txtAmount)
        private val txtDescription: TextView = itemView.findViewById(R.id.txtDescription)
        private val txtDate: TextView = itemView.findViewById(R.id.txtDate)
        private val txtStatus: TextView = itemView.findViewById(R.id.txtStatus)
        private val txtAccount: TextView = itemView.findViewById(R.id.txtAccount)

        init {
            // Thêm click listener cho toàn bộ item
            itemView.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    val transaction = getItem(position)
                    onItemClickListener?.invoke(transaction)
                }
            }
        }

        fun bind(transaction: Transaction, currentUserId: String) {
            val isSentTransaction = transaction.senderId == currentUserId
            val isReceivedTransaction = transaction.receiverId == currentUserId

            // Format amount
            val amount = transaction.amount
            val displayAmount = if (isSentTransaction) {
                // Gửi tiền: hiển thị số âm
                "-${formatCurrency(amount)}"
            } else {
                // Nhận tiền: hiển thị số dương
                "+${formatCurrency(amount)}"
            }
            txtAmount.text = displayAmount
            txtDescription.text = transaction.description

            val date = Date(transaction.timestamp)
            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

            txtDate.text = dateFormat.format(date)
            txtStatus.text = transaction.status

            val accountInfo = when {
                isSentTransaction -> {
                    when (transaction.type) {
                        "WITHIN_BANK" -> "To: ${transaction.receiverName ?: "Account: ${maskAccountNumber(transaction.receiverAccount)}"}"
                        "INTERBANK" -> "To: ${transaction.bankName} - ${maskAccountNumber(transaction.receiverAccount)}"
                        "UTILITY_PAYMENT" -> {
                            // Hiển thị thông tin utility
                            when (transaction.utilityType) {
                                "ELECTRICITY" -> "EVN - Electricity Bill"
                                "WATER" -> "SAWACO - Water Bill"
                                "PHONE_TOPUP" -> "Mobile Top-up"
                                "FLIGHT_TICKET" -> "Flight Ticket"
                                "MOVIE_TICKET" -> "Movie Ticket"
                                "HOTEL_BOOKING" -> "Hotel Booking"
                                "ECOMMERCE" -> "E-commerce"
                                else -> "${transaction.providerName ?: ""} - ${transaction.utilityType ?: ""}"
                            }
                        }
                        else -> "Payment"
                    }
                }
                else -> {
                    // Nhận tiền
                    "From: ${transaction.senderName ?: "Account: ${maskAccountNumber(transaction.senderAccount)}"}"
                }
            }
            txtAccount.text = accountInfo

            val colorRes = when {
                isSentTransaction -> R.color.red // Màu đỏ cho gửi tiền
                isReceivedTransaction -> R.color.green // Màu xanh cho nhận tiền
                else -> R.color.text_primary
            }
            txtAmount.setTextColor(itemView.context.resources.getColor(colorRes))
        }

        private fun formatCurrency(amount: Long): String {
            return "${String.format("%,d", amount)}"
        }

        private fun maskAccountNumber(accountNumber: String?): String {
            // QUAN TRỌNG: Thêm kiểm tra null và empty
            if (accountNumber.isNullOrEmpty()) {
                return "**** ----"
            }

            return if (accountNumber.length >= 4) {
                "**** ${accountNumber.substring(accountNumber.length - 4)}"
            } else {
                accountNumber
            }
        }
    }

    class TransactionDiffCallback : DiffUtil.ItemCallback<Transaction>() {
        override fun areItemsTheSame(oldItem: Transaction, newItem: Transaction): Boolean {
            return oldItem.transactionId == newItem.transactionId
        }

        override fun areContentsTheSame(oldItem: Transaction, newItem: Transaction): Boolean {
            return oldItem == newItem
        }
    }
}
