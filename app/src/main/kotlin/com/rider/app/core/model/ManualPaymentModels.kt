package com.rider.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class PaymentMethod(val label: String) {
  CASH("Cash"),
  UPI("UPI"),
  BANK_TRANSFER("Bank Transfer"),
  OTHER("Other"),
}

@Serializable
enum class ParticipantDueStatus(val label: String) {
  PENDING("Pending"),
  PARTIALLY_PAID("Partially Paid"),
  PAID("Paid"),
  WAIVED("Waived"),
}

@Serializable
data class ParticipantDueConfig(
  val memberId: String,
  val memberName: String,
  val amountDueInr: Int,
  val isWaived: Boolean = false,
  val updatedByName: String = "",
  val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class ManualPaymentRecord(
  val id: String,
  val memberId: String,
  val memberName: String,
  val amountInr: Int,
  val paymentDateIso: String,
  val method: PaymentMethod,
  val notes: String = "",
  val recordedById: String,
  val recordedByName: String,
  val timestampEpochMs: Long,
  val isVoided: Boolean = false,
  val voidReason: String = "",
  val voidedByName: String = "",
  val voidedAtEpochMs: Long? = null,
)

data class MemberPaymentSummary(
  val memberId: String,
  val memberName: String,
  val dueInr: Int,
  val paidInr: Int,
  val balanceInr: Int,
  val status: ParticipantDueStatus,
  val isWaived: Boolean,
)
