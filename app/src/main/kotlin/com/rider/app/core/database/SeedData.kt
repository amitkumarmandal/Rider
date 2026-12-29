package com.rider.app.core.database

import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.*
import java.time.DayOfWeek
import java.time.LocalDate

object SeedData {
  val users: List<RiderUser> = listOf(
    RiderUser(
      id = "u_admin",
      name = "Amit Deshmukh",
      email = "amit@riderclub.in",
      phone = "+91 98230 11223",
      role = UserRole.ADMIN,
      isSuperAdmin = true,
      status = RegistrationStatus.APPROVED,
      homeCity = "Pune",
      defaultBikeModel = "Royal Enfield Himalayan 450",
      defaultBikeReg = "MH12TR4501",
      emergencyContactName = "Meera Deshmukh",
      emergencyContactPhone = "+91 98230 99001",
      dlNumber = "MH1220180044123",
      dlExpiryIso = "2031-08-15",
      avatarColorHex = 0xFF0E7490,
    ),
    RiderUser(
      id = "u_leader",
      name = "Rohan Kulkarni",
      email = "rohan@riderclub.in",
      phone = "+91 98111 44556",
      role = UserRole.LEADER,
      status = RegistrationStatus.APPROVED,
      homeCity = "Pune",
      defaultBikeModel = "KTM 390 Adventure",
      defaultBikeReg = "MH14KT0390",
      emergencyContactName = "Suresh Kulkarni",
      emergencyContactPhone = "+91 98111 00112",
      dlNumber = "MH1420190088211",
      dlExpiryIso = "2029-11-20",
      avatarColorHex = 0xFFD97706,
    ),
    RiderUser(
      id = "u_sneha",
      name = "Sneha Nair",
      email = "sneha@riderclub.in",
      phone = "+91 97654 22334",
      role = UserRole.MEMBER,
      status = RegistrationStatus.APPROVED,
      homeCity = "Mumbai",
      defaultBikeModel = "Triumph Scrambler 400X",
      defaultBikeReg = "MH01SC4009",
      dlNumber = "MH0120200077102",
      dlExpiryIso = "2030-05-12",
      avatarColorHex = 0xFF7C3AED,
    ),
    RiderUser(
      id = "u_vikram",
      name = "Vikram Joshi",
      email = "vikram@riderclub.in",
      phone = "+91 98900 55667",
      role = UserRole.MEMBER,
      status = RegistrationStatus.APPROVED,
      homeCity = "Pune",
      dlNumber = "MH1220170033199",
      dlExpiryIso = "2026-01-10",
      avatarColorHex = 0xFF059669,
    ),
    RiderUser(
      id = "u_karan",
      name = "Karan Mehta",
      email = "karan.new@riderclub.in",
      phone = "+91 99220 77889",
      role = UserRole.MEMBER,
      status = RegistrationStatus.PENDING,
      homeCity = "Bengaluru",
      defaultBikeModel = "BMW G310 GS",
      defaultBikeReg = "KA03GS3100",
      avatarColorHex = 0xFFDC2626,
    ),
  )

