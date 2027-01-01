package com.rider.app.core.platform

import android.util.LruCache
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.SightseeingSpot
import com.rider.app.core.model.TransitMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class PlaceSuggestion(
  val title: String,
  val subtitle: String,
  val lat: Double,
  val lng: Double,
  val source: String,
)

data class ParsedMapPin(
  val name: String,
  val lat: Double,
  val lng: Double,
)

@Serializable
data class RoutePoint(
  val lat: Double,
  val lng: Double,
)

@Serializable
data class RouteGeometryResult(
  val points: List<RoutePoint>,
  val distanceKm: Int,
  val durationMinutes: Int,
  val trafficDelayMinutes: Int = 0,
  val steps: List<String> = emptyList(),
  val source: String = "Offline",
)

object TourLocationAndRoutingClient {
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private const val TIMEOUT_MS = 7_500
  private val routeMemoryCache = LruCache<String, RouteGeometryResult>(100)
  private val searchMemoryCache = LruCache<String, List<PlaceSuggestion>>(80)

  suspend fun searchPlaces(
    query: String,
    countrySet: String = "IN",
    tomTomKey: String = "",
  ): List<PlaceSuggestion> = withContext(Dispatchers.IO) {
    val q = query.trim()
    if (q.length < 2) {
      return@withContext emptyList()
    }
    val cacheKey = "${q.lowercase()}|$countrySet|${tomTomKey.isNotBlank()}"
    searchMemoryCache.get(cacheKey)?.let { return@withContext it }

    val tomTomResults = if (tomTomKey.isNotBlank()) {
      queryTomTomAutocomplete(q, countrySet, tomTomKey).ifEmpty {
        if (countrySet.isNotBlank()) queryTomTomAutocomplete(q, "", tomTomKey) else emptyList()
      }
    } else {
      emptyList()
    }

    val nominatimResults = if (tomTomResults.isEmpty()) {
      queryNominatim(q)
    } else {
      emptyList()
    }

    val remote = (tomTomResults + nominatimResults)
      .distinctBy { it.title.lowercase().trim() to String.format("%.2f", it.lat) }
      .take(8)

    val combined = if (remote.isNotEmpty()) {
      remote
    } else {
      TourPlanningEngine.searchCities(q).map {
        PlaceSuggestion(it.name, "${it.state} • ${it.tagline}", it.lat, it.lng, "Offline")
      }.take(6)
    }

    if (combined.isNotEmpty()) {
      searchMemoryCache.put(cacheKey, combined)
    }
    combined
  }

  suspend fun searchPlacesNear(
    query: String,
    nearLat: Double,
    nearLng: Double,
    isHotel: Boolean,
    countrySet: String = "IN",
    tomTomKey: String = "",
  ): List<PlaceSuggestion> = withContext(Dispatchers.IO) {
    val q = query.trim()
    if (q.length < 2 && (nearLat == 0.0 && nearLng == 0.0)) return@withContext emptyList()
    val effectiveQuery = q.ifBlank { if (isHotel) "hotel resort stay" else "tourist attraction viewpoint" }
    val tt = if (tomTomKey.isNotBlank()) {
      queryTomTomPoiNear(effectiveQuery, nearLat, nearLng, isHotel, countrySet, tomTomKey)
    } else {
      emptyList()
    }
    if (tt.isNotEmpty()) return@withContext tt
    val nomQuery = if (q.isNotBlank()) q else if (isHotel) "hotel" else "attraction"
    queryNominatimNear(nomQuery, nearLat, nearLng).ifEmpty {
      queryNominatim(effectiveQuery)
    }
  }

