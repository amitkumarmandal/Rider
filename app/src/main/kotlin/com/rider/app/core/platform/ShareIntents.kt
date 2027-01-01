package com.rider.app.core.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.browser.customtabs.CustomTabsIntent
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.Tour
import com.rider.app.core.model.TransitMode

object ShareIntents {

  fun formatTourShareText(
    tour: Tour,
    options: ShareExportOptions = ShareExportOptions(),
    includeLiveTrackerUrl: Boolean = true,
  ): String {
    val (days, nights) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
    val budget = TourPlanningEngine.computeBudgetSummary(tour)
    return buildString {
      appendLine("🏍️ *${tour.title}* (${days}D / ${nights}N)")
      appendLine("📍 ${tour.origin} → ${tour.destination} (${tour.distanceKm} km • ${tour.transitMode.displayName})")
      appendLine("📅 ${tour.startDateIso} to ${tour.endDateIso} | Status: ${tour.status.displayName}")
      appendLine("💰 Est. ₹${budget.totalInr} total (₹${budget.perPersonInr}/member)")
      if (includeLiveTrackerUrl && tour.cloudShare.liveSharingEnabled && tour.cloudShare.shareId.isNotBlank()) {
        appendLine("🛰️ Live Tracker: https://rider.app/live/${tour.cloudShare.shareId}")
      }
      if (options.includeMembers && tour.members.isNotEmpty()) {
        appendLine()
        appendLine("👥 *Riders / Members (${tour.members.size}):*")
        tour.members.forEach { appendLine("• ${it.name} (${it.role.displayName})") }
      }
      if (options.includeTravel && tour.travelLegs.isNotEmpty()) {
        appendLine()
        appendLine("🛣️ *Travel & Route:*")
        tour.travelLegs.filter { it.isIncluded }.take(6).forEach {
          appendLine("• ${it.from} → ${it.to} (${it.mode.displayName}, ${it.distanceKm} km, ₹${it.fareInr})")
        }
      }
      if (options.includeHotels && tour.hotels.isNotEmpty()) {
        appendLine()
        val stays = tour.hotels.filter { it.isIncluded }.ifEmpty { tour.hotels }
        appendLine("🏨 *Stay:* ${stays.first().hotelName} (${stays.first().nights}N • ${stays.first().mealPlan.code})")
      }
      if (options.includeMeals && tour.meals.isNotEmpty()) {
        appendLine()
        appendLine("🍽️ *Meals Plan (${tour.dietaryPreference.displayName}):*")
        tour.meals.filter { it.isIncluded }.take(5).forEach {
          val cost = if (it.coveredByHotelPlan) "Included in stay" else "₹${it.costInr}/pax"
          appendLine("• Day ${it.dayNumber} ${it.slot.displayName}: ${it.venueOrNotes} ($cost)")
        }
      }
      if (options.includeSpots && tour.spots.isNotEmpty()) {
        appendLine()
        appendLine("📸 *Highlights:* ${tour.spots.filter { it.isIncluded }.take(5).joinToString(", ") { it.name }}")
      }
      if (options.includeItinerary && tour.itinerary.isNotEmpty()) {
        appendLine()
        appendLine("🗺️ *Itinerary Snapshot:*")
        tour.itinerary
          .filter { it.isIncluded }
          .sortedWith(compareBy({ it.dayNumber }, { it.timeSlot }))
          .take(6)
          .forEach { appendLine("D${it.dayNumber} ${it.timeSlot}: ${it.title}") }
      }
      if (options.includeOtherExpenses) {
        appendLine()
        appendLine("📊 *Budget Breakdown:* Lodging ₹${budget.lodgingInr} • Food ₹${budget.foodInr} • Travel ₹${budget.travelInr} • Other ₹${budget.otherInr}")
      }
    }.trim()
  }

  fun shareFormattedToWhatsApp(context: Context, text: String) {
    val waIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      setPackage("com.whatsapp")
      putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(waIntent) }.onFailure {
      val fallback = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
      }
      context.startActivity(Intent.createChooser(fallback, "Share Tour Details"))
    }
  }

  fun openCustomTabPreview(context: Context, url: String) {
    runCatching {
      val customTabs = CustomTabsIntent.Builder().setShowTitle(true).build()
      customTabs.launchUrl(context, Uri.parse(url))
    }.onFailure {
      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
  }

  fun openGoogleMapsDirections(
    context: Context,
    destLat: Double,
    destLng: Double,
    destLabel: String,
    mode: TransitMode = TransitMode.BIKE,
  ) {
    val navMode = when (mode) {
      TransitMode.BIKE -> "l" // two-wheeler mode where supported, falls back to driving
      TransitMode.CAR, TransitMode.BUS -> "d"
      else -> "r"
    }
    val navUri = Uri.parse("google.navigation:q=$destLat,$destLng&mode=$navMode")
    val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
      setPackage("com.google.android.apps.maps")
    }
    runCatching { context.startActivity(navIntent) }.onFailure {
      val geoUri = Uri.parse("geo:$destLat,$destLng?q=$destLat,$destLng(${Uri.encode(destLabel)})")
      context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
    }
  }

  fun dialEmergency112(context: Context) {
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))
    context.startActivity(intent)
  }

  fun shareSosCoordinates(context: Context, tourTitle: String, lat: Double, lng: Double) {
    val msg = "🚨 EMERGENCY RIDER SOS ($tourTitle)\nMy live location: https://maps.google.com/?q=$lat,$lng\nCoordinates: $lat, $lng"
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, msg)
    }
    context.startActivity(Intent.createChooser(intent, "Send Emergency SOS Coordinates"))
  }

  fun sendSosSms(context: Context, phone: String, tourTitle: String, lat: Double?, lng: Double?) {
    if (phone.isBlank()) return
    val locText = if (lat != null && lng != null) {
      "Location: https://maps.google.com/?q=$lat,$lng ($lat, $lng)"
    } else {
      "GPS fix unavailable — please call back immediately."
    }
    val msg = "EMERGENCY RIDER SOS ($tourTitle). $locText"
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")).apply {
      putExtra("sms_body", msg)
    }
    runCatching { context.startActivity(intent) }
  }

  fun dialPhone(context: Context, phone: String) {
    if (phone.isBlank()) return
    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")))
  }

  fun parsePickedContact(context: Context, contactUri: Uri): Pair<String, String>? {
    val cr = context.contentResolver
    var name = ""
    var phone = ""
    cr.query(contactUri, null, null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
        val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
        val hasPhoneIdx = cursor.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)
        if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: ""
        val contactId = if (idIdx >= 0) cursor.getString(idIdx) else null
        val hasPhone = if (hasPhoneIdx >= 0) cursor.getInt(hasPhoneIdx) > 0 else false
        if (contactId != null && hasPhone) {
          cr.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            null,
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(contactId),
            null,
          )?.use { pCursor ->
            if (pCursor.moveToFirst()) {
              val numIdx = pCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
              if (numIdx >= 0) phone = pCursor.getString(numIdx) ?: ""
            }
          }
        }
      }
    }
    return if (name.isNotBlank()) name to phone else null
  }
}