  fun holidaysForYear(year: Int): List<RegionalHoliday> {
    // Include an explicit upcoming Thursday holiday dynamically so the Bridge-Day engine always demonstrates a Thu-Sun suggestion
    val today = LocalDate.now()
    var nextThursday = today.plusDays(10)
    while (nextThursday.dayOfWeek != DayOfWeek.THURSDAY) {
      nextThursday = nextThursday.plusDays(1)
    }
    return listOf(
      RegionalHoliday("h_rep_$year", "Republic Day", "$year-01-26", "IN-ALL", "Pan-India"),
      RegionalHoliday("h_netaji_$year", "Netaji Subhas Jayanti", "$year-01-23", "IN-WB", "Kolkata, West Bengal"),
      RegionalHoliday("h_shiv_$year", "Chhatrapati Shivaji Maharaj Jayanti", "$year-02-19", "IN-MH", "Maharashtra"),
      RegionalHoliday("h_holi_$year", "Holi (Dhulandi)", "$year-03-04", "IN-ALL", "Pan-India"),
      RegionalHoliday("h_ugadi_$year", "Ugadi / Gudi Padwa", "$year-03-19", "IN-MH", "Maharashtra"),
      RegionalHoliday("h_ugadi_ka_$year", "Ugadi", "$year-03-19", "IN-KA", "Karnataka"),
      RegionalHoliday("h_goodfri_$year", "Good Friday", "$year-04-03", "IN-ALL", "Pan-India"),
      RegionalHoliday("h_poila_$year", "Poila Boishakh (Bengali New Year)", "$year-04-15", "IN-WB", "Kolkata, West Bengal"),
      RegionalHoliday("h_mahaday_$year", "Maharashtra Day", "$year-05-01", "IN-MH", "Maharashtra"),
      RegionalHoliday("h_rabindra_$year", "Rabindra Jayanti", "$year-05-09", "IN-WB", "Kolkata, West Bengal"),
      RegionalHoliday("h_ind_$year", "Independence Day", "$year-08-15", "IN-ALL", "Pan-India"),
      RegionalHoliday("h_ganesh_$year", "Ganesh Chaturthi", "$year-09-14", "IN-MH", "Maharashtra"),
      RegionalHoliday("h_gandhi_$year", "Gandhi Jayanti", "$year-10-02", "IN-ALL", "Pan-India"),
      RegionalHoliday("h_durga_ashtami_$year", "Durga Puja Maha Ashtami", "$year-10-18", "IN-WB", "Kolkata, West Bengal"),
      RegionalHoliday("h_durga_navami_$year", "Durga Puja Maha Navami", "$year-10-19", "IN-WB", "Kolkata, West Bengal"),
      RegionalHoliday("h_dussehra_$year", "Dussehra", "$year-10-20", "IN-ALL", "Pan-India"),
      RegionalHoliday("h_rajyotsava_$year", "Karnataka Rajyotsava", "$year-11-01", "IN-KA", "Karnataka"),
      RegionalHoliday("h_gujarat_$year", "Gujarat Foundation Day", "$year-05-01", "IN-GJ", "Gujarat"),
      RegionalHoliday("h_rajasthan_$year", "Rajasthan Day", "$year-03-30", "IN-RJ", "Rajasthan"),
      RegionalHoliday("h_chhath_$year", "Chhath Puja", "$year-11-15", "IN-DL", "Delhi NCR"),
      RegionalHoliday("h_diwali_$year", "Diwali Laxmi Pujan", "$year-11-08", "IN-ALL", "Pan-India"),
      RegionalHoliday("h_kali_puja_$year", "Kali Puja", "$year-11-08", "IN-WB", "Kolkata, West Bengal"),
      RegionalHoliday("h_xmas_$year", "Christmas Day", "$year-12-25", "IN-ALL", "Pan-India"),
      RegionalHoliday("h_thu_bridge_wb", "Regional Festival (Thursday)", nextThursday.toString(), "IN-WB", "Kolkata, West Bengal"),
      RegionalHoliday("h_thu_bridge", "Regional Festival (Thursday)", nextThursday.toString(), "IN-MH", "Maharashtra"),
      RegionalHoliday("h_thu_bridge_ka", "Regional Festival (Thursday)", nextThursday.toString(), "IN-KA", "Karnataka"),
      RegionalHoliday("h_thu_bridge_dl", "Regional Festival (Thursday)", nextThursday.toString(), "IN-DL", "Delhi NCR"),
      RegionalHoliday("h_thu_bridge_gj", "Regional Festival (Thursday)", nextThursday.toString(), "IN-GJ", "Gujarat"),
      RegionalHoliday("h_thu_bridge_rj", "Regional Festival (Thursday)", nextThursday.toString(), "IN-RJ", "Rajasthan"),
    ).distinctBy { it.id }
  }

