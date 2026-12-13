package com.example.orangecaramelbanking.ui.customer

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.orangecaramelbanking.data.model.Account
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.databinding.ActivityCustomerDetailsBinding
import com.example.orangecaramelbanking.ui.account.AccountListAdapter
import com.example.orangecaramelbanking.ui.dialog.CreateAccountDialog
import com.example.orangecaramelbanking.ui.ekyc.FaceRecognitionActivity
import com.example.orangecaramelbanking.viewmodel.CustomerDetailsViewModel

class CustomerDetailsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCustomerDetailsBinding
    private lateinit var viewModel: CustomerDetailsViewModel
    private lateinit var accountAdapter: AccountListAdapter
    private var customer: Customer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomerDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Nhận customer object từ intent
        customer = intent.getSerializableExtra("CUSTOMER") as? Customer

        viewModel = ViewModelProvider(this)[CustomerDetailsViewModel::class.java]

        setupUI()
        setupObservers()
        loadCustomerData()
    }

    private fun setupUI() {
        // Setup RecyclerView cho accounts
        accountAdapter = AccountListAdapter { account ->
            openAccountDetails(account)
        }

        binding.recyclerAccounts.layoutManager = LinearLayoutManager(this)
        binding.recyclerAccounts.adapter = accountAdapter

        // Buttons
        binding.btnBack.setOnClickListener { finish() }

        // Thêm nút eKYC cho bank officer
        binding.btnEkyc.setOnClickListener {
            customer?.let { customer ->
                when (customer.ekycStatus) {
                    "VERIFIED" -> {
                        Toast.makeText(this, "eKYC already verified", Toast.LENGTH_SHORT).show()
                    }
                    "PENDING_VERIFICATION" -> {
                        Toast.makeText(this, "eKYC is pending verification", Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        // Start face recognition cho khách hàng này
                        val intent = Intent(this, FaceRecognitionActivity::class.java)
                        intent.putExtra("customerId", customer.customerId)
                        intent.putExtra("isBankOfficer", true) // Đánh dấu đây là từ bank officer
                        startActivity(intent)
                    }
                }
            }
        }

        // Nút xác minh eKYC (cho bank officer phê duyệt)
        binding.btnVerifyEkyc.setOnClickListener {
            customer?.let { customer ->
                if (customer.ekycStatus == "PENDING_VERIFICATION") {
                    viewModel.verifyEkyc(customer.customerId)
                } else {
                    Toast.makeText(this, "Customer eKYC status is not pending", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnCreateChecking.setOnClickListener {
            showCreateAccountDialog("CHECKING")
        }

        binding.btnCreateSaving.setOnClickListener {
            showCreateAccountDialog("SAVING")
        }

        binding.btnCreateMortgage.setOnClickListener {
            showCreateAccountDialog("MORTGAGE")
        }
    }

    private fun setupObservers() {
        viewModel.customerAccounts.observe(this) { accounts ->
            accountAdapter.submitList(accounts)

            // Hiển thị số lượng accounts
            val checkingCount = accounts.count { it.accountType == "CHECKING" }
            val savingCount = accounts.count { it.accountType == "SAVING" }
            val mortgageCount = accounts.count { it.accountType == "MORTGAGE" }

            binding.txtAccountsSummary.text =
                "Accounts: $checkingCount Checking, $savingCount Saving, $mortgageCount Mortgage"

            // Kiểm tra và cập nhật trạng thái các nút tạo tài khoản
            updateCreateAccountButtons(accounts)

            if (accounts.isEmpty()) {
                binding.txtNoAccounts.visibility = android.view.View.VISIBLE
                binding.recyclerAccounts.visibility = android.view.View.GONE
            } else {
                binding.txtNoAccounts.visibility = android.view.View.GONE
                binding.recyclerAccounts.visibility = android.view.View.VISIBLE
            }
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) android.view.View.VISIBLE else android.view.View.GONE
        }

        viewModel.errorMessage.observe(this) { error ->
            if (error.isNotEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            }
        }

        viewModel.accountCreated.observe(this) { message ->
            if (message.isNotEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }

        viewModel.ekycVerified.observe(this) { message ->
            if (message.isNotEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                // Refresh customer data
                customer?.let { viewModel.loadCustomerAccounts(it.customerId) }
            }
        }
    }

    private fun updateCreateAccountButtons(accounts: List<Account>) {
        // Kiểm tra xem đã có loại tài khoản nào chưa
        val hasChecking = accounts.any { it.accountType == "CHECKING" }
        val hasSaving = accounts.any { it.accountType == "SAVING" }
        val hasMortgage = accounts.any { it.accountType == "MORTGAGE" }

        // Vô hiệu hóa nút nếu đã có tài khoản loại đó
        binding.btnCreateChecking.isEnabled = !hasChecking
        binding.btnCreateSaving.isEnabled = !hasSaving
        binding.btnCreateMortgage.isEnabled = !hasMortgage

        // Cập nhật text
        binding.btnCreateChecking.text = if (hasChecking) "✓ Checking" else "+ Checking"
        binding.btnCreateSaving.text = if (hasSaving) "✓ Saving" else "+ Saving"
        binding.btnCreateMortgage.text = if (hasMortgage) "✓ Mortgage" else "+ Mortgage"
    }

    private fun loadCustomerData() {
        customer?.let {
            // Hiển thị thông tin customer
            binding.txtFullName.text = it.fullName
            binding.txtEmail.text = it.email
            binding.txtPhone.text = it.phoneNumber
            binding.txtIdentityCard.text = it.identityCard
            binding.txtAccountNumber.text = it.accountNumber
            binding.txtDateOfBirth.text = it.dateOfBirth

            // Hiển thị eKYC status với màu sắc
            updateEkycStatusDisplay(it.ekycStatus)

            // Load accounts của customer
            viewModel.loadCustomerAccounts(it.customerId)
        } ?: run {
            Toast.makeText(this, "Invalid customer data", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun updateEkycStatusDisplay(ekycStatus: String) {
        binding.txtEkycStatus.text = ekycStatus

        // Hiển thị layout chứa các nút eKYC
        binding.layoutEkycActions.visibility = android.view.View.VISIBLE

        when (ekycStatus) {
            "VERIFIED" -> {
                binding.txtEkycStatus.setTextColor(getColor(android.R.color.holo_green_dark))
                binding.btnVerifyEkyc.visibility = android.view.View.GONE
                binding.btnEkyc.visibility = android.view.View.GONE
            }
            "PENDING_VERIFICATION" -> {
                binding.txtEkycStatus.setTextColor(getColor(android.R.color.holo_orange_dark))
                binding.btnVerifyEkyc.visibility = android.view.View.VISIBLE
                binding.btnEkyc.visibility = android.view.View.GONE
            }
            "NOT_SUBMITTED" -> {
                binding.txtEkycStatus.setTextColor(getColor(android.R.color.holo_red_dark))
                binding.btnVerifyEkyc.visibility = android.view.View.GONE
                binding.btnEkyc.visibility = android.view.View.VISIBLE
            }
        }
    }


    private fun showCreateAccountDialog(accountType: String) {
        customer?.let { customer ->
            // Kiểm tra xem đã có tài khoản loại này chưa
            viewModel.customerAccounts.value?.let { accounts ->
                val alreadyExists = accounts.any { it.accountType == accountType }
                if (alreadyExists) {
                    Toast.makeText(this, "$accountType account already exists for this customer", Toast.LENGTH_SHORT).show()
                    return
                }
            }

            when (accountType) {
                "CHECKING" -> {
                    Toast.makeText(this, "Checking account is created automatically for customers", Toast.LENGTH_SHORT).show()
                }
                "SAVING" -> {
                    // THÊM: Lắng nghe khi cần hiển thị dialog chọn plan
                    supportFragmentManager.setFragmentResultListener("show_select_plan", this) { requestKey, bundle ->
                        if (requestKey == "show_select_plan") {
                            val customerId = bundle.getString("customerId") ?: ""
                            val initialBalance = bundle.getDouble("initialBalance", 0.0)

                            // Hiển thị dialog chọn saving plan
                            showSelectSavingPlanDialog(customerId, initialBalance)
                        }
                    }

                    // Sử dụng dialog mới với customerId
                    val dialog = CreateAccountDialog(
                        accountType = accountType,
                        customerName = customer.fullName,
                        customerId = customer.customerId, // THÊM customerId
                        onCreateClick = { accountData ->
                            // Xử lý khi có accountData từ dialog
                            handleSavingAccountCreation(customer.customerId, accountData)
                        }
                    )

                    dialog.show(supportFragmentManager, "CreateAccountDialog")
                }
                "MORTGAGE" -> {
                    val dialog = CreateAccountDialog(
                        accountType = accountType,
                        customerName = customer.fullName,
                        customerId = customer.customerId, // THÊM customerId
                        onCreateClick = { accountData ->
                            val loanAmount = accountData["loanAmount"] as? Double ?: 0.0
                            val interestRate = accountData["interestRate"] as? Double ?: 0.08
                            val loanTerm = accountData["loanTerm"] as? Int ?: 360
                            val propertyValue = accountData["propertyValue"] as? Double ?: 0.0
                            val propertyAddress = accountData["propertyAddress"] as? String ?: ""
                            viewModel.createMortgageAccount(
                                customer.customerId,
                                loanAmount,
                                interestRate,
                                loanTerm,
                                propertyValue,
                                propertyAddress
                            )
                        }
                    )
                    dialog.show(supportFragmentManager, "CreateAccountDialog")
                }
            }
        }
    }


    private fun showSelectSavingPlanDialog(customerId: String, initialBalance: Double) {
        android.util.Log.d("DEBUG", "Showing saving plan dialog. Balance: $initialBalance")

        // Load saving plans trước
        viewModel.loadActiveSavingPlans()

        viewModel.savingPlans.observe(this) { plans ->
            if (plans.isEmpty()) {
                Toast.makeText(this, "No saving plans available", Toast.LENGTH_SHORT).show()
                return@observe
            }

            val planNames = plans.map { "${it.planName} (${it.getFormattedTerm()}, ${it.getFormattedInterestRate()})" }.toTypedArray()

            AlertDialog.Builder(this)
                .setTitle("Select Saving Plan")
                .setItems(planNames) { _, which ->
                    val selectedPlan = plans[which]

                    // Validate deposit amount
                    if (initialBalance < selectedPlan.minimumDeposit) {
                        Toast.makeText(this,
                            "Minimum deposit for this plan is ${String.format("%,.0f", selectedPlan.minimumDeposit)} VND",
                            Toast.LENGTH_LONG).show()
                        return@setItems
                    }

                    if (selectedPlan.maximumDeposit > 0 && initialBalance > selectedPlan.maximumDeposit) {
                        Toast.makeText(this,
                            "Maximum deposit for this plan is ${String.format("%,.0f", selectedPlan.maximumDeposit)} VND",
                            Toast.LENGTH_LONG).show()
                        return@setItems
                    }

                    // Gửi kết quả về cho CreateAccountDialog
                    val result = Bundle().apply {
                        putString("planId", selectedPlan.planId)
                        putDouble("initialBalance", initialBalance)
                    }
                    supportFragmentManager.setFragmentResult("select_plan", result)
                }
                .setNegativeButton("Cancel", null)
                .show()

            // Remove observer để tránh memory leak
            viewModel.savingPlans.removeObservers(this)
        }
    }

    // THÊM: Hàm xử lý tạo saving account
    private fun handleSavingAccountCreation(customerId: String, accountData: Map<String, Any>) {
        val needSelectPlan = accountData["needSelectPlan"] as? Boolean ?: false
        val planId = accountData["planId"] as? String
        val initialBalance = accountData["initialBalance"] as? Double ?: 0.0

        if (needSelectPlan && planId != null) {
            // Tạo account với plan đã chọn
            viewModel.createSavingAccountWithPlan(
                customerId = customerId,
                planId = planId,
                initialBalance = initialBalance,
                onSuccess = { accountNumber ->
                    Toast.makeText(this, "Saving account created: $accountNumber", Toast.LENGTH_LONG).show()
                },
                onError = { error ->
                    Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                }
            )
        } else {
            // Fallback: tạo theo cách cũ (không dùng nữa)
            Toast.makeText(this, "Please select a saving plan", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAccountDetails(account: Account) {
        // TODO: Mở activity chi tiết account dựa trên loại account
        when (account.accountType) {
            "CHECKING" -> {
                Toast.makeText(this, "Opening Checking Account Details", Toast.LENGTH_SHORT).show()
                // Intent cho Checking Account Details
            }
            "SAVING" -> {
                Toast.makeText(this, "Opening Saving Account Details", Toast.LENGTH_SHORT).show()
                // Intent cho Saving Account Details
            }
            "MORTGAGE" -> {
                Toast.makeText(this, "Opening Mortgage Account Details", Toast.LENGTH_SHORT).show()
                // Intent cho Mortgage Account Details
            }
        }
    }
}