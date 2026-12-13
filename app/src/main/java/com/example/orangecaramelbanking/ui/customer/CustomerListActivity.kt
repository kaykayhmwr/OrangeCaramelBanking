package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.databinding.ActivityCustomerListBinding
import com.example.orangecaramelbanking.viewmodel.bankofficer.CustomerListViewModel

class CustomerListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCustomerListBinding
    private lateinit var viewModel: CustomerListViewModel
    private lateinit var adapter: CustomerListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomerListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[CustomerListViewModel::class.java]

        setupUI()
        setupObservers()
        loadCustomers()
    }

    private fun setupUI() {
        // Setup RecyclerView
        adapter = CustomerListAdapter { customer ->
            openCustomerDetails(customer)
        }

        binding.recyclerCustomers.layoutManager = LinearLayoutManager(this)
        binding.recyclerCustomers.adapter = adapter

        // Refresh
        binding.swipeRefresh.setOnRefreshListener {
            loadCustomers()
        }

        // Search
        binding.btnSearch.setOnClickListener {
            val query = binding.etSearch.text.toString().trim()
            if (query.isNotEmpty()) {
                searchCustomers(query)
            } else {
                loadCustomers()
            }
        }

        // Back
        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun setupObservers() {
        viewModel.customers.observe(this) { customers ->
            adapter.submitList(customers)
            binding.swipeRefresh.isRefreshing = false

            if (customers.isEmpty()) {
                binding.txtNoCustomers.visibility = android.view.View.VISIBLE
                binding.recyclerCustomers.visibility = android.view.View.GONE
            } else {
                binding.txtNoCustomers.visibility = android.view.View.GONE
                binding.recyclerCustomers.visibility = android.view.View.VISIBLE
            }
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) android.view.View.VISIBLE else android.view.View.GONE
        }

        viewModel.errorMessage.observe(this) { error ->
            Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun loadCustomers() {
        viewModel.loadCustomers()
    }

    private fun searchCustomers(query: String) {
        viewModel.searchCustomers(query)
    }

    // Trong CustomerListActivity.kt
    private fun openCustomerDetails(customer: Customer) {
        val intent = Intent(this, CustomerDetailsActivity::class.java)
        intent.putExtra("CUSTOMER", customer) // Truyền Customer object
        startActivity(intent)
    }
}