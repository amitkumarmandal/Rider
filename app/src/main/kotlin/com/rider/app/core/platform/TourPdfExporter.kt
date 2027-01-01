package com.rider.app.core.platform

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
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
      color = Color.parseColor("#0F172A")
      textSize = 20f
      isFakeBoldText = true
    }
    val headingPaint = Paint().apply {
      color = Color.parseColor("#B47B2B")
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
      color = Color.parseColor("#E5D5B5")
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

  /**
   * Generates a high-resolution Pearl-White & Champagne-Gold JPEG summary poster
   * matching my-planner's `TourPlannerPdfHelper.generateTourImage`.
   */
  fun exportSummaryImage(
    context: Context,
    tour: Tour,
    options: ShareExportOptions,
  ): File {
    val lines = buildList {
      val (days, nights) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
      val budget = TourPlanningEngine.computeBudgetSummary(tour)
      add("SECTION:${tour.origin} → ${tour.destination}  •  ${days}D / ${nights}N  •  ${tour.startDateIso} to ${tour.endDateIso}")
      add("Estimate: ₹${budget.totalInr} total (₹${budget.perPersonInr}/rider) • ${tour.transitMode.displayName}")
      if (options.includeMembers && tour.members.isNotEmpty()) {
        add("SECTION:Convoy Riders (${tour.members.size})")
        tour.members.take(10).forEach { add("• ${it.name} (${it.role.displayName})") }
      }
      if (options.includeTravel && tour.travelLegs.isNotEmpty()) {
        add("SECTION:Travel & Route")
        tour.travelLegs.filter { it.isIncluded }.take(8).forEach {
          add("• ${it.from} → ${it.to} (${it.mode.displayName}) • ${it.distanceKm} km • ₹${it.fareInr}")
        }
      }
      if (options.includeHotels && tour.hotels.isNotEmpty()) {
        add("SECTION:Stays & Lodging")
        tour.hotels.filter { it.isIncluded }.take(6).forEach {
          add("• ${it.hotelName} (${it.nights}N @ ₹${it.nightlyRateInr}/N, ${it.mealPlan.code})")
        }
      }
      if (options.includeSpots && tour.spots.isNotEmpty()) {
        add("SECTION:Sightseeing Highlights")
        tour.spots.filter { it.isIncluded }.take(10).forEach {
          add("• Day ${it.assignedDay}: ${it.name} (★${it.rating})")
        }
      }
      if (options.includeItinerary && tour.itinerary.isNotEmpty()) {
        add("SECTION:Itinerary")
        tour.itinerary.filter { it.isIncluded }.sortedWith(compareBy({ it.dayNumber }, { it.timeSlot })).take(14).forEach {
          add("• Day ${it.dayNumber} ${it.timeSlot} — ${it.title}")
        }
      }
      if (options.includeOtherExpenses) {
        add("SECTION:Budget Breakdown")
        add("• Lodging: ₹${budget.lodgingInr} | Food: ₹${budget.foodInr} | Travel: ₹${budget.travelInr} | Other: ₹${budget.otherInr}")
      }
    }

    val width = 1080
    val height = (260 + lines.sumOf { if (it.startsWith("SECTION:")) 52 else 36 }).coerceIn(720, 3200)
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val bgPaint = Paint().apply {
      shader = LinearGradient(
        0f,
        0f,
        0f,
        height.toFloat(),
        Color.parseColor("#FDFBF7"),
        Color.parseColor("#F5EFE6"),
        Shader.TileMode.CLAMP,
      )
    }
    c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    val headerPaint = Paint().apply {
      color = Color.parseColor("#0F172A")
      textSize = 42f
      isFakeBoldText = true
      isAntiAlias = true
    }
    val subPaint = Paint().apply {
      color = Color.parseColor("#B47B2B")
      textSize = 24f
      isFakeBoldText = true
      isAntiAlias = true
    }
    val secPaint = Paint().apply {
      color = Color.parseColor("#B47B2B")
      textSize = 26f
      isFakeBoldText = true
      isAntiAlias = true
    }
    val txtPaint = Paint().apply {
      color = Color.parseColor("#1E293B")
      textSize = 23f
      isAntiAlias = true
    }
    val linePaint = Paint().apply {
      color = Color.parseColor("#E5D5B5")
      strokeWidth = 2f
    }

    var y = 78f
    c.drawText("RIDER CLUB • TOUR PLAN", 56f, y, subPaint)
    y += 52f
    c.drawText(tour.title.take(36), 56f, y, headerPaint)
    y += 28f
    c.drawLine(56f, y, width - 56f, y, linePaint)
    y += 38f

    lines.forEach { raw ->
      if (y > height - 48f) return@forEach
      if (raw.startsWith("SECTION:")) {
        y += 14f
        c.drawText(raw.removePrefix("SECTION:"), 56f, y, secPaint)
        y += 34f
      } else {
        c.drawText(raw.take(72), 68f, y, txtPaint)
        y += 34f
      }
    }

    val exportDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
    val safeName = tour.title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(36)
    val outFile = File(exportDir, "Rider_${safeName}_Plan.jpg")
    FileOutputStream(outFile).use { fos ->
      bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
    }
    bmp.recycle()
    return outFile
  }

  fun shareImageFile(context: Context, imageFile: File, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "image/jpeg"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, "$title - Rider Plan Card")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Tour Summary Image"))
  }
}
