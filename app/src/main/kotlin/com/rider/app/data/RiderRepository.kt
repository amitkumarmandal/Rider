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
import java.io.File
import java.time.LocalDate
import java.util.UUID

class RiderRepository(
  private val context: Context,
  val firebaseSyncPort: FirebaseSyncPort = LocalOnlyFirebaseSyncPort(),
) {
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val dao = RiderDatabase.getInstance(context).riderDao()
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _currentUserId = MutableStateFlow("u_admin")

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

  val personalExpenses: StateFlow<List<PersonalExpenseEntity>> =
    dao.observePersonalExpenses()
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val syncOutbox: StateFlow<List<SyncOutboxEntity>> =
    dao.observeSyncOutbox()
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val localDbStats: StateFlow<LocalDbStats> =
    combine(
      users,
      tours,
      polls,
      holidays,
      mediaFolders,
      mediaItems,
      personalExpenses,
      dao.observeDraftCount(),
      syncOutbox,
    ) { arr ->
      @Suppress("UNCHECKED_CAST")
      val outbox = arr[8] as List<SyncOutboxEntity>
      LocalDbStats(
        usersCount = (arr[0] as List<*>).size,
        toursCount = (arr[1] as List<*>).size,
        pollsCount = (arr[2] as List<*>).size,
        holidaysCount = (arr[3] as List<*>).size,
        mediaFoldersCount = (arr[4] as List<*>).size,
        mediaItemsCount = (arr[5] as List<*>).size,
        personalExpensesCount = (arr[6] as List<*>).size,
        draftCount = arr[7] as Int,
        pendingOutboxCount = outbox.count { it.syncState != OutboxSyncState.SYNCED.name },
        totalOutboxCount = outbox.size,
      )
    }.stateIn(scope, SharingStarted.Eagerly, LocalDbStats())

  init {
    scope.launch { seedIfEmpty() }
  }

  private suspend fun seedIfEmpty() {
    val year = LocalDate.now().year
    val holidayEntities = (SeedData.holidaysForYear(year) + SeedData.holidaysForYear(year + 1)).map {
      HolidayEntity(it.id, it.regionCode, it.dateIso, json.encodeToString(it))
    }
    if (dao.countUsers() > 0) {
      // Ensure newly added regional holidays (e.g. Kolkata / West Bengal) are present on upgrades
      dao.upsertHolidays(holidayEntities.filter { it.regionCode == "IN-WB" })
      return
    }
    val userEntities = SeedData.users.map { UserEntity(it.id, json.encodeToString(it)) }
    val initialTours = SeedData.initialTours()
    val tourEntities = initialTours.map { it.toEntity() }
    val pollEntities = SeedData.initialPolls().map { PollEntity(it.id, it.createdAtEpochMs, json.encodeToString(it)) }
    val folderEntities = SeedData.initialMediaFolders().map { MediaFolderEntity(it.id, it.tourId, it.createdAtEpochMs, json.encodeToString(it)) }
    val mediaEntities = SeedData.initialMediaItems().map { MediaItemEntity(it.id, it.tourId, it.folderId, it.createdAtEpochMs, json.encodeToString(it)) }
    val cfgEntity = StorageConfigEntity("singleton", json.encodeToString(MediaStorageConfig()))

    dao.upsertUsers(userEntities)
    dao.upsertHolidays(holidayEntities)
    dao.upsertTours(tourEntities)
    dao.upsertPolls(pollEntities)
    dao.upsertMediaFolders(folderEntities)
    dao.upsertMediaItems(mediaEntities)
    dao.upsertStorageConfig(cfgEntity)

    // Seed linked personal expenses from any initial synced ledger entries
    val initialPersonal = initialTours.flatMap { tour ->
      tour.ledger.filter { it.syncToPersonalExpense }.map { tx ->
        PersonalExpenseEntity(
          id = "pe_${tx.id}",
          tourId = tour.id,
          ledgerTransactionId = tx.id,
          title = tx.title,
          amountInr = tx.amountInr,
          category = tx.expenseCategory.name,
          userId = tx.memberId,
          createdAtEpochMs = tx.timestampEpochMs,
        )
      }
    }
    initialPersonal.forEach { dao.upsertPersonalExpense(it) }

    // Stage initial records into sync_outbox so local DB is immediately backfill-ready for Firebase
    val outbox = buildList {
      userEntities.forEach { add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.USERS, it.id, OutboxOperation.UPSERT, it.payloadJson)) }
      tourEntities.forEach { add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.TOURS, it.id, OutboxOperation.UPSERT, it.payloadJson)) }
      pollEntities.forEach { add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.POLLS, it.id, OutboxOperation.UPSERT, it.payloadJson)) }
      folderEntities.forEach { add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.MEDIA_FOLDERS, it.id, OutboxOperation.UPSERT, it.payloadJson)) }
      mediaEntities.forEach { add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.MEDIA_ITEMS, it.id, OutboxOperation.UPSERT, it.payloadJson)) }
      add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.STORAGE_CONFIG, cfgEntity.id, OutboxOperation.UPSERT, cfgEntity.payloadJson))
    }
    dao.upsertOutbox(outbox)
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

  private suspend fun stageOutbox(collection: String, documentId: String, operation: OutboxOperation, payloadJson: String) {
    val entry = LocalDbMigrationHelper.createOutboxEntry(collection, documentId, operation, payloadJson)
    dao.upsertOutbox(listOf(entry))
  }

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
    val payload = json.encodeToString(newUser)
    dao.upsertUsers(listOf(UserEntity(newUser.id, payload)))
    stageOutbox(FirestoreCollections.USERS, newUser.id, OutboxOperation.UPSERT, payload)
    return newUser
  }

  suspend fun updateUserStatusAndRole(userId: String, status: RegistrationStatus, role: UserRole) {
    val existing = users.value.firstOrNull { it.id == userId } ?: return
    val updated = existing.copy(status = status, role = role)
    val payload = json.encodeToString(updated)
    dao.upsertUsers(listOf(UserEntity(updated.id, payload)))
    stageOutbox(FirestoreCollections.USERS, updated.id, OutboxOperation.UPSERT, payload)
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
    val entity = saved.toEntity()
    dao.upsertTours(listOf(entity))
    stageOutbox(FirestoreCollections.TOURS, saved.id, OutboxOperation.UPSERT, entity.payloadJson)
    return saved
  }

  suspend fun updateTour(tourId: String, transform: (Tour) -> Tour) {
    val existing = tours.value.firstOrNull { it.id == tourId } ?: return
    val updated = transform(existing).copy(updatedAtEpochMs = System.currentTimeMillis())
    val entity = updated.toEntity()
    dao.upsertTours(listOf(entity))
    stageOutbox(FirestoreCollections.TOURS, updated.id, OutboxOperation.UPSERT, entity.payloadJson)
  }

  suspend fun softDeleteTour(tourId: String) {
    val existing = tours.value.firstOrNull { it.id == tourId } ?: return
    val linked = dao.getPersonalExpensesForTour(tourId)
    dao.deletePersonalExpensesForTour(tourId)
    linked.forEach { pe ->
      stageOutbox(FirestoreCollections.PERSONAL_EXPENSES, pe.id, OutboxOperation.DELETE, "{}")
    }
    val deleted = existing.copy(
      isDeleted = true,
      deletedAtEpochMs = System.currentTimeMillis(),
      updatedAtEpochMs = System.currentTimeMillis(),
    )
    val entity = deleted.toEntity()
    dao.upsertTours(listOf(entity))
    stageOutbox(FirestoreCollections.TOURS, deleted.id, OutboxOperation.UPSERT, entity.payloadJson)
  }

  suspend fun syncPersonalExpenseFromLedger(tourId: String, tx: LedgerTransaction) {
    if (!tx.syncToPersonalExpense) return
    val pe = PersonalExpenseEntity(
      id = "pe_${tx.id}",
      tourId = tourId,
      ledgerTransactionId = tx.id,
      title = tx.title,
      amountInr = tx.amountInr,
      category = tx.expenseCategory.name,
      userId = tx.memberId,
      createdAtEpochMs = tx.timestampEpochMs,
    )
    dao.upsertPersonalExpense(pe)
    stageOutbox(
      FirestoreCollections.PERSONAL_EXPENSES,
      pe.id,
      OutboxOperation.UPSERT,
      "{\"id\":\"${pe.id}\",\"tourId\":\"${pe.tourId}\",\"title\":\"${pe.title}\",\"amountInr\":${pe.amountInr}}",
    )
  }

  suspend fun removePersonalExpenseForTx(txId: String) {
    dao.deletePersonalExpenseByTxId(txId)
    stageOutbox(FirestoreCollections.PERSONAL_EXPENSES, "pe_$txId", OutboxOperation.DELETE, "{}")
  }

  // Persistent Tour Wizard Draft APIs
  suspend fun saveWizardDraft(stepIndex: Int, draft: Tour) {
    val entity = TourDraftEntity(
      id = "wizard_active_draft",
      stepIndex = stepIndex,
      updatedAtEpochMs = System.currentTimeMillis(),
      payloadJson = json.encodeToString(draft),
    )
    dao.upsertDraft(entity)
  }

  suspend fun loadWizardDraft(): Pair<Int, Tour>? {
    val row = dao.getDraftOnce() ?: return null
    val parsed = runCatching { json.decodeFromString<Tour>(row.payloadJson) }.getOrNull() ?: return null
    return row.stepIndex to parsed
  }

  suspend fun clearWizardDraft() {
    dao.deleteDraft()
  }

  suspend fun createPoll(poll: TourPoll) {
    val payload = json.encodeToString(poll)
    dao.upsertPolls(listOf(PollEntity(poll.id, poll.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.POLLS, poll.id, OutboxOperation.UPSERT, payload)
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
    val payload = json.encodeToString(updated)
    dao.upsertPolls(listOf(PollEntity(updated.id, updated.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.POLLS, updated.id, OutboxOperation.UPSERT, payload)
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
    val payload = json.encodeToString(updated)
    dao.upsertPolls(listOf(PollEntity(updated.id, updated.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.POLLS, updated.id, OutboxOperation.UPSERT, payload)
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
    val payload = json.encodeToString(updatedPoll)
    dao.upsertPolls(listOf(PollEntity(updatedPoll.id, updatedPoll.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.POLLS, updatedPoll.id, OutboxOperation.UPSERT, payload)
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
    val payload = json.encodeToString(folder)
    dao.upsertMediaFolders(listOf(MediaFolderEntity(folder.id, folder.tourId, folder.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.MEDIA_FOLDERS, folder.id, OutboxOperation.UPSERT, payload)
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
    val payload = json.encodeToString(finalized)
    dao.upsertMediaItems(listOf(MediaItemEntity(finalized.id, finalized.tourId, finalized.folderId, finalized.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.MEDIA_ITEMS, finalized.id, OutboxOperation.UPSERT, payload)
    return finalized
  }

  suspend fun saveStorageConfig(config: MediaStorageConfig, secret: String) {
    if (secret.isNotBlank()) {
      CryptoStore.putSecret(context, "storage_secret_${config.activeProvider.name}", secret)
    }
    val payload = json.encodeToString(config)
    dao.upsertStorageConfig(StorageConfigEntity("singleton", payload))
    stageOutbox(FirestoreCollections.STORAGE_CONFIG, "singleton", OutboxOperation.UPSERT, payload)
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

  suspend fun exportLocalDatabaseSnapshot(): File =
    LocalDbMigrationHelper.exportSnapshotFile(context, dao)

  suspend fun attemptFirebaseBackfill(): Result<Int> {
    val pending = dao.getPendingOutboxOnce()
    val res = firebaseSyncPort.backfillAll(pending)
    if (res.isSuccess && pending.isNotEmpty()) {
      dao.updateOutboxState(pending.map { it.outboxKey }, OutboxSyncState.SYNCED.name)
    }
    return res
  }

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
          batteryPercent = 18,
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
          distanceFromLeaderKm = 4.2,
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