  suspend fun fetchWeatherForecast(
    lat: Double,
    lng: Double,
    startDateIso: String,
    endDateIso: String,
  ): String? = withContext(Dispatchers.IO) {
    if (lat == 0.0 && lng == 0.0) return@withContext null
    runCatching {
      val url = URL(
        "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lng&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=14",
      )
      val body = httpGet(url) ?: return@runCatching null
      val daily = json.parseToJsonElement(body).jsonObject["daily"]?.jsonObject ?: return@runCatching null
      val times = daily["time"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }.orEmpty()
      val highs = daily["temperature_2m_max"]?.jsonArray?.mapNotNull { it.jsonPrimitive.doubleOrNull }.orEmpty()
      val lows = daily["temperature_2m_min"]?.jsonArray?.mapNotNull { it.jsonPrimitive.doubleOrNull }.orEmpty()
      val rain = daily["precipitation_probability_max"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }.orEmpty()
      if (times.isEmpty() || highs.isEmpty() || lows.isEmpty()) return@runCatching null
      val idx = times.indexOf(startDateIso).takeIf { it >= 0 } ?: 0
      val hi = highs.getOrNull(idx)?.roundToInt() ?: highs.first().roundToInt()
      val lo = lows.getOrNull(idx)?.roundToInt() ?: lows.first().roundToInt()
      val rainPct = rain.getOrNull(idx) ?: rain.firstOrNull() ?: 0
      val tag = if (rainPct >= 45) "Rain possible" else "Clear / Pleasant"
      "$tag • ${lo}–${hi}°C • Rain ${rainPct}% (Open-Meteo)"
    }.getOrNull()
  }

  suspend fun geocodePlace(
    query: String,
    countrySet: String = "IN",
    tomTomKey: String = "",
  ): Pair<Double, Double>? = withContext(Dispatchers.IO) {
    val trimmed = query.trim()
    TourPlanningEngine.cityCatalog
      .firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
      ?.let { return@withContext it.lat to it.lng }
    if (tomTomKey.isNotBlank()) {
      val tt = queryTomTomAutocomplete(trimmed, countrySet, tomTomKey).firstOrNull()
      if (tt != null) return@withContext tt.lat to tt.lng
    }
    val nom = queryNominatim(trimmed).firstOrNull()
    nom?.let { it.lat to it.lng }
  }

  suspend fun reverseGeocode(
    lat: Double,
    lng: Double,
    tomTomKey: String = "",
  ): String? = withContext(Dispatchers.IO) {
    if (tomTomKey.isNotBlank()) {
      val ttName = runCatching {
        val url = URL("https://api.tomtom.com/search/2/reverseGeocode/$lat,$lng.json?key=${tomTomKey.trim()}&radius=250")
        val body = httpGet(url) ?: return@runCatching null
        val root = json.parseToJsonElement(body).jsonObject
        val addr = root["addresses"]?.jsonArray?.firstOrNull()?.jsonObject?.get("address")?.jsonObject
        addr?.get("freeformAddress")?.jsonPrimitive?.content
          ?: addr?.get("municipality")?.jsonPrimitive?.content
      }.getOrNull()
      if (!ttName.isNullOrBlank()) return@withContext ttName
    }
    runCatching {
      val url = URL("https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lng")
      val body = httpGet(url, mapOf("User-Agent" to "RiderClubAndroid/1.0")) ?: return@runCatching null
      val root = json.parseToJsonElement(body).jsonObject
      root["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        ?: root["display_name"]?.jsonPrimitive?.content?.split(",")?.take(2)?.joinToString(", ")
    }.getOrNull()
  }

  suspend fun parseGoogleMapsUrl(
    rawUrl: String,
    tomTomKey: String = "",
  ): Result<ParsedMapPin> = withContext(Dispatchers.IO) {
    runCatching {
      val trimmed = rawUrl.trim()
      require(trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        "Enter a valid http/https Google Maps link."
      }
      var resolvedUrl = trimmed
      if ("goo.gl" in trimmed || "maps.app" in trimmed) {
        val conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
          instanceFollowRedirects = true
          connectTimeout = TIMEOUT_MS
          readTimeout = TIMEOUT_MS
          setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        runCatching {
          conn.responseCode
          resolvedUrl = conn.url.toString()
        }.also { runCatching { conn.disconnect() } }
      }

      val atRegex = Regex("""@(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""")
      val qRegex = Regex("""[?&](?:q|ll|query)=(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""")
      val bangRegex = Regex("""!3d(-?\d+(?:\.\d+)?)!4d(-?\d+(?:\.\d+)?)""")
      val match = bangRegex.find(resolvedUrl) ?: atRegex.find(resolvedUrl) ?: qRegex.find(resolvedUrl)
      val lat: Double
      val lng: Double
      if (match != null) {
        lat = match.groupValues[1].toDouble()
        lng = match.groupValues[2].toDouble()
      } else {
        error("Could not extract coordinates from Maps URL.")
      }
      val nameMatch = Regex("""/place/([^/@]+)""").find(resolvedUrl)?.groupValues?.getOrNull(1)
        ?.replace('+', ' ')
        ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }
      val resolvedName = nameMatch?.takeIf { it.isNotBlank() }
        ?: reverseGeocode(lat, lng, tomTomKey)
        ?: "Pinned Stop (${String.format("%.4f", lat)}, ${String.format("%.4f", lng)})"
      ParsedMapPin(resolvedName, lat, lng)
    }
  }

