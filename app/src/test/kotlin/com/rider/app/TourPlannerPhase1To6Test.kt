package com.rider.app

import com.rider.app.core.model.AiIntegrationConfig
import com.rider.app.core.model.AiProviderType
import com.rider.app.core.model.LocationProviderConfig
import com.rider.app.core.model.RoadMarkerType
import com.rider.app.core.model.SightseeingSpot
import com.rider.app.core.model.Tour
import com.rider.app.core.model.TransitMode
import com.rider.app.core.platform.HealthSeverity
import com.rider.app.core.platform.TourHealthDiagnosticEngine
import com.rider.app.core.platform.TourLocationAndRoutingClient
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TourPlannerPhase1To6Test {

  @Test
  fun `health diagnostic flags missing legs bikes and incomplete itinerary`() {
    val tour = Tour(
      id = "t_health",
      title = "Goa Run",
      origin = "Pune",
      destination = "Goa",
      startDateIso = "2027-02-10",
      endDateIso = "2027-02-12",
      transitMode = TransitMode.BIKE,
      bikeAssignments = emptyList(),
      travelLegs = emptyList(),
      hotels = emptyList(),
      members = emptyList(),
    )
    val issues = TourHealthDiagnosticEngine.checkTourHealth(tour)
    assertTrue(issues.any { it.id == "h_legs" && it.severity == HealthSeverity.HIGH })
    assertTrue(issues.any { it.id == "h_bikes" && it.severity == HealthSeverity.HIGH })
    assertTrue(issues.any { it.id == "h_hotels" })
    assertTrue(issues.any { it.id == "h_members" })
  }

  @Test
  fun `tsp 2-opt optimizer visits closer waypoints first offline`() = runBlocking {
    val origin = 18.5204 to 73.8567 // Pune
    val farGoa = SightseeingSpot("far", "Goa Beach", lat = 15.2993, lng = 74.1240)
    val nearLonavala = SightseeingSpot("near", "Lonavala", lat = 18.7557, lng = 73.4091)
    val midSatara = SightseeingSpot("mid", "Satara", lat = 17.6805, lng = 74.0183)

    val ordered = TourLocationAndRoutingClient.optimizeWaypoints(
      origin = origin,
      spots = listOf(farGoa, midSatara, nearLonavala),
      destination = 15.2993 to 74.1240,
      tomTomKey = "",
    )
    assertEquals(listOf("Lonavala", "Satara", "Goa Beach"), ordered.map { it.name })
  }

  @Test
  fun `google maps coordinate url parsing extracts lat lng`() = runBlocking {
    val res = TourLocationAndRoutingClient.parseGoogleMapsUrl(
      "https://www.google.com/maps/place/Baga+Beach/@15.5553,73.7517,15z",
    )
    assertTrue(res.isSuccess)
    val pin = res.getOrThrow()
    assertEquals(15.5553, pin.lat, 0.001)
    assertEquals(73.7517, pin.lng, 0.001)
    assertTrue(pin.name.contains("Baga"))
  }

  @Test
  fun `ai integration config provides defaults for all four requested providers`() {
    val cfg = AiIntegrationConfig()
    assertEquals(4, AiProviderType.entries.size)
    assertTrue(cfg.settingsFor(AiProviderType.OPENROUTER).selectedModel.isNotBlank())
    assertTrue(cfg.settingsFor(AiProviderType.GROQ).selectedModel.isNotBlank())
    assertTrue(cfg.settingsFor(AiProviderType.NVIDIA_NIM).selectedModel.isNotBlank())
    assertTrue(cfg.settingsFor(AiProviderType.HUGGINGFACE).selectedModel.isNotBlank())
    val loc = LocationProviderConfig()
    assertEquals(2500, loc.dailyLimit)
    assertEquals(6, RoadMarkerType.entries.size)
  }
}
