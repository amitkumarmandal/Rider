package com.rider.app.location

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.rider.app.core.domain.TourPlanningEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

data class SelfTelemetry(
  val isTracking: Boolean = false,
  val isSharingGps: Boolean = false,
  val lat: Double = 0.0,
  val lng: Double = 0.0,
  val speedKmh: Float = 0f,
  val headingDeg: Float = 0f,
  val accuracyMeters: Float = 0f,
  val batteryPercent: Int = 0,
  val updatedAtEpochMs: Long = 0L,
) {
  val hasRealFix: Boolean
    get() = updatedAtEpochMs > 0L && (lat != 0.0 || lng != 0.0)
}

class RidingLocationService : Service() {

  private lateinit var fusedClient: FusedLocationProviderClient
  private lateinit var locationCallback: LocationCallback

  override fun onCreate() {
    super.onCreate()
    fusedClient = LocationServices.getFusedLocationProviderClient(this)
    createNotificationChannel()
    locationCallback = object : LocationCallback() {
      override fun onLocationResult(result: LocationResult) {
        val loc = result.lastLocation ?: return
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val battery = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(1, 100)
        _telemetry.value = _telemetry.value.copy(
          isTracking = true,
          lat = loc.latitude,
          lng = loc.longitude,
          speedKmh = (loc.speed * 3.6f).coerceAtLeast(0f),
          headingDeg = loc.bearing,
          accuracyMeters = loc.accuracy,
          batteryPercent = battery,
          updatedAtEpochMs = System.currentTimeMillis(),
        )
      }
    }
  }

  @SuppressLint("MissingPermission")
  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      stopSelf()
      return START_NOT_STICKY
    }
    val tourTitle = intent?.getStringExtra(EXTRA_TOUR_TITLE) ?: "Active Ride"
    startForeground(NOTIFICATION_ID, buildNotification(tourTitle))
    _telemetry.value = _telemetry.value.copy(isTracking = true)

    val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 12_000L)
      .setMinUpdateIntervalMillis(10_000L)
      .build()
    runCatching {
      fusedClient.requestLocationUpdates(req, locationCallback, Looper.getMainLooper())
    }
    return START_STICKY
  }

  override fun onDestroy() {
    runCatching { fusedClient.removeLocationUpdates(locationCallback) }
    _telemetry.value = _telemetry.value.copy(isTracking = false)
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun createNotificationChannel() {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel = NotificationChannel(
      CHANNEL_ID,
      "Rider Live GPS Navigation",
      NotificationManager.IMPORTANCE_LOW,
    )
    nm.createNotificationChannel(channel)
  }

  private fun buildNotification(tourTitle: String): Notification {
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle("Rider Live Telemetry Active")
      .setContentText("Sharing GPS beacons for $tourTitle")
      .setSmallIcon(android.R.drawable.ic_menu_compass)
      .setOngoing(true)
      .build()
  }

  companion object {
    const val CHANNEL_ID = "rider_live_gps_channel"
    const val NOTIFICATION_ID = 4401
    const val ACTION_STOP = "com.rider.app.STOP_RIDING_GPS"
    const val EXTRA_TOUR_TITLE = "tour_title"

    private val _telemetry = MutableStateFlow(SelfTelemetry())
    val telemetry: StateFlow<SelfTelemetry> = _telemetry.asStateFlow()

    fun setShareGps(enabled: Boolean) {
      _telemetry.value = _telemetry.value.copy(isSharingGps = enabled)
    }

    fun start(context: Context, tourTitle: String) {
      val intent = Intent(context, RidingLocationService::class.java).apply {
        putExtra(EXTRA_TOUR_TITLE, tourTitle)
      }
      context.startForegroundService(intent)
    }

    fun stop(context: Context) {
      _telemetry.value = _telemetry.value.copy(isTracking = false, isSharingGps = false)
      context.stopService(Intent(context, RidingLocationService::class.java))
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinates(context: Context): Pair<Double, Double>? {
      return suspendCancellableCoroutine { cont ->
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation
          .addOnSuccessListener { loc ->
            if (loc != null) {
              if (cont.isActive) cont.resume(loc.latitude to loc.longitude)
              return@addOnSuccessListener
            }
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
              .addOnSuccessListener { fresh ->
                if (cont.isActive) cont.resume(fresh?.let { it.latitude to it.longitude })
              }
              .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
              }
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(null)
          }
      }
    }

    @SuppressLint("MissingPermission")
    suspend fun detectCurrentCity(context: Context): String {
      val coords = getCurrentCoordinates(context) ?: return ""
      val geocoded = runCatching {
        @Suppress("DEPRECATION")
        val list = if (Build.VERSION.SDK_INT >= 33) null
        else Geocoder(context, Locale.getDefault()).getFromLocation(coords.first, coords.second, 1)
        list?.firstOrNull()?.locality ?: list?.firstOrNull()?.subAdminArea
      }.getOrNull()
      if (!geocoded.isNullOrBlank()) return geocoded
      val nearest = TourPlanningEngine.cityCatalog.minByOrNull { city ->
        TourPlanningEngine.haversineKm(coords.first, coords.second, city.lat, city.lng)
      }
      return nearest?.name.orEmpty()
    }
  }
}
