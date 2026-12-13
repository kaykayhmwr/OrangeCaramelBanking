package com.example.orangecaramelbanking.ui.ekyc

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.databinding.ActivityEkycVerificationListBinding
import com.example.orangecaramelbanking.ui.ekyc.EkycListAdapter
import com.example.orangecaramelbanking.viewmodel.EkycVerificationListViewModel

class EkycVerificationListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEkycVerificationListBinding
    private lateinit var viewModel: EkycVerificationListViewModel
    private lateinit var adapter: EkycListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEkycVerificationListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[EkycVerificationListViewModel::class.java]

        setupUI()
        setupObservers()
        loadPendingEkyc()
    }

    private fun setupUI() {
        adapter = EkycListAdapter { customer ->
            openVerificationScreen(customer)
        }

        binding.recyclerEkyc.layoutManager = LinearLayoutManager(this)
        binding.recyclerEkyc.adapter = adapter

        binding.swipeRefresh.setOnRefreshListener {
            loadPendingEkyc()
        }

        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun setupObservers() {
        viewModel.pendingCustomers.observe(this) { customers ->
            adapter.submitList(customers)
            binding.swipeRefresh.isRefreshing = false

            if (customers.isEmpty()) {
                binding.txtNoData.visibility = android.view.View.VISIBLE
                binding.recyclerEkyc.visibility = android.view.View.GONE
            } else {
                binding.txtNoData.visibility = android.view.View.GONE
                binding.recyclerEkyc.visibility = android.view.View.VISIBLE
            }
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) android.view.View.VISIBLE else android.view.View.GONE
        }
    }

    private fun loadPendingEkyc() {
        viewModel.loadPendingEkycCustomers()
    }

    private fun openVerificationScreen(customer: Customer) {
        val intent = Intent(this, EkycVerificationActivity::class.java)
        intent.putExtra("customerId", customer.customerId)
        startActivity(intent)
    }
}