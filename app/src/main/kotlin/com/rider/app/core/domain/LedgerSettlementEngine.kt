package com.rider.app.core.domain

import com.rider.app.core.model.LedgerEntryType
import com.rider.app.core.model.LedgerTransaction
import com.rider.app.core.model.ParticipantAcceptanceStatus
import com.rider.app.core.model.TourMember
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

enum class BalanceStatus(val label: String) {
  SURPLUS("SURPLUS"),
  DEFICIT("DEFICIT"),
  SETTLED("SETTLED"),
}

data class MemberLedgerBalance(
  val memberId: String,
  val memberName: String,
  val fundContributionInr: Int,
  val equalShareInr: Int,
  val outOfPocketInr: Int,
  val netBalanceInr: Int,
  val status: BalanceStatus,
)

data class SettlementTransfer(
  val fromMemberId: String,
  val fromMemberName: String,
  val toMemberId: String,
  val toMemberName: String,
  val amountInr: Int,
)

data class LedgerSummary(
  val collectedInr: Int,
  val fundPaidInr: Int,
  val selfPaidInr: Int,
  val totalSpendInr: Int,
  val poolBalanceInr: Int,
  val memberBalances: List<MemberLedgerBalance>,
  val suggestedTransfers: List<SettlementTransfer>,
)

object LedgerSettlementEngine {

  fun calculate(
    members: List<TourMember>,
    transactions: List<LedgerTransaction>,
  ): LedgerSummary {
    val eligibleMembers = members.filter { m ->
      m.acceptanceStatus != ParticipantAcceptanceStatus.DECLINED ||
        transactions.any { tx -> tx.memberId == m.id || tx.targetMemberId == m.id }
    }
    val activeMembers =
      if (eligibleMembers.isNotEmpty()) eligibleMembers
      else if (members.isNotEmpty()) members
      else listOf(TourMember(id = "self", name = "Trip Leader"))

    val collected =
      transactions.filter { it.type == LedgerEntryType.CONTRIBUTION }.sumOf { it.amountInr }
    val fundPaid =
      transactions.filter { it.type == LedgerEntryType.FUND_EXPENSE }.sumOf { it.amountInr }
    val selfPaid =
      transactions.filter { it.type == LedgerEntryType.SELF_PAID }.sumOf { it.amountInr }
    val totalSpend = fundPaid + selfPaid
    val poolBalance = collected - fundPaid
    val equalShare = (totalSpend.toDouble() / activeMembers.size).roundToInt()

    val balances = activeMembers.map { m ->
      val contrib = transactions
        .filter { it.type == LedgerEntryType.CONTRIBUTION && it.memberId == m.id }
        .sumOf { it.amountInr }
      val self = transactions
        .filter { it.type == LedgerEntryType.SELF_PAID && it.memberId == m.id }
        .sumOf { it.amountInr }
      val settledPaid = transactions
        .filter { it.type == LedgerEntryType.SETTLEMENT && it.memberId == m.id }
        .sumOf { it.amountInr }
      val settledReceived = transactions
        .filter { it.type == LedgerEntryType.SETTLEMENT && it.targetMemberId == m.id }
        .sumOf { it.amountInr }

      // Net = total money member put in (pool contributions + out-of-pocket + settlements paid - settlements received) - equalShare
      val net = (contrib + self + settledPaid - settledReceived) - equalShare
      val status = when {
        net > 5 -> BalanceStatus.SURPLUS
        net < -5 -> BalanceStatus.DEFICIT
        else -> BalanceStatus.SETTLED
      }
      MemberLedgerBalance(
        memberId = m.id,
        memberName = m.name,
        fundContributionInr = contrib,
        equalShareInr = equalShare,
        outOfPocketInr = self,
        netBalanceInr = net,
        status = status,
      )
    }

    val transfers = computeMinTransfers(balances)
    return LedgerSummary(
      collectedInr = collected,
      fundPaidInr = fundPaid,
      selfPaidInr = selfPaid,
      totalSpendInr = totalSpend,
      poolBalanceInr = poolBalance,
      memberBalances = balances,
      suggestedTransfers = transfers,
    )
  }

  private fun computeMinTransfers(balances: List<MemberLedgerBalance>): List<SettlementTransfer> {
    val creditors = balances
      .filter { it.netBalanceInr > 5 }
      .map { it.memberId to (it.memberName to it.netBalanceInr) }
      .toMutableList()
    val debtors = balances
      .filter { it.netBalanceInr < -5 }
      .map { it.memberId to (it.memberName to abs(it.netBalanceInr)) }
      .toMutableList()

    val transfers = mutableListOf<SettlementTransfer>()
    var i = 0
    var j = 0
    while (i < debtors.size && j < creditors.size) {
      val (debtorId, debtorPair) = debtors[i]
      val (debtorName, debtAmt) = debtorPair
      val (creditorId, creditorPair) = creditors[j]
      val (creditorName, creditAmt) = creditorPair

      val transferAmt = min(debtAmt, creditAmt)
      if (transferAmt > 0) {
        transfers += SettlementTransfer(
          fromMemberId = debtorId,
          fromMemberName = debtorName,
          toMemberId = creditorId,
          toMemberName = creditorName,
          amountInr = transferAmt,
        )
      }
      val remDebt = debtAmt - transferAmt
      val remCredit = creditAmt - transferAmt
      debtors[i] = debtorId to (debtorName to remDebt)
      creditors[j] = creditorId to (creditorName to remCredit)
      if (remDebt <= 5) i++
      if (remCredit <= 5) j++
    }
    return transfers
  }
}
