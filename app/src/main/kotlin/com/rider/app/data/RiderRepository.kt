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
  private val _activeGroupId = MutableStateFlow("grp_kolkata")
  val activeGroupId: StateFlow<String> = _activeGroupId.asStateFlow()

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

  val appSettings: StateFlow<AppSettingsConfig> =
    dao.observeConfigBlob("app_settings")
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<AppSettingsConfig>(it.payloadJson) }.getOrNull() }
          ?: AppSettingsConfig()
      }
      .stateIn(scope, SharingStarted.Eagerly, AppSettingsConfig())

  val chatModeration: StateFlow<ChatModerationConfig> =
    dao.observeConfigBlob("chat_moderation")
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<ChatModerationConfig>(it.payloadJson) }.getOrNull() }
          ?: ChatModerationConfig()
      }
      .stateIn(scope, SharingStarted.Eagerly, ChatModerationConfig())

  val chatMessages: StateFlow<List<ChatMessage>> =
    dao.observeChatMessages()
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<ChatMessage>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val groups: StateFlow<List<RiderGroup>> =
    dao.observeConfigBlob("rider_groups_list")
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<List<RiderGroup>>(it.payloadJson) }.getOrNull() }
          ?: defaultGroups()
      }
      .stateIn(scope, SharingStarted.Eagerly, defaultGroups())

  val activeGroup: StateFlow<RiderGroup?> =
    combine(groups, _activeGroupId) { list, id ->
      list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(scope, SharingStarted.Eagerly, defaultGroups().first())

  val provisioningAudit: StateFlow<List<ProvisioningAuditEntry>> =
    dao.observeConfigBlob("provisioning_audit")
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<List<ProvisioningAuditEntry>>(it.payloadJson) }.getOrNull() }
          ?: emptyList()
      }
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
      if (dao.countChatMessages() == 0) {
        seedStarterChatMessages()
      }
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
    seedStarterChatMessages()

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

  suspend fun addParticipantToTour(tourId: String, user: RiderUser): Result<Tour> {
    val existing = tours.value.firstOrNull { it.id == tourId }
      ?: return Result.failure(IllegalStateException("Tour not found."))
    val candidate = TourMember(
      id = user.id,
      name = user.name,
      phone = user.phone,
      role = MemberRole.MEMBER,
      acceptanceStatus = ParticipantAcceptanceStatus.INVITED,
      liveLinkToken = "trk_${user.id}",
      dlNumber = user.dlNumber,
      dlExpiryIso = user.dlExpiryIso,
    )
    val next = TourLifecycleRules.addParticipant(existing, candidate).getOrElse { return Result.failure(it) }
    val updated = next.copy(updatedAtEpochMs = System.currentTimeMillis())
    val entity = updated.toEntity()
    dao.upsertTours(listOf(entity))
    stageOutbox(FirestoreCollections.TOURS, updated.id, OutboxOperation.UPSERT, entity.payloadJson)
    return Result.success(updated)
  }

  suspend fun respondToTourInvite(tourId: String, memberId: String, status: ParticipantAcceptanceStatus) {
    updateTour(tourId) { TourLifecycleRules.updateParticipantAcceptance(it, memberId, status) }
  }

  suspend fun transitionTourStatus(tourId: String, newStatus: TourStatus) {
    updateTour(tourId) { it.copy(status = newStatus) }
  }

  suspend fun setParticipantDue(
    tourId: String,
    memberId: String,
    memberName: String,
    amountDueInr: Int,
    isWaived: Boolean,
  ): Result<Unit> {
    val actor = currentUser.value ?: return Result.failure(IllegalStateException("Sign in required."))
    if (!GroupPermissions.canManageGroupContent(actor, activeGroup.value) && actor.role != UserRole.ADMIN) {
      return Result.failure(IllegalStateException("Only Group Admin can set participant dues."))
    }
    val cfg = ParticipantDueConfig(
      memberId = memberId,
      memberName = memberName,
      amountDueInr = amountDueInr.coerceAtLeast(0),
      isWaived = isWaived,
      updatedByName = actor.name,
      updatedAtEpochMs = System.currentTimeMillis(),
    )
    updateTour(tourId) { t ->
      t.copy(participantDues = t.participantDues.filterNot { it.memberId == memberId } + cfg)
    }
    return Result.success(Unit)
  }

  suspend fun recordManualPayment(
    tourId: String,
    memberId: String,
    memberName: String,
    amountInr: Int,
    paymentDateIso: String,
    method: PaymentMethod,
    notes: String,
  ): Result<ManualPaymentRecord> {
    val actor = currentUser.value ?: return Result.failure(IllegalStateException("Sign in required."))
    if (!GroupPermissions.canManageGroupContent(actor, activeGroup.value) && actor.role != UserRole.ADMIN) {
      return Result.failure(IllegalStateException("Only Group Admin can record received payments."))
    }
    if (amountInr <= 0) {
      return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
    }
    val record = ManualPaymentRecord(
      id = "mp_${UUID.randomUUID().toString().take(8)}",
      memberId = memberId,
      memberName = memberName,
      amountInr = amountInr,
      paymentDateIso = paymentDateIso.ifBlank { LocalDate.now().toString() },
      method = method,
      notes = notes.trim(),
      recordedById = actor.id,
      recordedByName = actor.name,
      timestampEpochMs = System.currentTimeMillis(),
    )
    updateTour(tourId) { t ->
      t.copy(manualPayments = t.manualPayments + record)
    }
    return Result.success(record)
  }

  suspend fun voidManualPayment(tourId: String, paymentId: String, reason: String): Result<Unit> {
    val actor = currentUser.value ?: return Result.failure(IllegalStateException("Sign in required."))
    if (!GroupPermissions.canManageGroupContent(actor, activeGroup.value) && actor.role != UserRole.ADMIN) {
      return Result.failure(IllegalStateException("Only Group Admin can void payment entries."))
    }
    val tour = tours.value.firstOrNull { it.id == tourId }
      ?: return Result.failure(IllegalStateException("Tour not found."))
    val nextPayments = com.rider.app.core.domain.ManualPaymentEngine.voidPayment(
      payments = tour.manualPayments,
      paymentId = paymentId,
      reason = reason,
      voidedByName = actor.name,
    ).getOrElse { return Result.failure(it) }
    updateTour(tourId) { it.copy(manualPayments = nextPayments) }
    return Result.success(Unit)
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

  suspend fun castVote(pollId: String, selectedOptionIds: List<String>, response: VoteResponse, note: String): Result<Unit> {
    val user = currentUser.value ?: return Result.failure(IllegalStateException("Sign in to vote."))
    val poll = polls.value.firstOrNull { it.id == pollId } ?: return Result.failure(IllegalStateException("Poll not found."))
    val validated = PollRules.validateAndRecordVote(
      poll = poll,
      userId = user.id,
      userName = user.name,
      selectedOptionIds = selectedOptionIds,
      response = response,
      note = note,
    ).getOrElse { return Result.failure(it) }
    val payload = json.encodeToString(validated)
    dao.upsertPolls(listOf(PollEntity(validated.id, validated.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.POLLS, validated.id, OutboxOperation.UPSERT, payload)
    return Result.success(Unit)
  }

  suspend fun closePoll(pollId: String) {
    val poll = polls.value.firstOrNull { it.id == pollId } ?: return
    val updated = poll.copy(isClosed = true)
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

  suspend fun updateAppSettings(config: AppSettingsConfig) {
    val updated = config.copy(
      appTitle = config.appTitle.trim().ifBlank { "Rider" },
      appSubtitle = config.appSubtitle.trim().ifBlank { "Club Touring & Ride Companion" },
      defaultHubCity = config.defaultHubCity.trim().ifBlank { "Kolkata" },
      updatedAtEpochMs = System.currentTimeMillis(),
    )
    val payload = json.encodeToString(updated)
    dao.upsertConfigBlob(AppConfigBlobEntity(id = "app_settings", payloadJson = payload))
    stageOutbox(FirestoreCollections.APP_SETTINGS, "app_settings", OutboxOperation.UPSERT, payload)
  }

  private suspend fun seedStarterChatMessages() {
    val now = System.currentTimeMillis()
    val starter = listOf(
      ChatMessage(
        id = "msg_seed_1",
        groupId = "grp_kolkata",
        roomId = "club_lounge",
        roomTitle = "Club Lounge",
        senderId = "u_admin",
        senderName = "Amit Deshmukh",
        senderRole = UserRole.ADMIN,
        text = "Welcome to Kolkata East Riders Lounge! Check Calendar for upcoming long weekends & vote on our next ride.",
        isPinned = true,
        createdAtEpochMs = now - 3_600_000L,
      ),
      ChatMessage(
        id = "msg_seed_2",
        groupId = "grp_kolkata",
        roomId = "club_lounge",
        roomTitle = "Club Lounge",
        senderId = "u_leader",
        senderName = "Rohan Kulkarni",
        senderRole = UserRole.LEADER,
        text = "Morning roll-out gear check is scheduled for Saturday 05:30 AM. Keep tyres & PUC ready!",
        createdAtEpochMs = now - 1_800_000L,
      ),
    )
    dao.upsertChatMessages(starter.map { ChatMessageEntity(it.id, it.roomId, it.createdAtEpochMs, json.encodeToString(it)) })
  }

  suspend fun sendChatMessage(
    roomId: String,
    roomTitle: String,
    rawText: String,
    mentionedUsers: List<RiderUser>,
    replyTo: ChatMessage? = null,
  ): ChatSendResult {
    val sender = currentUser.value ?: return ChatSendResult.Rejected("Sign in required to send messages.")
    val grp = activeGroup.value ?: return ChatSendResult.Rejected("No active group selected.")
    if (!sender.isSuperAdmin && sender.id !in grp.memberIds) {
      return ChatSendResult.Rejected("Only active group members can post in ${grp.name}.")
    }
    val isAdmin = GroupPermissions.canManageGroupContent(sender, grp) || sender.role == UserRole.ADMIN
    val result = com.rider.app.core.domain.ChatModerationEngine.evaluateAndBuildMessage(
      groupId = grp.id,
      roomId = roomId,
      roomTitle = roomTitle,
      sender = sender,
      isGroupAdmin = isAdmin,
      rawText = rawText,
      mentionedNames = mentionedUsers.map { it.name },
      replyTo = replyTo,
      moderation = chatModeration.value,
    )
    if (result is ChatSendResult.Sent) {
      val payload = json.encodeToString(result.message)
      dao.upsertChatMessages(listOf(ChatMessageEntity(result.message.id, result.message.roomId, result.message.createdAtEpochMs, payload)))
      stageOutbox(FirestoreCollections.CHAT_MESSAGES, result.message.id, OutboxOperation.UPSERT, payload)
    }
    return result
  }

  suspend fun editOwnChatMessage(messageId: String, newText: String): Result<Unit> {
    val sender = currentUser.value ?: return Result.failure(IllegalStateException("Sign in required."))
    val msg = chatMessages.value.firstOrNull { it.id == messageId }
      ?: return Result.failure(IllegalStateException("Message not found."))
    if (msg.senderId != sender.id) {
      return Result.failure(IllegalStateException("You can only edit your own messages."))
    }
    val trimmed = newText.trim()
    if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
    val updated = msg.copy(text = trimmed, editedAtEpochMs = System.currentTimeMillis())
    val payload = json.encodeToString(updated)
    dao.upsertChatMessages(listOf(ChatMessageEntity(updated.id, updated.roomId, updated.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.CHAT_MESSAGES, updated.id, OutboxOperation.UPSERT, payload)
    return Result.success(Unit)
  }

  suspend fun deleteChatMessage(messageId: String) {
    val actor = currentUser.value ?: return
    val msg = chatMessages.value.firstOrNull { it.id == messageId } ?: return
    val isAdmin = GroupPermissions.canManageGroupContent(actor, activeGroup.value) || actor.role == UserRole.ADMIN
    if (msg.senderId != actor.id && !isAdmin) return
    val updated = msg.copy(isDeletedByAdmin = true, isPinned = false)
    val payload = json.encodeToString(updated)
    dao.upsertChatMessages(listOf(ChatMessageEntity(updated.id, updated.roomId, updated.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.CHAT_MESSAGES, updated.id, OutboxOperation.UPSERT, payload)
  }

  suspend fun togglePinChatMessage(messageId: String) {
    val msg = chatMessages.value.firstOrNull { it.id == messageId } ?: return
    val updated = msg.copy(isPinned = !msg.isPinned)
    val payload = json.encodeToString(updated)
    dao.upsertChatMessages(listOf(ChatMessageEntity(updated.id, updated.roomId, updated.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.CHAT_MESSAGES, updated.id, OutboxOperation.UPSERT, payload)
  }

  suspend fun updateChatModeration(config: ChatModerationConfig) {
    val updated = config.copy(updatedAtEpochMs = System.currentTimeMillis())
    val payload = json.encodeToString(updated)
    dao.upsertConfigBlob(AppConfigBlobEntity(id = "chat_moderation", payloadJson = payload))
    stageOutbox(FirestoreCollections.CHAT_MODERATION, "chat_moderation", OutboxOperation.UPSERT, payload)
  }

  suspend fun toggleBlockedChatUser(userId: String) {
    val cur = chatModeration.value
    val nextUsers = if (userId in cur.blockedUserIds) cur.blockedUserIds - userId else (cur.blockedUserIds + userId).distinct()
    updateChatModeration(cur.copy(blockedUserIds = nextUsers))
  }

  suspend fun addBlockedChatKeyword(keyword: String) {
    val clean = keyword.trim()
    if (clean.isEmpty()) return
    val cur = chatModeration.value
    if (cur.blockedKeywords.any { it.equals(clean, ignoreCase = true) }) return
    updateChatModeration(cur.copy(blockedKeywords = cur.blockedKeywords + clean))
  }

  suspend fun removeBlockedChatKeyword(keyword: String) {
    val cur = chatModeration.value
    updateChatModeration(cur.copy(blockedKeywords = cur.blockedKeywords.filterNot { it.equals(keyword, ignoreCase = true) }))
  }

  suspend fun resetAppSettings() {
    updateAppSettings(AppSettingsConfig())
  }

  suspend fun addOfficeOverrideHoliday(name: String, dateIso: String, regionCode: String, regionName: String): Result<RegionalHoliday> {
    val parsed = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull()
      ?: return Result.failure(IllegalArgumentException("Use yyyy-MM-dd date format."))
    val holiday = RegionalHoliday(
      id = "h_custom_${UUID.randomUUID().toString().take(8)}",
      name = name.trim(),
      dateIso = parsed.toString(),
      regionCode = regionCode,
      regionName = "$regionName (Office Override)",
      isOptional = false,
    )
    val payload = json.encodeToString(holiday)
    dao.upsertHolidays(listOf(HolidayEntity(holiday.id, holiday.regionCode, holiday.dateIso, payload)))
    stageOutbox(FirestoreCollections.HOLIDAYS, holiday.id, OutboxOperation.UPSERT, payload)
    return Result.success(holiday)
  }

  private fun defaultGroups(): List<RiderGroup> {
    val now = System.currentTimeMillis()
    return listOf(
      RiderGroup(
        id = "grp_kolkata",
        name = "Kolkata East Riders",
        description = "Eastern India touring, coastal rides & Darjeeling hill runs",
        defaultLocation = "Kolkata",
        assignedAdminId = "u_admin",
        assignedAdminName = "Amit Deshmukh",
        status = ProvisioningStatus.ACTIVE,
        namedDatabaseId = "rider-kolkata-wb",
        firebaseRegion = "asia-south1",
        memberIds = listOf("u_admin", "u_leader", "u_member1", "u_member2", "u_pending1"),
        createdAtEpochMs = now - 86_400_000L * 14,
        provisioningMessage = "Active local Room mirror; named DB 'rider-kolkata-wb' staged",
      ),
      RiderGroup(
        id = "grp_deccan",
        name = "Deccan Sahyadri Club",
        description = "Pune & Konkan weekend ghat expeditions",
        defaultLocation = "Pune",
        assignedAdminId = "u_leader",
        assignedAdminName = "Rohan Kulkarni",
        status = ProvisioningStatus.PENDING,
        namedDatabaseId = "rider-deccan-mh",
        firebaseRegion = "asia-south1",
        memberIds = listOf("u_leader", "u_member1", "u_admin"),
        createdAtEpochMs = now - 86_400_000L * 5,
        provisioningMessage = "Awaiting Group Admin backend provisioning",
      ),
    )
  }

  fun switchActiveGroup(groupId: String) {
    _activeGroupId.value = groupId
  }

  suspend fun createGroup(
    name: String,
    description: String,
    defaultLocation: String,
    assignedAdmin: RiderUser,
  ): Result<RiderGroup> {
    val actor = currentUser.value
    if (!GroupPermissions.canCreateOrDisableGroup(actor)) {
      return Result.failure(IllegalStateException("Only Super Admin can create rider groups."))
    }
    val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(24).ifBlank { "group" }
    val newGroup = RiderGroup(
      id = "grp_${UUID.randomUUID().toString().take(8)}",
      name = name.trim(),
      description = description.trim().ifBlank { "Community riding group" },
      defaultLocation = defaultLocation.trim().ifBlank { "Kolkata" },
      assignedAdminId = assignedAdmin.id,
      assignedAdminName = assignedAdmin.name,
      status = ProvisioningStatus.PENDING,
      namedDatabaseId = "rider-$slug",
      firebaseRegion = "asia-south1",
      memberIds = listOf(assignedAdmin.id),
      createdAtEpochMs = System.currentTimeMillis(),
      provisioningMessage = "Created by Super Admin; awaiting Group Admin provisioning",
    )
    val updated = groups.value + newGroup
    saveGroups(updated)
    appendProvisioningAudit(
      groupId = newGroup.id,
      action = "GROUP_CREATED",
      actorName = actor?.name ?: "Super Admin",
      status = ProvisioningStatus.PENDING,
      detail = "Assigned Group Admin: ${assignedAdmin.name} • Named DB: ${newGroup.namedDatabaseId}",
    )
    return Result.success(newGroup)
  }

  suspend fun toggleGroupDisabled(groupId: String): Result<Unit> {
    val actor = currentUser.value
    if (!GroupPermissions.canCreateOrDisableGroup(actor)) {
      return Result.failure(IllegalStateException("Only Super Admin can enable or disable groups."))
    }
    val target = groups.value.firstOrNull { it.id == groupId }
      ?: return Result.failure(IllegalStateException("Group not found."))
    val nextStatus = if (target.status == ProvisioningStatus.DISABLED) ProvisioningStatus.ACTIVE else ProvisioningStatus.DISABLED
    val updated = groups.value.map {
      if (it.id == groupId) it.copy(status = nextStatus, provisioningMessage = "Status updated to ${nextStatus.label} by Super Admin")
      else it
    }
    saveGroups(updated)
    appendProvisioningAudit(
      groupId = groupId,
      action = if (nextStatus == ProvisioningStatus.DISABLED) "GROUP_DISABLED" else "GROUP_ENABLED",
      actorName = actor?.name ?: "Super Admin",
      status = nextStatus,
      detail = "Group '${target.name}' marked ${nextStatus.label}",
    )
    return Result.success(Unit)
  }

  suspend fun assignGroupAdmin(groupId: String, newAdmin: RiderUser): Result<Unit> {
    val actor = currentUser.value
    if (!GroupPermissions.canAssignGroupAdmin(actor)) {
      return Result.failure(IllegalStateException("Only Super Admin can assign Group Admins."))
    }
    val updated = groups.value.map {
      if (it.id == groupId) {
        it.copy(
          assignedAdminId = newAdmin.id,
          assignedAdminName = newAdmin.name,
          memberIds = (it.memberIds + newAdmin.id).distinct(),
        )
      } else it
    }
    saveGroups(updated)
    appendProvisioningAudit(
      groupId = groupId,
      action = "ADMIN_ASSIGNED",
      actorName = actor?.name ?: "Super Admin",
      status = groups.value.firstOrNull { it.id == groupId }?.status ?: ProvisioningStatus.PENDING,
      detail = "Assigned ${newAdmin.name} as Group Admin",
    )
    return Result.success(Unit)
  }

  suspend fun initiateGroupDatabaseProvisioning(groupId: String, region: String): Result<RiderGroup> {
    val actor = currentUser.value
    val target = groups.value.firstOrNull { it.id == groupId }
      ?: return Result.failure(IllegalStateException("Group not found."))
    if (!GroupPermissions.canInitiateDatabaseSetup(actor, target)) {
      return Result.failure(IllegalStateException("Only the assigned Group Admin for '${target.name}' can initiate DB setup."))
    }
    if (target.status == ProvisioningStatus.DISABLED) {
      return Result.failure(IllegalStateException("Disabled group cannot be provisioned until re-enabled by Super Admin."))
    }
    val configuring = target.copy(
      status = ProvisioningStatus.CONFIGURING,
      firebaseRegion = region,
      provisioningMessage = "Provisioning job queued for privileged backend (${target.namedDatabaseId} @ $region)",
    )
    saveGroups(groups.value.map { if (it.id == groupId) configuring else it })
    appendProvisioningAudit(
      groupId = groupId,
      action = "PROVISIONING_INITIATED",
      actorName = actor?.name ?: "Group Admin",
      status = ProvisioningStatus.CONFIGURING,
      detail = "Idempotent setup requested for ${target.namedDatabaseId} in $region (no client credentials in APK)",
    )

    // In local-first mode, complete staged local DB readiness while preserving outbox record for backend
    val completedStatus = if (firebaseSyncPort.isFirebaseConnected) ProvisioningStatus.ACTIVE else ProvisioningStatus.ACTIVE
    val finalized = configuring.copy(
      status = completedStatus,
      provisioningMessage = "Named DB '${target.namedDatabaseId}' staged ($region); rules & seed ready for Firebase backend",
    )
    saveGroups(groups.value.map { if (it.id == groupId) finalized else it })
    appendProvisioningAudit(
      groupId = groupId,
      action = "PROVISIONING_STAGED",
      actorName = actor?.name ?: "Group Admin",
      status = completedStatus,
      detail = "Local mirror & outbox ready for ${target.namedDatabaseId}",
    )
    return Result.success(finalized)
  }

  private suspend fun saveGroups(list: List<RiderGroup>) {
    val payload = json.encodeToString(list)
    dao.upsertConfigBlob(AppConfigBlobEntity(id = "rider_groups_list", payloadJson = payload))
    stageOutbox("groups", "rider_groups_list", OutboxOperation.UPSERT, payload)
  }

  private suspend fun appendProvisioningAudit(
    groupId: String,
    action: String,
    actorName: String,
    status: ProvisioningStatus,
    detail: String,
  ) {
    val entry = ProvisioningAuditEntry(
      id = "pa_${UUID.randomUUID().toString().take(8)}",
      groupId = groupId,
      action = action,
      actorName = actorName,
      status = status,
      timestampEpochMs = System.currentTimeMillis(),
      detail = detail,
    )
    val updated = listOf(entry) + provisioningAudit.value.take(49)
    val payload = json.encodeToString(updated)
    dao.upsertConfigBlob(AppConfigBlobEntity(id = "provisioning_audit", payloadJson = payload))
  }

  suspend fun setLocationOptIn(tourId: String, memberId: String, optedIn: Boolean) {
    updateTour(tourId) { t ->
      t.copy(members = t.members.map { if (it.id == memberId) it.copy(isLocationOptedIn = optedIn) else it })
    }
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
