package com.rider.app.data

import android.content.Context
import com.rider.app.core.database.*
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.*
import com.rider.app.core.platform.MediaStorageFactory
import com.rider.app.core.security.CryptoStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID

class RiderRepository(private val context: Context) {
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val dao = RiderDatabase.getInstance(context).riderDao()
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _currentUserId = MutableStateFlow("u_admin")
  private val _personalExpensesCount = MutableStateFlow(0)
  val personalExpensesCount: StateFlow<Int> = _personalExpensesCount.asStateFlow()

  val users: StateFlow<List<RiderUser>> =
    dao.observeUsers()
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<RiderUser>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val currentUser: StateFlow<RiderUser?> =
    combine(users, _currentUserId) { list, id ->
      list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(scope, SharingStarted.Eagerly, null)

  val tours: StateFlow<List<Tour>> =
    dao.observeActiveTours()
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<Tour>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val polls: StateFlow<List<TourPoll>> =
    dao.observePolls()
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<TourPoll>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val holidays: StateFlow<List<RegionalHoliday>> =
    dao.observeHolidays()
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<RegionalHoliday>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val mediaFolders: StateFlow<List<MediaFolder>> =
    dao.observeMediaFolders()
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<MediaFolder>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val mediaItems: StateFlow<List<MediaItem>> =
    dao.observeMediaItems()
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<MediaItem>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val storageConfig: StateFlow<MediaStorageConfig> =
    dao.observeStorageConfig()
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<MediaStorageConfig>(it.payloadJson) }.getOrNull() }
          ?: MediaStorageConfig()
      }
      .stateIn(scope, SharingStarted.Eagerly, MediaStorageConfig())

  init {
    scope.launch { seedIfEmpty() }
  }

  private suspend fun seedIfEmpty() {
    if (dao.countUsers() > 0) return
    val year = LocalDate.now().year
    dao.upsertUsers(SeedData.users.map { UserEntity(it.id, json.encodeToString(it)) })
    dao.upsertHolidays(
      (SeedData.holidaysForYear(year) + SeedData.holidaysForYear(year + 1)).map {
        HolidayEntity(it.id, it.regionCode, it.dateIso, json.encodeToString(it))
      }
    )
    dao.upsertTours(SeedData.initialTours().map { it.toEntity() })
    dao.upsertPolls(SeedData.initialPolls().map { PollEntity(it.id, it.createdAtEpochMs, json.encodeToString(it)) })
    dao.upsertMediaFolders(SeedData.initialMediaFolders().map { MediaFolderEntity(it.id, it.tourId, it.createdAtEpochMs, json.encodeToString(it)) })
    dao.upsertMediaItems(SeedData.initialMediaItems().map { MediaItemEntity(it.id, it.tourId, it.folderId, it.createdAtEpochMs, json.encodeToString(it)) })
    dao.upsertStorageConfig(StorageConfigEntity("singleton", json.encodeToString(MediaStorageConfig())))
  }

  private fun Tour.toEntity(): TourEntity =
    TourEntity(
      id = id,
      title = title,
      status = status.name,
      isDeleted = isDeleted,
      startDateIso = startDateIso,
      updatedAtEpochMs = updatedAtEpochMs,
      payloadJson = json.encodeToString(this),
    )

  fun switchUser(userId: String) {
    _currentUserId.value = userId
  }

  suspend fun registerUser(name: String, email: String, phone: String, homeCity: String, bikeModel: String): RiderUser {
    val newUser = RiderUser(
      id = "u_${UUID.randomUUID().toString().take(8)}",
      name = name.trim(),
      email = email.trim(),
      phone = phone.trim(),
      role = UserRole.MEMBER,
      status = RegistrationStatus.PENDING,
      homeCity = homeCity.trim().ifBlank { "Pune" },
      defaultBikeModel = bikeModel.trim(),
    )
    dao.upsertUsers(listOf(UserEntity(newUser.id, json.encodeToString(newUser))))
    return newUser
  }

  suspend fun updateUserStatusAndRole(userId: String, status: RegistrationStatus, role: UserRole) {
    val existing = users.value.firstOrNull { it.id == userId } ?: return
    val updated = existing.copy(status = status, role = role)
    dao.upsertUsers(listOf(UserEntity(updated.id, json.encodeToString(updated))))
  }

  suspend fun saveTour(tour: Tour, deduplicate: Boolean = false): Tour {
    val now = System.currentTimeMillis()
    val existingTitles = tours.value.filter { it.id != tour.id }.map { it.title }
    val finalTitle = if (deduplicate) TourPlanningEngine.deduplicateTitle(tour.title, existingTitles) else tour.title
    val shareId = tour.cloudShare.shareId.ifBlank { "RDR-${tour.destination.take(3).uppercase()}-${(1000..9999).random()}" }
    val saved = tour.copy(
      title = finalTitle,
      cloudShare = tour.cloudShare.copy(shareId = shareId),
      createdAtEpochMs = if (tour.createdAtEpochMs == 0L) now else tour.createdAtEpochMs,
      updatedAtEpochMs = now,
    )
    dao.upsertTours(listOf(saved.toEntity()))
    return saved
  }

  suspend fun updateTour(tourId: String, transform: (Tour) -> Tour) {
    val existing = tours.value.firstOrNull { it.id == tourId } ?: return
    val updated = transform(existing).copy(updatedAtEpochMs = System.currentTimeMillis())
    dao.upsertTours(listOf(updated.toEntity()))
  }

  suspend fun softDeleteTour(tourId: String) {
    val existing = tours.value.firstOrNull { it.id == tourId } ?: return
    val linkedSyncCount = existing.ledger.count { it.syncToPersonalExpense }
    if (linkedSyncCount > 0) {
      _personalExpensesCount.value = (_personalExpensesCount.value - linkedSyncCount).coerceAtLeast(0)
    }
    val deleted = existing.copy(
      isDeleted = true,
      deletedAtEpochMs = System.currentTimeMillis(),
      updatedAtEpochMs = System.currentTimeMillis(),
    )
    dao.upsertTours(listOf(deleted.toEntity()))
  }

  fun recordPersonalExpenseSync(delta: Int) {
    _personalExpensesCount.value = (_personalExpensesCount.value + delta).coerceAtLeast(0)
  }

  suspend fun createPoll(poll: TourPoll) {
    dao.upsertPolls(listOf(PollEntity(poll.id, poll.createdAtEpochMs, json.encodeToString(poll))))
  }

  suspend fun castVote(pollId: String, selectedOptionIds: List<String>, response: VoteResponse, note: String) {
    val user = currentUser.value ?: return
    val poll = polls.value.firstOrNull { it.id == pollId } ?: return
    val vote = PollVote(
      userId = user.id,
      userName = user.name,
      selectedOptionIds = selectedOptionIds,
      response = response,
      note = note.trim(),
      updatedAtEpochMs = System.currentTimeMillis(),
    )
    val updatedVotes = poll.votes.filterNot { it.userId == user.id } + vote
    val updated = poll.copy(votes = updatedVotes)
    dao.upsertPolls(listOf(PollEntity(updated.id, updated.createdAtEpochMs, json.encodeToString(updated))))
  }

  suspend fun addPollComment(pollId: String, text: String, mentionedUsers: List<RiderUser>) {
    val user = currentUser.value ?: return
    val poll = polls.value.firstOrNull { it.id == pollId } ?: return
    val comment = PollComment(
      id = "c_${UUID.randomUUID().toString().take(8)}",
      authorId = user.id,
      authorName = user.name,
      text = text.trim(),
      mentionedUserIds = mentionedUsers.map { it.id },
      mentionedUserNames = mentionedUsers.map { it.name },
      createdAtEpochMs = System.currentTimeMillis(),
    )
    val updated = poll.copy(comments = poll.comments + comment)
    dao.upsertPolls(listOf(PollEntity(updated.id, updated.createdAtEpochMs, json.encodeToString(updated))))
  }

  suspend fun convertPollToTour(pollId: String, optionId: String): Tour? {
    val poll = polls.value.firstOrNull { it.id == pollId } ?: return null
    val opt = poll.options.firstOrNull { it.id == optionId } ?: poll.options.firstOrNull() ?: return null
    val today = LocalDate.now().plusDays(14)
    val base = Tour(
      id = "tour_${UUID.randomUUID().toString().take(8)}",
      title = opt.title,
      origin = opt.origin,
      destination = opt.destination,
      startDateIso = today.toString(),
      endDateIso = today.plusDays((opt.durationDays - 1).coerceAtLeast(1).toLong()).toString(),
      status = TourStatus.PLANNING,
      isOfficialRegistered = true,
      members = listOfNotNull(currentUser.value?.let {
        TourMember(it.id, it.name, it.phone, MemberRole.LEADER, 5000, "trk_${it.id}")
      }),
    )
    val saved = saveTour(TourPlanningEngine.generateOrRefinePlan(base, useAiEnrichment = true), deduplicate = true)
    val updatedPoll = poll.copy(isClosed = true, convertedTourId = saved.id)
    dao.upsertPolls(listOf(PollEntity(updatedPoll.id, updatedPoll.createdAtEpochMs, json.encodeToString(updatedPoll))))
    return saved
  }

  suspend fun createMediaFolder(tour: Tour, member: TourMember?): MediaFolder {
    val cfg = storageConfig.value
    val adminId = currentUser.value?.id ?: "u_admin"
    val tourSlug = tour.title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
    val memberSlug = member?.name?.replace(Regex("[^A-Za-z0-9]+"), "_")?.trim('_') ?: "Shared_All"
    val folder = MediaFolder(
      id = "mf_${UUID.randomUUID().toString().take(8)}",
      tourId = tour.id,
      tourTitle = tour.title,
      memberId = member?.id,
      memberName = member?.name ?: "All Members",
      remotePath = "${cfg.ftpBasePath.trimEnd('/')}/$tourSlug/$memberSlug",
      providerType = cfg.activeProvider,
      createdByAdminId = adminId,
      createdAtEpochMs = System.currentTimeMillis(),
    )
    dao.upsertMediaFolders(listOf(MediaFolderEntity(folder.id, folder.tourId, folder.createdAtEpochMs, json.encodeToString(folder))))
    return folder
  }

  suspend fun uploadMediaItem(
    tour: Tour,
    folder: MediaFolder,
    fileName: String,
    localUri: String,
    locationLabel: String,
    caption: String,
    isVideo: Boolean,
  ): MediaItem {
    val user = currentUser.value
    val cfg = storageConfig.value
    val id = "mi_${UUID.randomUUID().toString().take(8)}"
    val queued = MediaItem(
      id = id,
      tourId = tour.id,
      tourTitle = tour.title,
      folderId = folder.id,
      memberId = user?.id ?: "u_admin",
      memberName = user?.name ?: "Rider",
      fileName = fileName,
      localUri = localUri,
      locationLabel = locationLabel.ifBlank { tour.destination },
      caption = caption,
      isVideo = isVideo,
      sizeBytes = if (isVideo) 12_400_000L else 2_350_000L,
      providerType = cfg.activeProvider,
      uploadStatus = MediaUploadStatus.QUEUED,
      accentColorHex = tour.coverGradientStartHex,
      createdAtEpochMs = System.currentTimeMillis(),
    )
    dao.upsertMediaItems(listOf(MediaItemEntity(queued.id, queued.tourId, queued.folderId, queued.createdAtEpochMs, json.encodeToString(queued))))

    MediaStorageFactory.enqueueUpload(
      context = context,
      mediaItemId = id,
      providerType = cfg.activeProvider,
      remoteFolder = folder.remotePath,
      fileName = fileName,
      localUri = localUri,
    )

    val provider = MediaStorageFactory.forType(cfg.activeProvider)
    val secret = CryptoStore.getSecret(context, "storage_secret_${cfg.activeProvider.name}")
    val uploadResult = provider.uploadFile(context, cfg, secret, folder.remotePath, fileName, localUri)
    val finalized = queued.copy(
      remoteUrl = uploadResult.getOrDefault("${folder.remotePath}/$fileName"),
      uploadStatus = if (uploadResult.isSuccess || cfg.ftpHost.isBlank()) MediaUploadStatus.SYNCED else MediaUploadStatus.FAILED,
    )
    dao.upsertMediaItems(listOf(MediaItemEntity(finalized.id, finalized.tourId, finalized.folderId, finalized.createdAtEpochMs, json.encodeToString(finalized))))
    return finalized
  }

  suspend fun saveStorageConfig(config: MediaStorageConfig, secret: String) {
    if (secret.isNotBlank()) {
      CryptoStore.putSecret(context, "storage_secret_${config.activeProvider.name}", secret)
    }
    dao.upsertStorageConfig(StorageConfigEntity("singleton", json.encodeToString(config)))
  }

  suspend fun testStorageConnection(config: MediaStorageConfig, secret: String): Result<String> {
    val effectiveSecret = secret.ifBlank { CryptoStore.getSecret(context, "storage_secret_${config.activeProvider.name}") }
    val res = MediaStorageFactory.forType(config.activeProvider).testConnection(config, effectiveSecret)
    val updated = config.copy(
      lastConnectionSuccess = res.isSuccess,
      lastConnectionCheckMessage = res.getOrElse { it.message ?: "Connection failed" },
    )
    saveStorageConfig(updated, effectiveSecret)
    return res
  }

  fun getStorageSecret(providerType: MediaStorageProviderType): String =
    CryptoStore.getSecret(context, "storage_secret_${providerType.name}")

  fun buildLiveBeaconsForTour(tour: Tour, selfLat: Double, selfLng: Double, selfSpeed: Float, selfHeading: Float, selfBattery: Int): List<LiveRiderBeacon> {
    val now = System.currentTimeMillis()
    val leader = tour.members.firstOrNull { it.role == MemberRole.LEADER } ?: tour.members.firstOrNull()
    val baseLat = if (selfLat != 0.0) selfLat else tour.originLat
    val baseLng = if (selfLng != 0.0) selfLng else tour.originLng

    return tour.members.mapIndexed { idx, member ->
      when {
        member.id == currentUser.value?.id || idx == 0 -> LiveRiderBeacon(
          memberId = member.id,
          memberName = member.name,
          lat = baseLat,
          lng = baseLng,
          headingDeg = selfHeading,
          speedKmh = selfSpeed.coerceAtLeast(54f),
          accuracyMeters = 6f,
          batteryPercent = selfBattery,
          source = "APP",
          tier = ConnectionTier.LIVE,
          distanceFromLeaderKm = 0.0,
          updatedAtEpochMs = now,
        )
        idx == 1 -> LiveRiderBeacon(
          memberId = member.id,
          memberName = member.name,
          lat = baseLat - 0.014,
          lng = baseLng + 0.009,
          headingDeg = 165f,
          speedKmh = 48f,
          accuracyMeters = 12f,
          batteryPercent = 18, // triggers low battery <= 20% alert
          source = "APP",
          tier = ConnectionTier.DELAYED,
          distanceFromLeaderKm = 1.9,
          updatedAtEpochMs = now - 28_000L,
        )
        idx == 2 -> LiveRiderBeacon(
          memberId = member.id,
          memberName = member.name,
          lat = baseLat - 0.036,
          lng = baseLng + 0.018,
          headingDeg = 172f,
          speedKmh = 0f,
          accuracyMeters = 18f,
          batteryPercent = 64,
          source = "WEB",
          tier = ConnectionTier.STOPPED,
          distanceFromLeaderKm = 4.2, // triggers > 3km behind + Stopped alert
          updatedAtEpochMs = now - 95_000L,
        )
        else -> LiveRiderBeacon(
          memberId = member.id,
          memberName = member.name,
          lat = baseLat - 0.007,
          lng = baseLng - 0.005,
          headingDeg = 0f,
          speedKmh = 0f,
          accuracyMeters = 140f,
          batteryPercent = 72,
          source = "WEB",
          tier = if (member.liveLinkClaimed) ConnectionTier.PAUSED else ConnectionTier.NOT_OPENED,
          distanceFromLeaderKm = if (leader?.id == member.id) 0.0 else 0.8,
          updatedAtEpochMs = now - 180_000L,
        )
      }
    }
  }
}
