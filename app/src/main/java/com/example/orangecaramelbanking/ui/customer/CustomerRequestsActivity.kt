package com.example.orangecaramelbanking.ui.customer

import android.app.AlertDialog
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.orangecaramelbanking.data.model.CustomerUpdateRequest
import com.example.orangecaramelbanking.databinding.ActivityCustomerRequestsBinding
import com.example.orangecaramelbanking.databinding.DialogRequestDetailsBinding
import com.example.orangecaramelbanking.viewmodel.bankofficer.CustomerRequestsViewModel

class CustomerRequestsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCustomerRequestsBinding
    private lateinit var viewModel: CustomerRequestsViewModel
    private lateinit var adapter: CustomerRequestsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomerRequestsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[CustomerRequestsViewModel::class.java]

        setupUI()
        setupObservers()
        loadRequests()
    }

    private fun setupUI() {
        // Setup RecyclerView
        adapter = CustomerRequestsAdapter(
            onApproveClick = { request ->
                showApproveDialog(request)
            },
            onRejectClick = { request ->
                showRejectDialog(request)
            },
            onViewDetailsClick = { request ->
                showRequestDetailsDialog(request)
            }
        )

        binding.recyclerRequests.layoutManager = LinearLayoutManager(this)
        binding.recyclerRequests.adapter = adapter

        // Refresh
        binding.swipeRefresh.setOnRefreshListener {
            loadRequests()
        }

        // Back
        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun setupObservers() {
        viewModel.requests.observe(this) { requests ->
            adapter.submitList(requests)
            binding.swipeRefresh.isRefreshing = false

            if (requests.isEmpty()) {
                binding.txtNoRequests.visibility = android.view.View.VISIBLE
                binding.recyclerRequests.visibility = android.view.View.GONE
            } else {
                binding.txtNoRequests.visibility = android.view.View.GONE
                binding.recyclerRequests.visibility = android.view.View.VISIBLE
            }
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) android.view.View.VISIBLE else android.view.View.GONE
        }

        viewModel.successMessage.observe(this) { message ->
            if (message.isNotEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                loadRequests()
            }
        }

        viewModel.errorMessage.observe(this) { error ->
            if (error.isNotEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadRequests() {
        viewModel.loadPendingRequests()
    }

    private fun showApproveDialog(request: CustomerUpdateRequest) {
        AlertDialog.Builder(this)
            .setTitle("Approve Request")
            .setMessage("Are you sure you want to approve this update request?\n\nCustomer: ${request.customerName}\nField: ${request.fieldToUpdate}\nFrom: ${request.oldValue}\nTo: ${request.newValue}")
            .setPositiveButton("Approve") { dialog, _ ->
                viewModel.approveRequest(request.requestId)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRejectDialog(request: CustomerUpdateRequest) {
        val reasonEditText = android.widget.EditText(this)
        reasonEditText.hint = "Enter reason for rejection"

        AlertDialog.Builder(this)
            .setTitle("Reject Request")
            .setMessage("Enter reason for rejection:")
            .setView(reasonEditText)
            .setPositiveButton("Reject") { dialog, _ ->
                val reason = reasonEditText.text.toString().trim()
                if (reason.isNotEmpty()) {
                    viewModel.rejectRequest(request.requestId, reason)
                } else {
                    Toast.makeText(this, "Please enter a reason", Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRequestDetailsDialog(request: CustomerUpdateRequest) {
        val dialogBinding = DialogRequestDetailsBinding.inflate(layoutInflater)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .setPositiveButton("Close", null)
            .create()

        // Format date
        val dateFormat = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
        val submittedDate = dateFormat.format(java.util.Date(request.submittedAt))

        // Set data
        dialogBinding.txtCustomerName.text = request.customerName
        dialogBinding.txtCustomerId.text = "Customer ID: ${request.customerId}"
        dialogBinding.txtField.text = "Field: ${request.fieldToUpdate}"
        dialogBinding.txtOldValue.text = "Old Value: ${request.oldValue}"
        dialogBinding.txtNewValue.text = "New Value: ${request.newValue}"
        dialogBinding.txtReason.text = "Reason: ${request.reason}"
        dialogBinding.txtSubmittedAt.text = "Submitted: $submittedDate"
        dialogBinding.txtStatus.text = "Status: ${request.status}"

        if (request.reviewedBy.isNotEmpty()) {
            dialogBinding.txtReviewedBy.text = "Reviewed By: ${request.reviewedBy}"
            val reviewedDate = dateFormat.format(java.util.Date(request.reviewedAt))
            dialogBinding.txtReviewedAt.text = "Reviewed At: $reviewedDate"
            dialogBinding.txtNotes.text = "Notes: ${request.notes}"
        } else {
            dialogBinding.txtReviewedBy.visibility = android.view.View.GONE
            dialogBinding.txtReviewedAt.visibility = android.view.View.GONE
            dialogBinding.txtNotes.visibility = android.view.View.GONE
        }

        dialog.show()
    }
}