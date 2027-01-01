package com.rider.app.core.platform

import android.util.LruCache
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.ActivityCategory
import com.rider.app.core.model.AiIntegrationConfig
import com.rider.app.core.model.AiProviderType
import com.rider.app.core.model.HotelStay
import com.rider.app.core.model.ItineraryActivity
import com.rider.app.core.model.MealItem
import com.rider.app.core.model.MealSlot
import com.rider.app.core.model.SightseeingSpot
import com.rider.app.core.model.Tour
import com.rider.app.core.model.TransitMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class TourHealthIssue(
  val id: String,
  val severity: HealthSeverity,
  val title: String,
  val detail: String,
  val targetTabIndex: Int,
)

enum class HealthSeverity {
  HIGH,
  MEDIUM,
  INFO,
}

object TourHealthDiagnosticEngine {
  fun checkTourHealth(tour: Tour): List<TourHealthIssue> {
    val issues = mutableListOf<TourHealthIssue>()
    val totalDays = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso).first

    if (tour.travelLegs.none { it.isIncluded }) {
      issues += TourHealthIssue(
        id = "h_legs",
        severity = HealthSeverity.HIGH,
        title = "No active travel legs",
        detail = "Add at least one outbound travel leg or transit ticket.",
        targetTabIndex = 1,
      )
    }
    if (tour.transitMode == TransitMode.BIKE && tour.bikeAssignments.isEmpty()) {
      issues += TourHealthIssue(
        id = "h_bikes",
        severity = HealthSeverity.HIGH,
        title = "Bikes not assigned",
        detail = "Assign rider & bike registrations for convoy compliance.",
        targetTabIndex = 2,
      )
    }
    if (tour.hotels.isEmpty() || tour.hotels.all { it.bookingStatus.name == "NOT_BOOKED" }) {
      issues += TourHealthIssue(
        id = "h_hotels",
        severity = HealthSeverity.MEDIUM,
        title = "Accommodation not confirmed",
        detail = "Confirm stay bookings or mark already-booked hotels.",
        targetTabIndex = 3,
      )
    }
    val coveredDays = tour.itinerary.filter { it.isIncluded }.map { it.dayNumber }.distinct().size
    if (coveredDays < totalDays) {
      issues += TourHealthIssue(
        id = "h_itin",
        severity = HealthSeverity.MEDIUM,
        title = "Incomplete day-wise itinerary",
        detail = "$coveredDays of $totalDays day(s) have planned activities.",
        targetTabIndex = 7,
      )
    }
    val missingGeoCount = tour.spots.count { it.isIncluded && it.lat == 0.0 && it.lng == 0.0 }
    if (missingGeoCount > 0) {
      issues += TourHealthIssue(
        id = "h_geo",
        severity = HealthSeverity.INFO,
        title = "$missingGeoCount sightseeing spot(s) missing GPS pin",
        detail = "Open Explore or Map to resolve coordinates for routing.",
        targetTabIndex = 5,
      )
    }
    if (tour.members.size < 2) {
      issues += TourHealthIssue(
        id = "h_members",
        severity = HealthSeverity.MEDIUM,
        title = "Convoy has fewer than 2 riders",
        detail = "Invite riding companions to split costs & track live convoy.",
        targetTabIndex = 9,
      )
    }
    val budget = TourPlanningEngine.computeBudgetSummary(tour)
    if (budget.totalInr <= 0) {
      issues += TourHealthIssue(
        id = "h_budget",
        severity = HealthSeverity.INFO,
        title = "Budget estimate is ₹0",
        detail = "Review lodging, food, and travel estimates in Expense Analytics.",
        targetTabIndex = 10,
      )
    }
    return issues
  }
}

object TourAiPlannerClient {
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private const val TIMEOUT_MS = 22_000
  private val adviceCache = LruCache<String, String>(40)

