package com.example.orangecaramelbanking.ui.customer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.data.model.Customer

class CustomerListAdapter(
    private val onItemClick: (Customer) -> Unit
) : ListAdapter<Customer, CustomerListAdapter.CustomerViewHolder>(CustomerDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CustomerViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_customer, parent, false)
        return CustomerViewHolder(view, onItemClick)
    }

    override fun onBindViewHolder(holder: CustomerViewHolder, position: Int) {
        val customer = getItem(position)
        holder.bind(customer)
    }

    class CustomerViewHolder(
        itemView: View,
        private val onItemClick: (Customer) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val txtName: TextView = itemView.findViewById(R.id.txtCustomerName)
        private val txtEmail: TextView = itemView.findViewById(R.id.txtCustomerEmail)
        private val txtPhone: TextView = itemView.findViewById(R.id.txtCustomerPhone)
        private val txtAccountNumber: TextView = itemView.findViewById(R.id.txtAccountNumber)
        private val txtEkycStatus: TextView = itemView.findViewById(R.id.txtEkycStatus)

        fun bind(customer: Customer) {
            txtName.text = customer.fullName
            txtEmail.text = customer.email
            txtPhone.text = customer.phoneNumber
            txtAccountNumber.text = "Acc: ${customer.accountNumber}"

            // Set eKYC status with color
            when (customer.ekycStatus) {
                "VERIFIED" -> {
                    txtEkycStatus.text = "✓ Verified"
                    txtEkycStatus.setTextColor(itemView.context.getColor(R.color.green))
                }
                "PENDING_VERIFICATION" -> {
                    txtEkycStatus.text = "⏳ Pending"
                    txtEkycStatus.setTextColor(itemView.context.getColor(R.color.orange))
                }
                "NOT_SUBMITTED" -> {
                    txtEkycStatus.text = "✗ Not Submitted"
                    txtEkycStatus.setTextColor(itemView.context.getColor(R.color.red))
                }
                else -> {
                    txtEkycStatus.text = customer.ekycStatus
                }
            }

            itemView.setOnClickListener {
                onItemClick(customer)
            }
        }
    }

    class CustomerDiffCallback : DiffUtil.ItemCallback<Customer>() {
        override fun areItemsTheSame(oldItem: Customer, newItem: Customer): Boolean {
            return oldItem.customerId == newItem.customerId
        }

        override fun areContentsTheSame(oldItem: Customer, newItem: Customer): Boolean {
            return oldItem == newItem
        }
    }
}