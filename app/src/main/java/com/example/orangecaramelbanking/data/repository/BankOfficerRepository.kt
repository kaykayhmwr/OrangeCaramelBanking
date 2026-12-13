package com.example.orangecaramelbanking.data.repository

import android.util.Log
import com.example.orangecaramelbanking.data.model.Account
import com.example.orangecaramelbanking.data.model.CheckingAccount
import com.example.orangecaramelbanking.data.model.Customer
import com.example.orangecaramelbanking.data.model.CustomerUpdateRequest
import com.example.orangecaramelbanking.data.model.MortgageAccount
import com.example.orangecaramelbanking.data.model.SavingAccount
import com.example.orangecaramelbanking.data.model.SavingPlan
import com.example.orangecaramelbanking.data.model.SavingRateConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.*
import com.google.firebase.Timestamp

class BankOfficerRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val TAG = "BankOfficerRepository"

    // Lấy thông tin bank officer
    fun getOfficerInfo(
        officerId: String,
        onSuccess: (BankOfficerInfo) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("bankOfficer")
            .document(officerId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val officer = BankOfficerInfo(
                        id = document.id,
                        fullName = document.getString("fullName") ?: "",
                        email = document.getString("email") ?: "",
                        department = document.getString("department") ?: "",
                        branchId = document.getString("branchId") ?: "",
                        position = document.getString("position") ?: "Officer"
                    )
                    onSuccess(officer)
                } else {
                    // Fallback: check user collection
                    getUserInfo(officerId, onSuccess, onError)
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting officer info: ${e.message}")
                onError("Failed to load officer information")
            }
    }

    private fun getUserInfo(
        userId: String,
        onSuccess: (BankOfficerInfo) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("user")
            .document(userId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val officer = BankOfficerInfo(
                        id = document.id,
                        fullName = document.getString("fullName") ?: "",
                        email = document.getString("email") ?: "",
                        department = document.getString("department") ?: "Customer Service",
                        branchId = document.getString("branchId") ?: "",
                        position = "Bank Officer"
                    )
                    onSuccess(officer)
                } else {
                    onError("Officer information not found")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting user info: ${e.message}")
                onError("Failed to load user information")
            }
    }
    // Trong BankOfficerRepository.kt, sửa hàm createSavingPlan:
    fun createSavingPlan(
        savingPlan: SavingPlan,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        // Kiểm tra planCode đã tồn tại chưa
        db.collection("savingPlan")
            .whereEqualTo("planCode", savingPlan.planCode)
            .limit(1)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!querySnapshot.isEmpty) {
                    onError("Mã gói ${savingPlan.planCode} đã tồn tại!")
                    return@addOnSuccessListener
                }

                // Đảm bảo tất cả các field bắt buộc có giá trị
                val planData = hashMapOf<String, Any>(
                    "planName" to savingPlan.planName,
                    "planCode" to savingPlan.planCode,
                    "termMonths" to savingPlan.termMonths,
                    "interestRate" to savingPlan.interestRate,
                    "minimumDeposit" to savingPlan.minimumDeposit,
                    "maximumDeposit" to savingPlan.maximumDeposit,
                    "withdrawalAllowed" to savingPlan.withdrawalAllowed,
                    "earlyWithdrawalPenalty" to savingPlan.earlyWithdrawalPenalty,
                    "interestPayoutFrequency" to savingPlan.interestPayoutFrequency,
                    "compoundFrequency" to savingPlan.compoundFrequency,
                    "description" to savingPlan.description,
                    "benefits" to savingPlan.benefits,
                    "status" to savingPlan.status,
                    "createdBy" to savingPlan.createdBy,
                    "targetCustomerType" to savingPlan.targetCustomerType
                )


                // Thêm timestamps - sử dụng Long trực tiếp
                planData["createdAt"] = savingPlan.createdAt
                planData["updatedAt"] = savingPlan.updatedAt
                planData["effectiveFrom"] = savingPlan.effectiveFrom

                // Thêm effectiveTo nếu có
                savingPlan.effectiveTo?.let {
                    planData["effectiveTo"] = it
                }

                db.collection("savingPlan")
                    .add(planData)
                    .addOnSuccessListener { documentReference ->
                        val planId = documentReference.id
                        Log.d(TAG, "Saving plan created: $planId - ${savingPlan.planName}")
                        onSuccess(planId)
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Failed to create saving plan: ${e.message}")
                        onError("Không thể tạo gói tiết kiệm mới: ${e.message}")
                    }
            }
    }

    // Tạo customer account mới
    fun createCustomerAccount(
        email: String,
        password: String,
        fullName: String,
        phoneNumber: String = "",
        dateOfBirth: String = "",
        address: String = "",
        identityCard: String = "",
        initialBalance: Double = 0.0,
        onSuccess: (customerId: String) -> Unit,
        onError: (String) -> Unit
    ) {
        Log.d(TAG, "Creating customer account: $email")

        // 1. Tạo authentication user
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { authResult ->
                val customerId = authResult.user?.uid
                if (customerId == null) {
                    onError("Failed to create authentication user")
                    return@addOnSuccessListener
                }

                val currentOfficerId = auth.currentUser?.uid ?: ""

                // 2. Tạo checking account (tài khoản thanh toán)
                val accountNumber = generateAccountNumber()
                createCheckingAccountInternal(customerId, accountNumber, initialBalance,
                    onSuccess = {
                        // 3. Tạo user document
                        createUserDocument(customerId, email, fullName, phoneNumber,
                            accountNumber, dateOfBirth, address, identityCard, currentOfficerId,
                            onSuccess = {
                                // 4. Tạo customer document (QUAN TRỌNG)
                                createCustomerDocument(customerId, email, fullName, phoneNumber,
                                    accountNumber, dateOfBirth, address, identityCard, currentOfficerId,
                                    onSuccess = {
                                        onSuccess(customerId)
                                    },
                                    onError = onError
                                )
                            },
                            onError = onError
                        )
                    },
                    onError = onError
                )
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Auth creation failed: ${e.message}")
                onError("Failed to create account: ${e.message}")
            }
    }

    // HÀM MỚI: Tạo checking account nội bộ (cho createCustomerAccount)
    private fun createCheckingAccountInternal(
        customerId: String,
        accountNumber: String,
        initialBalance: Double,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val accountId = "${customerId}_CHECKING_${System.currentTimeMillis()}"

        val checkingAccount = hashMapOf<String, Any>(
            "accountId" to accountId,  // THÊM accountId
            "customerId" to customerId,
            "accountNumber" to accountNumber,
            "accountType" to "CHECKING",
            "balance" to initialBalance,
            "status" to "ACTIVE",
            "createdAt" to System.currentTimeMillis(),
            "updatedAt" to System.currentTimeMillis(),
            "overdraftLimit" to 1000.0,
            "monthlyFee" to 0.0,
            "dailyLimit" to 5000.0,
            "branchCode" to "HCM001",
            "transactionCount" to 0
        )

        db.collection("checkingAccount")
            .document(accountId)  // Sử dụng accountId làm document ID
            .set(checkingAccount)
            .addOnSuccessListener {
                Log.d(TAG, "Checking account created: $accountNumber")
                onSuccess()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to create checking account: ${e.message}")
                onError("Failed to create checking account")
            }
    }

    // Thêm hàm mới: Tạo customer document
    private fun createCustomerDocument(
        customerId: String,
        email: String,
        fullName: String,
        phoneNumber: String,
        accountNumber: String,
        dateOfBirth: String,
        address: String,
        identityCard: String,
        createdBy: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val customerData = hashMapOf<String, Any>(
            "customerId" to customerId,
            "email" to email,
            "fullName" to fullName,
            "phoneNumber" to phoneNumber,
            "accountNumber" to accountNumber,
            "dateOfBirth" to dateOfBirth,
            "address" to address,
            "identityCard" to identityCard,
            "ekycStatus" to "NOT_SUBMITTED",
            "faceImageUrl" to "",
            "idCardFrontUrl" to "",
            "idCardBackUrl" to "",
            "selfieWithIdCardUrl" to "",
            "status" to "ACTIVE",
            "createdBy" to createdBy,
            "verifiedBy" to "",
            "verifiedAt" to 0L,
            "createdAt" to System.currentTimeMillis(),
            "updatedAt" to System.currentTimeMillis()
        )

        db.collection("customer")
            .document(customerId)
            .set(customerData)
            .addOnSuccessListener {
                Log.d(TAG, "Customer document created: $customerId")
                onSuccess()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to create customer document: ${e.message}")
                onError("Failed to create customer profile")
            }
    }

    // HÀM MỚI: Tạo Checking Account độc lập (cho CustomerDetails)
    fun createCheckingAccount(
        customerId: String,
        accountData: Map<String, Any>,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val accountNumber = generateAccountNumber()
        val accountId = "${customerId}_CHECKING_${System.currentTimeMillis()}"

        val data = hashMapOf<String, Any>(
            "accountId" to accountId,
            "customerId" to customerId,
            "accountNumber" to accountNumber,
            "accountType" to "CHECKING",
            "status" to "ACTIVE",
            "createdAt" to System.currentTimeMillis(),
            "updatedAt" to System.currentTimeMillis(),
            "balance" to (accountData["initialBalance"] as? Double ?: 0.0),
            "overdraftLimit" to (accountData["overdraftLimit"] as? Double ?: 1000.0),
            "monthlyFee" to (accountData["monthlyFee"] as? Double ?: 0.0),
            "dailyLimit" to (accountData["dailyLimit"] as? Double ?: 5000.0),
            "branchCode" to (accountData["branchCode"] as? String ?: "HCM001"),
            "transactionCount" to 0
        )

        db.collection("checkingAccount")
            .document(accountId)
            .set(data)
            .addOnSuccessListener {
                Log.d(TAG, "Checking account created: $accountNumber")
                onSuccess(accountNumber)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to create checking account: ${e.message}")
                onError("Failed to create checking account: ${e.message}")
            }
    }

    // HÀM MỚI: Hàm để ViewModel gọi - lấy customers
    fun getCustomersList(
        onSuccess: (List<Customer>) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("customer")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { querySnapshot ->
                val customers = mutableListOf<Customer>()
                for (document in querySnapshot.documents) {
                    val customer = Customer(
                        customerId = document.id,
                        email = document.getString("email") ?: "",
                        fullName = document.getString("fullName") ?: "",
                        phoneNumber = document.getString("phoneNumber") ?: "",
                        accountNumber = document.getString("accountNumber") ?: "",
                        dateOfBirth = document.getString("dateOfBirth") ?: "",
                        address = document.getString("address") ?: "",
                        identityCard = document.getString("identityCard") ?: "",
                        ekycStatus = document.getString("ekycStatus") ?: "NOT_SUBMITTED",
                        faceImageUrl = document.getString("faceImageUrl") ?: "",
                        idCardFrontUrl = document.getString("idCardFrontUrl") ?: "",
                        idCardBackUrl = document.getString("idCardBackUrl") ?: "",
                        selfieWithIdCardUrl = document.getString("selfieWithIdCardUrl") ?: "",
                        status = document.getString("status") ?: "ACTIVE",
                        createdBy = document.getString("createdBy") ?: "",
                        verifiedBy = document.getString("verifiedBy") ?: "",
                        verifiedAt = getTimestampAsLong(document, "verifiedAt"),
                        createdAt = getTimestampAsLong(document, "createdAt"),
                        updatedAt = getTimestampAsLong(document, "updatedAt")
                    )
                    customers.add(customer)
                }
                onSuccess(customers)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting customers from customer collection: ${e.message}")
                onError("Failed to load customers")
            }
    }

    private fun createUserDocument(
        customerId: String,
        email: String,
        fullName: String,
        phoneNumber: String,
        accountNumber: String,
        dateOfBirth: String,
        address: String,
        identityCard: String,
        createdBy: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val userData = hashMapOf<String, Any>(
            "email" to email,
            "fullName" to fullName,
            "phoneNumber" to phoneNumber,
            "role" to "CUSTOMER",
            "accountNumber" to accountNumber,
            "dateOfBirth" to dateOfBirth,
            "address" to address,
            "identityCard" to identityCard,
            "createdBy" to createdBy,
            "createdAt" to System.currentTimeMillis(),
            "updatedAt" to System.currentTimeMillis(),
            "ekycStatus" to "NOT_SUBMITTED"
        )

        db.collection("user")
            .document(customerId)
            .set(userData)
            .addOnSuccessListener {
                Log.d(TAG, "User document created for: $email")
                onSuccess()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to create user document: ${e.message}")
                onError("Failed to create user profile")
            }
    }

    private fun generateAccountNumber(): String {
        return (1000000000L..9999999999L).random().toString()
    }

    // HÀM CŨ: Giữ lại cho tương thích
    fun getCustomers(
        onSuccess: (List<CustomerInfo>) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("user")
            .whereEqualTo("role", "CUSTOMER")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { querySnapshot ->
                val customers = mutableListOf<CustomerInfo>()
                for (document in querySnapshot.documents) {
                    val customer = CustomerInfo(
                        id = document.id,
                        fullName = document.getString("fullName") ?: "",
                        email = document.getString("email") ?: "",
                        phoneNumber = document.getString("phoneNumber") ?: "",
                        accountNumber = document.getString("accountNumber") ?: "",
                        createdAt = document.getLong("createdAt") ?: 0,
                        ekycStatus = document.getString("ekycStatus") ?: "NOT_SUBMITTED"
                    )
                    customers.add(customer)
                }
                onSuccess(customers)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting customers: ${e.message}")
                onError("Failed to load customers")
            }
    }

    // HÀM CŨ: Giữ lại
    fun getCustomersFromCustomerCollection(
        onSuccess: (List<Customer>) -> Unit,
        onError: (String) -> Unit
    ) {
        getCustomersList(onSuccess, onError) // Gọi lại hàm mới
    }

    // Lấy customer chi tiết từ customer collection
    fun getCustomerDetailsFromCustomerCollection(
        customerId: String,
        onSuccess: (Customer) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("customer")
            .document(customerId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val customer = Customer(
                        customerId = document.id,
                        email = document.getString("email") ?: "",
                        fullName = document.getString("fullName") ?: "",
                        phoneNumber = document.getString("phoneNumber") ?: "",
                        accountNumber = document.getString("accountNumber") ?: "",
                        dateOfBirth = document.getString("dateOfBirth") ?: "",
                        address = document.getString("address") ?: "",
                        identityCard = document.getString("identityCard") ?: "",
                        ekycStatus = document.getString("ekycStatus") ?: "NOT_SUBMITTED",
                        faceImageUrl = document.getString("faceImageUrl") ?: "",
                        idCardFrontUrl = document.getString("idCardFrontUrl") ?: "",
                        idCardBackUrl = document.getString("idCardBackUrl") ?: "",
                        selfieWithIdCardUrl = document.getString("selfieWithIdCardUrl") ?: "",
                        status = document.getString("status") ?: "ACTIVE",
                        createdBy = document.getString("createdBy") ?: "",
                        verifiedBy = document.getString("verifiedBy") ?: "",
                        verifiedAt = getTimestampAsLong(document, "verifiedAt"),
                        createdAt = getTimestampAsLong(document, "createdAt"),
                        updatedAt = getTimestampAsLong(document, "updatedAt")
                    )
                    onSuccess(customer)
                } else {
                    onError("Customer not found")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting customer details: ${e.message}")
                onError("Failed to load customer information")
            }
    }

    // SỬA: Helper function để xử lý timestamp
    private fun getTimestampAsLong(document: DocumentSnapshot, field: String): Long {
        return try {
            when {
                document.contains(field) -> {
                    val value = document.get(field)
                    when (value) {
                        is Long -> value
                        is Int -> value.toLong()
                        is Double -> value.toLong()
                        is com.google.firebase.Timestamp -> value.toDate().time
                        is String -> value.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                }
                else -> 0L
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting timestamp for field $field: ${e.message}")
            0L
        }
    }

    // Lấy tất cả accounts của một customer
    fun getCustomerAccounts(
        customerId: String,
        onSuccess: (List<Account>) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("checkingAccount")
            .whereEqualTo("customerId", customerId)
            .get()
            .addOnSuccessListener { checkingDocs ->
                db.collection("savingAccount")
                    .whereEqualTo("customerId", customerId)
                    .get()
                    .addOnSuccessListener { savingDocs ->
                        db.collection("mortgageAccount")
                            .whereEqualTo("customerId", customerId)
                            .get()
                            .addOnSuccessListener { mortgageDocs ->
                                val accounts = mutableListOf<Account>()

                                // Checking accounts
                                for (doc in checkingDocs.documents) {
                                    val account = CheckingAccount(
                                        accountId = doc.id,
                                        customerId = doc.getString("customerId") ?: "",
                                        accountNumber = doc.getString("accountNumber") ?: "",
                                        balance = doc.getDouble("balance") ?: 0.0,
                                        status = doc.getString("status") ?: "ACTIVE",
                                        createdAt = getTimestampAsLong(doc, "createdAt"),
                                        updatedAt = getTimestampAsLong(doc, "updatedAt"),
                                        overdraftLimit = doc.getDouble("overdraftLimit") ?: 1000.0,
                                        monthlyFee = doc.getDouble("monthlyFee") ?: 0.0,
                                        transactionCount = doc.getLong("transactionCount")?.toInt() ?: 0,
                                        dailyLimit = doc.getDouble("dailyLimit") ?: 5000.0,
                                        branchCode = doc.getString("branchCode") ?: ""
                                    )
                                    accounts.add(account)
                                }

                                // Saving accounts
                                for (doc in savingDocs.documents) {
                                    val account = SavingAccount(
                                        accountId = doc.id,
                                        customerId = doc.getString("customerId") ?: "",
                                        accountNumber = doc.getString("accountNumber") ?: "",
                                        balance = doc.getDouble("balance") ?: 0.0,
                                        status = doc.getString("status") ?: "ACTIVE",
                                        createdAt = getTimestampAsLong(doc, "createdAt"),
                                        updatedAt = getTimestampAsLong(doc, "updatedAt"),
                                        planId = doc.getString("planId") ?: "",
                                        planCode = doc.getString("planCode") ?: "",
                                        interestRate = doc.getDouble("interestRate") ?: 0.05,
                                        minimumBalance = doc.getDouble("minimumBalance") ?: 100.0,
                                        maturityDate = doc.getLong("maturityDate") ?: 0L,
                                        interestAccrued = doc.getDouble("interestAccrued") ?: 0.0,
                                        termMonths = doc.getLong("termMonths")?.toInt() ?: 12,
                                        compoundFrequency = doc.getString("compoundFrequency") ?: "MONTHLY"
                                    )
                                    accounts.add(account)
                                }

                                // Mortgage accounts
                                for (doc in mortgageDocs.documents) {
                                    val account = MortgageAccount(
                                        accountId = doc.id,
                                        customerId = doc.getString("customerId") ?: "",
                                        accountNumber = doc.getString("accountNumber") ?: "",
                                        balance = doc.getDouble("balance") ?: 0.0,
                                        status = doc.getString("status") ?: "ACTIVE",
                                        createdAt = getTimestampAsLong(doc, "createdAt"),
                                        updatedAt = getTimestampAsLong(doc, "updatedAt"),
                                        loanAmount = doc.getDouble("loanAmount") ?: 0.0,
                                        interestRate = doc.getDouble("interestRate") ?: 0.08,
                                        loanTerm = doc.getLong("loanTerm")?.toInt() ?: 360,
                                        monthlyPayment = doc.getDouble("monthlyPayment") ?: 0.0,
                                        loanRemain = doc.getDouble("loanRemain") ?: 0.0,
                                        propertyValue = doc.getDouble("propertyValue") ?: 0.0,
                                        collateralDescription = doc.getString("collateralDescription") ?: "",
                                        propertyAddress = doc.getString("propertyAddress") ?: "",
                                        startDate = doc.getLong("startDate") ?: System.currentTimeMillis(),
                                        endDate = doc.getLong("endDate") ?: 0L
                                    )
                                    accounts.add(account)
                                }

                                onSuccess(accounts)
                            }
                            .addOnFailureListener { e ->
                                onError("Failed to load mortgage accounts: ${e.message}")
                            }
                    }
                    .addOnFailureListener { e ->
                        onError("Failed to load saving accounts: ${e.message}")
                    }
            }
            .addOnFailureListener { e ->
                onError("Failed to load checking accounts: ${e.message}")
            }
    }

    // Tạo account mới (generic)
    fun createAccount(
        customerId: String,
        accountType: String,
        accountData: MutableMap<String, Any>,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val collectionName = when (accountType) {
            "CHECKING" -> "checkingAccount"
            "SAVING" -> "savingAccount"
            "MORTGAGE" -> "mortgageAccount"
            else -> return onError("Invalid account type")
        }

        val accountNumber = generateAccountNumber()
        val accountId = "${customerId}_${accountType}_${System.currentTimeMillis()}"

        Log.d(TAG, "Creating $accountType account for customer: $customerId")
        Log.d(TAG, "Account data: $accountData")

        accountData["accountId"] = accountId
        accountData["customerId"] = customerId
        accountData["accountNumber"] = accountNumber
        accountData["accountType"] = accountType
        accountData["status"] = "ACTIVE"
        accountData["createdAt"] = System.currentTimeMillis()
        accountData["updatedAt"] = System.currentTimeMillis()

        when (accountType) {
            "SAVING" -> {
                if (!accountData.containsKey("compoundFrequency")) {
                    accountData["compoundFrequency"] = "MONTHLY"
                }
                if (!accountData.containsKey("interestAccrued")) {
                    accountData["interestAccrued"] = 0.0
                }
            }
            "MORTGAGE" -> {
                if (!accountData.containsKey("collateralDescription")) {
                    accountData["collateralDescription"] = "Residential Property"
                }
            }
        }

        db.collection(collectionName)
            .document(accountId)
            .set(accountData)
            .addOnSuccessListener {
                Log.d(TAG, "$accountType account created: $accountNumber for customer: $customerId")
                onSuccess(accountNumber)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to create $accountType account: ${e.message}")
                onError("Failed to create $accountType account: ${e.message}")
            }
    }

    // SỬA: Lấy thông tin customer chi tiết
    fun getCustomerDetails(
        customerId: String,
        onSuccess: (CustomerDetails) -> Unit,
        onError: (String) -> Unit
    ) {
        // Lấy thông tin từ user collection
        db.collection("user")
            .document(customerId)
            .get()
            .addOnSuccessListener { userDoc ->
                if (userDoc.exists()) {
                    // SỬA: Tìm checking account bằng customerId (query)
                    db.collection("checkingAccount")
                        .whereEqualTo("customerId", customerId)
                        .limit(1)
                        .get()
                        .addOnSuccessListener { querySnapshot ->
                            val accountDoc = querySnapshot.documents.firstOrNull()
                            val customerDetails = CustomerDetails(
                                id = customerId,
                                fullName = userDoc.getString("fullName") ?: "",
                                email = userDoc.getString("email") ?: "",
                                phoneNumber = userDoc.getString("phoneNumber") ?: "",
                                dateOfBirth = userDoc.getString("dateOfBirth") ?: "",
                                address = userDoc.getString("address") ?: "",
                                identityCard = userDoc.getString("identityCard") ?: "",
                                accountNumber = userDoc.getString("accountNumber") ?: "",
                                ekycStatus = userDoc.getString("ekycStatus") ?: "NOT_SUBMITTED",
                                balance = accountDoc?.getDouble("balance") ?: 0.0,
                                accountStatus = accountDoc?.getString("status") ?: "ACTIVE",
                                createdAt = userDoc.getLong("createdAt") ?: 0
                            )
                            onSuccess(customerDetails)
                        }
                        .addOnFailureListener { e ->
                            onError("Failed to load account information")
                        }
                } else {
                    onError("Customer not found")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting customer details: ${e.message}")
                onError("Failed to load customer information")
            }
    }

    // SỬA: Lấy balance từ checking account
    fun getBalanceFromCheckingAccount(
        customerId: String,
        onSuccess: (Double) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("checkingAccount")
            .whereEqualTo("customerId", customerId)
            .limit(1)
            .get()
            .addOnSuccessListener { querySnapshot ->
                val document = querySnapshot.documents.firstOrNull()
                if (document != null) {
                    val balance = document.getDouble("balance") ?: 0.0
                    onSuccess(balance)
                } else {
                    onError("Checking account not found")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting balance: ${e.message}")
                onError("Failed to load balance")
            }
    }

    // SỬA: Cập nhật thông tin customer (cả user và customer collection)
    fun updateCustomerInfo(
        customerId: String,
        fullName: String? = null,
        phoneNumber: String? = null,
        dateOfBirth: String? = null,
        address: String? = null,
        identityCard: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val updates = hashMapOf<String, Any>()
        updates["updatedAt"] = System.currentTimeMillis()

        fullName?.let { updates["fullName"] = it }
        phoneNumber?.let { updates["phoneNumber"] = it }
        dateOfBirth?.let { updates["dateOfBirth"] = it }
        address?.let { updates["address"] = it }
        identityCard?.let { updates["identityCard"] = it }

        // Cập nhật user collection
        db.collection("user")
            .document(customerId)
            .update(updates)
            .addOnSuccessListener {
                // Cập nhật customer collection
                db.collection("customer")
                    .document(customerId)
                    .update(updates)
                    .addOnSuccessListener {
                        Log.d(TAG, "Customer info updated in both collections: $customerId")
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Failed to update customer collection: ${e.message}")
                        onSuccess() // Vẫn thành công vì user collection đã cập nhật
                    }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to update customer: ${e.message}")
                onError("Failed to update customer information")
            }
    }

    // HÀM MỚI: Xác minh eKYC
    fun verifyEkyc(
        customerId: String,
        officerId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val updates = hashMapOf<String, Any>(
            "ekycStatus" to "VERIFIED",
            "verifiedBy" to officerId,
            "verifiedAt" to System.currentTimeMillis(),
            "updatedAt" to System.currentTimeMillis()
        )

        // Cập nhật customer collection
        db.collection("customer")
            .document(customerId)
            .update(updates)
            .addOnSuccessListener {
                // Cập nhật user collection
                db.collection("user")
                    .document(customerId)
                    .update(updates)
                    .addOnSuccessListener {
                        Log.d(TAG, "eKYC verified for customer: $customerId")
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Failed to update user eKYC status: ${e.message}")
                        onError("Failed to verify eKYC")
                    }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to verify eKYC: ${e.message}")
                onError("Failed to verify eKYC: ${e.message}")
            }
    }

    // HÀM MỚI: Lấy dashboard statistics
    fun getDashboardStats(
        onSuccess: (DashboardStats) -> Unit,
        onError: (String) -> Unit
    ) {
        // Lấy total customers
        getTotalCustomers(
            onSuccess = { customerCount ->
                // Lấy total accounts
                getTotalAccounts(
                    onSuccess = { accountCount ->
                        // Lấy pending eKYC
                        getPendingEkycCount(
                            onSuccess = { pendingCount ->
                                val stats = DashboardStats(
                                    totalCustomers = customerCount,
                                    totalAccounts = accountCount,
                                    pendingEkyc = pendingCount
                                )
                                onSuccess(stats)
                            },
                            onError = onError
                        )
                    },
                    onError = onError
                )
            },
            onError = onError
        )
    }

    // HÀM MỚI: Lấy tổng số accounts
    fun getTotalAccounts(
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit
    ) {
        var total = 0
        val collections = listOf("checkingAccount", "savingAccount", "mortgageAccount")

        var completedCount = 0
        val onCollectionCounted = {
            completedCount++
            if (completedCount == collections.size) {
                onSuccess(total)
            }
        }

        collections.forEach { collection ->
            db.collection(collection)
                .get()
                .addOnSuccessListener { querySnapshot ->
                    total += querySnapshot.size()
                    onCollectionCounted()
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Error counting $collection: ${e.message}")
                    onCollectionCounted()
                }
        }
    }

    // Lấy tổng số customers
    fun getTotalCustomers(
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("user")
            .whereEqualTo("role", "CUSTOMER")
            .get()
            .addOnSuccessListener { querySnapshot ->
                onSuccess(querySnapshot.size())
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error counting customers: ${e.message}")
                onError("Failed to get customer count")
            }
    }

    // Lấy số eKYC pending
    fun getPendingEkycCount(
        onSuccess: (Int) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("user")
            .whereEqualTo("ekycStatus", "PENDING_VERIFICATION")
            .get()
            .addOnSuccessListener { querySnapshot ->
                onSuccess(querySnapshot.size())
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error counting pending eKYC: ${e.message}")
                onError("Failed to get pending eKYC count")
            }
    }
    // Trong BankOfficerRepository.kt - Thêm các hàm sau:

    // Thêm hàm này vào BankOfficerRepository.kt

    // Lấy danh sách khách hàng cần xác minh eKYC
    fun getPendingEkycCustomers(
        onSuccess: (List<Customer>) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("customer")
            .whereEqualTo("ekycStatus", "PENDING_VERIFICATION")
            .get()
            .addOnSuccessListener { querySnapshot ->
                val customers = mutableListOf<Customer>()
                for (document in querySnapshot.documents) {
                    val customer = Customer(
                        customerId = document.id,
                        email = document.getString("email") ?: "",
                        fullName = document.getString("fullName") ?: "",
                        phoneNumber = document.getString("phoneNumber") ?: "",
                        accountNumber = document.getString("accountNumber") ?: "",
                        dateOfBirth = document.getString("dateOfBirth") ?: "",
                        address = document.getString("address") ?: "",
                        identityCard = document.getString("identityCard") ?: "",
                        ekycStatus = document.getString("ekycStatus") ?: "PENDING_VERIFICATION",
                        faceImageUrl = document.getString("faceImageUrl") ?: "",
                        idCardFrontUrl = document.getString("idCardFrontUrl") ?: "",
                        idCardBackUrl = document.getString("idCardBackUrl") ?: "",
                        selfieWithIdCardUrl = document.getString("selfieWithIdCardUrl") ?: "",
                        status = document.getString("status") ?: "ACTIVE",
                        createdBy = document.getString("createdBy") ?: "",
                        verifiedBy = document.getString("verifiedBy") ?: "",
                        verifiedAt = getTimestampAsLong(document, "verifiedAt"),
                        createdAt = getTimestampAsLong(document, "createdAt"),
                        updatedAt = getTimestampAsLong(document, "updatedAt")
                    )
                    customers.add(customer)
                }
                onSuccess(customers)
            }
            .addOnFailureListener { e ->
                onError("Failed to load pending eKYC: ${e.message}")
            }
    }


    // Khách hàng tạo yêu cầu
    fun createUpdateRequest(
        customerId: String,
        fieldToUpdate: String,
        oldValue: String,
        newValue: String,
        reason: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val requestId = "${customerId}_${fieldToUpdate}_${System.currentTimeMillis()}"

        // Lấy thông tin khách hàng
        getCustomerDetailsFromCustomerCollection(customerId,
            onSuccess = { customer ->
                val request = hashMapOf<String, Any>(
                    "requestId" to requestId,
                    "customerId" to customerId,
                    "customerName" to customer.fullName,
                    "fieldToUpdate" to fieldToUpdate,
                    "oldValue" to oldValue,
                    "newValue" to newValue,
                    "reason" to reason,
                    "status" to "PENDING",
                    "submittedAt" to System.currentTimeMillis(),
                    "reviewedBy" to "",
                    "reviewedAt" to 0L,
                    "notes" to ""
                )

                db.collection("customerUpdateRequest")
                    .document(requestId)
                    .set(request)
                    .addOnSuccessListener {
                        Log.d(TAG, "Update request created: $requestId")
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        onError("Failed to create request: ${e.message}")
                    }
            },
            onError = onError
        )
    }

    // Bank officer lấy danh sách yêu cầu
    fun getPendingUpdateRequests(
        onSuccess: (List<CustomerUpdateRequest>) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("customerUpdateRequest")
            .whereEqualTo("status", "PENDING")
//            .orderBy("submittedAt", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { querySnapshot ->
                val requests = mutableListOf<CustomerUpdateRequest>()
                for (document in querySnapshot.documents) {
                    val request = CustomerUpdateRequest(
                        requestId = document.id,
                        customerId = document.getString("customerId") ?: "",
                        customerName = document.getString("customerName") ?: "",
                        fieldToUpdate = document.getString("fieldToUpdate") ?: "",
                        oldValue = document.getString("oldValue") ?: "",
                        newValue = document.getString("newValue") ?: "",
                        reason = document.getString("reason") ?: "",
                        status = document.getString("status") ?: "PENDING",
                        submittedAt = getTimestampAsLong(document, "submittedAt"),
                        reviewedBy = document.getString("reviewedBy") ?: "",
                        reviewedAt = getTimestampAsLong(document, "reviewedAt"),
                        notes = document.getString("notes") ?: ""
                    )
                    requests.add(request)
                }
                onSuccess(requests)
            }
            .addOnFailureListener { e ->
                onError("Failed to load requests: ${e.message}")
            }
    }

    // Bank officer xử lý yêu cầu
    fun processUpdateRequest(
        requestId: String,
        officerId: String,
        isApproved: Boolean,
        notes: String = "",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val updates = hashMapOf<String, Any>(
            "status" to if (isApproved) "APPROVED" else "REJECTED",
            "reviewedBy" to officerId,
            "reviewedAt" to System.currentTimeMillis(),
            "notes" to notes
        )

        // 1. Cập nhật trạng thái request
        db.collection("customerUpdateRequest")
            .document(requestId)
            .update(updates)
            .addOnSuccessListener {
                // 2. Nếu approved, cập nhật thông tin khách hàng
                if (isApproved) {
                    db.collection("customerUpdateRequest")
                        .document(requestId)
                        .get()
                        .addOnSuccessListener { document ->
                            val customerId = document.getString("customerId") ?: ""
                            val fieldToUpdate = document.getString("fieldToUpdate") ?: ""
                            val newValue = document.getString("newValue") ?: ""

                            // Cập nhật thông tin khách hàng
                            val customerUpdates = hashMapOf<String, Any>()
                            when (fieldToUpdate) {
                                "fullName" -> customerUpdates["fullName"] = newValue
                                "phoneNumber" -> customerUpdates["phoneNumber"] = newValue
                                "address" -> customerUpdates["address"] = newValue
                                "dateOfBirth" -> customerUpdates["dateOfBirth"] = newValue
                                "identityCard" -> customerUpdates["identityCard"] = newValue
                            }

                            updateCustomerInfo(
                                customerId = customerId,
                                fullName = if (fieldToUpdate == "fullName") newValue else null,
                                phoneNumber = if (fieldToUpdate == "phoneNumber") newValue else null,
                                address = if (fieldToUpdate == "address") newValue else null,
                                dateOfBirth = if (fieldToUpdate == "dateOfBirth") newValue else null,
                                identityCard = if (fieldToUpdate == "identityCard") newValue else null,
                                onSuccess = { onSuccess() },
                                onError = onError
                            )
                        }
                } else {
                    onSuccess()
                }
            }
            .addOnFailureListener { e ->
                onError("Failed to process request: ${e.message}")
            }
    }

    // ==== SAVING PLAN MANAGEMENT FUNCTIONS ====

    // 1. Lấy danh sách tất cả saving plans
// 1. Lấy danh sách tất cả saving plans
    fun getAllSavingPlans(
        onSuccess: (List<SavingPlan>) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("savingPlan")
            .orderBy("termMonths", Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener { querySnapshot ->
                val plans = mutableListOf<SavingPlan>()

                for (document in querySnapshot.documents) {
                    // SỬA LẠI: Chuyển đổi từ Firestore document → SavingPlan
                    val plan = SavingPlan(
                        planId = document.id,
                        planName = document.getString("planName") ?: "",
                        planCode = document.getString("planCode") ?: "",
                        termMonths = document.getLong("termMonths")?.toInt() ?: 0,
                        interestRate = document.getDouble("interestRate") ?: 0.0,
                        minimumDeposit = document.getDouble("minimumDeposit") ?: 0.0,
                        maximumDeposit = document.getDouble("maximumDeposit") ?: 0.0,
                        withdrawalAllowed = document.getBoolean("withdrawalAllowed") ?: false,
                        earlyWithdrawalPenalty = document.getDouble("earlyWithdrawalPenalty") ?: 0.0,
                        interestPayoutFrequency = document.getString("interestPayoutFrequency") ?: "MONTHLY",
                        compoundFrequency = document.getString("compoundFrequency") ?: "MONTHLY",
                        description = document.getString("description") ?: "",
                        benefits = document.get("benefits") as? List<String> ?: emptyList(),
                        status = document.getString("status") ?: "ACTIVE",
                        createdBy = document.getString("createdBy") ?: "",
                        createdAt = getTimestampAsLong(document, "createdAt"),
                        updatedAt = getTimestampAsLong(document, "updatedAt"),
                        effectiveFrom = getTimestampAsLong(document, "effectiveFrom"),
                        // SỬA QUAN TRỌNG: effectiveTo có thể là null (Timestamp)
                        effectiveTo = getTimestampAsLongNullable(document, "effectiveTo") ?: 0L,
                        targetCustomerType = document.getString("targetCustomerType") ?: "GENERAL"
                    )
                    plans.add(plan)
                }
                onSuccess(plans)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting saving plans: ${e.message}")
                onError("Không thể tải danh sách gói tiết kiệm")
            }
    }
    // Helper function để xử lý timestamp có thể null
    private fun getTimestampAsLongNullable(document: DocumentSnapshot, field: String): Long? {
        return try {
            when {
                document.contains(field) -> {
                    val value = document.get(field)
                    when (value) {
                        is Long -> value
                        is Int -> value.toLong()
                        is Double -> value.toLong()
                        is com.google.firebase.Timestamp -> value.toDate().time
                        is String -> value.toLongOrNull()
                        else -> null
                    }
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting nullable timestamp for field $field: ${e.message}")
            null
        }
    }
    // 2. Lấy saving plan theo ID
// 2. Lấy saving plan theo ID
    fun getSavingPlanById(
        planId: String,
        onSuccess: (SavingPlan) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("savingPlan")
            .document(planId)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val plan = SavingPlan(
                        planId = document.id,
                        planName = document.getString("planName") ?: "",
                        planCode = document.getString("planCode") ?: "",
                        termMonths = document.getLong("termMonths")?.toInt() ?: 0,
                        interestRate = document.getDouble("interestRate") ?: 0.0,
                        minimumDeposit = document.getDouble("minimumDeposit") ?: 0.0,
                        maximumDeposit = document.getDouble("maximumDeposit") ?: 0.0,
                        withdrawalAllowed = document.getBoolean("withdrawalAllowed") ?: false,
                        earlyWithdrawalPenalty = document.getDouble("earlyWithdrawalPenalty") ?: 0.0,
                        interestPayoutFrequency = document.getString("interestPayoutFrequency") ?: "MONTHLY",
                        compoundFrequency = document.getString("compoundFrequency") ?: "MONTHLY",
                        description = document.getString("description") ?: "",
                        benefits = document.get("benefits") as? List<String> ?: emptyList(),
                        status = document.getString("status") ?: "ACTIVE",
                        createdBy = document.getString("createdBy") ?: "",
                        // SỬA: Dùng hàm getTimestampAsLong
                        createdAt = getTimestampAsLong(document, "createdAt"),
                        updatedAt = getTimestampAsLong(document, "updatedAt"),
                        effectiveFrom = getTimestampAsLong(document, "effectiveFrom"),
                        // SỬA: effectiveTo có thể null
                        effectiveTo = getTimestampAsLongNullable(document, "effectiveTo") ?: 0L,
                        targetCustomerType = document.getString("targetCustomerType") ?: "GENERAL"
                    )
                    onSuccess(plan)
                } else {
                    onError("Không tìm thấy gói tiết kiệm")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting saving plan: ${e.message}")
                onError("Không thể tải thông tin gói tiết kiệm")
            }
    }


// 3. Tạo saving plan mới
// 7. Lấy các active saving plans
fun getActiveSavingPlans(
    onSuccess: (List<SavingPlan>) -> Unit,
    onError: (String) -> Unit
) {
    // Đơn giản hóa: chỉ lấy các plan có status = ACTIVE
    db.collection("savingPlan")
        .whereEqualTo("status", "ACTIVE")
        .get()
        .addOnSuccessListener { querySnapshot ->
            val activePlans = mutableListOf<SavingPlan>()

            for (document in querySnapshot.documents) {
                try {
                    // Sử dụng hàm đã sửa để parse document
                    val plan = parseSavingPlanFromDocument(document)
                    if (plan != null) {
                        // Kiểm tra thêm nếu cần
                        val now = System.currentTimeMillis()
                        val effectiveTo = plan.effectiveTo

                        // Plan được coi là active nếu:
                        // 1. Status = ACTIVE
                        // 2. effectiveFrom <= now
                        // 3. effectiveTo == null hoặc effectiveTo > now
                        val isActive = plan.status == "ACTIVE" &&
                                plan.effectiveFrom <= now &&
                                (effectiveTo == null || effectiveTo > now)

                        if (isActive) {
                            activePlans.add(plan)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing saving plan: ${e.message}")
                }
            }

            if (activePlans.isEmpty()) {
                onSuccess(emptyList())
            } else {
                // Sắp xếp theo termMonths
                val sortedPlans = activePlans.sortedBy { it.termMonths }
                onSuccess(sortedPlans)
            }
        }
        .addOnFailureListener { e ->
            Log.e(TAG, "Error getting active saving plans: ${e.message}")
            onError("Không thể tải gói tiết kiệm đang hoạt động: ${e.message}")
        }
}

    // Helper function để parse document
    private fun parseSavingPlanFromDocument(document: DocumentSnapshot): SavingPlan? {
        return try {
            SavingPlan(
                planId = document.id,
                planName = document.getString("planName") ?: "",
                planCode = document.getString("planCode") ?: "",
                termMonths = document.getLong("termMonths")?.toInt() ?: 0,
                interestRate = document.getDouble("interestRate") ?: 0.0,
                minimumDeposit = document.getDouble("minimumDeposit") ?: 0.0,
                maximumDeposit = document.getDouble("maximumDeposit") ?: 0.0,
                withdrawalAllowed = document.getBoolean("withdrawalAllowed") ?: false,
                earlyWithdrawalPenalty = document.getDouble("earlyWithdrawalPenalty") ?: 0.0,
                interestPayoutFrequency = document.getString("interestPayoutFrequency") ?: "AT_MATURITY",
                compoundFrequency = document.getString("compoundFrequency") ?: "MONTHLY",
                description = document.getString("description") ?: "",
                benefits = (document.get("benefits") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                status = document.getString("status") ?: "ACTIVE",
                createdBy = document.getString("createdBy") ?: "",
                createdAt = getTimestampAsLong(document, "createdAt"),
                updatedAt = getTimestampAsLong(document, "updatedAt"),
                effectiveFrom = getTimestampAsLong(document, "effectiveFrom"),
                effectiveTo = getTimestampAsLongNullable(document, "effectiveTo"),
                targetCustomerType = document.getString("targetCustomerType") ?: "GENERAL"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse saving plan: ${e.message}")
            null
        }
    }

    // 4. Cập nhật lãi suất của saving plan
    fun updateSavingPlanInterestRate(
        planId: String,
        newInterestRate: Double,
        changeReason: String,
        officerId: String,
        officerName: String,
        effectiveFrom: Long = System.currentTimeMillis(),
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        // Lấy plan cũ để lưu lịch sử
        getSavingPlanById(planId,
            onSuccess = { oldPlan ->
                // 1. Lưu vào lịch sử thay đổi
                val configId = "RATE_${planId}_${System.currentTimeMillis()}"
                val rateConfig = hashMapOf<String, Any>(
                    "configId" to configId,
                    "planId" to planId,
                    "planCode" to oldPlan.planCode,
                    "oldInterestRate" to oldPlan.interestRate,
                    "newInterestRate" to newInterestRate,
                    "changeReason" to changeReason,
                    "changedBy" to officerId,
                    "officerName" to officerName,
                    "effectiveFrom" to effectiveFrom,
                    "approvalStatus" to "APPROVED",
                    "createdAt" to System.currentTimeMillis()
                )

                db.collection("savingRateConfig")
                    .document(configId)
                    .set(rateConfig)
                    .addOnSuccessListener {
                        // 2. Cập nhật plan với lãi suất mới
                        val updates = hashMapOf<String, Any>(
                            "interestRate" to newInterestRate,
                            "updatedAt" to System.currentTimeMillis()
                        )

                        db.collection("savingPlan")
                            .document(planId)
                            .update(updates)
                            .addOnSuccessListener {
                                Log.d(TAG, "Saving plan rate updated: $planId from ${oldPlan.interestRate} to $newInterestRate")

                                // 3. Cập nhật tất cả saving accounts đang dùng plan này
                                updateSavingAccountsWithPlan(planId, newInterestRate,
                                    onSuccess = {
                                        onSuccess()
                                    },
                                    onError = onError
                                )
                            }
                            .addOnFailureListener { e ->
                                onError("Không thể cập nhật gói tiết kiệm")
                            }
                    }
                    .addOnFailureListener { e ->
                        onError("Không thể lưu lịch sử thay đổi")
                    }
            },
            onError = onError
        )
    }

    // 5. Cập nhật tất cả saving accounts đang dùng plan này
    private fun updateSavingAccountsWithPlan(
        planId: String,
        newInterestRate: Double,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("savingAccount")
            .whereEqualTo("planId", planId)
            .whereEqualTo("status", "ACTIVE")
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (querySnapshot.isEmpty) {
                    onSuccess()
                    return@addOnSuccessListener
                }

                val batch = db.batch()
                var updateCount = 0

                for (document in querySnapshot.documents) {
                    val updates = hashMapOf<String, Any>(
                        "interestRate" to newInterestRate,
                        "updatedAt" to System.currentTimeMillis()
                    )
                    batch.update(document.reference, updates)
                    updateCount++
                }

                batch.commit()
                    .addOnSuccessListener {
                        Log.d(TAG, "Updated $updateCount saving accounts with new rate")
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        onError("Không thể cập nhật tài khoản tiết kiệm")
                    }
            }
            .addOnFailureListener { e ->
                onError("Không thể tìm tài khoản tiết kiệm")
            }
    }

    // 6. Lấy lịch sử thay đổi lãi suất của một plan
//    fun getSavingPlanRateHistory(
//        planId: String,
//        onSuccess: (List<SavingRateConfig>) -> Unit,
//        onError: (String) -> Unit
//    ) {
//        db.collection("savingRateConfig")
//            .whereEqualTo("planId", planId)
//            .orderBy("createdAt", Query.Direction.DESCENDING)
//            .limit(20)
//            .get()
//            .addOnSuccessListener { querySnapshot ->
//                val history = mutableListOf<SavingRateConfig>()
//
//                for (document in querySnapshot.documents) {
//                    val config = SavingRateConfig(
//                        configId = document.id,
//                        planId = document.getString("planId") ?: "",
//                        planCode = document.getString("planCode") ?: "",
//                        oldInterestRate = document.getDouble("oldInterestRate") ?: 0.0,
//                        newInterestRate = document.getDouble("newInterestRate") ?: 0.0,
//                        changeReason = document.getString("changeReason") ?: "",
//                        changeNotes = document.getString("changeNotes") ?: "",
//                        changedBy = document.getString("changedBy") ?: "",
//                        officerName = document.getString("officerName") ?: "",
//                        effectiveFrom = document.getLong("effectiveFrom") ?: System.currentTimeMillis(),
//                        approvedBy = document.getString("approvedBy") ?: "",
//                        approvalStatus = document.getString("approvalStatus") ?: "PENDING",
//                        createdAt = document.getLong("createdAt") ?: System.currentTimeMillis()
//                    )
//                    history.add(config)
//                }
//                onSuccess(history)
//            }
//            .addOnFailureListener { e ->
//                Log.e(TAG, "Error getting rate history: ${e.message}")
//                onError("Không thể tải lịch sử thay đổi lãi suất")
//            }
//    }
    // 6. Lấy lịch sử thay đổi lãi suất của một plan
    fun getSavingPlanRateHistory(
        planId: String,
        onSuccess: (List<SavingRateConfig>) -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("savingRateConfig")
            .whereEqualTo("planId", planId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .get()
            .addOnSuccessListener { querySnapshot ->
                val history = mutableListOf<SavingRateConfig>()

                for (document in querySnapshot.documents) {
                    try {
                        val config = SavingRateConfig(
                            configId = document.id,
                            planId = document.getString("planId") ?: "",
                            planCode = document.getString("planCode") ?: "",
                            oldInterestRate = document.getDouble("oldInterestRate") ?: 0.0,
                            newInterestRate = document.getDouble("newInterestRate") ?: 0.0,
                            changeReason = document.getString("changeReason") ?: "",
                            changeNotes = document.getString("changeNotes") ?: "",
                            changedBy = document.getString("changedBy") ?: "",
                            officerName = document.getString("officerName") ?: "",
                            effectiveFrom = getTimestampAsLong(document, "effectiveFrom"),
                            approvedBy = document.getString("approvedBy") ?: "",
                            approvalStatus = document.getString("approvalStatus") ?: "PENDING",
                            createdAt = getTimestampAsLong(document, "createdAt")
                        )
                        history.add(config)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing rate config: ${e.message}")
                    }
                }

                if (history.isEmpty()) {
                    Log.d(TAG, "No rate history found for plan: $planId")
                }

                onSuccess(history)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error getting rate history: ${e.message}")
                onError("Không thể tải lịch sử thay đổi lãi suất: ${e.message}")
            }
    }

    // 7. Lấy các active saving plans
// 7. Lấy các active saving plans
//    fun getActiveSavingPlans(
//        onSuccess: (List<SavingPlan>) -> Unit,
//        onError: (String) -> Unit
//    ) {
//        val now = com.google.firebase.Timestamp.now()
//
//        db.collection("savingPlan")
//            .whereEqualTo("status", "ACTIVE")
//            .whereLessThanOrEqualTo("effectiveFrom", now)
//            .get()
//            .addOnSuccessListener { querySnapshot ->
//                val activePlans = mutableListOf<SavingPlan>()
//
//                for (document in querySnapshot.documents) {
//                    val effectiveToTimestamp = document.getTimestamp("effectiveTo")
//
//                    // Kiểm tra: effectiveTo == null (vô thời hạn) HOẶC effectiveTo > now
//                    val isActive = effectiveToTimestamp == null || effectiveToTimestamp > now
//
//                    if (isActive) {
//                        val plan = SavingPlan(
//                            planId = document.id,
//                            planName = document.getString("planName") ?: "",
//                            planCode = document.getString("planCode") ?: "",
//                            termMonths = document.getLong("termMonths")?.toInt() ?: 0,
//                            interestRate = document.getDouble("interestRate") ?: 0.0,
//                            minimumDeposit = document.getDouble("minimumDeposit") ?: 0.0,
//                            maximumDeposit = document.getDouble("maximumDeposit") ?: 0.0,
//                            withdrawalAllowed = document.getBoolean("withdrawalAllowed") ?: false,
//                            earlyWithdrawalPenalty = document.getDouble("earlyWithdrawalPenalty") ?: 0.0,
//                            interestPayoutFrequency = document.getString("interestPayoutFrequency") ?: "MONTHLY",
//                            compoundFrequency = document.getString("compoundFrequency") ?: "MONTHLY",
//                            description = document.getString("description") ?: "",
//                            benefits = document.get("benefits") as? List<String> ?: emptyList(),
//                            status = document.getString("status") ?: "ACTIVE",
//                            createdBy = document.getString("createdBy") ?: "",
//                            createdAt = getTimestampAsLong(document, "createdAt"),
//                            updatedAt = getTimestampAsLong(document, "updatedAt"),
//                            effectiveFrom = getTimestampAsLong(document, "effectiveFrom"),
//                            // SỬA: effectiveTo có thể null
//                            effectiveTo = getTimestampAsLongNullable(document, "effectiveTo") ?: 0L,
//                            targetCustomerType = document.getString("targetCustomerType") ?: "GENERAL"
//                        )
//                        activePlans.add(plan)
//                    }
//                }
//
//                if (activePlans.isEmpty()) {
//                    onSuccess(emptyList())
//                } else {
//                    onSuccess(activePlans)
//                }
//            }
//            .addOnFailureListener { e ->
//                Log.e(TAG, "Error getting active saving plans: ${e.message}")
//                onError("Không thể tải gói tiết kiệm đang hoạt động")
//            }
//    }
    // 7. Lấy các active saving plans
//    fun getActiveSavingPlans(
//        onSuccess: (List<SavingPlan>) -> Unit,
//        onError: (String) -> Unit
//    ) {
//        // Đơn giản hóa: chỉ lấy các plan có status = ACTIVE
//        db.collection("savingPlan")
//            .whereEqualTo("status", "ACTIVE")
//            .get()
//            .addOnSuccessListener { querySnapshot ->
//                val activePlans = mutableListOf<SavingPlan>()
//
//                for (document in querySnapshot.documents) {
//                    try {
//                        // Sử dụng hàm đã sửa để parse document
//                        val plan = parseSavingPlanFromDocument(document)
//                        if (plan != null) {
//                            // Kiểm tra thêm nếu cần
//                            val now = System.currentTimeMillis()
//                            val effectiveTo = plan.effectiveTo
//
//                            // Plan được coi là active nếu:
//                            // 1. Status = ACTIVE
//                            // 2. effectiveFrom <= now
//                            // 3. effectiveTo == null hoặc effectiveTo > now
//                            val isActive = plan.status == "ACTIVE" &&
//                                    plan.effectiveFrom <= now &&
//                                    (effectiveTo == null || effectiveTo > now)
//
//                            if (isActive) {
//                                activePlans.add(plan)
//                            }
//                        }
//                    } catch (e: Exception) {
//                        Log.e(TAG, "Error parsing saving plan: ${e.message}")
//                    }
//                }
//
//                if (activePlans.isEmpty()) {
//                    onSuccess(emptyList())
//                } else {
//                    // Sắp xếp theo termMonths
//                    val sortedPlans = activePlans.sortedBy { it.termMonths }
//                    onSuccess(sortedPlans)
//                }
//            }
//            .addOnFailureListener { e ->
//                Log.e(TAG, "Error getting active saving plans: ${e.message}")
//                onError("Không thể tải gói tiết kiệm đang hoạt động: ${e.message}")
//            }
//    }
}

// Data classes
data class BankOfficerInfo(
    val id: String = "",
    val fullName: String = "",
    val email: String = "",
    val department: String = "",
    val branchId: String = "",
    val position: String = ""
)

data class CustomerInfo(
    val id: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val accountNumber: String = "",
    val createdAt: Long = 0,
    val ekycStatus: String = ""
)

data class CustomerDetails(
    val id: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val dateOfBirth: String = "",
    val address: String = "",
    val identityCard: String = "",
    val accountNumber: String = "",
    val ekycStatus: String = "",
    val balance: Double = 0.0,
    val accountStatus: String = "",
    val createdAt: Long = 0
)

// HÀM MỚI: Dashboard statistics
data class DashboardStats(
    val totalCustomers: Int = 0,
    val totalAccounts: Int = 0,
    val pendingEkyc: Int = 0
)