  suspend fun generateOrRefineWithAi(
    baseTour: Tour,
    refinePrompt: String?,
    aiConfig: AiIntegrationConfig,
    apiKeyProvider: (AiProviderType) -> String,
    tomTomKey: String = "",
    countrySet: String = "IN",
  ): Pair<Tour, String> = withContext(Dispatchers.IO) {
    // 1. Resolve real Origin & Destination coordinates first (TomTom / Nominatim)
    val resolvedOrigin = if (baseTour.originLat != 0.0 || baseTour.originLng != 0.0) {
      baseTour.originLat to baseTour.originLng
    } else {
      TourLocationAndRoutingClient.geocodePlace(baseTour.origin, countrySet, tomTomKey) ?: (0.0 to 0.0)
    }
    val resolvedDest = if (baseTour.destinationLat != 0.0 || baseTour.destinationLng != 0.0) {
      baseTour.destinationLat to baseTour.destinationLng
    } else {
      TourLocationAndRoutingClient.geocodePlace(baseTour.destination, countrySet, tomTomKey) ?: (0.0 to 0.0)
    }

    // 2. Fetch real road distance, ETA & live weather & destination POIs in parallel
    val (routeResult, realWeather, livePoiSpots, livePoiHotels) = coroutineScope {
      val routeDef = async {
        if ((resolvedOrigin.first != 0.0 || resolvedOrigin.second != 0.0) &&
          (resolvedDest.first != 0.0 || resolvedDest.second != 0.0)
        ) {
          val viaCoords = baseTour.viaStops.mapNotNull { stop ->
            TourLocationAndRoutingClient.geocodePlace(stop, countrySet, tomTomKey)
          }
          val waypoints = listOf(resolvedOrigin) + viaCoords + listOf(resolvedDest)
          TourLocationAndRoutingClient.calculateRoute(waypoints, baseTour.transitMode, tomTomKey)
        } else null
      }
      val weatherDef = async {
        TourLocationAndRoutingClient.fetchWeatherForecast(
          resolvedDest.first,
          resolvedDest.second,
          baseTour.startDateIso,
          baseTour.endDateIso,
        )
      }
      val spotsDef = async {
        TourLocationAndRoutingClient.searchPlacesNear(
          query = "${baseTour.destination} ${baseTour.theme.displayName}",
          nearLat = resolvedDest.first,
          nearLng = resolvedDest.second,
          isHotel = false,
          countrySet = countrySet,
          tomTomKey = tomTomKey,
        )
      }
      val hotelsDef = async {
        if (baseTour.preferredHotelName.isBlank()) {
          TourLocationAndRoutingClient.searchPlacesNear(
            query = "${baseTour.destination} ${baseTour.lodgingCategory.displayName}",
            nearLat = resolvedDest.first,
            nearLng = resolvedDest.second,
            isHotel = true,
            countrySet = countrySet,
            tomTomKey = tomTomKey,
          )
        } else emptyList()
      }
      listOf(routeDef.await(), weatherDef.await(), spotsDef.await(), hotelsDef.await())
    }

    @Suppress("UNCHECKED_CAST")
    val route = routeResult as? RouteGeometryResult
    val weatherText = (realWeather as? String).orEmpty()
    @Suppress("UNCHECKED_CAST")
    val nearbySpots = (livePoiSpots as? List<PlaceSuggestion>).orEmpty()
    @Suppress("UNCHECKED_CAST")
    val nearbyHotels = (livePoiHotels as? List<PlaceSuggestion>).orEmpty()

    val groundedBase = baseTour.copy(
      originLat = resolvedOrigin.first,
      originLng = resolvedOrigin.second,
      destinationLat = resolvedDest.first,
      destinationLng = resolvedDest.second,
      distanceKm = route?.distanceKm ?: baseTour.distanceKm,
      estimatedTransitMinutes = route?.durationMinutes ?: baseTour.estimatedTransitMinutes,
      weatherSummary = weatherText.ifBlank { baseTour.weatherSummary },
      preferredHotelName = baseTour.preferredHotelName.ifBlank { nearbyHotels.firstOrNull()?.title.orEmpty() },
    )

    val baseline = TourPlanningEngine.generateOrRefinePlan(
      draft = groundedBase,
      useAiEnrichment = true,
      refinePrompt = refinePrompt,
    ).let { plan ->
      // Replace catalog spots with live TomTom/Nominatim POI spots when available and not user-modified
      val lockedSpots = plan.spots.filter { it.isUserModified }
      val totalDays = TourPlanningEngine.computeDaysNights(plan.startDateIso, plan.endDateIso).first
      val updatedSpots = if (lockedSpots.isEmpty() && nearbySpots.isNotEmpty()) {
        nearbySpots.take(5).mapIndexed { idx, s ->
          SightseeingSpot(
            id = "poi_${UUID.randomUUID().toString().take(6)}_$idx",
            name = s.title,
            description = s.subtitle.take(90),
            rating = 4.5,
            ticketPriceInr = 0,
            assignedDay = ((idx % totalDays) + 1).coerceIn(1, totalDays),
            lat = s.lat,
            lng = s.lng,
          )
        }
      } else plan.spots
      val updatedHotels = if (plan.hotels.none { it.isUserModified } && nearbyHotels.isNotEmpty()) {
        val h = nearbyHotels.first()
        plan.hotels.mapIndexed { i, stay ->
          if (i == 0) stay.copy(hotelName = h.title, location = h.subtitle.ifBlank { plan.destination }, lat = h.lat, lng = h.lng)
          else stay
        }
      } else plan.hotels
      plan.copy(spots = updatedSpots, hotels = updatedHotels)
    }

    val candidateOrder = buildList {
      add(aiConfig.activeProvider)
      if (aiConfig.autoFallbackEnabled) {
        AiProviderType.entries.filter { it != aiConfig.activeProvider }.forEach { add(it) }
      }
    }.filter { apiKeyProvider(it).isNotBlank() }

    if (candidateOrder.isEmpty()) {
      val routeTag = route?.source ?: "Estimate"
      return@withContext baseline to "Built using live $routeTag route & location POIs (configure an AI key in Configuration -> AI for LLM itinerary enrichment)"
    }

    val days = TourPlanningEngine.computeDaysNights(baseline.startDateIso, baseline.endDateIso).first
    val prompt = buildString {
      appendLine("You are an expert motorcycle & group tour planner for India & Asia.")
      appendLine("Plan a real ${days}-day ${baseline.transitMode.displayName} tour from ${baseline.origin} to ${baseline.destination}.")
      appendLine("Road distance: ${baseline.distanceKm} km, Dates: ${baseline.startDateIso} to ${baseline.endDateIso}, Weather: ${baseline.weatherSummary.ifBlank { "check season" }}.")
      appendLine("Style: ${baseline.tripStyle.displayName}, Theme: ${baseline.theme.displayName}, Riders: ${baseline.capacity}, Lodging: ${baseline.lodgingCategory.displayName}, Dining: ${baseline.diningStyle.displayName} (${baseline.dietaryPreference.displayName}), Meal plan: ${baseline.mealPlan.code}.")
      if (nearbySpots.isNotEmpty()) {
        appendLine("Verified nearby places: ${nearbySpots.joinToString { it.title }}")
      }
      if (nearbyHotels.isNotEmpty()) {
        appendLine("Verified nearby stays: ${nearbyHotels.take(3).joinToString { it.title }}")
      }
      if (!refinePrompt.isNullOrBlank()) {
        appendLine("User refinement instruction: $refinePrompt")
      }
      appendLine("Return ONLY valid JSON with real local places, highways, stays, and food stops:")
      appendLine("""{"title":"Short route title","overviewNarrative":"2 sentence summary","viaStops":["Highway town 1","Highway town 2"],"hotel":{"name":"Real hotel name","area":"Locality","nightlyRateInr":3500},"spots":[{"name":"Real Spot Name","description":"1 line highlight","ticketPriceInr":100,"day":1}],"meals":[{"day":1,"slot":"LUNCH","venue":"Local dhaba or restaurant name","costInr":350}],"itinerary":[{"day":1,"time":"06:30 AM","title":"Activity","category":"TRAVEL","notes":"route/safety tip"}],"tips":["tip 1","tip 2"]}""")
    }

    for (provider in candidateOrder) {
      val key = apiKeyProvider(provider).trim()
      val settings = aiConfig.settingsFor(provider)
      val model = settings.selectedModel.ifBlank { provider.defaultModels.first() }
      val endpoint = settings.customEndpointUrl.trim().ifBlank { provider.endpointUrl }

      val rawText = runCatching {
        callChatCompletions(endpoint = endpoint, apiKey = key, model = model, prompt = prompt, maxTokens = 1800)
      }.getOrNull() ?: continue

      val enriched = parseAndApplyAiJson(baseline, rawText, countrySet, tomTomKey)
      if (enriched != null) {
        return@withContext enriched.copy(aiModelName = "$model (${provider.displayName})") to
          "Enriched live via ${provider.displayName} ($model) + ${route?.source ?: "Location API"}"
      }
    }

    baseline to "Built with live ${route?.source ?: "Location API"} & Open-Meteo weather (AI provider response unavailable)"
  }