  suspend fun calculateRoute(
    waypoints: List<Pair<Double, Double>>,
    mode: TransitMode,
    tomTomKey: String = "",
    cacheDir: File? = null,
    useLiveRouting: Boolean = true,
  ): RouteGeometryResult = withContext(Dispatchers.IO) {
    if (waypoints.size < 2) {
      return@withContext RouteGeometryResult(
        points = waypoints.map { RoutePoint(it.first, it.second) },
        distanceKm = 0,
        durationMinutes = 0,
        source = "Single Point",
      )
    }
    if (!useLiveRouting || mode == TransitMode.FLIGHT || mode == TransitMode.TRAIN) {
      return@withContext buildOfflineRoute(waypoints, mode)
    }
    val key = routeCacheKey(waypoints, mode, tomTomKey.isNotBlank())
    routeMemoryCache.get(key)?.let { return@withContext it }

    val diskFile = cacheDir?.let { File(File(it, "tour_route_cache").apply { mkdirs() }, "$key.json") }
    if (diskFile != null && diskFile.exists()) {
      val cached = runCatching { json.decodeFromString<RouteGeometryResult>(diskFile.readText()) }.getOrNull()
      if (cached != null) {
        routeMemoryCache.put(key, cached)
        return@withContext cached
      }
    }

    val ttRoute = if (tomTomKey.isNotBlank()) queryTomTomRoute(waypoints, mode, tomTomKey) else null
    val result = ttRoute ?: queryOsrmRoute(waypoints, mode) ?: buildOfflineRoute(waypoints, mode)

    routeMemoryCache.put(key, result)
    if (diskFile != null) {
      runCatching { diskFile.writeText(json.encodeToString(result)) }
    }
    result
  }

  suspend fun optimizeWaypoints(
    origin: Pair<Double, Double>,
    spots: List<SightseeingSpot>,
    destination: Pair<Double, Double>?,
    tomTomKey: String = "",
  ): List<SightseeingSpot> = withContext(Dispatchers.IO) {
    val withCoords = spots.filter { it.lat != 0.0 || it.lng != 0.0 }
    val withoutCoords = spots.filter { it.lat == 0.0 && it.lng == 0.0 }
    if (withCoords.size <= 2) return@withContext spots

    if (tomTomKey.isNotBlank() && withCoords.size in 3..14) {
      val ordered = runCatching { queryTomTomBestOrder(origin, withCoords, destination, tomTomKey) }.getOrNull()
      if (!ordered.isNullOrEmpty() && ordered.size == withCoords.size) {
        return@withContext ordered + withoutCoords
      }
    }
    // Nearest-neighbor + 2-opt TSP offline heuristic
    val remaining = withCoords.toMutableList()
    val tour = mutableListOf<SightseeingSpot>()
    var cur = origin
    while (remaining.isNotEmpty()) {
      val nextIdx = remaining.indices.minBy { i ->
        rawHaversineKm(cur.first, cur.second, remaining[i].lat, remaining[i].lng)
      }
      val next = remaining.removeAt(nextIdx)
      tour += next
      cur = next.lat to next.lng
    }
    // 2-opt local improvement
    var improved = true
    var passes = 0
    while (improved && passes < 12) {
      improved = false
      passes++
      for (i in 0 until tour.size - 2) {
        for (j in i + 2 until tour.size) {
          val a = tour[i]
          val b = tour[i + 1]
          val c = tour[j]
          val d = tour.getOrNull(j + 1)
          val before = rawHaversineKm(a.lat, a.lng, b.lat, b.lng) +
            if (d != null) rawHaversineKm(c.lat, c.lng, d.lat, d.lng) else 0.0
          val after = rawHaversineKm(a.lat, a.lng, c.lat, c.lng) +
            if (d != null) rawHaversineKm(b.lat, b.lng, d.lat, d.lng) else 0.0
          if (after + 0.05 < before) {
            tour.subList(i + 1, j + 1).reverse()
            improved = true
          }
        }
      }
    }
    tour + withoutCoords
  }

