package com.example.orangecaramelbanking.ui.ekyc

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.data.model.Customer

class EkycListAdapter(
    private val onItemClick: (Customer) -> Unit
) : ListAdapter<Customer, EkycListAdapter.EkycViewHolder>(CustomerDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EkycViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_ekyc_customer, parent, false)
        return EkycViewHolder(view)
    }

    override fun onBindViewHolder(holder: EkycViewHolder, position: Int) {
        val customer = getItem(position)
        holder.bind(customer)
        holder.itemView.setOnClickListener { onItemClick(customer) }
    }

    class EkycViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val txtName: TextView = itemView.findViewById(R.id.txtCustomerName)
        private val txtEmail: TextView = itemView.findViewById(R.id.txtEmail)
        private val txtPhone: TextView = itemView.findViewById(R.id.txtPhone)
        private val txtIdCard: TextView = itemView.findViewById(R.id.txtIdCard)

        fun bind(customer: Customer) {
            txtName.text = customer.fullName
            txtEmail.text = customer.email
            txtPhone.text = customer.phoneNumber
            txtIdCard.text = "ID: ${customer.identityCard}"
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