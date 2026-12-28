package com.rider.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object AuthRoute : NavKey

@Serializable data class HomeTabsRoute(val initialTab: Int = 0) : NavKey

@Serializable
data class WizardRoute(
  val prefillOrigin: String? = null,
  val prefillDestination: String? = null,
  val prefillStartIso: String? = null,
  val prefillEndIso: String? = null,
) : NavKey

@Serializable data class TourDetailsRoute(val tourId: String) : NavKey

@Serializable data class TourMapRoute(val tourId: String) : NavKey

@Serializable data class LiveRideRoute(val tourId: String) : NavKey

@Serializable data object AdminRoute : NavKey
