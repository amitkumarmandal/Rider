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

  @Test
  fun groupPermissions_enforcesSuperAdminVsGroupAdminVsMemberBoundaries() {
    val superAdmin = RiderUser("u1", "Super", "s@r.in", "1", role = UserRole.ADMIN, isSuperAdmin = true)
    val groupAdmin = RiderUser("u2", "GAdmin", "g@r.in", "2", role = UserRole.LEADER, isSuperAdmin = false)
    val member = RiderUser("u3", "Mem", "m@r.in", "3", role = UserRole.MEMBER, isSuperAdmin = false)
    val group = RiderGroup(
      id = "grp1",
      name = "Kolkata Riders",
      description = "East Hub",
      assignedAdminId = "u2",
      assignedAdminName = "GAdmin",
      adminIds = listOf("u2", "u4"),
      adminNames = listOf("GAdmin", "CoAdmin"),
      namedDatabaseId = "rider-kolkata",
      memberIds = listOf("u2", "u3", "u4"),
    )
    val coAdmin = RiderUser("u4", "CoAdmin", "c@r.in", "4", role = UserRole.LEADER, isSuperAdmin = false)

    assertTrue(GroupPermissions.canCreateOrDisableGroup(superAdmin))
    assertFalse(GroupPermissions.canCreateOrDisableGroup(groupAdmin))
    assertFalse(GroupPermissions.canCreateOrDisableGroup(member))

    // Super Admin cannot initiate DB setup for a group assigned to other Group Admins; both Group Admins can
    assertFalse(GroupPermissions.canInitiateDatabaseSetup(superAdmin, group))
    assertTrue(GroupPermissions.canInitiateDatabaseSetup(groupAdmin, group))
    assertTrue(GroupPermissions.canInitiateDatabaseSetup(coAdmin, group))
    assertFalse(GroupPermissions.canInitiateDatabaseSetup(member, group))

    assertEquals(GroupRole.SUPER_ADMIN, GroupPermissions.effectiveRole(superAdmin, group))
    assertEquals(GroupRole.GROUP_ADMIN, GroupPermissions.effectiveRole(groupAdmin, group))
    assertEquals(GroupRole.GROUP_ADMIN, GroupPermissions.effectiveRole(coAdmin, group))
    assertEquals(GroupRole.MEMBER, GroupPermissions.effectiveRole(member, group))
  }

  @Test
  fun smartCalendar_handlesLeapYearFifthSaturdayOddSaturdayAndOverrides() {
    // 2028 is a leap year; Feb 29 2028 is a Tuesday
    val leapHoliday = RegionalHoliday("h_leap", "Leap Day Fest", "2028-02-29", "IN-WB", "Kolkata")
    val leapWindows = SmartCalendarEngine.findSmartWindows(
      holidays = listOf(leapHoliday),
      regionCode = "IN-WB",
      schedule = WorkSchedule.FIVE_DAY,
      paidLeaveQuota = 2,
      departureCity = "Kolkata",
      year = 2028,
    )
    assertTrue(leapWindows.any { it.startDateIso <= "2028-02-29" && it.endDateIso >= "2028-02-29" })

    // May 2026: May 2 (1st Sat), May 9 (2nd Sat), May 16 (3rd Sat), May 23 (4th Sat), May 30 (5th Sat)
    assertTrue(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 5, 2), WorkSchedule.ODD_SATURDAY))
    assertFalse(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 5, 9), WorkSchedule.ODD_SATURDAY))
    assertTrue(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 5, 16), WorkSchedule.ODD_SATURDAY))
    assertFalse(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 5, 30), WorkSchedule.ALT_SATURDAY))
    assertFalse(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 5, 30), WorkSchedule.ODD_SATURDAY))

    // Custom off days (Friday + Sunday)
    val customOffs = setOf(java.time.DayOfWeek.FRIDAY, java.time.DayOfWeek.SUNDAY)
    assertTrue(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 5, 1), WorkSchedule.CUSTOM, customOffs))
    assertFalse(SmartCalendarEngine.isScheduledOffDay(LocalDate.of(2026, 5, 2), WorkSchedule.CUSTOM, customOffs))

    // Overlapping regional + office override on same date
    val base = RegionalHoliday("h1", "Pooja", "2026-10-19", "IN-WB", "Kolkata")
    val overrideHol = RegionalHoliday("h2", "Pooja", "2026-10-19", "IN-WB", "Office Override")
    val combined = SmartCalendarEngine.findSmartWindows(
      holidays = listOf(base),
      regionCode = "IN-WB",
      schedule = WorkSchedule.FIVE_DAY,
      paidLeaveQuota = 2,
      departureCity = "Kolkata",
      year = 2026,
      officeOverrideHolidays = listOf(overrideHol),
    )
    assertTrue(combined.isNotEmpty())
  }

  @Test
  fun pollRules_enforcesSingleChoiceVoteChangeAndClosedStates() {
    val opts = listOf(
      PollTourOption("o1", "Digha", "Kolkata", "Digha", listOf("Beach"), 2, 180, 5000, "2026-05-01"),
      PollTourOption("o2", "Darjeeling", "Kolkata", "Darjeeling", listOf("Hills"), 4, 600, 10000, "2026-05-01"),
    )
    val singlePoll = TourPoll(
      id = "p1",
      title = "May Ride",
      description = "Pick one",
      createdById = "u_admin",
      createdByName = "Amit",
      deadlineIso = "2026-04-25",
      allowMultipleChoices = false,
      allowVoteChanges = false,
      options = opts,
      createdAtEpochMs = 1L,
    )

    // Multi-option selection rejected on single-choice poll
    val multiErr = PollRules.validateAndRecordVote(singlePoll, "u1", "Rohan", listOf("o1", "o2"), VoteResponse.YES, "")
    assertTrue(multiErr.isFailure)

    // First valid single vote succeeds
    val voted = PollRules.validateAndRecordVote(singlePoll, "u1", "Rohan", listOf("o1"), VoteResponse.YES, "In!").getOrThrow()
    assertEquals(1, voted.votes.size)

    // Changing vote rejected when allowVoteChanges == false
    val lockedErr = PollRules.validateAndRecordVote(voted, "u1", "Rohan", listOf("o2"), VoteResponse.MAYBE, "")
    assertTrue(lockedErr.isFailure)

    // When allowVoteChanges == true, vote replaces existing user vote cleanly
    val changeable = voted.copy(allowVoteChanges = true)
    val updated = PollRules.validateAndRecordVote(changeable, "u1", "Rohan", listOf("o2"), VoteResponse.YES, "Changed").getOrThrow()
    assertEquals(1, updated.votes.size)
    assertEquals(listOf("o2"), updated.votes.first().selectedOptionIds)

    // Closed poll rejects votes
    val closedErr = PollRules.validateAndRecordVote(updated.copy(isClosed = true), "u2", "Sneha", listOf("o1"), VoteResponse.YES, "")
    assertTrue(closedErr.isFailure)
  }

  @Test
  fun tourLifecycle_preventsDuplicatesOverCapacityAndRespectsAcceptance() {
    val base = Tour(
      id = "t_cap",
      title = "Capacity Test",
      origin = "Kolkata",
      destination = "Digha",
      startDateIso = "2026-06-01",
      endDateIso = "2026-06-03",
      capacity = 2,
      status = TourStatus.REGISTERED,
      members = listOf(TourMember("u1", "Amit", role = MemberRole.LEADER)),
    )

    // Duplicate rejected
    val dup = TourLifecycleRules.addParticipant(base, TourMember("u1", "Amit"))
    assertTrue(dup.isFailure)

    // Adding second member succeeds
    val withTwo = TourLifecycleRules.addParticipant(
      base,
      TourMember("u2", "Rohan", acceptanceStatus = ParticipantAcceptanceStatus.INVITED),
    ).getOrThrow()
    assertEquals(2, withTwo.members.size)

    // Adding third member exceeds capacity=2 -> rejected
    val overCap = TourLifecycleRules.addParticipant(withTwo, TourMember("u3", "Sneha"))
    assertTrue(overCap.isFailure)

    // Acceptance transition
    val accepted = TourLifecycleRules.updateParticipantAcceptance(withTwo, "u2", ParticipantAcceptanceStatus.ACCEPTED)
    assertEquals(ParticipantAcceptanceStatus.ACCEPTED, accepted.members.first { it.id == "u2" }.acceptanceStatus)

    // Read-only lifecycle lock check
    assertTrue(TourLifecycleRules.isReadOnly(TourStatus.CLOSED))
    assertTrue(TourLifecycleRules.isReadOnly(TourStatus.COMPLETED))
    assertFalse(TourLifecycleRules.isReadOnly(TourStatus.READY))
  }

  @Test
  fun manualPayment_tracksPartialBalancesAuditedVoidsAndMemberPrivacy() {
    val members = listOf(
      TourMember("u1", "Amit", role = MemberRole.LEADER),
      TourMember("u2", "Rohan"),
      TourMember("u3", "Sneha"),
    )
    val dues = listOf(
      ParticipantDueConfig("u1", "Amit", 4000, isWaived = false),
      ParticipantDueConfig("u2", "Rohan", 4000, isWaived = false),
      ParticipantDueConfig("u3", "Sneha", 4000, isWaived = true),
    )
    val p1 = ManualPaymentRecord("mp1", "u2", "Rohan", 1500, "2026-06-01", PaymentMethod.UPI, "Part 1", "u1", "Amit", 10L)
    val p2 = ManualPaymentRecord("mp2", "u2", "Rohan", 2500, "2026-06-02", PaymentMethod.CASH, "Part 2", "u1", "Amit", 20L)
    val tour = Tour(
      id = "t_pay",
      title = "Payment Test",
      origin = "Kolkata",
      destination = "Digha",
      startDateIso = "2026-06-10",
      endDateIso = "2026-06-12",
      members = members,
      participantDues = dues,
      manualPayments = listOf(p1, p2),
    )

    // Full payment -> PAID
    val adminSummaries = ManualPaymentEngine.visibleMemberSummaries(tour, viewerId = "u1", isGroupAdmin = true)
    assertEquals(3, adminSummaries.size)
    assertEquals(ParticipantDueStatus.PAID, adminSummaries.first { it.memberId == "u2" }.status)
    assertEquals(ParticipantDueStatus.WAIVED, adminSummaries.first { it.memberId == "u3" }.status)

    // Audited void on mp2 -> balance restored to 2500 & status PARTIALLY_PAID, voided record preserved
    val voidedList = ManualPaymentEngine.voidPayment(tour.manualPayments, "mp2", "Duplicate entry", "Amit").getOrThrow()
    val tourAfterVoid = tour.copy(manualPayments = voidedList)
    val rohanAfterVoid = ManualPaymentEngine.visibleMemberSummaries(tourAfterVoid, viewerId = "u2", isGroupAdmin = false)
    assertEquals(1, rohanAfterVoid.size) // Member sees ONLY own summary!
    assertEquals(1500, rohanAfterVoid.first().paidInr)
    assertEquals(2500, rohanAfterVoid.first().balanceInr)
    assertEquals(ParticipantDueStatus.PARTIALLY_PAID, rohanAfterVoid.first().status)

    // Member payment list privacy: u1 has 0 payments, u2 has 2 records
    assertTrue(ManualPaymentEngine.visiblePayments(tourAfterVoid, viewerId = "u1", isGroupAdmin = false).isEmpty())
    assertEquals(2, ManualPaymentEngine.visiblePayments(tourAfterVoid, viewerId = "u2", isGroupAdmin = false).size)
  }

  @Test
  fun chatModeration_enforcesBlockedUsersKeywordsAndGroupIsolation() {
    val member = RiderUser("u2", "Rohan", "r@r.in", "2", role = UserRole.MEMBER)
    val baseMod = ChatModerationConfig(
      chatEnabled = true,
      blockedUserIds = listOf("u_blocked"),
      blockedKeywords = listOf("spam", "scam"),
      keywordAction = KeywordModerationAction.BLOCK_MESSAGE,
    )

    // Blocked user rejected
    val blockedSender = member.copy(id = "u_blocked")
    val resUser = ChatModerationEngine.evaluateAndBuildMessage(
      groupId = "grp_kolkata", roomId = "club_lounge", roomTitle = "Club Lounge",
      sender = blockedSender, isGroupAdmin = false, rawText = "Hello",
      mentionedNames = emptyList(), replyTo = null, moderation = baseMod,
    )
    assertTrue(resUser is ChatSendResult.Rejected)

    // Keyword BLOCK_MESSAGE rejected
    val resKwBlock = ChatModerationEngine.evaluateAndBuildMessage(
      groupId = "grp_kolkata", roomId = "club_lounge", roomTitle = "Club Lounge",
      sender = member, isGroupAdmin = false, rawText = "Join this SPAM link",
      mentionedNames = emptyList(), replyTo = null, moderation = baseMod,
    )
    assertTrue(resKwBlock is ChatSendResult.Rejected)

    // Keyword MASK_KEYWORDS masks with ***
    val maskMod = baseMod.copy(keywordAction = KeywordModerationAction.MASK_KEYWORDS)
    val resMask = ChatModerationEngine.evaluateAndBuildMessage(
      groupId = "grp_kolkata", roomId = "club_lounge", roomTitle = "Club Lounge",
      sender = member, isGroupAdmin = false, rawText = "Avoid scam offers",
      mentionedNames = emptyList(), replyTo = null, moderation = maskMod,
    )
    assertTrue(resMask is ChatSendResult.Sent)
    val maskedMsg = (resMask as ChatSendResult.Sent).message
    assertTrue(maskedMsg.isFlagged)
    assertEquals("Avoid *** offers", maskedMsg.text)

    // Cross-group isolation: Kolkata message never leaks into Deccan group
    val otherGroupMsg = maskedMsg.copy(id = "m_other", groupId = "grp_deccan")
    val kolkataFeed = ChatModerationEngine.filterMessagesForGroupAndRoom(listOf(maskedMsg, otherGroupMsg), "grp_kolkata", "club_lounge")
    assertEquals(1, kolkataFeed.size)
    assertEquals("grp_kolkata", kolkataFeed.first().groupId)
  }

  @Test
  fun liveRideTelemetry_respectsOptInStaleThresholdAndEndedTours() {
    val now = 1_000_000L
    assertFalse(LiveRideTelemetryRules.isBeaconStale(now - 15_000L, now))
    assertTrue(LiveRideTelemetryRules.isBeaconStale(now - 90_000L, now))
    assertTrue(LiveRideTelemetryRules.isBeaconStale(0L, now))

    val activeTour = Tour(
      id = "t_live",
      title = "Live Ride",
      origin = "Kolkata",
      destination = "Digha",
      startDateIso = "2026-06-01",
      endDateIso = "2026-06-03",
      status = TourStatus.ACTIVE,
      members = listOf(
        TourMember("u1", "Amit", isLocationOptedIn = true),
        TourMember("u2", "Rohan", isLocationOptedIn = false),
      ),
    )
    val beacons = listOf(
      LiveRiderBeacon("u1", "Amit", 22.5, 88.3, updatedAtEpochMs = now - 10_000L),
      LiveRiderBeacon("u2", "Rohan", 22.4, 88.2, updatedAtEpochMs = now - 10_000L),
      LiveRiderBeacon("u_outsider", "Stranger", 22.3, 88.1, updatedAtEpochMs = now - 10_000L),
    )
    val visible = LiveRideTelemetryRules.filterOptedInParticipantBeacons(activeTour, beacons)
    assertEquals(1, visible.size)
    assertEquals("u1", visible.first().memberId)

    // Ended tour stops showing live beacons
    val endedVisible = LiveRideTelemetryRules.filterOptedInParticipantBeacons(activeTour.copy(status = TourStatus.COMPLETED), beacons)
    assertTrue(endedVisible.isEmpty())
  }

  @Test
  fun groupAdminRules_allowsAddAndDeleteWhileEnforcingAtLeastOneAdmin() {
    val superAdmin = RiderUser("u_super", "Super", "s@r.in", "1", role = UserRole.ADMIN, isSuperAdmin = true)
    val admin1 = RiderUser("u_a1", "Amit", "a1@r.in", "2", role = UserRole.ADMIN)
    val admin2 = RiderUser("u_a2", "Rohan", "a2@r.in", "3", role = UserRole.MEMBER)
    val member = RiderUser("u_m1", "Sneha", "m1@r.in", "4", role = UserRole.MEMBER)

    val group = RiderGroup(
      id = "grp_1",
      name = "Kolkata Riders",
      description = "Test",
      assignedAdminId = admin1.id,
      assignedAdminName = admin1.name,
      adminIds = listOf(admin1.id),
      adminNames = listOf(admin1.name),
      namedDatabaseId = "rider-kolkata",
      memberIds = listOf(admin1.id),
    )

    // Non-Super Admin cannot add or remove Group Admin
    assertTrue(GroupAdminRules.addAdmin(member, group, admin2).isFailure)
    assertTrue(GroupAdminRules.removeAdmin(admin1, group, admin1.id).isFailure)

    // Cannot remove the last remaining Group Admin
    val lastErr = GroupAdminRules.removeAdmin(superAdmin, group, admin1.id)
    assertTrue(lastErr.isFailure)

    // Super Admin adds second Group Admin
    val withTwo = GroupAdminRules.addAdmin(superAdmin, group, admin2).getOrThrow()
    assertEquals(listOf(admin1.id, admin2.id), withTwo.allAdminIds())
    assertTrue(admin2.id in withTwo.memberIds)

    // Super Admin deletes primary admin -> remaining admin promoted cleanly
    val afterDelete = GroupAdminRules.removeAdmin(superAdmin, withTwo, admin1.id).getOrThrow()
    assertEquals(listOf(admin2.id), afterDelete.allAdminIds())
    assertEquals(admin2.id, afterDelete.assignedAdminId)
    assertEquals(admin2.name, afterDelete.assignedAdminName)

    // Deleting the remaining single admin is still blocked
    assertTrue(GroupAdminRules.removeAdmin(superAdmin, afterDelete, admin2.id).isFailure)
  }

  @Test
  fun googleServicesJsonParser_extractsDynamicGroupCredentials() {
    val sample = """
      {
        "project_info": {
          "project_id": "rider-kolkata-group",
          "firebase_url": "https://rider-kolkata-group-default-rtdb.asia-southeast1.firebasedatabase.app",
          "storage_bucket": "rider-kolkata-group.firebasestorage.app"
        },
        "client": [
          {
            "client_info": {
              "mobilesdk_app_id": "1:999888777:android:abc123def456",
              "android_client_info": { "package_name": "com.rider.app" }
            },
            "api_key": [{ "current_key": "AIzaSyTestGroupKey123" }]
          }
        ]
      }
    """.trimIndent()

    val parsed = com.rider.app.core.database.GoogleServicesJsonParser.parse(sample).getOrThrow()
    assertEquals("rider-kolkata-group", parsed.projectId)
    assertEquals("1:999888777:android:abc123def456", parsed.appId)
    assertEquals("AIzaSyTestGroupKey123", parsed.apiKey)
    assertEquals("https://rider-kolkata-group-default-rtdb.asia-southeast1.firebasedatabase.app", parsed.realtimeDbUrl)
    assertEquals("rider-kolkata-group.firebasestorage.app", parsed.storageBucket)

    assertTrue(com.rider.app.core.database.GoogleServicesJsonParser.parse("{}").isFailure)
  }

  @Test
  fun groupPermissions_superAdminRequiresExplicitGroupAdminAssignment() {
    val superAdmin = RiderUser("u_super", "Super", "s@r.in", "7278767163", role = UserRole.MEMBER, isSuperAdmin = true)
    val otherAdmin = RiderUser("u_a1", "Amit", "a@r.in", "9800000001", role = UserRole.ADMIN)
    val groupWithoutSuper = RiderGroup(
      id = "g1",
      name = "G1",
      description = "D",
      assignedAdminId = otherAdmin.id,
      assignedAdminName = otherAdmin.name,
      adminIds = listOf(otherAdmin.id),
      adminNames = listOf(otherAdmin.name),
      namedDatabaseId = "db1",
    )
    assertFalse(GroupPermissions.isGroupAdmin(superAdmin, groupWithoutSuper))
    assertFalse(GroupPermissions.hasAnyGroupAdminAccess(superAdmin, listOf(groupWithoutSuper)))
    assertEquals(GroupRole.SUPER_ADMIN, GroupPermissions.effectiveRole(superAdmin, groupWithoutSuper))

    val groupWithSuper = groupWithoutSuper.copy(adminIds = listOf(otherAdmin.id, superAdmin.id))
    assertTrue(GroupPermissions.isGroupAdmin(superAdmin, groupWithSuper))
    assertTrue(GroupPermissions.hasAnyGroupAdminAccess(superAdmin, listOf(groupWithSuper)))
    assertEquals(GroupRole.GROUP_ADMIN, GroupPermissions.effectiveRole(superAdmin, groupWithSuper))
  }

  @Test
  fun computeBudgetSummary_dividesByActualMembersWhenNonEmpty() {
    val tour = Tour(
      id = "t_pax",
      title = "Budget Split",
      origin = "Kolkata",
      destination = "Digha",
      startDateIso = "2026-06-01",
      endDateIso = "2026-06-03",
      capacity = 10,
      members = listOf(
        TourMember("u1", "Amit", role = MemberRole.LEADER),
        TourMember("u2", "Rohan"),
      ),
      travelLegs = listOf(TravelLeg("l1", "Kolkata", "Digha", TransitMode.CAR, fareInr = 4000, isIncluded = true)),
      hotels = listOf(HotelStay("h1", "Hotel", nights = 2, nightlyRateInr = 2000, roomCount = 1, isIncluded = true)),
    )
    val summary = TourPlanningEngine.computeBudgetSummary(tour)
    assertEquals(8000, summary.travelInr + summary.lodgingInr)
    assertEquals(summary.totalInr / 2, summary.perPersonInr)
  }

  @Test
  fun groupPermissions_perGroupIsolation_enforcesGroupSpecificAdminList() {
    val adminA = RiderUser("u_a1", "Admin A", "a@r.in", "9800000001", role = UserRole.ADMIN)
    val groupA = RiderGroup(
      id = "g_a",
      name = "Group A",
      description = "Alpha",
      assignedAdminId = adminA.id,
      assignedAdminName = adminA.name,
      adminIds = listOf(adminA.id),
      adminNames = listOf(adminA.name),
      namedDatabaseId = "db_a",
    )
    val groupB = RiderGroup(
      id = "g_b",
      name = "Group B",
      description = "Beta",
      assignedAdminId = "u_other",
      assignedAdminName = "Other Admin",
      adminIds = listOf("u_other"),
      adminNames = listOf("Other Admin"),
      namedDatabaseId = "db_b",
    )
    assertTrue(GroupPermissions.isGroupAdmin(adminA, groupA))
    assertFalse(GroupPermissions.isGroupAdmin(adminA, groupB))
    assertTrue(GroupPermissions.hasAnyGroupAdminAccess(adminA, listOf(groupA, groupB)))
    assertFalse(GroupPermissions.hasAnyGroupAdminAccess(adminA, listOf(groupB)))
  }

  @Test
  fun chatModeration_enforcesSlowModeAndLongestFirstMasking() {
    val sender = RiderUser("u_m1", "Rohan", "r@r.in", "9800000002", role = UserRole.MEMBER)
    val mod = ChatModerationConfig(
      chatEnabled = true,
      slowModeSeconds = 15,
      blockedKeywords = listOf("bad", "badword"),
      keywordAction = com.rider.app.core.model.KeywordModerationAction.MASK_KEYWORDS,
    )
    val (masked, flagged) = com.rider.app.core.domain.ChatModerationEngine
      .moderateTextOnly("hello badword and bad", isGroupAdmin = false, moderation = mod)
      .getOrThrow()
    assertTrue(flagged)
    assertEquals("hello *** and ***", masked)

    val rejected = com.rider.app.core.domain.ChatModerationEngine.evaluateAndBuildMessage(
      groupId = "g1",
      roomId = "r1",
      roomTitle = "Club Lounge",
      sender = sender,
      isGroupAdmin = false,
      rawText = "Testing slow mode",
      mentionedNames = emptyList(),
      replyTo = null,
      moderation = mod,
      nowEpochMs = 20_000L,
      lastSenderMessageEpochMs = 10_000L,
    )
    assertTrue(rejected is com.rider.app.core.model.ChatSendResult.Rejected)

    val allowed = com.rider.app.core.domain.ChatModerationEngine.evaluateAndBuildMessage(
      groupId = "g1",
      roomId = "r1",
      roomTitle = "Club Lounge",
      sender = sender,
      isGroupAdmin = false,
      rawText = "Testing after cooldown",
      mentionedNames = emptyList(),
      replyTo = null,
      moderation = mod,
      nowEpochMs = 30_000L,
      lastSenderMessageEpochMs = 10_000L,
    )
    assertTrue(allowed is com.rider.app.core.model.ChatSendResult.Sent)
  }

  @Test
  fun manualPaymentEngine_voidPayment_rejectsBlankReasonAndVoidsWithReason() {
    val rec = com.rider.app.core.model.ManualPaymentRecord(
      id = "p1",
      memberId = "u1",
      memberName = "Ayan",
      amountInr = 1500,
      paymentDateIso = "2026-05-01",
      method = com.rider.app.core.model.PaymentMethod.UPI,
      notes = "",
      recordedById = "u_admin",
      recordedByName = "Admin",
      timestampEpochMs = 1000L,
    )
    val rejected = com.rider.app.core.domain.ManualPaymentEngine.voidPayment(
      payments = listOf(rec),
      paymentId = "p1",
      reason = "   ",
      voidedByName = "Admin",
    )
    assertTrue(rejected.isFailure)

    val voidedList = com.rider.app.core.domain.ManualPaymentEngine.voidPayment(
      payments = listOf(rec),
      paymentId = "p1",
      reason = "Duplicate entry",
      voidedByName = "Admin",
      nowEpochMs = 5000L,
    ).getOrThrow()
    assertTrue(voidedList.first().isVoided)
    assertEquals("Duplicate entry", voidedList.first().voidReason)
    assertEquals(5000L, voidedList.first().voidedAtEpochMs)
  }

  @Test
  fun ledgerSettlementEngine_excludesDeclinedMembersWithNoActivity() {
    val members = listOf(
      TourMember("m1", "Amit", role = MemberRole.LEADER, acceptanceStatus = com.rider.app.core.model.ParticipantAcceptanceStatus.ACCEPTED),
      TourMember("m2", "Rohan", role = MemberRole.MEMBER, acceptanceStatus = com.rider.app.core.model.ParticipantAcceptanceStatus.ACCEPTED),
      TourMember("m3", "Vikram", role = MemberRole.MEMBER, acceptanceStatus = com.rider.app.core.model.ParticipantAcceptanceStatus.DECLINED),
    )
    val txs = listOf(
      com.rider.app.core.model.LedgerTransaction(
        id = "tx1",
        title = "Group Fund",
        amountInr = 3000,
        type = com.rider.app.core.model.LedgerEntryType.CONTRIBUTION,
        memberId = "m1",
        timestampEpochMs = 1000L,
      ),
      com.rider.app.core.model.LedgerTransaction(
        id = "tx2",
        title = "Highway Fuel",
        amountInr = 3000,
        type = com.rider.app.core.model.LedgerEntryType.FUND_EXPENSE,
        expenseCategory = com.rider.app.core.model.ExpenseCategory.TRAVEL,
        memberId = "m1",
        timestampEpochMs = 2000L,
      ),
    )
    val summary = LedgerSettlementEngine.calculate(members, txs)
    assertEquals(2, summary.memberBalances.size)
    assertEquals(1500, summary.memberBalances.first().equalShareInr)
    assertFalse(summary.memberBalances.any { it.memberId == "m3" })
  }
}