  fun initialTours(): List<Tour> {
    val now = System.currentTimeMillis()
    val today = LocalDate.now()

    val membersGoa = listOf(
      TourMember("u_admin", "Amit Deshmukh", "+91 98230 11223", MemberRole.LEADER, 6000, "trk_amit", true, "MH1220180044123", "2031-08-15", "POL-BAJ-9921", today.plusMonths(5).toString(), today.plusMonths(3).toString()),
      TourMember("u_leader", "Rohan Kulkarni", "+91 98111 44556", MemberRole.MEMBER, 6000, "trk_rohan", true, "MH1420190088211", "2029-11-20", "POL-ICICI-4410", today.plusDays(12).toString(), today.minusDays(4).toString()),
      TourMember("u_sneha", "Sneha Nair", "+91 97654 22334", MemberRole.MEMBER, 5000, "trk_sneha", true, "MH0120200077102", "2030-05-12", "POL-HDFC-8812", today.plusMonths(8).toString(), today.plusMonths(2).toString()),
      TourMember("u_vikram", "Vikram Joshi", "+91 98900 55667", MemberRole.MEMBER, 5000, "trk_vikram", false, "MH1220170033199", today.plusDays(20).toString(), "POL-TATA-3321", today.plusMonths(4).toString(), today.plusDays(8).toString()),
    )

    val goaActiveBase = Tour(
      id = "tour_goa_active",
      title = "Konkan & Goa Throttle Run",
      origin = "Pune",
      destination = "Goa",
      originLat = 18.5204,
      originLng = 73.8567,
      destinationLat = 15.2993,
      destinationLng = 74.1240,
      theme = TourTheme.BEACH,
      tripStyle = TripStyle.ADVENTURE_RIDE,
      status = TourStatus.ACTIVE,
      isOfficialRegistered = true,
      startDateIso = today.plusDays(1).toString(),
      endDateIso = today.plusDays(4).toString(),
      capacity = 4,
      roomCount = 2,
      transitMode = TransitMode.BIKE,
      travelClass = "Touring Group",
      boardingPoint = "Chandni Chowk Bypass, Pune",
      viaStops = listOf("Satara", "Kolhapur", "Amboli Ghat"),
      isRoundTrip = true,
      localCommute = LocalCommuteType.RENTAL_BIKE,
      bikePauseEveryKm = 80,
      bikeRestMinutes = 20,
      motorcycleCount = 3,
      bikeAssignments = listOf(
        BikeAssignment("b1", "MH12TR4501", "RE Himalayan 450", "u_admin", "u_vikram"),
        BikeAssignment("b2", "MH14KT0390", "KTM 390 Adventure", "u_leader", null),
        BikeAssignment("b3", "MH01SC4009", "Triumph Scrambler 400X", "u_sneha", null),
      ),
      lodgingCategory = LodgingCategory.RESORT_HOTEL,
      preferredHotelName = "Palolem Cliffside Resort",
      lodgingBookingStatus = BookingStatus.CONFIRMED,
      roomType = RoomType.AC_DELUXE,
      mealPlan = MealPlan.CP,
      nightlyRateInr = 4500,
      dietaryPreference = DietaryPreference.NON_VEG,
      diningStyle = DiningStyle.MID_RANGE_CAFE,
      dailyMealBudgetPerPersonInr = 1200,
      weatherSummary = "29°C Coastal Breeze",
      coverGradientStartHex = 0xFF0E7490,
      coverGradientEndHex = 0xFFF59E0B,
      members = membersGoa,
      ledger = listOf(
        LedgerTransaction("l1", "Initial Pool - Amit", 6000, LedgerEntryType.CONTRIBUTION, ExpenseCategory.OTHER, "u_admin", timestampEpochMs = now - 86400_000L * 2),
        LedgerTransaction("l2", "Initial Pool - Rohan", 6000, LedgerEntryType.CONTRIBUTION, ExpenseCategory.OTHER, "u_leader", timestampEpochMs = now - 86400_000L * 2),
        LedgerTransaction("l3", "Initial Pool - Sneha", 5000, LedgerEntryType.CONTRIBUTION, ExpenseCategory.OTHER, "u_sneha", timestampEpochMs = now - 86400_000L * 2),
        LedgerTransaction("l4", "Initial Pool - Vikram", 5000, LedgerEntryType.CONTRIBUTION, ExpenseCategory.OTHER, "u_vikram", timestampEpochMs = now - 86400_000L * 2),
        LedgerTransaction("l5", "Resort Advance Deposit", 9000, LedgerEntryType.FUND_EXPENSE, ExpenseCategory.LODGING, "u_admin", timestampEpochMs = now - 86400_000L),
        LedgerTransaction("l6", "Amboli Breakfast & Chai", 1840, LedgerEntryType.SELF_PAID, ExpenseCategory.FOOD, "u_leader", timestampEpochMs = now - 43200_000L, syncToPersonalExpense = true),
        LedgerTransaction("l7", "Toll & Fuel Top-up", 2400, LedgerEntryType.FUND_EXPENSE, ExpenseCategory.TRAVEL, "u_admin", timestampEpochMs = now - 21600_000L),
      ),
      cloudShare = CloudShareConfig(
        shareId = "RDR-GOA-2026",
        liveSharingEnabled = true,
        expiryHours = 48,
        expiresAtEpochMs = now + 48 * 3600_000L,
      ),
      createdAtEpochMs = now - 86400_000L * 7,
      updatedAtEpochMs = now,
    )
    val goaActive = TourPlanningEngine.generateOrRefinePlan(goaActiveBase, useAiEnrichment = true).copy(
      hotels = listOf(
        HotelStay("h1", "Palolem Cliffside Resort", LodgingCategory.RESORT_HOTEL, RoomType.AC_DELUXE, 2, 3, 4500, MealPlan.CP, "South Goa", 15.0100, 74.0230, BookingStatus.CONFIRMED),
      ),
    )

    val udaipurPlannedBase = Tour(
      id = "tour_udaipur_plan",
      title = "Udaipur Lakes & Heritage Escape",
      origin = "Mumbai",
      destination = "Udaipur",
      originLat = 19.0760,
      originLng = 72.8777,
      destinationLat = 24.5854,
      destinationLng = 73.7125,
      theme = TourTheme.HISTORIC,
      tripStyle = TripStyle.FAMILY_VACATION,
      status = TourStatus.PLANNING,
      isOfficialRegistered = true,
      startDateIso = today.plusDays(24).toString(),
      endDateIso = today.plusDays(27).toString(),
      capacity = 6,
      roomCount = 3,
      transitMode = TransitMode.TRAIN,
      travelClass = "2A AC",
      boardingPoint = "Bandra Terminus (BDTS)",
      viaStops = listOf("Vadodara", "Ahmedabad"),
      isRoundTrip = true,
      localCommute = LocalCommuteType.AUTO_CAB,
      lodgingCategory = LodgingCategory.LUXURY_HERITAGE,
      preferredHotelName = "Lake Pichola Haveli",
      lodgingBookingStatus = BookingStatus.NOT_BOOKED,
      roomType = RoomType.SUITE,
      mealPlan = MealPlan.MAP,
      nightlyRateInr = 7800,
      dietaryPreference = DietaryPreference.VEG,
      diningStyle = DiningStyle.FINE_DINING,
      dailyMealBudgetPerPersonInr = 1800,
      weatherSummary = "24°C Pleasant",
      coverGradientStartHex = 0xFF7C3AED,
      coverGradientEndHex = 0xFFEC4899,
      members = membersGoa.take(3),
      tickets = listOf(
        TicketBooking("t1", TransitMode.TRAIN, "Western Railway", "12995 Bandra–Udaipur SF", "PNR4829104812", "2A AC", "Bandra Terminus", "Platform 4", "https://www.irctc.co.in", listOf("Amit: A1-19", "Rohan: A1-20", "Sneha: A1-22")),
      ),
      createdAtEpochMs = now - 86400_000L * 4,
      updatedAtEpochMs = now - 3600_000L,
    )
    val udaipurPlanned = TourPlanningEngine.generateOrRefinePlan(udaipurPlannedBase, useAiEnrichment = true)

    val lonavalaCompletedBase = Tour(
      id = "tour_lonavala_done",
      title = "Sahyadri Monsoon Misty Ride",
      origin = "Pune",
      destination = "Lonavala",
      originLat = 18.5204,
      originLng = 73.8567,
      destinationLat = 18.7557,
      destinationLng = 73.4091,
      theme = TourTheme.MOUNTAIN,
      tripStyle = TripStyle.WEEKEND_GETAWAY,
      status = TourStatus.COMPLETED,
      isOfficialRegistered = true,
      startDateIso = today.minusDays(38).toString(),
      endDateIso = today.minusDays(36).toString(),
      capacity = 4,
      roomCount = 2,
      transitMode = TransitMode.BIKE,
      travelClass = "Cruiser / Adventure",
      lodgingCategory = LodgingCategory.HOMESTAY,
      preferredHotelName = "Pawna Lake Wooden Chalet",
      lodgingBookingStatus = BookingStatus.CONFIRMED,
      mealPlan = MealPlan.AP,
      nightlyRateInr = 2600,
      weatherSummary = "21°C Misty",
      coverGradientStartHex = 0xFF065F46,
      coverGradientEndHex = 0xFF10B981,
      members = membersGoa,
      createdAtEpochMs = now - 86400_000L * 45,
      updatedAtEpochMs = now - 86400_000L * 35,
    )
    val lonavalaCompleted = TourPlanningEngine.generateOrRefinePlan(lonavalaCompletedBase, useAiEnrichment = false)

    val spitiUpcomingBase = Tour(
      id = "tour_spiti_upcoming",
      title = "Spiti High-Altitude Circuit",
      origin = "Delhi",
      destination = "Spiti Valley",
      originLat = 28.6139,
      originLng = 77.2090,
      destinationLat = 32.2461,
      destinationLng = 78.0349,
      theme = TourTheme.CAMPING,
      tripStyle = TripStyle.ADVENTURE_RIDE,
      status = TourStatus.PLANNING,
      isOfficialRegistered = false,
      startDateIso = today.plusMonths(3).toString(),
      endDateIso = today.plusMonths(3).plusDays(7).toString(),
      capacity = 8,
      roomCount = 4,
      transitMode = TransitMode.BIKE,
      travelClass = "Adventure Tourer",
      lodgingCategory = LodgingCategory.CAMP_TENT,
      preferredHotelName = "Chandratal Base Camp",
      lodgingBookingStatus = BookingStatus.RESERVED,
      roomType = RoomType.TENT,
      mealPlan = MealPlan.MAP,
      nightlyRateInr = 1800,
      weatherSummary = "11°C Crisp Alpine",
      coverGradientStartHex = 0xFF1E3A8A,
      coverGradientEndHex = 0xFF38BDF8,
      members = membersGoa.take(2),
      createdAtEpochMs = now - 86400_000L * 2,
      updatedAtEpochMs = now - 7200_000L,
    )
    val spitiUpcoming = TourPlanningEngine.generateOrRefinePlan(spitiUpcomingBase, useAiEnrichment = true)

    return listOf(goaActive, udaipurPlanned, lonavalaCompleted, spitiUpcoming)
  }

