package com.example.orangecaramelbanking.data.model

import java.io.Serializable
import java.text.SimpleDateFormat
import java.util.*

// Data class để tạo mới Saving Plan (cho create function)
data class CreateSavingPlan(
    val planName: String = "",
    val planCode: String = "",
    val termMonths: Int = 0,
    val interestRate: Double = 0.0,
    val minimumDeposit: Double = 0.0,
    val maximumDeposit: Double = 0.0,
    val withdrawalAllowed: Boolean = false,
    val earlyWithdrawalPenalty: Double = 0.0,
    val interestPayoutFrequency: String = "AT_MATURITY",
    val compoundFrequency: String = "MONTHLY",
    val description: String = "",
    val benefits: List<String> = emptyList(),
    val status: String = "ACTIVE",
    val createdBy: String = "",
    val targetCustomerType: String = "GENERAL"
)

// Main SavingPlan data class
data class SavingPlan(
    val planId: String = "",
    val planName: String = "",
    val planCode: String = "",
    val termMonths: Int = 0,
    val interestRate: Double = 0.0,
    val minimumDeposit: Double = 0.0,
    val maximumDeposit: Double = 0.0,
    val withdrawalAllowed: Boolean = false,
    val earlyWithdrawalPenalty: Double = 0.0,
    val interestPayoutFrequency: String = "",
    val compoundFrequency: String = "",
    val description: String = "",
    val benefits: List<String> = emptyList(),
    val status: String = "ACTIVE",
    val createdBy: String = "",

    // Sử dụng Long thay vì Timestamp để tránh xung đột
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val effectiveFrom: Long = System.currentTimeMillis(),
    val effectiveTo: Long? = null, // Null = không giới hạn thời gian

    val targetCustomerType: String = ""
) : Serializable {

    // Format lãi suất để hiển thị
    fun getFormattedInterestRate(): String {
        return String.format("%.2f%%", interestRate * 100)
    }

    // Format kỳ hạn
    fun getFormattedTerm(): String {
        return if (termMonths >= 12) {
            "${termMonths / 12} năm ${termMonths % 12} tháng"
        } else {
            "$termMonths tháng"
        }
    }

    // Kiểm tra plan có đang active không
    fun isActive(): Boolean {
        val now = System.currentTimeMillis()

        // Kiểm tra status
        if (status != "ACTIVE") {
            return false
        }

        // Kiểm tra effectiveFrom
        if (now < effectiveFrom) {
            return false
        }

        // Kiểm tra effectiveTo (nếu có)
        return effectiveTo == null || now < effectiveTo
    }

    // Format ngày tháng để hiển thị
    fun getFormattedCreatedAt(): String {
        return formatDate(createdAt)
    }

    fun getFormattedEffectiveFrom(): String {
        return formatDate(effectiveFrom)
    }

    fun getFormattedEffectiveTo(): String {
        return if (effectiveTo != null) {
            formatDate(effectiveTo)
        } else {
            "Không giới hạn"
        }
    }

    // Helper function để format date
    private fun formatDate(timestamp: Long): String {
        return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            .format(Date(timestamp))
    }

    // Format date với time
    fun getFormattedCreatedAtWithTime(): String {
        return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            .format(Date(createdAt))
    }

    // Format tiền tệ
    fun getFormattedMinimumDeposit(): String {
        return formatCurrency(minimumDeposit)
    }

    fun getFormattedMaximumDeposit(): String {
        return if (maximumDeposit > 0) {
            formatCurrency(maximumDeposit)
        } else {
            "Không giới hạn"
        }
    }

    private fun formatCurrency(amount: Double): String {
        return if (amount >= 1_000_000_000) {
            "${String.format("%.1f", amount / 1_000_000_000)} tỷ"
        } else if (amount >= 1_000_000) {
            "${String.format("%.1f", amount / 1_000_000)} triệu"
        } else if (amount >= 1_000) {
            "${String.format("%.1f", amount / 1_000)} nghìn"
        } else {
            "${String.format("%.0f", amount)} VND"
        }
    }

    // Helper để tạo description ngắn
    fun getShortDescription(): String {
        return if (description.length > 100) {
            description.substring(0, 100) + "..."
        } else {
            description
        }
    }

    // Kiểm tra xem deposit có hợp lệ không
    fun isValidDeposit(amount: Double): Boolean {
        if (amount < minimumDeposit) {
            return false
        }
        if (maximumDeposit > 0 && amount > maximumDeposit) {
            return false
        }
        return true
    }

    // Lấy deposit validation message
    fun getDepositValidationMessage(amount: Double): String {
        if (amount < minimumDeposit) {
            return "Số tiền tối thiểu: ${getFormattedMinimumDeposit()}"
        }
        if (maximumDeposit > 0 && amount > maximumDeposit) {
            return "Số tiền tối đa: ${getFormattedMaximumDeposit()}"
        }
        return "Hợp lệ"
    }

    // Tính lãi suất hàng tháng
    fun getMonthlyInterestRate(): Double {
        return interestRate / 12.0
    }

    // Tính lãi dự kiến
    fun calculateExpectedInterest(deposit: Double): Double {
        return deposit * interestRate * (termMonths / 12.0)
    }

    // Tính lãi hàng tháng
    fun calculateMonthlyInterest(deposit: Double): Double {
        return deposit * getMonthlyInterestRate()
    }

    // Kiểm tra xem có cho phép rút trước hạn không
    fun getWithdrawalInfo(): String {
        return if (withdrawalAllowed) {
            "Cho phép (phí ${String.format("%.1f", earlyWithdrawalPenalty * 100)}%)"
        } else {
            "Không cho phép"
        }
    }

    companion object {
        // Factory method để tạo từ CreateSavingPlan
        fun fromCreate(createPlan: CreateSavingPlan, planId: String = ""): SavingPlan {
            return SavingPlan(
                planId = planId,
                planName = createPlan.planName,
                planCode = createPlan.planCode,
                termMonths = createPlan.termMonths,
                interestRate = createPlan.interestRate,
                minimumDeposit = createPlan.minimumDeposit,
                maximumDeposit = createPlan.maximumDeposit,
                withdrawalAllowed = createPlan.withdrawalAllowed,
                earlyWithdrawalPenalty = createPlan.earlyWithdrawalPenalty,
                interestPayoutFrequency = createPlan.interestPayoutFrequency,
                compoundFrequency = createPlan.compoundFrequency,
                description = createPlan.description,
                benefits = createPlan.benefits,
                status = createPlan.status,
                createdBy = createPlan.createdBy,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                effectiveFrom = System.currentTimeMillis(),
                effectiveTo = null,
                targetCustomerType = createPlan.targetCustomerType
            )
        }

        // Tạo sample plans
        fun createSamplePlan1(): SavingPlan {
            return SavingPlan(
                planName = "Gói 3 tháng ngắn hạn",
                planCode = "SAVING_3M",
                termMonths = 3,
                interestRate = 0.055,
                minimumDeposit = 1000000.0,
                maximumDeposit = 500000000.0,
                withdrawalAllowed = false,
                earlyWithdrawalPenalty = 0.5,
                interestPayoutFrequency = "AT_MATURITY",
                compoundFrequency = "MONTHLY",
                description = "Gói tiết kiệm ngắn hạn 3 tháng, phù hợp cho những khoản tiền nhàn rỗi trong thời gian ngắn",
                benefits = listOf("Linh hoạt", "Lãi suất ổn định", "An toàn tuyệt đối"),
                status = "ACTIVE",
                targetCustomerType = "GENERAL"
            )
        }

        fun createSamplePlan2(): SavingPlan {
            return SavingPlan(
                planName = "Gói 6 tháng cơ bản",
                planCode = "SAVING_6M",
                termMonths = 6,
                interestRate = 0.065,
                minimumDeposit = 1000000.0,
                maximumDeposit = 1000000000.0,
                withdrawalAllowed = true,
                earlyWithdrawalPenalty = 0.3,
                interestPayoutFrequency = "AT_MATURITY",
                compoundFrequency = "MONTHLY",
                description = "Gói tiết kiệm 6 tháng phổ biến, được nhiều khách hàng lựa chọn",
                benefits = listOf("Được rút trước hạn", "Lãi suất cao", "Linh hoạt"),
                status = "ACTIVE",
                targetCustomerType = "GENERAL"
            )
        }

        fun createSamplePlan3(): SavingPlan {
            return SavingPlan(
                planName = "Gói 12 tháng dài hạn",
                planCode = "SAVING_12M",
                termMonths = 12,
                interestRate = 0.075,
                minimumDeposit = 5000000.0,
                maximumDeposit = 0.0,
                withdrawalAllowed = false,
                earlyWithdrawalPenalty = 0.7,
                interestPayoutFrequency = "MONTHLY",
                compoundFrequency = "MONTHLY",
                description = "Gói tiết kiệm dài hạn 1 năm với lãi suất cao nhất, nhận lãi hàng tháng",
                benefits = listOf("Lãi suất cao nhất", "Nhận lãi hàng tháng", "Tiết kiệm dài hạn"),
                status = "ACTIVE",
                targetCustomerType = "GENERAL"
            )
        }

        // Lấy danh sách sample plans
        fun getSamplePlans(): List<SavingPlan> {
            return listOf(
                createSamplePlan1(),
                createSamplePlan2(),
                createSamplePlan3()
            )
        }
    }
}