  private fun queryTomTomAutocomplete(query: String, countrySet: String, apiKey: String): List<PlaceSuggestion> =
    runCatching {
      val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
      val countryParam = if (countrySet.isNotBlank()) "&countrySet=${countrySet.trim()}" else ""
      val url = URL("https://api.tomtom.com/search/2/search/$encoded.json?key=${apiKey.trim()}&typeahead=true&limit=6$countryParam")
      val body = httpGet(url) ?: return@runCatching emptyList()
      val results = json.parseToJsonElement(body).jsonObject["results"]?.jsonArray ?: return@runCatching emptyList()
      results.mapNotNull { elem ->
        val obj = elem.jsonObject
        val pos = obj["position"]?.jsonObject ?: return@mapNotNull null
        val lat = pos["lat"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
        val lng = pos["lon"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
        val poiName = obj["poi"]?.jsonObject?.get("name")?.jsonPrimitive?.content
        val addr = obj["address"]?.jsonObject
        val freeform = addr?.get("freeformAddress")?.jsonPrimitive?.content.orEmpty()
        val title = poiName?.takeIf { it.isNotBlank() }
          ?: addr?.get("municipality")?.jsonPrimitive?.content
          ?: freeform.substringBefore(",").ifBlank { query }
        PlaceSuggestion(
          title = title,
          subtitle = freeform.ifBlank { "TomTom Location" },
          lat = lat,
          lng = lng,
          source = "TomTom",
        )
      }
    }.getOrDefault(emptyList())

  private fun queryNominatim(query: String): List<PlaceSuggestion> =
    runCatching {
      val encoded = URLEncoder.encode(query, "UTF-8")
      val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=6")
      val body = httpGet(url, mapOf("User-Agent" to "RiderClubAndroid/1.0")) ?: return@runCatching emptyList()
      val arr = json.parseToJsonElement(body).jsonArray
      arr.mapNotNull { elem ->
        val obj = elem.jsonObject
        val lat = obj["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
        val lon = obj["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
        val display = obj["display_name"]?.jsonPrimitive?.content.orEmpty()
        val title = display.substringBefore(",").trim().ifBlank { query }
        PlaceSuggestion(title, display, lat, lon, "Nominatim")
      }
    }.getOrDefault(emptyList())

  private fun queryTomTomPoiNear(
    query: String,
    lat: Double,
    lng: Double,
    isHotel: Boolean,
    countrySet: String,
    apiKey: String,
  ): List<PlaceSuggestion> = runCatching {
    val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
    val categorySet = if (isHotel) "7314" else "7376,9376"
    val geoBias = if (lat != 0.0 || lng != 0.0) "&lat=$lat&lon=$lng&radius=35000" else ""
    val countryParam = if (countrySet.isNotBlank() && geoBias.isEmpty()) "&countrySet=${countrySet.trim()}" else ""
    val url = URL(
      "https://api.tomtom.com/search/2/poiSearch/$encoded.json?key=${apiKey.trim()}&limit=6&categorySet=$categorySet$geoBias$countryParam",
    )
    val body = httpGet(url) ?: return@runCatching emptyList()
    val results = json.parseToJsonElement(body).jsonObject["results"]?.jsonArray ?: return@runCatching emptyList()
    results.mapNotNull { elem ->
      val obj = elem.jsonObject
      val pos = obj["position"]?.jsonObject ?: return@mapNotNull null
      val pLat = pos["lat"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
      val pLng = pos["lon"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
      val name = obj["poi"]?.jsonObject?.get("name")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val freeform = obj["address"]?.jsonObject?.get("freeformAddress")?.jsonPrimitive?.content.orEmpty()
      PlaceSuggestion(name, freeform.ifBlank { "TomTom POI" }, pLat, pLng, "TomTom")
    }
  }.getOrDefault(emptyList())

  private fun queryNominatimNear(query: String, lat: Double, lng: Double): List<PlaceSuggestion> {
    if (lat == 0.0 && lng == 0.0) return emptyList()
    return runCatching {
      val d = 0.25
      val viewbox = "${lng - d},${lat + d},${lng + d},${lat - d}"
      val encoded = URLEncoder.encode(query, "UTF-8")
      val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=6&viewbox=$viewbox&bounded=1")
      val body = httpGet(url, mapOf("User-Agent" to "RiderClubAndroid/1.0")) ?: return@runCatching emptyList()
      val arr = json.parseToJsonElement(body).jsonArray
      arr.mapNotNull { elem ->
        val obj = elem.jsonObject
        val pLat = obj["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
        val pLon = obj["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
        val display = obj["display_name"]?.jsonPrimitive?.content.orEmpty()
        val title = display.substringBefore(",").trim().ifBlank { query }
        PlaceSuggestion(title, display, pLat, pLon, "Nominatim")
      }
    }.getOrDefault(emptyList())
  }

  private fun queryTomTomRoute(
    waypoints: List<Pair<Double, Double>>,
    mode: TransitMode,
    apiKey: String,
  ): RouteGeometryResult? = runCatching {
    val locs = waypoints.joinToString(":") { "${it.first},${it.second}" }
    val travelMode = when (mode) {
      TransitMode.BIKE -> "motorcycle"
      TransitMode.CAR, TransitMode.BUS -> "car"
      else -> "car"
    }
    val url = URL(
      "https://api.tomtom.com/routing/1/calculateRoute/$locs/json?key=${apiKey.trim()}&travelMode=$travelMode&traffic=true&computeTravelTimeFor=all",
    )
    val body = httpGet(url) ?: return@runCatching null
    val routeObj = json.parseToJsonElement(body).jsonObject["routes"]?.jsonArray?.firstOrNull()?.jsonObject
      ?: return@runCatching null
    val summary = routeObj["summary"]?.jsonObject
    val meters = summary?.get("lengthInMeters")?.jsonPrimitive?.intOrNull ?: 0
    val secs = summary?.get("travelTimeInSeconds")?.jsonPrimitive?.intOrNull ?: 0
    val delaySecs = summary?.get("trafficDelayInSeconds")?.jsonPrimitive?.intOrNull ?: 0
    val legs = routeObj["legs"]?.jsonArray ?: return@runCatching null
    val points = mutableListOf<RoutePoint>()
    legs.forEach { leg ->
      leg.jsonObject["points"]?.jsonArray?.forEach { pt ->
        val pObj = pt.jsonObject
        val lat = pObj["latitude"]?.jsonPrimitive?.doubleOrNull
        val lng = pObj["longitude"]?.jsonPrimitive?.doubleOrNull
        if (lat != null && lng != null) points += RoutePoint(lat, lng)
      }
    }
    if (points.size < 2) return@runCatching null
    RouteGeometryResult(
      points = downsample(points, 120),
      distanceKm = (meters / 1000.0).roundToInt().coerceAtLeast(1),
      durationMinutes = (secs / 60.0).roundToInt().coerceAtLeast(10),
      trafficDelayMinutes = (delaySecs / 60.0).roundToInt().coerceAtLeast(0),
      source = "TomTom Traffic",
    )
  }.getOrNull()

  private fun queryTomTomBestOrder(
    origin: Pair<Double, Double>,
    spots: List<SightseeingSpot>,
    destination: Pair<Double, Double>?,
    apiKey: String,
  ): List<SightseeingSpot>? {
    val dest = destination ?: (spots.last().lat to spots.last().lng)
    val allPoints = listOf(origin) + spots.map { it.lat to it.lng } + listOf(dest)
    val locs = allPoints.joinToString(":") { "${it.first},${it.second}" }
    val url = URL(
      "https://api.tomtom.com/routing/1/calculateRoute/$locs/json?key=${apiKey.trim()}&travelMode=motorcycle&computeBestOrder=true",
    )
    val body = httpGet(url) ?: return null
    val root = json.parseToJsonElement(body).jsonObject
    val optArr = root["optimizedWaypoints"]?.jsonArray ?: return null
    val reordered = optArr.mapNotNull { elem ->
      val providedIdx = elem.jsonObject["providedIndex"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
      // providedIndex is 0-based over intermediate waypoints (spots)
      spots.getOrNull(providedIdx)
    }
    return reordered.takeIf { it.size == spots.size }
  }

  private fun queryOsrmRoute(
    waypoints: List<Pair<Double, Double>>,
    mode: TransitMode,
  ): RouteGeometryResult? = runCatching {
    val coords = waypoints.joinToString(";") { "${it.second},${it.first}" }
    val url = URL("https://router.project-osrm.org/route/v1/driving/$coords?overview=full&geometries=geojson")
    val body = httpGet(url) ?: return@runCatching null
    val routeObj = json.parseToJsonElement(body).jsonObject["routes"]?.jsonArray?.firstOrNull()?.jsonObject
      ?: return@runCatching null
    val meters = routeObj["distance"]?.jsonPrimitive?.doubleOrNull ?: 0.0
    val secs = routeObj["duration"]?.jsonPrimitive?.doubleOrNull ?: 0.0
    val coordArr = routeObj["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return@runCatching null
    val points = coordArr.mapNotNull { pair ->
      val arr = pair.jsonArray
      val lon = arr.getOrNull(0)?.jsonPrimitive?.doubleOrNull
      val lat = arr.getOrNull(1)?.jsonPrimitive?.doubleOrNull
      if (lat != null && lon != null) RoutePoint(lat, lon) else null
    }
    if (points.size < 2) return@runCatching null
    val speedFactor = if (mode == TransitMode.BIKE) 1.08 else 1.0
    RouteGeometryResult(
      points = downsample(points, 120),
      distanceKm = (meters / 1000.0).roundToInt().coerceAtLeast(1),
      durationMinutes = ((secs / 60.0) * speedFactor).roundToInt().coerceAtLeast(10),
      trafficDelayMinutes = 0,
      source = "OSRM",
    )
  }.getOrNull()

  private fun buildOfflineRoute(waypoints: List<Pair<Double, Double>>, mode: TransitMode): RouteGeometryResult {
    var totalKm = 0
    for (i in 0 until waypoints.size - 1) {
      val (lat1, lng1) = waypoints[i]
      val (lat2, lng2) = waypoints[i + 1]
      totalKm += TourPlanningEngine.haversineKm(lat1, lng1, lat2, lng2)
    }
    val duration = TourPlanningEngine.estimateTransitDurationMinutes(
      distanceKm = totalKm,
      mode = mode,
      pauseEveryKm = 80,
      restMinutes = 20,
    )
    return RouteGeometryResult(
      points = waypoints.map { RoutePoint(it.first, it.second) },
      distanceKm = totalKm,
      durationMinutes = duration,
      trafficDelayMinutes = 0,
      source = "Offline Estimate",
    )
  }

  private fun downsample(points: List<RoutePoint>, maxCount: Int): List<RoutePoint> {
    if (points.size <= maxCount) return points
    val step = (points.size - 1).toFloat() / (maxCount - 1)
    return (0 until maxCount).map { idx ->
      points[(idx * step).roundToInt().coerceIn(0, points.lastIndex)]
    }
  }

  private fun routeCacheKey(waypoints: List<Pair<Double, Double>>, mode: TransitMode, hasTomTom: Boolean): String {
    val raw = "${mode.name}|$hasTomTom|" + waypoints.joinToString(";") {
      "${String.format("%.3f", it.first)},${String.format("%.3f", it.second)}"
    }
    val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }
  }

  private fun httpGet(url: URL, headers: Map<String, String> = emptyMap()): String? {
    val conn = (url.openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      connectTimeout = TIMEOUT_MS
      readTimeout = TIMEOUT_MS
      headers.forEach { (k, v) -> setRequestProperty(k, v) }
    }
    return try {
      if (conn.responseCode in 200..299) {
        conn.inputStream?.bufferedReader()?.use { it.readText() }
      } else null
    } finally {
      conn.disconnect()
    }
  }

  private fun rawHaversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
      cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    return 2.0 * r * atan2(sqrt(a), sqrt(1.0 - a))
  }
}