  suspend fun fetchQuickRiderAdvice(
    destination: String,
    weather: String,
    speedKmh: Float,
    aiConfig: AiIntegrationConfig,
    apiKeyProvider: (AiProviderType) -> String,
  ): String = withContext(Dispatchers.IO) {
    val cacheKey = "${destination.lowercase()}|${weather.lowercase()}|${(speedKmh / 10).toInt()}"
    adviceCache.get(cacheKey)?.let { return@withContext it }

    val fallbackTip = when {
      speedKmh >= 85f -> "Maintain 3-second staggered convoy spacing ahead of $destination; check mirror formation."
      weather.contains("rain", ignoreCase = true) -> "Wet tarmac protocol: smooth throttle inputs, increase braking distance, switch hazard lights if visibility drops."
      else -> "Keep stagger formation approaching $destination; watch cross-traffic & plan a fuel/hydration stop every 80 km."
    }

    val provider = AiProviderType.entries.firstOrNull {
      (it == aiConfig.activeProvider || aiConfig.autoFallbackEnabled) && apiKeyProvider(it).isNotBlank()
    } ?: return@withContext fallbackTip

    val key = apiKeyProvider(provider).trim()
    val settings = aiConfig.settingsFor(provider)
    val model = settings.selectedModel.ifBlank { provider.defaultModels.first() }
    val endpoint = settings.customEndpointUrl.trim().ifBlank { provider.endpointUrl }
    val prompt = "Give 1 concise motorcycle convoy safety & route tip (max 22 words) for riders heading to $destination in $weather at ${speedKmh.toInt()} km/h."

    val reply = runCatching {
      callChatCompletions(endpoint, key, model, prompt, maxTokens = 70)
    }.getOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: fallbackTip

    adviceCache.put(cacheKey, reply)
    reply
  }

