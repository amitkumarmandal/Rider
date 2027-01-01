package com.rider.app.core.domain

import com.rider.app.core.model.ManualPaymentRecord
import com.rider.app.core.model.MemberPaymentSummary
import com.rider.app.core.model.ParticipantDueConfig
import com.rider.app.core.model.ParticipantDueStatus
import com.rider.app.core.model.Tour

object ManualPaymentEngine {
  fun calculateMemberSummary(
    memberId: String,
    memberName: String,
    dueConfig: ParticipantDueConfig?,
    payments: List<ManualPaymentRecord>,
  ): MemberPaymentSummary {
    val dueInr = (dueConfig?.amountDueInr ?: 0).coerceAtLeast(0)
    val isWaived = dueConfig?.isWaived == true
    val paidInr = payments
      .filter { it.memberId == memberId && !it.isVoided }
      .sumOf { it.amountInr }
      .coerceAtLeast(0)
    val balanceInr = if (isWaived) 0 else (dueInr - paidInr).coerceAtLeast(0)
    val status = when {
      isWaived -> ParticipantDueStatus.WAIVED
      dueInr > 0 && paidInr >= dueInr -> ParticipantDueStatus.PAID
      paidInr > 0 && balanceInr > 0 -> ParticipantDueStatus.PARTIALLY_PAID
      dueInr == 0 && paidInr > 0 -> ParticipantDueStatus.PAID
      else -> ParticipantDueStatus.PENDING
    }
    return MemberPaymentSummary(
      memberId = memberId,
      memberName = memberName,
      dueInr = dueInr,
      paidInr = paidInr,
      balanceInr = balanceInr,
      status = status,
      isWaived = isWaived,
    )
  }

  /**
   * Role-scoped visibility:
   * - Group Admin sees summaries for all enrolled tour participants.
   * - Member sees ONLY their own dues and recorded payments.
   */
  fun visibleMemberSummaries(
    tour: Tour,
    viewerId: String?,
    isGroupAdmin: Boolean,
  ): List<MemberPaymentSummary> {
    val targetMembers = if (isGroupAdmin) {
      tour.members
    } else {
      tour.members.filter { it.id == viewerId }
    }
    return targetMembers.map { m ->
      val dueCfg = tour.participantDues.firstOrNull { it.memberId == m.id }
      calculateMemberSummary(m.id, m.name, dueCfg, tour.manualPayments)
    }
  }

  fun visiblePayments(
    tour: Tour,
    viewerId: String?,
    isGroupAdmin: Boolean,
  ): List<ManualPaymentRecord> {
    val list = if (isGroupAdmin) {
      tour.manualPayments
    } else {
      tour.manualPayments.filter { it.memberId == viewerId }
    }
    return list.sortedByDescending { it.timestampEpochMs }
  }

  fun voidPayment(
    payments: List<ManualPaymentRecord>,
    paymentId: String,
    reason: String,
    voidedByName: String,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Result<List<ManualPaymentRecord>> {
    val target = payments.firstOrNull { it.id == paymentId }
      ?: return Result.failure(IllegalArgumentException("Payment record not found."))
    if (target.isVoided) {
      return Result.failure(IllegalStateException("Payment record is already voided."))
    }
    val cleanReason = reason.trim()
    if (cleanReason.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter a reason to void this payment."))
    }
    return Result.success(
      payments.map {
        if (it.id == paymentId) {
          it.copy(
            isVoided = true,
            voidReason = cleanReason,
            voidedByName = voidedByName,
            voidedAtEpochMs = nowEpochMs,
          )
        } else it
      },
    )
  }
}
