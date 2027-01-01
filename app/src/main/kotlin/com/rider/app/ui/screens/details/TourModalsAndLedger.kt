package com.rider.app.ui.screens.details

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.core.domain.BalanceStatus
import com.rider.app.core.domain.LedgerSettlementEngine
import com.rider.app.core.domain.ManualPaymentEngine
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.*
import com.rider.app.core.platform.ShareExportOptions
import com.rider.app.core.platform.ShareIntents
import com.rider.app.core.platform.TourPdfExporter
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.CurrencyMaskText
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderTeal
import java.util.UUID

@Composable
private fun modalFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = ChampagneGlassTokens.GoldAccent,
  unfocusedBorderColor = ChampagneGlassTokens.GoldBorder,
  focusedLabelColor = ChampagneGlassTokens.BronzeGold,
  unfocusedLabelColor = ChampagneGlassTokens.MutedSlate,
  focusedContainerColor = Color.White,
  unfocusedContainerColor = Color.White.copy(alpha = 0.85f),
  focusedTextColor = ChampagneGlassTokens.HeadingDark,
  unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
)

@Composable
private fun modalChipColors() = FilterChipDefaults.filterChipColors(
  selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
  selectedLabelColor = ChampagneGlassTokens.BronzeGold,
  containerColor = ChampagneGlassTokens.CardBgStrong,
  labelColor = ChampagneGlassTokens.MutedSlate,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourShareDetailsSheet(
  tour: Tour,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var opts by remember { mutableStateOf(ShareExportOptions()) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = ChampagneGlassTokens.BgTop,
    scrimColor = ChampagneGlassTokens.HeadingDark.copy(alpha = 0.30f),
  ) {
    Column(
      modifier = Modifier.navigationBarsPadding().padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Share Tour Details & Voucher", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
      Text("Choose which of the 7 sections to include in A4 PDF & WhatsApp export:", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)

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
                colors = CheckboxDefaults.colors(checkedColor = ChampagneGlassTokens.GoldAccent),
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
              Text(label, style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.HeadingDark)
            }
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = {
            val file = TourPdfExporter.exportA4Voucher(context, tour, opts)
            TourPdfExporter.sharePdfFile(context, file, tour.title)
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
          ),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("PDF", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
          onClick = {
            val imgFile = TourPdfExporter.exportSummaryImage(context, tour, opts)
            TourPdfExporter.shareImageFile(context, imgFile, tour.title)
          },
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.Image, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("JPEG", color = ChampagneGlassTokens.HeadingDark, fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
          onClick = {
            val formatted = ShareIntents.formatTourShareText(tour, opts, includeLiveTrackerUrl = true)
            ShareIntents.shareFormattedToWhatsApp(context, formatted)
          },
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Default.Share, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("WhatsApp", color = ChampagneGlassTokens.HeadingDark, fontWeight = FontWeight.SemiBold)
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

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = ChampagneGlassTokens.BgTop,
    scrimColor = ChampagneGlassTokens.HeadingDark.copy(alpha = 0.30f),
  ) {
    LazyColumn(
      modifier = Modifier.navigationBarsPadding().padding(horizontal = 20.dp),
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text("Cloud Sharing Hub & Privacy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
        Text("Share ID: ${cfg.shareId} • Synced to Cloud Hub", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
      }
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text("Tour Live Sharing", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
            Text("Publishes live GPS beacons & web invite", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate)
          }
          Switch(
            checked = cfg.liveSharingEnabled,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ChampagneGlassTokens.GoldAccent),
            onCheckedChange = { on ->
              val exp = cfg.expiryHours?.let { System.currentTimeMillis() + it * 3600_000L }
              onUpdateCloudShare(cfg.copy(liveSharingEnabled = on, expiresAtEpochMs = exp))
            },
          )
        }
      }
      item {
        Text("Auto-Expiry Link Timer", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          val timers = listOf(6 to "6h", 12 to "12h", 24 to "24h", 48 to "48h", 72 to "72h", 168 to "7d")
          items(timers) { (hrs, label) ->
            val sel = cfg.expiryHours == hrs
            FilterChip(
              selected = sel,
              colors = modalChipColors(),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = sel,
                borderColor = ChampagneGlassTokens.GoldBorder,
                selectedBorderColor = ChampagneGlassTokens.GoldAccent,
              ),
              onClick = {
                onUpdateCloudShare(cfg.copy(expiryHours = hrs, expiresAtEpochMs = System.currentTimeMillis() + hrs * 3600_000L))
              },
              label = { Text(label) },
            )
          }
        }
      }
      item {
        Text("Web Visibility Controls (7 Toggles)", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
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
            Text(label, color = ChampagneGlassTokens.HeadingDark)
            Switch(
              checked = checked,
              colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ChampagneGlassTokens.GoldAccent),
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

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = ChampagneGlassTokens.BgTop,
    scrimColor = ChampagneGlassTokens.HeadingDark.copy(alpha = 0.30f),
  ) {
    LazyColumn(
      modifier = Modifier.navigationBarsPadding().padding(horizontal = 18.dp),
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
            Text("Shared Expense & Ledger", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Pool Balance: ", color = ChampagneGlassTokens.MutedSlate)
              CurrencyMaskText(summary.poolBalanceInr, isMasked, color = ChampagneGlassTokens.BronzeGold)
            }
          }
          IconButton(onClick = { isMasked = !isMasked }) {
            Icon(if (isMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Privacy Mask", tint = ChampagneGlassTokens.BronzeGold)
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
              colors = SegmentedButtonDefaults.colors(
                activeContainerColor = ChampagneGlassTokens.AmberPillBg,
                activeContentColor = ChampagneGlassTokens.BronzeGold,
                activeBorderColor = ChampagneGlassTokens.GoldAccent,
                inactiveContainerColor = Color.White.copy(alpha = 0.85f),
                inactiveContentColor = ChampagneGlassTokens.MutedSlate,
                inactiveBorderColor = ChampagneGlassTokens.GoldBorder,
              ),
            ) { Text(label, maxLines = 1) }
          }
        }
      }

      if (isGroupAdmin && !isReadOnly && subTab in 1..3) {
        item {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = { showEntryDialog = LedgerEntryType.FUND_EXPENSE },
              colors = ButtonDefaults.buttonColors(
                containerColor = ChampagneGlassTokens.GoldAccent,
                contentColor = ChampagneGlassTokens.HeadingDark,
              ),
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.weight(1f),
            ) { Text("Pay Expense", fontWeight = FontWeight.Bold) }
            OutlinedButton(
              onClick = { showEntryDialog = LedgerEntryType.CONTRIBUTION },
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.weight(1f),
            ) { Text("Add Fund", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold) }
          }
        }
      }

      when (subTab) {
        0 -> {
          item {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color.White.copy(alpha = 0.85f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = if (isGroupAdmin) {
                  "External Payments Only (Cash / UPI / Bank Transfer). Admin defines dues and records receipts; corrections use audited voids."
                } else {
                  "Showing your personal tour dues and externally recorded receipts only."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ChampagneGlassTokens.MutedSlate,
                modifier = Modifier.padding(10.dp),
              )
            }
          }

          if (isGroupAdmin && !isReadOnly && tour.members.isNotEmpty()) {
            item {
              Button(
                onClick = { showRecordManualDialog = true },
                colors = ButtonDefaults.buttonColors(
                  containerColor = ChampagneGlassTokens.GoldAccent,
                  contentColor = ChampagneGlassTokens.HeadingDark,
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Default.Payments, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Record External Payment", fontWeight = FontWeight.Bold)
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
            OutlinedCard(
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
              colors = CardDefaults.outlinedCardColors(containerColor = Color.White.copy(alpha = 0.85f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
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
                if (isGroupAdmin && !isReadOnly) {
                  IconButton(onClick = { onDeleteTransaction(tx.id) }) { Icon(Icons.Default.Delete, null, tint = RiderCrimson) }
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
              OutlinedCard(
                border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White.copy(alpha = 0.85f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text("${tr.fromMemberName} → ${tr.toMemberName}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                    CurrencyMaskText(tr.amountInr, isMasked, color = ChampagneGlassTokens.BronzeGold)
                  }
                  if (isGroupAdmin && !isReadOnly) {
                    Button(
                      colors = ButtonDefaults.buttonColors(
                        containerColor = ChampagneGlassTokens.GoldAccent,
                        contentColor = ChampagneGlassTokens.HeadingDark,
                      ),
                      shape = RoundedCornerShape(999.dp),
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
                          ),
                        )
                      },
                    ) { Text("Mark Settled", fontWeight = FontWeight.Bold) }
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
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Set Due • ${ps.memberName}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = dueText,
            onValueChange = { dueText = it.filter(Char::isDigit) },
            label = { Text("Amount Due (₹)") },
            colors = modalFieldColors(),
            shape = RoundedCornerShape(14.dp),
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = waived,
              colors = CheckboxDefaults.colors(checkedColor = ChampagneGlassTokens.GoldAccent),
              onCheckedChange = { waived = it },
            )
            Text("Mark as Waived", color = ChampagneGlassTokens.HeadingDark)
          }
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            onSetParticipantDue(ps.memberId, ps.memberName, dueText.toIntOrNull() ?: 0, waived)
            dueEditMember = null
          },
        ) { Text("Save Due", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { dueEditMember = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showRecordManualDialog) {
    var selectedMember by remember { mutableStateOf(tour.members.firstOrNull()) }
    var amtText by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    var method by remember { mutableStateOf(PaymentMethod.UPI) }
    var notes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { showRecordManualDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Record External Payment", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Participant", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tour.members) { m ->
              val sel = selectedMember?.id == m.id
              FilterChip(
                selected = sel,
                colors = modalChipColors(),
                onClick = { selectedMember = m },
                label = { Text(m.name.substringBefore(" ")) },
              )
            }
          }
          OutlinedTextField(value = amtText, onValueChange = { amtText = it.filter(Char::isDigit); err = null }, label = { Text("Amount Received (₹)") }, colors = modalFieldColors(), shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Payment Date (yyyy-MM-dd)") }, colors = modalFieldColors(), shape = RoundedCornerShape(14.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(PaymentMethod.entries) { pm ->
              FilterChip(selected = method == pm, colors = modalChipColors(), onClick = { method = pm }, label = { Text(pm.label) })
            }
          }
          OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Reference / Notes") }, colors = modalFieldColors(), shape = RoundedCornerShape(14.dp))
          err?.let { Text(it, color = RiderCrimson, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold) }
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            val m = selectedMember
            val amt = amtText.toIntOrNull() ?: 0
            if (m == null) {
              err = "Select a participant."
            } else if (amt <= 0) {
              err = "Enter an amount greater than ₹0."
            } else {
              onRecordManualPayment(m.id, m.name, amt, dateIso, method, notes)
              showRecordManualDialog = false
            }
          },
        ) { Text("Record Receipt", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showRecordManualDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  voidTargetPayment?.let { rec ->
    var reason by remember { mutableStateOf("") }
    var voidErr by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { voidTargetPayment = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Audited Void • ₹${rec.amountInr}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Voiding marks this entry as reversed while preserving audit history.", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
          OutlinedTextField(value = reason, onValueChange = { reason = it; voidErr = null }, label = { Text("Void Reason *") }, colors = modalFieldColors(), shape = RoundedCornerShape(14.dp))
          voidErr?.let { Text(it, color = RiderCrimson, style = MaterialTheme.typography.labelSmall) }
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = RiderCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            if (reason.isBlank()) {
              voidErr = "Please provide a void reason."
            } else {
              onVoidManualPayment(rec.id, reason.trim())
              voidTargetPayment = null
            }
          },
        ) { Text("Confirm Void", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { voidTargetPayment = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  showEntryDialog?.let { defaultType ->
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var entryType by remember { mutableStateOf(defaultType) }
    var expCat by remember { mutableStateOf(ExpenseCategory.FOOD) }
    var selectedMemberId by remember { mutableStateOf(tour.members.firstOrNull()?.id ?: "u_admin") }
    var syncPersonal by remember { mutableStateOf(false) }
    var entryErr by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { showEntryDialog = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text(if (defaultType == LedgerEntryType.CONTRIBUTION) "Add Pool Fund" else "Record Expense", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Description") }, colors = modalFieldColors(), shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit); entryErr = null }, label = { Text("Amount (₹)") }, colors = modalFieldColors(), shape = RoundedCornerShape(14.dp))
          if (defaultType != LedgerEntryType.CONTRIBUTION) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              FilterChip(selected = entryType == LedgerEntryType.FUND_EXPENSE, colors = modalChipColors(), onClick = { entryType = LedgerEntryType.FUND_EXPENSE }, label = { Text("Pool Fund") })
              FilterChip(selected = entryType == LedgerEntryType.SELF_PAID, colors = modalChipColors(), onClick = { entryType = LedgerEntryType.SELF_PAID }, label = { Text("Self Paid") })
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(ExpenseCategory.entries) { c ->
                FilterChip(selected = expCat == c, colors = modalChipColors(), onClick = { expCat = c }, label = { Text(c.displayName) })
              }
            }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tour.members) { m ->
              FilterChip(selected = selectedMemberId == m.id, colors = modalChipColors(), onClick = { selectedMemberId = m.id }, label = { Text(m.name.substringBefore(" ")) })
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = syncPersonal,
              colors = CheckboxDefaults.colors(checkedColor = ChampagneGlassTokens.GoldAccent),
              onCheckedChange = { syncPersonal = it },
            )
            Text("Sync to Personal Expense", color = ChampagneGlassTokens.HeadingDark)
          }
          entryErr?.let { Text(it, color = RiderCrimson, style = MaterialTheme.typography.labelSmall) }
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            val amt = amount.toIntOrNull() ?: 0
            if (amt <= 0) {
              entryErr = "Enter an amount greater than ₹0."
            } else {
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
                ),
              )
              showEntryDialog = null
            }
          },
        ) { Text("Save", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showEntryDialog = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }
}

@Composable
private fun LedgerKpi(label: String, amount: Int, masked: Boolean, modifier: Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = Color.White.copy(alpha = 0.85f),
    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
  ) {
    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(label, style = MaterialTheme.typography.labelSmall)
      CurrencyMaskText(amount, masked, style = MaterialTheme.typography.labelLarge)
    }
  }
}

/**
 * Planned vs. Actual Budget Comparison Modal with Expense Donut Chart
 * matching my-planner's `TourBudgetDialog`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourBudgetComparisonSheet(
  tour: Tour,
  onDismiss: () -> Unit,
) {
  val planned = remember(tour) { TourPlanningEngine.computeBudgetSummary(tour) }
  val (days, _) = remember(tour.startDateIso, tour.endDateIso) {
    TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
  }
  val actualSpendTx = remember(tour.ledger) {
    tour.ledger.filter { it.type == LedgerEntryType.FUND_EXPENSE || it.type == LedgerEntryType.SELF_PAID }
  }
  val actualTravel = actualSpendTx.filter { it.expenseCategory == ExpenseCategory.TRAVEL }.sumOf { it.amountInr }
  val actualLodging = actualSpendTx.filter { it.expenseCategory == ExpenseCategory.LODGING }.sumOf { it.amountInr }
  val actualFood = actualSpendTx.filter { it.expenseCategory == ExpenseCategory.FOOD }.sumOf { it.amountInr }
  val actualOther = actualSpendTx.filter { it.expenseCategory == ExpenseCategory.OTHER }.sumOf { it.amountInr }
  val totalActual = actualTravel + actualLodging + actualFood + actualOther
  val pax = tour.members.size.coerceAtLeast(tour.capacity).coerceAtLeast(1)

  val slices = listOf(
    Triple("Travel", planned.travelInr, RiderTeal),
    Triple("Lodging", planned.lodgingInr, ChampagneGlassTokens.BronzeGold),
    Triple("Food", planned.foodInr, RiderAmber),
    Triple("Other", planned.otherInr, RiderEmerald),
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = ChampagneGlassTokens.BgTop,
    scrimColor = ChampagneGlassTokens.HeadingDark.copy(alpha = 0.30f),
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp),
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text("Budget vs. Actual Analytics", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
        Text("${tour.title} • ${days}D • $pax Riders", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(120.dp)) {
              val sum = planned.totalInr.coerceAtLeast(1).toFloat()
              var startAngle = -90f
              slices.forEach { (_, amount, color) ->
                val sweep = (amount / sum) * 360f
                if (sweep > 0f) {
                  drawArc(
                    color = color,
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Butt),
                  )
                  startAngle += sweep
                }
              }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("Planned", style = MaterialTheme.typography.labelSmall)
              Text("₹${planned.totalInr}", fontWeight = FontWeight.Bold)
            }
          }

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LedgerKpi("Actual Spent", totalActual, masked = false, modifier = Modifier.fillMaxWidth())
            LedgerKpi("Est. Per Member", planned.perPersonInr, masked = false, modifier = Modifier.fillMaxWidth())
            LedgerKpi("Est. Per Day", (planned.totalInr / days.coerceAtLeast(1)), masked = false, modifier = Modifier.fillMaxWidth())
          }
        }
      }

      val categories = listOf(
        Triple("Travel & Transit", planned.travelInr to actualTravel, RiderTeal),
        Triple("Hotel & Lodging", planned.lodgingInr to actualLodging, ChampagneGlassTokens.BronzeGold),
        Triple("Food & Dining", planned.foodInr to actualFood, RiderAmber),
        Triple("Other & Permits", planned.otherInr to actualOther, RiderEmerald),
      )
      items(categories) { (label, pair, color) ->
        val (est, act) = pair
        val ratio = if (est > 0) (act.toFloat() / est.toFloat()).coerceIn(0f, 1.5f) else 0f
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color.White.copy(alpha = 0.85f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(label, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              Text("Planned ₹$est • Actual ₹$act", style = MaterialTheme.typography.bodySmall, color = color, fontWeight = FontWeight.SemiBold)
            }
            LinearProgressIndicator(
              progress = { ratio.coerceIn(0f, 1f) },
              color = if (act > est && est > 0) RiderCrimson else color,
              modifier = Modifier.fillMaxWidth().height(8.dp),
            )
          }
        }
      }
    }
  }
}
