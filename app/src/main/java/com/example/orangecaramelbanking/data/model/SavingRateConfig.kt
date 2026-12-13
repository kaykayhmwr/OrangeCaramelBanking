package com.example.orangecaramelbanking.data.model

import java.io.Serializable
import java.text.SimpleDateFormat
import java.util.*

// Lưu lịch sử thay đổi lãi suất của từng plan
data class SavingRateConfig(
    val configId: String = "",
    val planId: String = "",                    // Liên kết với SavingPlan
    val planCode: String = "",                  // Lưu lại cho dễ query
    val oldInterestRate: Double = 0.0,          // Lãi suất cũ
    val newInterestRate: Double = 0.0,          // Lãi suất mới
    val changeReason: String = "",              // Lý do thay đổi
    val changeNotes: String = "",               // Ghi chú chi tiết
    val changedBy: String = "",                 // Officer thay đổi
    val officerName: String = "",               // Tên officer
    val effectiveFrom: Long = System.currentTimeMillis(), // Ngày có hiệu lực
    val approvedBy: String = "",                // Người phê duyệt (nếu cần)
    val approvalStatus: String = "PENDING",     // PENDING, APPROVED, REJECTED
    val createdAt: Long = System.currentTimeMillis()
) : Serializable {

    // Mức thay đổi (+/-)
    fun getRateChange(): Double {
        return newInterestRate - oldInterestRate
    }

    // Format mức thay đổi
    fun getFormattedChange(): String {
        val change = getRateChange() * 100
        return if (change >= 0) {
            "+${String.format("%.2f", change)}%"
        } else {
            "${String.format("%.2f", change)}%"
        }
    }

    // Format ngày có hiệu lực
    fun getFormattedEffectiveDate(): String {
        return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            .format(Date(effectiveFrom))
    }
}