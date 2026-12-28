package com.rider.app.core.platform

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.Tour
import com.rider.app.core.security.CryptoStore
import java.io.File
import java.io.FileOutputStream

data class ShareExportOptions(
  val includeMembers: Boolean = true,
  val includeSpots: Boolean = true,
  val includeTravel: Boolean = true,
  val includeHotels: Boolean = true,
  val includeItinerary: Boolean = true,
  val includeMeals: Boolean = true,
  val includeOtherExpenses: Boolean = true,
)

object TourPdfExporter {
  // Standard A4 @ 72 DPI
  private const val PAGE_WIDTH = 595
  private const val PAGE_HEIGHT = 842
  private const val MARGIN = 40f

  fun exportA4Voucher(
    context: Context,
    tour: Tour,
    options: ShareExportOptions,
  ): File {
    val pdf = PdfDocument()
    var pageNumber = 1
    var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
    var page = pdf.startPage(pageInfo)
    var canvas = page.canvas
    var y = MARGIN + 10f

    val titlePaint = Paint().apply {
      color = Color.parseColor("#0F4C5C")
      textSize = 20f
      isFakeBoldText = true
    }
    val headingPaint = Paint().apply {
      color = Color.parseColor("#1E293B")
      textSize = 13f
      isFakeBoldText = true
    }
    val bodyPaint = Paint().apply {
      color = Color.parseColor("#334155")
      textSize = 10.5f
    }
    val mutedPaint = Paint().apply {
      color = Color.parseColor("#64748B")
      textSize = 9.5f
    }
    val linePaint = Paint().apply {
      color = Color.parseColor("#CBD5E1")
      strokeWidth = 1f
    }

    fun ensureSpace(needed: Float) {
      if (y + needed > PAGE_HEIGHT - MARGIN) {
        pdf.finishPage(page)
        pageNumber++
        pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        page = pdf.startPage(pageInfo)
        canvas = page.canvas
        y = MARGIN + 10f
      }
    }

    fun drawSectionTitle(label: String) {
      ensureSpace(28f)
      y += 8f
      canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
      y += 16f
      canvas.drawText(label, MARGIN, y, headingPaint)
      y += 14f
    }

    fun drawBullet(line: String) {
      ensureSpace(16f)
      val clipped = if (line.length > 86) line.take(83) + "..." else line
      canvas.drawText("• $clipped", MARGIN + 6f, y, bodyPaint)
      y += 14f
    }

    val (days, nights) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
    val budget = TourPlanningEngine.computeBudgetSummary(tour)

    canvas.drawText("RIDER TOUR VOUCHER", MARGIN, y, mutedPaint)
    y += 22f
    canvas.drawText(tour.title, MARGIN, y, titlePaint)
    y += 18f
    canvas.drawText(
      "${tour.origin} → ${tour.destination}  |  ${days}D / ${nights}N  |  ${tour.startDateIso} to ${tour.endDateIso}",
      MARGIN,
      y,
      bodyPaint,
    )
    y += 15f
    canvas.drawText(
      "Status: ${tour.status.displayName}  •  Mode: ${tour.transitMode.displayName}  •  Est: ₹${budget.totalInr} (₹${budget.perPersonInr}/pax)",
      MARGIN,
      y,
      mutedPaint,
    )
    y += 12f

    if (tour.cloudShare.liveSharingEnabled && tour.cloudShare.shareId.isNotBlank()) {
      drawBullet("Live Tracker URL: https://rider.app/live/${tour.cloudShare.shareId}")
    }

    if (options.includeMembers && tour.members.isNotEmpty()) {
      drawSectionTitle("Members & Riders (${tour.members.size})")
      tour.members.forEach {
        drawBullet("${it.name} [${it.role.displayName}]  ${it.phone}  DL: ${CryptoStore.maskSensitive(it.dlNumber)}")
      }
    }

    if (options.includeTravel && tour.travelLegs.isNotEmpty()) {
      drawSectionTitle("Travel & Transit")
      tour.travelLegs.filter { it.isIncluded }.forEach {
        drawBullet("${it.from} → ${it.to} (${it.mode.displayName} ${it.travelClass}) • ${it.distanceKm} km • ₹${it.fareInr}")
      }
    }

    if (options.includeHotels && tour.hotels.isNotEmpty()) {
      drawSectionTitle("Lodging & Stays")
      tour.hotels.filter { it.isIncluded }.forEach {
        drawBullet("${it.hotelName} (${it.roomType.displayName} x${it.roomCount}) • ${it.nights}N @ ₹${it.nightlyRateInr}/N • ${it.mealPlan.code} • ${it.bookingStatus.displayName}")
      }
    }

    if (options.includeSpots && tour.spots.isNotEmpty()) {
      drawSectionTitle("Sightseeing Spots")
      tour.spots.filter { it.isIncluded }.forEach {
        drawBullet("Day ${it.assignedDay}: ${it.name} (★${it.rating}) — Ticket ₹${it.ticketPriceInr}")
      }
    }

    if (options.includeMeals && tour.meals.isNotEmpty()) {
      drawSectionTitle("Meals Plan (${tour.dietaryPreference.displayName})")
      tour.meals.filter { it.isIncluded }.take(12).forEach {
        val costText = if (it.coveredByHotelPlan) "Covered by ${tour.mealPlan.code}" else "₹${it.costInr}/pax"
        drawBullet("Day ${it.dayNumber} ${it.slot.displayName}: ${it.venueOrNotes} ($costText)")
      }
    }

    if (options.includeItinerary && tour.itinerary.isNotEmpty()) {
      drawSectionTitle("Day-by-Day Itinerary")
      tour.itinerary.filter { it.isIncluded }.sortedWith(compareBy({ it.dayNumber }, { it.timeSlot })).forEach {
        drawBullet("Day ${it.dayNumber} ${it.timeSlot} — ${it.title} [${it.category.displayName}]")
      }
    }

    if (options.includeOtherExpenses) {
      drawSectionTitle("Expense Breakdown")
      drawBullet("Lodging: ₹${budget.lodgingInr} (${budget.lodgingPct}%) | Food: ₹${budget.foodInr} (${budget.foodPct}%)")
      drawBullet("Travel: ₹${budget.travelInr} (${budget.travelPct}%) | Other: ₹${budget.otherInr} (${budget.otherPct}%)")
    }

    pdf.finishPage(page)

    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val safeName = tour.title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(36)
    val outFile = File(exportDir, "Rider_${safeName}_Voucher.pdf")
    FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
    pdf.close()
    return outFile
  }

  fun sharePdfFile(context: Context, pdfFile: File, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "application/pdf"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, "$title - Rider Voucher")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share A4 PDF Voucher"))
  }
}
