package com.rider.app.ui.screens.details

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.core.domain.BalanceStatus
import com.rider.app.core.domain.LedgerSettlementEngine
import com.rider.app.core.domain.ManualPaymentEngine
import com.rider.app.core.model.*
import com.rider.app.core.platform.ShareExportOptions
import com.rider.app.core.platform.ShareIntents
import com.rider.app.core.platform.TourPdfExporter
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.CurrencyMaskText
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderTeal
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourShareDetailsSheet(
  tour: Tour,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var opts by remember { mutableStateOf(ShareExportOptions()) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("Share Tour Details & Voucher", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text("Choose which of the 7 sections to include in A4 PDF & WhatsApp export:", style = MaterialTheme.typography.bodySmall)

      val checks = listOf(
        "Members" to opts.includeMembers,
        "Sightseeing Spots" to opts.includeSpots,
        "Travel" to opts.includeTravel,
        "Hotels" to opts.includeHotels,
        "Itinerary" to opts.includeItinerary,
        "Meals" to opts.includeMeals,
        "Other Expenses" to opts.includeOtherExpenses,
      )
      checks.chunked(2).forEach { pair ->
        Row(modifier = Modifier.fillMaxWidth()) {
          pair.forEach { (label, checked) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Checkbox(
                checked = checked,
                onCheckedChange = { c ->
                  opts = when (label) {
                    "Members" -> opts.copy(includeMembers = c)
                    "Sightseeing Spots" -> opts.copy(includeSpots = c)
                    "Travel" -> opts.copy(includeTravel = c)
                    "Hotels" -> opts.copy(includeHotels = c)
                    "Itinerary" -> opts.copy(includeItinerary = c)
                    "Meals" -> opts.copy(includeMeals = c)
                    else -> opts.copy(includeOtherExpenses = c)
                  }
                },
              )
              Text(label, style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = {
            val file = TourPdfExporter.exportA4Voucher(context, tour, opts)
            TourPdfExporter.sharePdfFile(context, file, tour.title)
          },
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Export A4 PDF")
        }
        OutlinedButton(
          onClick = {
            val formatted = ShareIntents.formatTourShareText(tour, opts, includeLiveTrackerUrl = true)
            ShareIntents.shareFormattedToWhatsApp(context, formatted)
          },
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("WhatsApp Share")
        }
      }
      Spacer(Modifier.height(10.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourSharingHubSheet(
  tour: Tour,
  onUpdateCloudShare: (CloudShareConfig) -> Unit,
  onUpdateMemberPhone: (memberId: String, phone: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val cfg = tour.cloudShare
  var pendingAssignMemberId by remember { mutableStateOf<String?>(null) }
  val contactLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
    val targetId = pendingAssignMemberId
    if (uri != null && targetId != null) {
      ShareIntents.parsePickedContact(context, uri)?.let { (_, phone) ->
        onUpdateMemberPhone(targetId, phone)
      }
    }
  }

  fun copyToClipboard(label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
  }

  val masterUrl = "https://rider.app/live/${cfg.shareId}"

  ModalBottomSheet(onDismissRequest = onDismiss) {
    LazyColumn(
      modifier = Modifier.padding(horizontal = 20.dp),
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text("Cloud Sharing Hub & Privacy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Share ID: ${cfg.shareId} • Synced to Cloud Hub", style = MaterialTheme.typography.bodySmall)
      }
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text("Tour Live Sharing", fontWeight = FontWeight.Bold)
            Text("Publishes live GPS beacons & web invite", style = MaterialTheme.typography.labelSmall)
          }
          Switch(
            checked = cfg.liveSharingEnabled,
            onCheckedChange = { on ->
              val exp = cfg.expiryHours?.let { System.currentTimeMillis() + it * 3600_000L }
              onUpdateCloudShare(cfg.copy(liveSharingEnabled = on, expiresAtEpochMs = exp))
            },
          )
        }
      }
      item {
        Text("Auto-Expiry Link Timer", fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          val timers = listOf(6 to "6h", 12 to "12h", 24 to "24h", 48 to "48h", 72 to "72h", 168 to "7d")
          items(timers) { (hrs, label) ->
            FilterChip(
              selected = cfg.expiryHours == hrs,
              onClick = {
                onUpdateCloudShare(cfg.copy(expiryHours = hrs, expiresAtEpochMs = System.currentTimeMillis() + hrs * 3600_000L))
              },
              label = { Text(label) },
            )
          }
        }
      }
      item {
        Text("Web Visibility Controls (7 Toggles)", fontWeight = FontWeight.SemiBold)
        val wv = cfg.webVisibility
        val toggles = listOf(
          "Title" to wv.showTitle,
          "Duration" to wv.showDuration,
          "Dates" to wv.showDates,
          "Total Members" to wv.showTotalMembers,
          "Total Estimate" to wv.showTotalEstimate,
          "Host" to wv.showHost,
          "Expense Split" to wv.showExpenseSplit,
        )
        toggles.forEach { (label, checked) ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(label)
            Switch(
              checked = checked,
              onCheckedChange = { v ->
                val nextWv = when (label) {
                  "Title" -> wv.copy(showTitle = v)
                  "Duration" -> wv.copy(showDuration = v)
                  "Dates" -> wv.copy(showDates = v)
                  "Total Members" -> wv.copy(showTotalMembers = v)
                  "Total Estimate" -> wv.copy(showTotalEstimate = v)
                  "Host" -> wv.copy(showHost = v)
                  else -> wv.copy(showExpenseSplit = v)
                }
                onUpdateCloudShare(cfg.copy(webVisibility = nextWv))
              },
            )
          }
        }
      }
      item {
        Text("Master Invite Link", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { copyToClipboard("Master Link", masterUrl) }) { Text("Copy") }
          OutlinedButton(onClick = { ShareIntents.shareFormattedToWhatsApp(context, "Join ${tour.title} Live Tracker: $masterUrl") }) { Text("Share") }
          FilledTonalButton(onClick = { ShareIntents.openCustomTabPreview(context, masterUrl) }) { Text("Browser Preview") }
        }
      }
      item {
        Text("Per-Member Claimable GPS Tracker Links", fontWeight = FontWeight.SemiBold)
      }
      items(tour.members, key = { it.id }) { m ->
        val token = m.liveLinkToken.ifBlank { "trk_${m.id}" }
        val url = "$masterUrl?member=$token"
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${m.name} (${m.phone.ifBlank { "Assign phone" }})", fontWeight = FontWeight.Bold)
              BadgeChip(if (m.liveLinkClaimed) "CLAIMED" else "UNCLAIMED", if (m.liveLinkClaimed) RiderEmerald.copy(0.2f) else RiderAmber.copy(0.2f), if (m.liveLinkClaimed) RiderEmerald else RiderAmber)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              TextButton(onClick = { copyToClipboard("${m.name} Link", url) }) { Text("Copy") }
              TextButton(onClick = { ShareIntents.shareFormattedToWhatsApp(context, "Your Rider live link: $url") }) { Text("Share") }
              TextButton(onClick = { pendingAssignMemberId = m.id; contactLauncher.launch(null) }) { Text("Contacts") }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourLedgerSheet(
  tour: Tour,
  isReadOnly: Boolean,
  viewerId: String? = null,
  isGroupAdmin: Boolean = true,
  onSetParticipantDue: (memberId: String, memberName: String, amountDueInr: Int, isWaived: Boolean) -> Unit = { _, _, _, _ -> },
  onRecordManualPayment: (memberId: String, memberName: String, amountInr: Int, dateIso: String, method: PaymentMethod, notes: String) -> Unit = { _, _, _, _, _, _ -> },
  onVoidManualPayment: (paymentId: String, reason: String) -> Unit = { _, _ -> },
  onAddTransaction: (LedgerTransaction) -> Unit,
  onDeleteTransaction: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var isMasked by remember { mutableStateOf(false) }
  var subTab by remember { mutableIntStateOf(0) } // 0 = Manual Payments, 1 = Balances, 2 = Transactions, 3 = Settle Up
  var txFilter by remember { mutableStateOf<LedgerEntryType?>(null) }
  var showEntryDialog by remember { mutableStateOf<LedgerEntryType?>(null) }
  var dueEditMember by remember { mutableStateOf<MemberPaymentSummary?>(null) }
  var showRecordManualDialog by remember { mutableStateOf(false) }
  var voidTargetPayment by remember { mutableStateOf<ManualPaymentRecord?>(null) }

  val summary = remember(tour.members, tour.ledger) {
    LedgerSettlementEngine.calculate(tour.members, tour.ledger)
  }
  val paymentSummaries = remember(tour, viewerId, isGroupAdmin) {
    ManualPaymentEngine.visibleMemberSummaries(tour, viewerId, isGroupAdmin)
  }
  val visibleManualPayments = remember(tour, viewerId, isGroupAdmin) {
    ManualPaymentEngine.visiblePayments(tour, viewerId, isGroupAdmin)
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    LazyColumn(
      modifier = Modifier.padding(horizontal = 18.dp),
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text("Shared Expense & Ledger", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Pool Balance: ")
              CurrencyMaskText(summary.poolBalanceInr, isMasked, color = RiderTeal)
            }
          }
          IconButton(onClick = { isMasked = !isMasked }) {
            Icon(if (isMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Privacy Mask")
          }
        }

        // 4 Summary KPIs
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          LedgerKpi("Collected", summary.collectedInr, isMasked, Modifier.weight(1f))
          LedgerKpi("Fund Paid", summary.fundPaidInr, isMasked, Modifier.weight(1f))
          LedgerKpi("Self Paid", summary.selfPaidInr, isMasked, Modifier.weight(1f))
          LedgerKpi("Total", summary.totalSpendInr, isMasked, Modifier.weight(1f))
        }
      }

      item {
        val tabs = listOf("Payments", "Balances", "Transactions", "Settle Up")
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          tabs.forEachIndexed { idx, label ->
            SegmentedButton(
              selected = subTab == idx,
              onClick = { subTab = idx },
              shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
            ) { Text(label, maxLines = 1) }
          }
        }
      }

      if (!isReadOnly && subTab in 1..3) {
        item {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { showEntryDialog = LedgerEntryType.FUND_EXPENSE }, modifier = Modifier.weight(1f)) { Text("Pay Expense") }
            FilledTonalButton(onClick = { showEntryDialog = LedgerEntryType.CONTRIBUTION }, modifier = Modifier.weight(1f)) { Text("Add Fund") }
          }
        }
      }

      when (subTab) {
        0 -> {
          item {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = if (isGroupAdmin) {
                  "External Payments Only (Cash / UPI / Bank Transfer). Admin defines dues and records receipts; corrections use audited voids."
                } else {
                  "Showing your personal tour dues and externally recorded receipts only."
                },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(10.dp),
              )
            }
          }

          if (isGroupAdmin && !isReadOnly && tour.members.isNotEmpty()) {
            item {
              Button(
                onClick = { showRecordManualDialog = true },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Default.Payments, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Record External Payment")
              }
            }
          }

          items(paymentSummaries, key = { it.memberId }) { ps ->
            val badgeColor = when (ps.status) {
              ParticipantDueStatus.PAID -> RiderEmerald
              ParticipantDueStatus.PARTIALLY_PAID -> RiderAmber
              ParticipantDueStatus.WAIVED -> RiderTeal
              ParticipantDueStatus.PENDING -> RiderCrimson
            }
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(ps.memberName, fontWeight = FontWeight.Bold)
                  Text(
                    "Due: ${if (isMasked) "••••" else "₹${ps.dueInr}"} • Paid: ${if (isMasked) "••••" else "₹${ps.paidInr}"} • Bal: ${if (isMasked) "••••" else "₹${ps.balanceInr}"}",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  BadgeChip(ps.status.label, badgeColor.copy(alpha = 0.16f), badgeColor)
                  if (isGroupAdmin && !isReadOnly) {
                    TextButton(
                      onClick = { dueEditMember = ps },
                      contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    ) { Text("Set Due") }
                  }
                }
              }
            }
          }

          item {
            Text(
              "Recorded Payment History (${visibleManualPayments.size})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
          if (visibleManualPayments.isEmpty()) {
            item {
              Text("No manual payment receipts recorded yet.", style = MaterialTheme.typography.bodySmall)
            }
          } else {
            items(visibleManualPayments, key = { it.id }) { rec ->
              OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("${rec.memberName} • ${rec.method.label}", fontWeight = FontWeight.Bold)
                      Text("Date: ${rec.paymentDateIso} • By ${rec.recordedByName}", style = MaterialTheme.typography.labelSmall)
                      if (rec.notes.isNotBlank()) {
                        Text(rec.notes, style = MaterialTheme.typography.bodySmall)
                      }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                      CurrencyMaskText(rec.amountInr, isMasked, color = if (rec.isVoided) RiderCrimson else RiderEmerald)
                      if (rec.isVoided) {
                        BadgeChip("VOIDED", RiderCrimson.copy(alpha = 0.16f), RiderCrimson)
                      } else if (isGroupAdmin && !isReadOnly) {
                        TextButton(
                          onClick = { voidTargetPayment = rec },
                          contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        ) { Text("Void", color = RiderCrimson) }
                      }
                    }
                  }
                  if (rec.isVoided) {
                    Text(
                      "Voided by ${rec.voidedByName}: ${rec.voidReason}",
                      style = MaterialTheme.typography.labelSmall,
                      color = RiderCrimson,
                    )
                  }
                }
              }
            }
          }
        }

        1 -> {
          items(summary.memberBalances, key = { it.memberId }) { mb ->
            val statusColor = when (mb.status) {
              BalanceStatus.SURPLUS -> RiderEmerald
              BalanceStatus.DEFICIT -> RiderCrimson
              BalanceStatus.SETTLED -> RiderTeal
            }
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(mb.memberName, fontWeight = FontWeight.Bold)
                  BadgeChip(mb.status.label, statusColor.copy(alpha = 0.18f), statusColor)
                }
                Text("Contribution: ${if (isMasked) "••••" else "₹${mb.fundContributionInr}"} • Out-of-Pocket: ${if (isMasked) "••••" else "₹${mb.outOfPocketInr}"}", style = MaterialTheme.typography.bodySmall)
                Text("Equal Share: ${if (isMasked) "••••" else "₹${mb.equalShareInr}"} • Net: ${if (isMasked) "••••" else "₹${mb.netBalanceInr}"}", style = MaterialTheme.typography.labelSmall, color = statusColor)
              }
            }
          }
        }

        2 -> {
          item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              item { FilterChip(selected = txFilter == null, onClick = { txFilter = null }, label = { Text("All") }) }
              items(listOf(LedgerEntryType.CONTRIBUTION, LedgerEntryType.FUND_EXPENSE, LedgerEntryType.SELF_PAID)) { t ->
                FilterChip(selected = txFilter == t, onClick = { txFilter = t }, label = { Text(t.displayName) })
              }
            }
          }
          val filteredTx = tour.ledger.filter { txFilter == null || it.type == txFilter }
          items(filteredTx, key = { it.id }) { tx ->
            val who = tour.members.firstOrNull { it.id == tx.memberId }?.name ?: "Member"
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(tx.title, fontWeight = FontWeight.Bold)
                  Text("${tx.type.displayName} • $who • ${tx.expenseCategory.displayName}", style = MaterialTheme.typography.labelSmall)
                }
                CurrencyMaskText(tx.amountInr, isMasked)
                if (!isReadOnly) {
                  IconButton(onClick = { onDeleteTransaction(tx.id) }) { Icon(Icons.Default.Delete, null) }
                }
              }
            }
          }
        }

        3 -> {
          if (summary.suggestedTransfers.isEmpty()) {
            item { Text("All balances are settled!", color = RiderEmerald, fontWeight = FontWeight.Bold) }
          } else {
            items(summary.suggestedTransfers) { tr ->
              Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text("${tr.fromMemberName} → ${tr.toMemberName}", fontWeight = FontWeight.Bold)
                    CurrencyMaskText(tr.amountInr, isMasked, color = RiderAmber)
                  }
                  if (!isReadOnly) {
                    Button(
                      onClick = {
                        onAddTransaction(
                          LedgerTransaction(
                            id = "tx_${UUID.randomUUID().toString().take(8)}",
                            title = "Settlement: ${tr.fromMemberName} to ${tr.toMemberName}",
                            amountInr = tr.amountInr,
                            type = LedgerEntryType.SETTLEMENT,
                            memberId = tr.fromMemberId,
                            targetMemberId = tr.toMemberId,
                            timestampEpochMs = System.currentTimeMillis(),
                          )
                        )
                      },
                    ) { Text("Mark Settled") }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  dueEditMember?.let { ps ->
    var dueText by remember { mutableStateOf(ps.dueInr.toString()) }
    var waived by remember { mutableStateOf(ps.isWaived) }
    AlertDialog(
      onDismissRequest = { dueEditMember = null },
      title = { Text("Set Due • ${ps.memberName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = dueText, onValueChange = { dueText = it }, label = { Text("Amount Due (₹)") })
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = waived, onCheckedChange = { waived = it })
            Text("Mark as Waived")
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSetParticipantDue(ps.memberId, ps.memberName, dueText.toIntOrNull() ?: 0, waived)
            dueEditMember = null
          },
        ) { Text("Save Due") }
      },
      dismissButton = { TextButton(onClick = { dueEditMember = null }) { Text("Cancel") } },
    )
  }

  if (showRecordManualDialog) {
    var selectedMember by remember { mutableStateOf(tour.members.firstOrNull()) }
    var amtText by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    var method by remember { mutableStateOf(PaymentMethod.UPI) }
    var notes by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showRecordManualDialog = false },
      title = { Text("Record External Payment") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Participant", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tour.members) { m ->
              FilterChip(selected = selectedMember?.id == m.id, onClick = { selectedMember = m }, label = { Text(m.name.substringBefore(" ")) })
            }
          }
          OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text("Amount Received (₹)") })
          OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Payment Date (yyyy-MM-dd)") })
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(PaymentMethod.entries) { pm ->
              FilterChip(selected = method == pm, onClick = { method = pm }, label = { Text(pm.label) })
            }
          }
          OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Reference / Notes") })
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val m = selectedMember
            val amt = amtText.toIntOrNull() ?: 0
            if (m != null && amt > 0) {
              onRecordManualPayment(m.id, m.name, amt, dateIso, method, notes)
              showRecordManualDialog = false
            }
          },
        ) { Text("Record Receipt") }
      },
      dismissButton = { TextButton(onClick = { showRecordManualDialog = false }) { Text("Cancel") } },
    )
  }

  voidTargetPayment?.let { rec ->
    var reason by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { voidTargetPayment = null },
      title = { Text("Audited Void • ₹${rec.amountInr}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Voiding marks this entry as reversed while preserving audit history.", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Void Reason *") })
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (reason.isNotBlank()) {
              onVoidManualPayment(rec.id, reason)
              voidTargetPayment = null
            }
          },
        ) { Text("Confirm Void") }
      },
      dismissButton = { TextButton(onClick = { voidTargetPayment = null }) { Text("Cancel") } },
    )
  }

  showEntryDialog?.let { defaultType ->
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var entryType by remember { mutableStateOf(defaultType) }
    var expCat by remember { mutableStateOf(ExpenseCategory.FOOD) }
    var selectedMemberId by remember { mutableStateOf(tour.members.firstOrNull()?.id ?: "u_admin") }
    var syncPersonal by remember { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { showEntryDialog = null },
      title = { Text(if (defaultType == LedgerEntryType.CONTRIBUTION) "Add Pool Fund" else "Record Expense") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Description") })
          OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (₹)") })
          if (defaultType != LedgerEntryType.CONTRIBUTION) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              FilterChip(selected = entryType == LedgerEntryType.FUND_EXPENSE, onClick = { entryType = LedgerEntryType.FUND_EXPENSE }, label = { Text("Pool Fund") })
              FilterChip(selected = entryType == LedgerEntryType.SELF_PAID, onClick = { entryType = LedgerEntryType.SELF_PAID }, label = { Text("Self Paid") })
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(ExpenseCategory.entries) { c ->
                FilterChip(selected = expCat == c, onClick = { expCat = c }, label = { Text(c.displayName) })
              }
            }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tour.members) { m ->
              FilterChip(selected = selectedMemberId == m.id, onClick = { selectedMemberId = m.id }, label = { Text(m.name.substringBefore(" ")) })
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = syncPersonal, onCheckedChange = { syncPersonal = it })
            Text("Sync to Personal Expense")
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val amt = amount.toIntOrNull() ?: 0
            if (amt > 0) {
              onAddTransaction(
                LedgerTransaction(
                  id = "tx_${UUID.randomUUID().toString().take(8)}",
                  title = title.ifBlank { entryType.displayName },
                  amountInr = amt,
                  type = entryType,
                  expenseCategory = expCat,
                  memberId = selectedMemberId,
                  timestampEpochMs = System.currentTimeMillis(),
                  syncToPersonalExpense = syncPersonal,
                )
              )
              showEntryDialog = null
            }
          },
        ) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showEntryDialog = null }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun LedgerKpi(label: String, amount: Int, masked: Boolean, modifier: Modifier) {
  Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(label, style = MaterialTheme.typography.labelSmall)
      CurrencyMaskText(amount, masked, style = MaterialTheme.typography.labelLarge)
    }
  }
}