  private suspend fun parseAndApplyAiJson(
    base: Tour,
    raw: String,
    countrySet: String,
    tomTomKey: String,
  ): Tour? = runCatching {
    val cleanedRaw = raw.replace("```json", "").replace("```", "").trim()
    val startIdx = cleanedRaw.indexOf('{')
    val endIdx = cleanedRaw.lastIndexOf('}')
    if (startIdx < 0 || endIdx <= startIdx) return@runCatching null
    val root = json.parseToJsonElement(cleanedRaw.substring(startIdx, endIdx + 1)).jsonObject

    val narrative = root["overviewNarrative"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
      ?: base.overviewNarrative

    val totalDays = TourPlanningEngine.computeDaysNights(base.startDateIso, base.endDateIso).first
    val userSpots = base.spots.filter { it.isUserModified }
    val rawSpots = root["spots"]?.jsonArray?.mapIndexedNotNull { idx, elem ->
      val o = elem.jsonObject
      val name = o["name"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
      Triple(name, o, idx)
    }.orEmpty()

    val parsedSpots = coroutineScope {
      rawSpots.map { (name, o, idx) ->
        async {
          val geo = TourLocationAndRoutingClient.geocodePlace("$name, ${base.destination}", countrySet, tomTomKey)
          SightseeingSpot(
            id = "ai_sp_${UUID.randomUUID().toString().take(6)}_$idx",
            name = name,
            description = o["description"]?.jsonPrimitive?.content.orEmpty(),
            ticketPriceInr = o["ticketPriceInr"]?.jsonPrimitive?.intOrNull ?: 0,
            assignedDay = (o["day"]?.jsonPrimitive?.intOrNull ?: 1).coerceIn(1, totalDays),
            lat = geo?.first ?: base.destinationLat,
            lng = geo?.second ?: base.destinationLng,
          )
        }
      }.awaitAll()
    }

    val hotelObj = root["hotel"]?.jsonObject
    val aiHotelName = hotelObj?.get("name")?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() }
    val updatedHotels = if (base.hotels.none { it.isUserModified } && aiHotelName != null && base.preferredHotelName.isBlank()) {
      val geo = TourLocationAndRoutingClient.geocodePlace("$aiHotelName, ${base.destination}", countrySet, tomTomKey)
      val area = hotelObj["area"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: base.destination
      val rate = (hotelObj["nightlyRateInr"]?.jsonPrimitive?.intOrNull ?: base.nightlyRateInr).coerceIn(500, 50_000)
      base.hotels.mapIndexed { idx, h ->
        if (idx == 0) h.copy(hotelName = aiHotelName, location = area, nightlyRateInr = rate, lat = geo?.first ?: h.lat, lng = geo?.second ?: h.lng)
        else h
      }
    } else base.hotels

    val parsedViaStops = root["viaStops"]?.jsonArray?.mapNotNull {
      (it as? JsonPrimitive)?.content?.trim()?.takeIf { s -> s.isNotBlank() }
    }.orEmpty()

    val parsedMeals = root["meals"]?.jsonArray?.mapIndexedNotNull { idx, elem ->
      val o = elem.jsonObject
      val venue = o["venue"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
      val slotStr = o["slot"]?.jsonPrimitive?.content?.uppercase().orEmpty()
      val slot = runCatching { MealSlot.valueOf(slotStr) }.getOrDefault(MealSlot.LUNCH)
      val day = (o["day"]?.jsonPrimitive?.intOrNull ?: 1).coerceIn(1, totalDays)
      val cost = o["costInr"]?.jsonPrimitive?.intOrNull ?: (base.dailyMealBudgetPerPersonInr / 3)
      MealItem(
        id = "ai_ml_${UUID.randomUUID().toString().take(6)}_$idx",
        dayNumber = day,
        slot = slot,
        venueOrNotes = venue,
        costInr = cost,
        coveredByHotelPlan = false,
        lat = base.destinationLat,
        lng = base.destinationLng,
      )
    }.orEmpty()

    val userMeals = base.meals.filter { it.isUserModified }
    val mergedMeals = if (parsedMeals.isNotEmpty()) {
      base.meals.map { existing ->
        if (existing.isUserModified || existing.coveredByHotelPlan) existing
        else parsedMeals.firstOrNull { it.dayNumber == existing.dayNumber && it.slot == existing.slot } ?: existing
      }
    } else if (userMeals.isNotEmpty()) base.meals else base.meals

    val userItin = base.itinerary.filter { it.isUserModified }
    val parsedItin = root["itinerary"]?.jsonArray?.mapIndexedNotNull { idx, elem ->
      val o = elem.jsonObject
      val title = o["title"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
      val catStr = o["category"]?.jsonPrimitive?.content?.uppercase().orEmpty()
      val cat = runCatching { ActivityCategory.valueOf(catStr) }.getOrDefault(ActivityCategory.SIGHTSEEING)
      ItineraryActivity(
        id = "ai_it_${UUID.randomUUID().toString().take(6)}_$idx",
        dayNumber = (o["day"]?.jsonPrimitive?.intOrNull ?: 1).coerceIn(1, totalDays),
        timeSlot = o["time"]?.jsonPrimitive?.content ?: "09:00 AM",
        title = title,
        category = cat,
        notes = o["notes"]?.jsonPrimitive?.content.orEmpty(),
      )
    }.orEmpty()

    val parsedTips = root["tips"]?.jsonArray?.mapNotNull {
      (it as? JsonPrimitive)?.content?.takeIf { s -> s.isNotBlank() }
    }.orEmpty()

    base.copy(
      overviewNarrative = narrative,
      viaStops = if (base.viaStops.isEmpty() && parsedViaStops.isNotEmpty()) parsedViaStops.take(4) else base.viaStops,
      hotels = updatedHotels,
      meals = mergedMeals,
      spots = if (parsedSpots.isNotEmpty()) (userSpots + parsedSpots).distinctBy { it.name.lowercase() } else base.spots,
      itinerary = if (parsedItin.isNotEmpty()) userItin + parsedItin else base.itinerary,
      tips = if (parsedTips.isNotEmpty()) parsedTips else base.tips,
      updatedAtEpochMs = System.currentTimeMillis(),
    )
  }.getOrNull()

  private fun callChatCompletions(
    endpoint: String,
    apiKey: String,
    model: String,
    prompt: String,
    maxTokens: Int,
  ): String {
    val bodyObj = buildJsonObject {
      put("model", model)
      put("temperature", 0.25)
      put("max_tokens", maxTokens)
      put(
        "messages",
        buildJsonArray {
          add(
            buildJsonObject {
              put("role", "user")
              put("content", prompt)
            },
          )
        },
      )
    }
    val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
      requestMethod = "POST"
      connectTimeout = TIMEOUT_MS
      readTimeout = TIMEOUT_MS
      doOutput = true
      setRequestProperty("Authorization", "Bearer $apiKey")
      setRequestProperty("Content-Type", "application/json")
    }
    return try {
      conn.outputStream.use { it.write(json.encodeToString(bodyObj).toByteArray(Charsets.UTF_8)) }
      val code = conn.responseCode
      val resp = (if (code in 200..299) conn.inputStream else conn.errorStream)
        ?.bufferedReader()?.use { it.readText() }.orEmpty()
      if (code !in 200..299) error("AI request failed (HTTP $code)")
      val choices = json.parseToJsonElement(resp).jsonObject["choices"]?.jsonArray
      choices?.firstOrNull()?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content.orEmpty()
    } finally {
      conn.disconnect()
    }
  }
}