  fun initialPolls(): List<TourPoll> {
    val now = System.currentTimeMillis()
    val today = LocalDate.now()
    return listOf(
      TourPoll(
        id = "poll_1",
        title = "Next Club Mega Ride — Vote Destination",
        description = "Pick our upcoming 4-day long-weekend ride. Comment with route suggestions and tag riders!",
        createdById = "u_admin",
        createdByName = "Amit Deshmukh",
        voteMode = PollVoteMode.TOUR_CHOICE,
        deadlineIso = today.plusDays(6).toString(),
        options = listOf(
          PollTourOption("opt_gokarna", "Gokarna Coastal Cliff Ride", "Pune", "Gokarna", listOf("Om Beach", "Mirjan Fort", "Yana Caves"), 4, 540, 8800, "${today.plusDays(20)} → ${today.plusDays(23)}"),
          PollTourOption("opt_hampi", "Hampi Boulder & Heritage Run", "Pune", "Hampi", listOf("Virupaksha Temple", "Vittala Chariot", "Sanapur Lake"), 4, 490, 7400, "${today.plusDays(20)} → ${today.plusDays(23)}"),
        ),
        votes = listOf(
          PollVote("u_admin", "Amit Deshmukh", listOf("opt_gokarna"), VoteResponse.YES, "Coastal sunset ride sounds ideal", now - 3600_000L * 5),
          PollVote("u_leader", "Rohan Kulkarni", listOf("opt_gokarna"), VoteResponse.YES, "NH48 + Karwar stretch is smooth", now - 3600_000L * 3),
          PollVote("u_sneha", "Sneha Nair", listOf("opt_hampi"), VoteResponse.MAYBE, "Interested in Hampi sunrise", now - 3600_000L * 2),
        ),
        comments = listOf(
          PollComment("c1", "u_leader", "Rohan Kulkarni", "@Sneha Nair check out the Mirjan Fort detour on the Gokarna route — super scenic!", listOf("u_sneha"), listOf("Sneha Nair"), now - 3600_000L * 2),
          PollComment("c2", "u_sneha", "Sneha Nair", "Good call @Rohan Kulkarni! Let's check ferry timings too.", listOf("u_leader"), listOf("Rohan Kulkarni"), now - 3600_000L),
        ),
        createdAtEpochMs = now - 86400_000L,
      ),
      TourPoll(
        id = "poll_2",
        title = "Early Morning Flag-off Time Poll (Goa Run)",
        description = "Confirm 05:30 AM Chandni Chowk assembly?",
        createdById = "u_admin",
        createdByName = "Amit Deshmukh",
        voteMode = PollVoteMode.YES_NO_MAYBE,
        deadlineIso = today.plusDays(1).toString(),
        options = listOf(
          PollTourOption("opt_flagoff", "05:30 AM Sharp Roll-out", "Pune", "Goa", listOf("Katraj Tunnel", "Amboli Breakfast Halt"), 4, 460, 11500, "${today.plusDays(1)} → ${today.plusDays(4)}"),
        ),
        votes = listOf(
          PollVote("u_admin", "Amit Deshmukh", listOf("opt_flagoff"), VoteResponse.YES, "Beats Satara traffic", now - 7200_000L),
          PollVote("u_vikram", "Vikram Joshi", listOf("opt_flagoff"), VoteResponse.YES, "Ready!", now - 3600_000L),
        ),
        comments = emptyList(),
        createdAtEpochMs = now - 43200_000L,
      ),
    )
  }

