package com.example.orangecaramelbanking.ui.customer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.orangecaramelbanking.R
import com.example.orangecaramelbanking.data.model.CustomerUpdateRequest

class CustomerRequestsAdapter(
    private val onApproveClick: (CustomerUpdateRequest) -> Unit,
    private val onRejectClick: (CustomerUpdateRequest) -> Unit,
    private val onViewDetailsClick: (CustomerUpdateRequest) -> Unit
) : ListAdapter<CustomerUpdateRequest, CustomerRequestsAdapter.RequestViewHolder>(RequestDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RequestViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_customer_request, parent, false)
        return RequestViewHolder(view)
    }

    override fun onBindViewHolder(holder: RequestViewHolder, position: Int) {
        val request = getItem(position)
        holder.bind(request, onApproveClick, onRejectClick, onViewDetailsClick)
    }

    class RequestViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val txtCustomerName: TextView = itemView.findViewById(R.id.txtCustomerName)
        private val txtField: TextView = itemView.findViewById(R.id.txtField)
        private val txtOldValue: TextView = itemView.findViewById(R.id.txtOldValue)
        private val txtNewValue: TextView = itemView.findViewById(R.id.txtNewValue)
        private val txtReason: TextView = itemView.findViewById(R.id.txtReason)
        private val txtSubmittedAt: TextView = itemView.findViewById(R.id.txtSubmittedAt)
        private val btnApprove: Button = itemView.findViewById(R.id.btnApprove)
        private val btnReject: Button = itemView.findViewById(R.id.btnReject)
        private val btnViewDetails: Button = itemView.findViewById(R.id.btnViewDetails)

        fun bind(
            request: CustomerUpdateRequest,
            onApproveClick: (CustomerUpdateRequest) -> Unit,
            onRejectClick: (CustomerUpdateRequest) -> Unit,
            onViewDetailsClick: (CustomerUpdateRequest) -> Unit
        ) {
            txtCustomerName.text = request.customerName
            txtField.text = "Field: ${request.fieldToUpdate}"
            txtOldValue.text = "From: ${request.oldValue}"
            txtNewValue.text = "To: ${request.newValue}"
            txtReason.text = "Reason: ${request.reason}"

            // Format date
            val date = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(request.submittedAt))
            txtSubmittedAt.text = "Submitted: $date"

            btnApprove.setOnClickListener { onApproveClick(request) }
            btnReject.setOnClickListener { onRejectClick(request) }
            btnViewDetails.setOnClickListener { onViewDetailsClick(request) }
        }
    }

    class RequestDiffCallback : DiffUtil.ItemCallback<CustomerUpdateRequest>() {
        override fun areItemsTheSame(oldItem: CustomerUpdateRequest, newItem: CustomerUpdateRequest): Boolean {
            return oldItem.requestId == newItem.requestId
        }

        override fun areContentsTheSame(oldItem: CustomerUpdateRequest, newItem: CustomerUpdateRequest): Boolean {
            return oldItem == newItem
        }
    }
}