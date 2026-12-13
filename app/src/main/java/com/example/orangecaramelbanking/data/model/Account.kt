package com.example.orangecaramelbanking.data.model

import java.io.Serializable

sealed class Account(
    open val accountId: String = "",
    open val customerId: String = "",
    open val accountNumber: String = "",
    open val accountType: String = "",  // CHECKING, SAVING, MORTGAGE
    open val balance: Double = 0.0,
    open val status: String = "ACTIVE",  // ACTIVE, INACTIVE, CLOSED
    open val createdAt: Long = System.currentTimeMillis(),
    open val updatedAt: Long = System.currentTimeMillis()
) : Serializable

data class CheckingAccount(
    override val accountId: String = "",
    override val customerId: String = "",
    override val accountNumber: String = "",
    override val balance: Double = 0.0,
    override val status: String = "ACTIVE",
    override val createdAt: Long = System.currentTimeMillis(),
    override val updatedAt: Long = System.currentTimeMillis(),
    val overdraftLimit: Double = 1000.0,  // Hạn mức thấu chi
    val monthlyFee: Double = 0.0,
    val transactionCount: Int = 0,
    val dailyLimit: Double = 5000.0,  // Giới hạn giao dịch hàng ngày
    val branchCode: String = ""
) : Account(accountId, customerId, accountNumber, "CHECKING", balance, status, createdAt, updatedAt)

data class SavingAccount(
    override val accountId: String = "",
    override val customerId: String = "",
    override val accountNumber: String = "",
    override val balance: Double = 0.0,
    override val status: String = "ACTIVE",
    override val createdAt: Long = System.currentTimeMillis(),
    override val updatedAt: Long = System.currentTimeMillis(),
    // THÊM FIELD planId để liên kết với SavingPlan
    val planId: String = "",                    // Liên kết với SavingPlan
    val planCode: String = "",                  // Lưu lại cho dễ query
    val interestRate: Double = 0.05,  // Lãi suất 5%/năm
    val minimumBalance: Double = 100.0,  // Số dư tối thiểu
    val maturityDate: Long = 0L,  // Ngày đáo hạn
    val interestAccrued: Double = 0.0,  // Lãi đã tích lũy
    val termMonths: Int = 12,  // Kỳ hạn (tháng)
    val compoundFrequency: String = "MONTHLY",  // Tần suất tính lãi
    val startDate: Long = System.currentTimeMillis(),
    val expectedInterest: Double = 0.0,         // Lãi dự kiến khi đáo hạn
    val lastInterestCalculation: Long = 0L,     // Lần tính lãi cuối cùng
    val earlyWithdrawalDate: Long = 0L,         // Ngày rút trước hạn (nếu có)
    val earlyWithdrawalPenalty: Double = 0.0    // Phí rút trước hạn
) : Account(accountId, customerId, accountNumber, "SAVING", balance, status, createdAt, updatedAt)

data class MortgageAccount(
    override val accountId: String = "",
    override val customerId: String = "",
    override val accountNumber: String = "",
    override val balance: Double = 0.0,
    override val status: String = "ACTIVE",
    override val createdAt: Long = System.currentTimeMillis(),
    override val updatedAt: Long = System.currentTimeMillis(),
    val loanAmount: Double = 0.0,  // Số tiền vay
    val interestRate: Double = 0.08,  // Lãi suất vay
    val loanTerm: Int = 360,  // Kỳ hạn vay (tháng)
    val monthlyPayment: Double = 0.0,  // Số tiền trả hàng tháng
    val loanRemain: Double = 0.0,  // Số dư nợ còn lại
    val propertyValue: Double = 0.0,  // Giá trị tài sản thế chấp
    val collateralDescription: String = "",  // Mô tả tài sản thế chấp
    val propertyAddress: String = "",  // Địa chỉ tài sản
    val startDate: Long = System.currentTimeMillis(),  // Ngày bắt đầu vay
    val endDate: Long = 0L  // Ngày kết thúc vay
) : Account(accountId, customerId, accountNumber, "MORTGAGE", balance, status, createdAt, updatedAt)