  fun initialMediaFolders(): List<MediaFolder> {
    val now = System.currentTimeMillis()
    return listOf(
      MediaFolder("mf_goa_amit", "tour_goa_active", "Konkan & Goa Throttle Run", "u_admin", "Amit Deshmukh", "/RiderMedia/KonkanGoa/Amit_Deshmukh", MediaStorageProviderType.GOOGLE_DRIVE, "u_admin", now - 86400_000L),
      MediaFolder("mf_goa_rohan", "tour_goa_active", "Konkan & Goa Throttle Run", "u_leader", "Rohan Kulkarni", "/RiderMedia/KonkanGoa/Rohan_Kulkarni", MediaStorageProviderType.GOOGLE_DRIVE, "u_admin", now - 86400_000L),
      MediaFolder("mf_lon_all", "tour_lonavala_done", "Sahyadri Monsoon Misty Ride", "u_sneha", "Sneha Nair", "/RiderMedia/SahyadriMonsoon/Sneha_Nair", MediaStorageProviderType.GOOGLE_DRIVE, "u_admin", now - 86400_000L * 35),
    )
  }

  fun initialMediaItems(): List<MediaItem> {
    val now = System.currentTimeMillis()
    return listOf(
      MediaItem("mi_1", "tour_goa_active", "Konkan & Goa Throttle Run", "mf_goa_amit", "u_admin", "Amit Deshmukh", "amboli_ghat_dawn.jpg", locationLabel = "Amboli Ghat Viewpoint", caption = "First mist stop after Kolhapur", isVideo = false, sizeBytes = 2_450_000L, providerType = MediaStorageProviderType.GOOGLE_DRIVE, accentColorHex = 0xFF0E7490, createdAtEpochMs = now - 14400_000L),
      MediaItem("mi_2", "tour_goa_active", "Konkan & Goa Throttle Run", "mf_goa_rohan", "u_leader", "Rohan Kulkarni", "chapora_ridge_drone.mp4", locationLabel = "Chapora Fort Cliff", caption = "Coastal convoy drone sweep", isVideo = true, sizeBytes = 14_800_000L, providerType = MediaStorageProviderType.GOOGLE_DRIVE, accentColorHex = 0xFFD97706, createdAtEpochMs = now - 10800_000L),
      MediaItem("mi_3", "tour_lonavala_done", "Sahyadri Monsoon Misty Ride", "mf_lon_all", "u_sneha", "Sneha Nair", "pawna_sunset_lineup.jpg", locationLabel = "Pawna Lake Ridge", caption = "4 bikes parked overlooking Pawna", isVideo = false, sizeBytes = 3_120_000L, providerType = MediaStorageProviderType.GOOGLE_DRIVE, accentColorHex = 0xFF059669, createdAtEpochMs = now - 86400_000L * 36),
      MediaItem("mi_4", "tour_lonavala_done", "Sahyadri Monsoon Misty Ride", "mf_lon_all", "u_sneha", "Sneha Nair", "tigers_leap_fog.jpg", locationLabel = "Tiger's Leap", caption = "Monsoon clouds rolling up the valley", isVideo = false, sizeBytes = 1_980_000L, providerType = MediaStorageProviderType.GOOGLE_DRIVE, accentColorHex = 0xFF4F46E5, createdAtEpochMs = now - 86400_000L * 36),
    )
  }
}
