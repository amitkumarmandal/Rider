package com.rider.app

import com.rider.app.core.database.*
import com.rider.app.core.domain.*
import com.rider.app.core.model.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class RiderEnginesTest {

  @Test
  fun smartCalendar_detectsThursdayHolidayFridayBridgeToSunday() {
    // 2026-04-02 is a Thursday
    val thursdayHoliday = RegionalHoliday(
      id = "h_test",
      name = "Regional Holiday",
      dateIso = "2026-04-02",
      regionCode = "IN-MH",
      regionName = "Maharashtra",
    )
    val windows = SmartCalendarEngine.findSmartWindows(
      holidays = listOf(thursdayHoliday),
      regionCode = "IN-MH",
      schedule = WorkSchedule.FIVE_DAY,
      paidLeaveQuota = 5,
      departureCity = "Pune",
      year = 2026,
    )
    val bridge = windows.firstOrNull {
      it.type == WindowType.BRIDGE_DAY &&
        it.startDateIso == "2026-04-02" &&
        it.endDateIso == "2026-04-05"
    }
    assertNotNull("Expected Thu-Sun bridge window", bridge)
    assertEquals(4, bridge!!.totalDays)
    assertEquals(1, bridge.leaveDaysRequired)
    assertEquals(listOf("2026-04-03"), bridge.suggestedLeaveDatesIso)
  }

  @Test
  fun smartCalendar_altSaturdayScheduleMarksSecondAndFourthSaturdayOff() {
    // April 2026: Apr 4 (1st Sat), Apr 11 (2nd Sat), Apr 18 (3rd Sat), Apr 25 (4th Sat)
    assertFalse(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 4, 4), WorkSchedule.ALT_SATURDAY))
    assertTrue(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 4, 11), WorkSchedule.ALT_SATURDAY))
    assertFalse(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 4, 18), WorkSchedule.ALT_SATURDAY))
    assertTrue(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 4, 25), WorkSchedule.ALT_SATURDAY))
  }

  @Test
  fun tourPlanning_disablesFlightAndTrainWhenNoAirportOrRailLink() {
    val (flightOk, _) = TourPlanningEngine.isTransitModeAvailable(TransitMode.FLIGHT, "Pune", "Goa")
    assertTrue(flightOk)

    val (noAirportOk, reason) = TourPlanningEngine.isTransitModeAvailable(TransitMode.FLIGHT, "Pune", "Mahabaleshwar")
    assertFalse(noAirportOk)
    assertNotNull(reason)

    val (noRailOk, _) = TourPlanningEngine.isTransitModeAvailable(TransitMode.TRAIN, "Pune", "Mahabaleshwar")
    assertFalse(noRailOk)
  }

  @Test
  fun tourPlanning_deduplicatesDuplicateTitles() {
    val existing = listOf("Goa Throttle Expedition", "Goa Throttle Expedition (2)")
    val result = TourPlanningEngine.deduplicateTitle("Goa Throttle Expedition", existing)
    assertEquals("Goa Throttle Expedition (3)", result)
  }

  @Test
  fun tourPlanning_refinementPreservesUserModifiedHotels() {
    val customHotel = HotelStay(
      id = "h_custom",
      hotelName = "My Handpicked Cliff Villa",
      nightlyRateInr = 9999,
      nights = 2,
      roomCount = 2,
      isUserModified = true,
    )
    val base = Tour(
      id = "t1",
      title = "Goa Test",
      origin = "Pune",
      destination = "Goa",
      startDateIso = "2026-05-01",
      endDateIso = "2026-05-03",
      hotels = listOf(customHotel),
    )
    val refined = TourPlanningEngine.generateOrRefinePlan(base, useAiEnrichment = true, refinePrompt = "Lower Budget")
    assertEquals(1, refined.hotels.size)
    assertEquals("My Handpicked Cliff Villa", refined.hotels.first().hotelName)
    assertEquals(9999, refined.hotels.first().nightlyRateInr)
  }

  @Test
  fun ledgerSettlement_computesMinCashFlowTransfersCorrectly() {
    val members = listOf(
      TourMember("m1", "Amit"),
      TourMember("m2", "Rohan"),
      TourMember("m3", "Sneha"),
    )
    val txs = listOf(
      LedgerTransaction("c1", "Pool Amit", 3000, LedgerEntryType.CONTRIBUTION, ExpenseCategory.OTHER, "m1", timestampEpochMs = 1L),
      LedgerTransaction("c2", "Pool Rohan", 3000, LedgerEntryType.CONTRIBUTION, ExpenseCategory.OTHER, "m2", timestampEpochMs = 2L),
      LedgerTransaction("e1", "Hotel", 4500, LedgerEntryType.FUND_EXPENSE, ExpenseCategory.LODGING, "m1", timestampEpochMs = 3L),
      LedgerTransaction("s1", "Fuel Self", 1500, LedgerEntryType.SELF_PAID, ExpenseCategory.TRAVEL, "m1", timestampEpochMs = 4L),
    )
    // Total spend = 4500 + 1500 = 6000 -> equal share = 2000/member
    // Amit put 3000 + 1500 = 4500 -> +2500 SURPLUS
    // Rohan put 3000 -> +1000 SURPLUS
    // Sneha put 0 -> -2000 DEFICIT (Wait: pool balance remaining = 6000 - 4500 = 1500)
    val summary = LedgerSettlementEngine.calculate(members, txs)
    assertEquals(6000, summary.totalSpendInr)
    assertEquals(1500, summary.poolBalanceInr)
    assertEquals(2000, summary.memberBalances.first().equalShareInr)
    assertEquals(BalanceStatus.SURPLUS, summary.memberBalances.first { it.memberId == "m1" }.status)
    assertEquals(BalanceStatus.DEFICIT, summary.memberBalances.first { it.memberId == "m3" }.status)
    assertTrue(summary.suggestedTransfers.any { it.fromMemberId == "m3" && it.amountInr > 0 })
  }

  @Test
  fun localDbMigration_stagesFirestoreOutboxEntriesDeterministically() = runTest {
    val entry = LocalDbMigrationHelper.createOutboxEntry(
      collection = FirestoreCollections.TOURS,
      documentId = "tour_goa_active",
      operation = OutboxOperation.UPSERT,
      payloadJson = "{\"id\":\"tour_goa_active\"}",
      nowEpochMs = 123456L,
    )
    assertEquals("tours:tour_goa_active", entry.outboxKey)
    assertEquals(OutboxSyncState.PENDING_FIREBASE.name, entry.syncState)
    assertEquals("UPSERT", entry.operation)

    val port = LocalOnlyFirebaseSyncPort()
    assertFalse(port.isFirebaseConnected)
    val res = port.backfillAll(listOf(entry))
    assertTrue(res.isFailure)
  }
}
