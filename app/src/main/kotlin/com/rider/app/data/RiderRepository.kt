package com.rider.app.data

import android.content.Context
import com.rider.app.core.database.*
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.*
import com.rider.app.core.platform.AiIntegrationClient
import com.rider.app.core.platform.MediaStorageFactory
import com.rider.app.core.platform.ParsedMapPin
import com.rider.app.core.platform.PlaceSuggestion
import com.rider.app.core.platform.RouteGeometryResult
import com.rider.app.core.platform.TomTomIntegrationClient
import com.rider.app.core.platform.TourAiPlannerClient
import com.rider.app.core.platform.TourLocationAndRoutingClient
import com.rider.app.core.security.CryptoStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class RiderRepository(
  private val context: Context,
  val firebaseSyncPort: FirebaseSyncPort = LocalOnlyFirebaseSyncPort(),
) {
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val mainDb = AppMainDatabase.getInstance(context)
  private val mainDao = mainDb.mainDao()
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val sessionPrefs = SessionPreferences(context)
  private val twoWaySync = FirestoreTwoWaySync(
    context = context,
    scope = scope,
    mainDao = mainDao,
    groupDaoProvider = { gid -> groupDao(gid) },
    groupResolver = { gid -> groups.value.firstOrNull { it.id == gid } },
  )

  private val _currentUserId = MutableStateFlow("")
  private val _activeGroupId = MutableStateFlow("")
  val liveLocations: StateFlow<List<LiveRiderBeacon>> = twoWaySync.liveLocations
  private val _isSessionReady = MutableStateFlow(false)
  val isSessionReady: StateFlow<Boolean> = _isSessionReady.asStateFlow()
  private val _savedDestination = MutableStateFlow("DASHBOARD")
  val savedDestination: StateFlow<String> = _savedDestination.asStateFlow()

  private fun groupDao(groupId: String = _activeGroupId.value): RiderDao =
    GroupDatabaseManager.getDatabase(context, groupId).riderDao()

  private val dao: RiderDao
    get() = groupDao(_activeGroupId.value)

  val userAdminRepository: UserAdminRepository by lazy {
    UserAdminRepository(context, mainDao, ::groupDao, json)
  }

  // --- MAIN APP DATABASE FLOWS (Users, Login, Rider Groups, Provisioning Audit) ---
  val users: StateFlow<List<RiderUser>> =
    mainDao.observeUsers()
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<RiderUser>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val currentUser: StateFlow<RiderUser?> =
    combine(users, _currentUserId) { list, id ->
      if (id.isBlank()) null else list.firstOrNull { it.id == id }
    }.stateIn(scope, SharingStarted.Eagerly, null)

  val groups: StateFlow<List<RiderGroup>> =
    mainDao.observeBlob("rider_groups_list")
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<List<RiderGroup>>(it.payloadJson) }.getOrNull() }
          ?: defaultGroups()
      }
      .stateIn(scope, SharingStarted.Eagerly, defaultGroups())

  val activeGroup: StateFlow<RiderGroup?> =
    combine(groups, _activeGroupId) { list, id ->
      list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(scope, SharingStarted.Eagerly, defaultGroups().firstOrNull())

  val taggedGroups: StateFlow<List<RiderGroup>> =
    combine(groups, currentUser) { allGroups, user ->
      if (user == null) emptyList()
      else if (user.isSuperAdmin) allGroups
      else allGroups.filter { g -> user.id in g.memberIds || user.id in g.allAdminIds() }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

  val taggedGroupTours: StateFlow<List<GroupTaggedTour>> =
    taggedGroups
      .flatMapLatest { assigned ->
        if (assigned.isEmpty()) flowOf(emptyList())
        else combine(
          assigned.map { g ->
            groupDao(g.id).observeActiveTours().map { rows ->
              rows.mapNotNull { row ->
                runCatching { json.decodeFromString<Tour>(row.payloadJson) }.getOrNull()
                  ?.let { GroupTaggedTour(g, it) }
              }
            }
          },
        ) { arrays -> arrays.flatMap { it } }
      }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val taggedGroupPolls: StateFlow<List<GroupTaggedPoll>> =
    taggedGroups
      .flatMapLatest { assigned ->
        if (assigned.isEmpty()) flowOf(emptyList())
        else combine(
          assigned.map { g ->
            groupDao(g.id).observePolls().map { rows ->
              rows.mapNotNull { row ->
                runCatching { json.decodeFromString<TourPoll>(row.payloadJson) }.getOrNull()
                  ?.let { GroupTaggedPoll(g, it) }
              }
            }
          },
        ) { arrays -> arrays.flatMap { it } }
      }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val provisioningAudit: StateFlow<List<ProvisioningAuditEntry>> =
    mainDao.observeBlob("provisioning_audit")
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<List<ProvisioningAuditEntry>>(it.payloadJson) }.getOrNull() }
          ?: emptyList()
      }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  // --- PER-GROUP SEPARATE DATABASE FLOWS (Auto-rebound on activeGroupId switch) ---
  val tours: StateFlow<List<Tour>> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeActiveTours() }
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<Tour>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val polls: StateFlow<List<TourPoll>> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observePolls() }
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<TourPoll>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val holidays: StateFlow<List<RegionalHoliday>> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeHolidays() }
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<RegionalHoliday>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val mediaFolders: StateFlow<List<MediaFolder>> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeMediaFolders() }
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<MediaFolder>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val mediaItems: StateFlow<List<MediaItem>> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeMediaItems() }
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<MediaItem>(it.payloadJson) }.getOrNull() } }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val storageConfig: StateFlow<MediaStorageConfig> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeStorageConfig() }
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<MediaStorageConfig>(it.payloadJson) }.getOrNull() }
          ?: MediaStorageConfig()
      }
      .stateIn(scope, SharingStarted.Eagerly, MediaStorageConfig())

  val locationConfig: StateFlow<LocationProviderConfig> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeConfigBlob("location_config") }
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<LocationProviderConfig>(it.payloadJson) }.getOrNull() }
          ?: LocationProviderConfig()
      }
      .stateIn(scope, SharingStarted.Eagerly, LocationProviderConfig())

  val aiConfig: StateFlow<AiIntegrationConfig> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeConfigBlob("ai_config") }
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<AiIntegrationConfig>(it.payloadJson) }.getOrNull() }
          ?: AiIntegrationConfig()
      }
      .stateIn(scope, SharingStarted.Eagerly, AiIntegrationConfig())

  val personalExpenses: StateFlow<List<PersonalExpenseEntity>> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observePersonalExpenses() }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val syncOutbox: StateFlow<List<SyncOutboxEntity>> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeSyncOutbox() }
      .stateIn(scope, SharingStarted.Eagerly, emptyList())

  val appSettings: StateFlow<AppSettingsConfig> =
    mainDao.observeBlob("app_settings")
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<AppSettingsConfig>(it.payloadJson) }.getOrNull() }
          ?: AppSettingsConfig()
      }
      .stateIn(scope, SharingStarted.Eagerly, AppSettingsConfig())

  val chatModeration: StateFlow<ChatModerationConfig> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeConfigBlob("chat_moderation") }
      .map { entity ->
        entity?.let { runCatching { json.decodeFromString<ChatModerationConfig>(it.payloadJson) }.getOrNull() }
          ?: ChatModerationConfig()
      }
      .stateIn(scope, SharingStarted.Eagerly, ChatModerationConfig())

  val chatMessages: StateFlow<List<ChatMessage>> =
    _activeGroupId
      .flatMapLatest { gid -> groupDao(gid).observeChatMessages() }
      .map { rows -> rows.mapNotNull { runCatching { json.decodeFromString<ChatMessage>(it.payloadJson) }.getOrNull() } }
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
      _activeGroupId.flatMapLatest { gid -> groupDao(gid).observeDraftCount() },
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
    scope.launch {
      val persisted = sessionPrefs.getSessionOnce()
      seedIfEmpty()
      if (persisted.userId.isNotBlank()) {
        val restoredUser = mainDao.getAllUsersOnce()
          .mapNotNull { runCatching { json.decodeFromString<RiderUser>(it.payloadJson) }.getOrNull() }
          .firstOrNull { it.id == persisted.userId }
        if (restoredUser != null && restoredUser.status == RegistrationStatus.APPROVED) {
          _currentUserId.value = persisted.userId
        } else {
          sessionPrefs.clearSession()
        }
      }
      if (persisted.activeGroupId.isNotBlank() && _currentUserId.value.isNotBlank()) {
        _activeGroupId.value = persisted.activeGroupId
        ensureGroupDbSeeded(persisted.activeGroupId)
        twoWaySync.startGroupListeners(persisted.activeGroupId)
      }
      _savedDestination.value = if (_currentUserId.value.isNotBlank()) persisted.lastDestination else "DASHBOARD"
      twoWaySync.startMainAppListeners()
      _isSessionReady.value = true
    }
    // F11: If the currently signed-in user is suspended or rejected remotely, sign out immediately
    scope.launch {
      currentUser.collect { user ->
        if (user != null && (user.status == RegistrationStatus.SUSPENDED || user.status == RegistrationStatus.REJECTED)) {
          signOut()
        }
      }
    }
  }

  private suspend fun seedIfEmpty() {
    // One-time clean reset: keep ONLY Super Admin (7278767163 / 123) and clean groups
    if (mainDao.getBlobOnce("db_cleaned_v2") == null) {
      mainDao.deleteAllUsers()
      val userEntities = SeedData.users.map { UserEntity(it.id, json.encodeToString(it)) }
      mainDao.upsertUsers(userEntities)
      mainDao.upsertBlob(AppConfigBlobEntity("rider_groups_list", json.encodeToString(emptyList<RiderGroup>())))
      mainDao.upsertBlob(AppConfigBlobEntity("provisioning_audit", json.encodeToString(emptyList<ProvisioningAuditEntry>())))
      mainDao.upsertBlob(AppConfigBlobEntity("db_cleaned_v2", "true"))
      _currentUserId.value = ""
      _activeGroupId.value = ""
    } else {
      if (mainDao.countUsers() == 0) {
        val userEntities = SeedData.users.map { UserEntity(it.id, json.encodeToString(it)) }
        mainDao.upsertUsers(userEntities)
        mainDao.upsertBlob(AppConfigBlobEntity("rider_groups_list", json.encodeToString(emptyList<RiderGroup>())))
      }
      // Ensure Super Admin does not carry default ADMIN role unless explicitly assigned as Group Admin
      val superUser = mainDao.getAllUsersOnce()
        .mapNotNull { runCatching { json.decodeFromString<RiderUser>(it.payloadJson) }.getOrNull() }
        .firstOrNull { it.id == "u_superadmin" }
      if (mainDao.getBlobOnce("superadmin_cred_0000_v1") == null) {
        val updatedSuper = (superUser ?: SeedData.users.first()).copy(
          phone = "0000",
          password = "0000",
          isSuperAdmin = true,
          status = RegistrationStatus.APPROVED,
          role = if (superUser?.role == UserRole.ADMIN) UserRole.MEMBER else (superUser?.role ?: UserRole.MEMBER),
        )
        mainDao.upsertUsers(listOf(UserEntity(updatedSuper.id, json.encodeToString(updatedSuper))))
        mainDao.upsertBlob(AppConfigBlobEntity("superadmin_cred_0000_v1", "true"))
      } else if (superUser != null && superUser.isSuperAdmin && superUser.role == UserRole.ADMIN) {
        val normalized = superUser.copy(role = UserRole.MEMBER)
        mainDao.upsertUsers(listOf(UserEntity(normalized.id, json.encodeToString(normalized))))
      }
    }

    // One-time database clear preserving Groups, Group Firebase DB configs & Group Admin credentials,
    // and setting up Admin credential (username: 123, password: 123).
    if (mainDao.getBlobOnce("db_clear_keep_groups_admin_123_v1") == null) {
      val currentGroups = mainDao.getBlobOnce("rider_groups_list")
        ?.let { runCatching { json.decodeFromString<List<RiderGroup>>(it.payloadJson) }.getOrNull() }
        ?: emptyList()
      val groupAdminIds = currentGroups.flatMap { it.allAdminIds() }.toSet()
      val existingUsers = mainDao.getAllUsersOnce()
        .mapNotNull { runCatching { json.decodeFromString<RiderUser>(it.payloadJson) }.getOrNull() }

      val preservedAdmins = existingUsers.filter { u ->
        u.isSuperAdmin || u.id in groupAdminIds || u.role == UserRole.ADMIN
      }.toMutableList()

      val existing123Idx = preservedAdmins.indexOfFirst { normalizePhone(it.phone) == "123" }
      if (existing123Idx >= 0) {
        preservedAdmins[existing123Idx] = preservedAdmins[existing123Idx].copy(
          phone = "123",
          password = "123",
          role = UserRole.ADMIN,
          status = RegistrationStatus.APPROVED,
        )
      } else {
        preservedAdmins.add(
          RiderUser(
            id = "u_admin_123",
            name = "Admin",
            email = "admin@riderclub.in",
            phone = "123",
            password = "123",
            role = UserRole.ADMIN,
            isSuperAdmin = false,
            status = RegistrationStatus.APPROVED,
            homeCity = "Kolkata",
            avatarColorHex = 0xFF7C3AED,
          ),
        )
      }
      if (preservedAdmins.none { it.isSuperAdmin }) {
        preservedAdmins.add(0, SeedData.users.first())
      }

      mainDao.deleteAllUsers()
      mainDao.upsertUsers(preservedAdmins.distinctBy { it.id }.map { UserEntity(it.id, json.encodeToString(it)) })

      (currentGroups.map { it.id } + "").distinct().forEach { gid ->
        val gDao = groupDao(gid)
        gDao.deleteAllTours()
        gDao.deleteAllPolls()
        gDao.deleteAllChatMessages()
        gDao.deleteAllMediaFolders()
        gDao.deleteAllMediaItems()
        gDao.deleteAllPersonalExpenses()
        gDao.deleteAllOutbox()
      }

      _currentUserId.value = ""
      sessionPrefs.clearSession()
      mainDao.upsertBlob(AppConfigBlobEntity("db_clear_keep_groups_admin_123_v1", "true"))
    }

    // Ensure local & Firestore credentials for Super Admin (0000/0000) and Admin (123/123) are intact
    if (mainDao.getBlobOnce("db_sync_admin_creds_v2") == null) {
      val currentUsers = mainDao.getAllUsersOnce()
        .mapNotNull { runCatching { json.decodeFromString<RiderUser>(it.payloadJson) }.getOrNull() }
        .toMutableList()
      val superIdx = currentUsers.indexOfFirst { it.id == "u_superadmin" }
      val superAdmin = (if (superIdx >= 0) currentUsers[superIdx] else SeedData.users.first()).copy(
        phone = "0000",
        password = "0000",
        isSuperAdmin = true,
        status = RegistrationStatus.APPROVED,
      )
      if (superIdx >= 0) currentUsers[superIdx] = superAdmin else currentUsers.add(0, superAdmin)

      val adminIdx = currentUsers.indexOfFirst { normalizePhone(it.phone) == "123" || it.id == "u_admin_123" }
      val admin123 = (if (adminIdx >= 0) currentUsers[adminIdx] else SeedData.users[1]).copy(
        phone = "123",
        password = "123",
        role = UserRole.ADMIN,
        status = RegistrationStatus.APPROVED,
      )
      if (adminIdx >= 0) currentUsers[adminIdx] = admin123 else currentUsers.add(admin123)

      mainDao.upsertUsers(currentUsers.map { UserEntity(it.id, json.encodeToString(it)) })
      val currentGroups = mainDao.getBlobOnce("rider_groups_list")
        ?.let { runCatching { json.decodeFromString<List<RiderGroup>>(it.payloadJson) }.getOrNull() }
        ?: emptyList()
      AppFirebaseBridge.pushUsers(context, listOf(superAdmin, admin123), userAdminRepository.buildGroupIdsByUserId(currentGroups))
      mainDao.upsertBlob(AppConfigBlobEntity("db_sync_admin_creds_v2", "true"))
    }
    ensureGroupDbSeeded("")
  }

  private fun normalizePhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return if (digits.length > 10) digits.takeLast(10) else digits
  }

  private suspend fun ensureGroupDbSeeded(groupId: String) {
    val gDao = groupDao(groupId)
    val year = LocalDate.now().year
    val holidayEntities = (SeedData.holidaysForYear(year) + SeedData.holidaysForYear(year + 1)).map {
      HolidayEntity(it.id, it.regionCode, it.dateIso, json.encodeToString(it))
    }
    val isDbCleared = mainDao.getBlobOnce("db_clear_keep_groups_admin_123_v1") != null
    if (gDao.getAllHolidaysOnce().isNotEmpty()) {
      gDao.upsertHolidays(holidayEntities.filter { it.regionCode == "IN-WB" })
      if (!isDbCleared && gDao.countChatMessages() == 0 && groupId == "grp_kolkata") {
        seedStarterChatMessagesForGroup(gDao, groupId)
      }
      return
    }

    gDao.upsertHolidays(holidayEntities)
    gDao.upsertStorageConfig(StorageConfigEntity("singleton", json.encodeToString(MediaStorageConfig())))
    if (isDbCleared) return

    if (groupId == "grp_kolkata") {
      val initialTours = SeedData.initialTours()
      val tourEntities = initialTours.map { it.toEntity() }
      val pollEntities = SeedData.initialPolls().map { PollEntity(it.id, it.createdAtEpochMs, json.encodeToString(it)) }
      val folderEntities = SeedData.initialMediaFolders().map { MediaFolderEntity(it.id, it.tourId, it.createdAtEpochMs, json.encodeToString(it)) }
      val mediaEntities = SeedData.initialMediaItems().map { MediaItemEntity(it.id, it.tourId, it.folderId, it.createdAtEpochMs, json.encodeToString(it)) }
      gDao.upsertTours(tourEntities)
      gDao.upsertPolls(pollEntities)
      gDao.upsertMediaFolders(folderEntities)
      gDao.upsertMediaItems(mediaEntities)
      seedStarterChatMessagesForGroup(gDao, groupId)

      val outbox = buildList {
        tourEntities.forEach { add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.TOURS, it.id, OutboxOperation.UPSERT, it.payloadJson)) }
        pollEntities.forEach { add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.POLLS, it.id, OutboxOperation.UPSERT, it.payloadJson)) }
        folderEntities.forEach { add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.MEDIA_FOLDERS, it.id, OutboxOperation.UPSERT, it.payloadJson)) }
        mediaEntities.forEach { add(LocalDbMigrationHelper.createOutboxEntry(FirestoreCollections.MEDIA_ITEMS, it.id, OutboxOperation.UPSERT, it.payloadJson)) }
      }
      gDao.upsertOutbox(outbox)
    } else if (groupId == "grp_deccan") {
      val deccanTour = SeedData.initialTours().first().copy(
        id = "tour_deccan_sahyadri",
        title = "Deccan Sahyadri Ghat Run",
        origin = "Pune",
        destination = "Mahabaleshwar",
        distanceKm = 240,
      )
      gDao.upsertTours(listOf(deccanTour.toEntity()))
      seedStarterChatMessagesForGroup(gDao, groupId)
    }
  }

  private suspend fun seedStarterChatMessagesForGroup(gDao: RiderDao, groupId: String) {
    val now = System.currentTimeMillis()
    val welcome = if (groupId == "grp_kolkata") {
      "Welcome to Kolkata East Riders Lounge! Check Calendar for upcoming long weekends & vote on our next ride."
    } else {
      "Welcome to Deccan Sahyadri Club! Isolated database active for Pune & Sahyadri rides."
    }
    val starter = listOf(
      ChatMessage(
        id = "msg_seed_${groupId}_1",
        groupId = groupId,
        roomId = "club_lounge",
        roomTitle = "Club Lounge",
        senderId = if (groupId == "grp_kolkata") "u_admin" else "u_leader",
        senderName = if (groupId == "grp_kolkata") "Amit Deshmukh" else "Rohan Kulkarni",
        senderRole = if (groupId == "grp_kolkata") UserRole.ADMIN else UserRole.LEADER,
        text = welcome,
        isPinned = true,
        createdAtEpochMs = now - 3_600_000L,
      ),
    )
    gDao.upsertChatMessages(starter.map { ChatMessageEntity(it.id, it.roomId, it.createdAtEpochMs, json.encodeToString(it)) })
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
    val gid = _activeGroupId.value
    if (gid.isBlank()) return
    val entry = LocalDbMigrationHelper.createOutboxEntry(
      collection = collection,
      documentId = documentId,
      operation = operation,
      payloadJson = payloadJson,
    )
    dao.upsertOutbox(listOf(entry))
    val group = groups.value.firstOrNull { it.id == gid }
    val canSyncRemote = AppFirebaseBridge.isMainAppFirebaseReady(context) ||
      (group != null && DynamicGroupFirebaseManager.hasCredentials(group))
    if (!canSyncRemote) return
    val res = when (operation) {
      OutboxOperation.UPSERT -> twoWaySync.pushGroupDocument(gid, collection, documentId, payloadJson)
      OutboxOperation.DELETE -> twoWaySync.deleteGroupDocument(gid, collection, documentId)
    }
    if (res.isSuccess) {
      dao.updateOutboxState(listOf(entry.outboxKey), OutboxSyncState.SYNCED.name)
    }
  }

  fun signOut() {
    _currentUserId.value = ""
    _activeGroupId.value = ""
    _savedDestination.value = ""
    twoWaySync.stopGroupListeners()
    scope.launch { sessionPrefs.clearSession() }
  }

  fun saveLastDestination(destName: String) {
    _savedDestination.value = destName
    scope.launch { sessionPrefs.saveLastDestination(destName) }
  }

  fun loginWithPhone(phone: String, password: String): Result<RiderUser> {
    val rawInput = phone.trim()
    val normalizedInput = normalizePhone(rawInput)
    if (rawInput.isBlank()) {
      return Result.failure(IllegalArgumentException("Enter your username or phone number."))
    }
    if (password.isBlank()) {
      return Result.failure(IllegalArgumentException("Enter your password."))
    }
    if (rawInput == "0000" && password == "0000") {
      val existingSuper = users.value.firstOrNull { it.id == "u_superadmin" || it.isSuperAdmin }
      val superAdmin = (existingSuper ?: SeedData.users.first()).copy(
        phone = "0000",
        password = "0000",
        isSuperAdmin = true,
        status = RegistrationStatus.APPROVED,
      )
      scope.launch {
        mainDao.upsertUsers(listOf(UserEntity(superAdmin.id, json.encodeToString(superAdmin))))
      }
      switchUser(superAdmin.id)
      return Result.success(superAdmin)
    }
    val user = users.value.firstOrNull {
      (it.username.isNotBlank() && it.username.equals(rawInput, ignoreCase = true)) ||
        (normalizedInput.isNotBlank() && normalizePhone(it.phone) == normalizedInput)
    } ?: return Result.failure(IllegalArgumentException("No account found for $phone."))
    if (user.password.isBlank()) {
      return Result.failure(IllegalStateException("No password set for this account. Contact your Admin."))
    }
    if (user.password != password) {
      return Result.failure(IllegalArgumentException("Incorrect password. Please try again."))
    }
    if (user.status != RegistrationStatus.APPROVED) {
      return Result.failure(IllegalStateException("${user.name} is ${user.status.name}. Admin approval is required before signing in."))
    }
    switchUser(user.id)
    return Result.success(user)
  }

  fun switchUser(userId: String) {
    _currentUserId.value = userId
    scope.launch { sessionPrefs.saveSignedInUser(userId) }
    val user = users.value.firstOrNull { it.id == userId }
    val firstAllowedGroup = groups.value.firstOrNull { user?.isSuperAdmin == true || userId in it.memberIds || userId in it.allAdminIds() }
    if (firstAllowedGroup != null && firstAllowedGroup.id != _activeGroupId.value) {
      switchActiveGroup(firstAllowedGroup.id)
    }
  }

  suspend fun registerUser(
    name: String,
    email: String,
    phone: String,
    homeCity: String,
    bikeModel: String,
    bikeReg: String = "",
    username: String = "",
    password: String = "",
    photoUrl: String = "",
    role: UserRole = UserRole.MEMBER,
    isSuperAdmin: Boolean = false,
    emergencyContactName: String = "",
    emergencyContactPhone: String = "",
    dlNumber: String = "",
    dlExpiryIso: String = "",
    bloodGroup: String = "",
    initialStatus: RegistrationStatus = RegistrationStatus.PENDING,
    groupId: String? = null,
    preferredId: String? = null,
  ): Result<RiderUser> = userAdminRepository.registerUser(
    name = name,
    email = email,
    phone = phone,
    homeCity = homeCity,
    bikeModel = bikeModel,
    bikeReg = bikeReg,
    username = username,
    password = password,
    photoUrl = photoUrl,
    role = role,
    isSuperAdmin = isSuperAdmin,
    emergencyContactName = emergencyContactName,
    emergencyContactPhone = emergencyContactPhone,
    dlNumber = dlNumber,
    dlExpiryIso = dlExpiryIso,
    bloodGroup = bloodGroup,
    initialStatus = initialStatus,
    groupId = groupId,
    existingUsers = users.value,
    existingGroups = groups.value,
    preferredId = preferredId,
  )

  suspend fun updateUserStatusAndRole(userId: String, status: RegistrationStatus, role: UserRole) {
    val actor = currentUser.value
    if (actor?.isSuperAdmin != true && !GroupPermissions.hasAnyGroupAdminAccess(actor, groups.value)) {
      return
    }
    val freshUsers = mainDao.getAllUsersOnce()
      .mapNotNull { runCatching { json.decodeFromString<RiderUser>(it.payloadJson) }.getOrNull() }
    val existing = freshUsers.firstOrNull { it.id == userId } ?: users.value.firstOrNull { it.id == userId } ?: return
    val updated = existing.copy(status = status, role = role)
    val payload = json.encodeToString(updated)
    mainDao.upsertUsers(listOf(UserEntity(updated.id, payload)))
    var nextGroups = groups.value
    if (role != UserRole.ADMIN) {
      nextGroups = groups.value.map { g ->
        val currentAdmins = g.allAdminIds()
        if (userId in currentAdmins && currentAdmins.size > 1) {
          val pairs = currentAdmins.mapIndexed { idx, id ->
            id to (g.allAdminNames().getOrNull(idx) ?: id)
          }.filterNot { it.first == userId }
          val primary = pairs.first()
          g.copy(
            assignedAdminId = primary.first,
            assignedAdminName = primary.second,
            adminIds = pairs.map { it.first },
            adminNames = pairs.map { it.second },
          )
        } else {
          g
        }
      }
      if (nextGroups != groups.value) {
        saveGroups(nextGroups)
      }
    }
    userAdminRepository.syncUserToFirestore(updated, nextGroups)
  }

  suspend fun updateUserDetails(updated: RiderUser): Result<Unit> {
    val actor = currentUser.value
    if (actor?.isSuperAdmin != true && !GroupPermissions.hasAnyGroupAdminAccess(actor, groups.value)) {
      return Result.failure(IllegalStateException("Only Group Admin or Super Admin can modify members."))
    }
    if (updated.name.isBlank() || updated.phone.isBlank()) {
      return Result.failure(IllegalArgumentException("Name and Phone are required."))
    }
    val payload = json.encodeToString(updated)
    mainDao.upsertUsers(listOf(UserEntity(updated.id, payload)))
    userAdminRepository.syncUserToFirestore(updated, groups.value)
    return Result.success(Unit)
  }

  suspend fun changeCurrentUserPassword(currentPassword: String, newPassword: String): Result<Unit> {
    val user = currentUser.value ?: return Result.failure(IllegalStateException("No signed-in user."))
    val trimmedCurrent = currentPassword.trim()
    val trimmedNew = newPassword.trim()
    if (trimmedNew.isBlank()) {
      return Result.failure(IllegalArgumentException("New password cannot be blank."))
    }
    if (user.password.isNotBlank() && trimmedCurrent != user.password) {
      return Result.failure(IllegalArgumentException("Current password is incorrect."))
    }
    val updated = user.copy(password = trimmedNew)
    mainDao.upsertUsers(listOf(UserEntity(updated.id, json.encodeToString(updated))))
    userAdminRepository.syncUserToFirestore(updated, groups.value)
    return Result.success(Unit)
  }

  suspend fun deleteUser(userId: String): Result<Unit> =
    userAdminRepository.deleteUser(
      actor = currentUser.value,
      userId = userId,
      currentUserId = _currentUserId.value,
      existingUsers = users.value,
      existingGroups = groups.value,
    )

  suspend fun superAdminRegisterOrUpdateUser(
    user: RiderUser,
    taggedGroupIds: Set<String>,
  ): Result<RiderUser> {
    val actor = currentUser.value
    if (actor?.isSuperAdmin != true) {
      return Result.failure(IllegalStateException("Only Super Admin can register users with role & group tags."))
    }
    if (user.name.isBlank() || user.phone.isBlank()) {
      return Result.failure(IllegalArgumentException("Full Name and Phone Number are required."))
    }
    val normPhone = normalizePhone(user.phone)
    val existingUser = users.value.firstOrNull { it.id == user.id }
    val duplicate = users.value.firstOrNull { it.id != user.id && normalizePhone(it.phone) == normPhone }
    if (duplicate != null) {
      return Result.failure(IllegalArgumentException("Phone number ${user.phone} is already registered (${duplicate.name})."))
    }
    val resolvedPassword = user.password.trim().ifBlank { existingUser?.password.orEmpty() }
    val finalUser = user.copy(
      name = user.name.trim(),
      phone = user.phone.trim(),
      email = user.email.trim(),
      password = resolvedPassword,
      homeCity = user.homeCity.trim().ifBlank { "Kolkata" },
      defaultBikeModel = user.defaultBikeModel.trim(),
      defaultBikeReg = user.defaultBikeReg.trim(),
    )
    mainDao.upsertUsers(listOf(UserEntity(finalUser.id, json.encodeToString(finalUser))))
    userAdminRepository.syncUserToFirestore(finalUser, groups.value)

    val updatedGroups = groups.value.map { g ->
      if (g.id in taggedGroupIds) {
        val nextMembers = (g.memberIds + finalUser.id).distinct()
        if (finalUser.role == UserRole.ADMIN) {
          val pairs = g.allAdminIds().zip(
            g.allAdminNames().let { n -> if (n.size == g.allAdminIds().size) n else g.allAdminIds() },
          ).toMutableList()
          if (pairs.none { it.first == finalUser.id }) {
            pairs.add(finalUser.id to finalUser.name)
          }
          val primary = pairs.first()
          g.copy(
            assignedAdminId = primary.first,
            assignedAdminName = primary.second,
            adminIds = pairs.map { it.first },
            adminNames = pairs.map { it.second },
            memberIds = nextMembers,
          )
        } else {
          val currentAdmins = g.allAdminIds()
          if (finalUser.id in currentAdmins && currentAdmins.size > 1) {
            val pairs = currentAdmins.mapIndexed { idx, id ->
              id to (g.allAdminNames().getOrNull(idx) ?: id)
            }.filterNot { it.first == finalUser.id }
            val primary = pairs.first()
            g.copy(
              assignedAdminId = primary.first,
              assignedAdminName = primary.second,
              adminIds = pairs.map { it.first },
              adminNames = pairs.map { it.second },
              memberIds = nextMembers,
            )
          } else {
            g.copy(memberIds = nextMembers)
          }
        }
      } else {
        val nextMembers = g.memberIds.filterNot { it == finalUser.id }
        val currentAdmins = g.allAdminIds()
        if (finalUser.id in currentAdmins && currentAdmins.size > 1) {
          val pairs = currentAdmins.mapIndexed { idx, id ->
            id to (g.allAdminNames().getOrNull(idx) ?: id)
          }.filterNot { it.first == finalUser.id }
          val primary = pairs.first()
          g.copy(
            assignedAdminId = primary.first,
            assignedAdminName = primary.second,
            adminIds = pairs.map { it.first },
            adminNames = pairs.map { it.second },
            memberIds = nextMembers,
          )
        } else {
          val currentAdmins = g.allAdminIds()
          if (finalUser.id in currentAdmins && currentAdmins.size > 1) {
            val pairs = currentAdmins.mapIndexed { idx, id ->
              id to (g.allAdminNames().getOrNull(idx) ?: id)
            }.filterNot { it.first == finalUser.id }
            val primary = pairs.first()
            g.copy(
              assignedAdminId = primary.first,
              assignedAdminName = primary.second,
              adminIds = pairs.map { it.first },
              adminNames = pairs.map { it.second },
              memberIds = nextMembers,
            )
          } else {
            g.copy(memberIds = nextMembers)
          }
        }
      }
    }
    saveGroups(updatedGroups)
    return Result.success(finalUser)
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

  private fun canManageActiveGroupTours(): Boolean {
    val actor = currentUser.value ?: return false
    return GroupPermissions.isGroupAdmin(actor, activeGroup.value)
  }

  private fun canPostLiveRideEvent(tourId: String): Boolean {
    val actor = currentUser.value ?: return false
    if (canManageActiveGroupTours()) return true
    val tour = tours.value.firstOrNull { it.id == tourId } ?: return false
    if (TourLifecycleRules.isReadOnly(tour.status)) return false
    val grp = activeGroup.value
    val isGroupMember = actor.isSuperAdmin ||
      (grp != null && (actor.id in grp.memberIds || actor.id in grp.allAdminIds()))
    val member = tour.members.firstOrNull { it.id == actor.id }
    return isGroupMember && member?.acceptanceStatus != ParticipantAcceptanceStatus.DECLINED
  }

  private suspend fun mutateTourSelfAction(tourId: String, transform: (Tour) -> Tour) {
    val existing = tours.value.firstOrNull { it.id == tourId } ?: return
    val updated = transform(existing).copy(updatedAtEpochMs = System.currentTimeMillis())
    val entity = updated.toEntity()
    dao.upsertTours(listOf(entity))
    stageOutbox(FirestoreCollections.TOURS, updated.id, OutboxOperation.UPSERT, entity.payloadJson)
  }

  suspend fun updateTour(tourId: String, transform: (Tour) -> Tour) {
    if (!canManageActiveGroupTours()) return
    mutateTourSelfAction(tourId, transform)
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
    val actor = currentUser.value ?: return
    if (actor.id != memberId && !canManageActiveGroupTours()) return
    mutateTourSelfAction(tourId) { TourLifecycleRules.updateParticipantAcceptance(it, memberId, status) }
  }

  suspend fun transitionTourStatus(tourId: String, newStatus: TourStatus) {
    if (!canManageActiveGroupTours()) return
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
    if (!canManageActiveGroupTours()) return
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
    val peJson = buildJsonObject {
      put("id", pe.id)
      put("tourId", pe.tourId)
      put("ledgerTransactionId", pe.ledgerTransactionId)
      put("title", pe.title)
      put("amountInr", pe.amountInr)
      put("category", pe.category)
      put("userId", pe.userId)
      put("createdAtEpochMs", pe.createdAtEpochMs)
    }.toString()
    stageOutbox(FirestoreCollections.PERSONAL_EXPENSES, pe.id, OutboxOperation.UPSERT, peJson)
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

  suspend fun castVote(
    pollId: String,
    selectedOptionIds: List<String>,
    response: VoteResponse,
    note: String,
    groupId: String = _activeGroupId.value,
  ): Result<Unit> {
    val user = currentUser.value ?: return Result.failure(IllegalStateException("Sign in to vote."))
    val targetDao = groupDao(groupId)
    val poll = taggedGroupPolls.value.firstOrNull { it.group.id == groupId && it.poll.id == pollId }?.poll
      ?: polls.value.firstOrNull { it.id == pollId }
      ?: return Result.failure(IllegalStateException("Poll not found."))
    val validated = PollRules.validateAndRecordVote(
      poll = poll,
      userId = user.id,
      userName = user.name,
      selectedOptionIds = selectedOptionIds,
      response = response,
      note = note,
    ).getOrElse { return Result.failure(it) }
    val payload = json.encodeToString(validated)
    targetDao.upsertPolls(listOf(PollEntity(validated.id, validated.createdAtEpochMs, payload)))
    if (AppFirebaseBridge.isMainAppFirebaseReady(context)) {
      validated.votes.firstOrNull { it.userId == user.id }?.let { myVote ->
        twoWaySync.pushVoteDocument(groupId, pollId, myVote)
      }
      twoWaySync.pushGroupDocument(groupId, FirestoreCollections.POLLS, validated.id, payload)
    }
    return Result.success(Unit)
  }

  suspend fun closePoll(pollId: String, groupId: String = _activeGroupId.value) {
    val targetDao = groupDao(groupId)
    val poll = taggedGroupPolls.value.firstOrNull { it.group.id == groupId && it.poll.id == pollId }?.poll
      ?: polls.value.firstOrNull { it.id == pollId } ?: return
    val updated = poll.copy(isClosed = true)
    val payload = json.encodeToString(updated)
    targetDao.upsertPolls(listOf(PollEntity(updated.id, updated.createdAtEpochMs, payload)))
    if (groupId == _activeGroupId.value) {
      stageOutbox(FirestoreCollections.POLLS, updated.id, OutboxOperation.UPSERT, payload)
    } else if (AppFirebaseBridge.isMainAppFirebaseReady(context)) {
      twoWaySync.pushGroupDocument(groupId, FirestoreCollections.POLLS, updated.id, payload)
    }
  }

  suspend fun addPollComment(
    pollId: String,
    text: String,
    mentionedUsers: List<RiderUser>,
    groupId: String = _activeGroupId.value,
  ) {
    val user = currentUser.value ?: return
    val targetDao = groupDao(groupId)
    val poll = taggedGroupPolls.value.firstOrNull { it.group.id == groupId && it.poll.id == pollId }?.poll
      ?: polls.value.firstOrNull { it.id == pollId } ?: return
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
    targetDao.upsertPolls(listOf(PollEntity(updated.id, updated.createdAtEpochMs, payload)))
    if (groupId == _activeGroupId.value) {
      stageOutbox(FirestoreCollections.POLLS, updated.id, OutboxOperation.UPSERT, payload)
    } else if (AppFirebaseBridge.isMainAppFirebaseReady(context)) {
      twoWaySync.pushGroupDocument(groupId, FirestoreCollections.POLLS, updated.id, payload)
    }
  }

  suspend fun convertPollToTour(
    pollId: String,
    optionId: String,
    groupId: String = _activeGroupId.value,
  ): Tour? {
    if (groupId != _activeGroupId.value) {
      switchActiveGroup(groupId)
    }
    val poll = taggedGroupPolls.value.firstOrNull { it.group.id == groupId && it.poll.id == pollId }?.poll
      ?: polls.value.firstOrNull { it.id == pollId } ?: return null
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

  fun hasStorageSecret(provider: MediaStorageProviderType): Boolean =
    CryptoStore.getSecret(context, "storage_secret_${provider.name}").isNotBlank()

  fun hasLocationApiKey(): Boolean =
    CryptoStore.getSecret(context, "location_tomtom_api_key").isNotBlank()

  fun getLocationApiKey(): String =
    CryptoStore.getSecret(context, "location_tomtom_api_key")

  suspend fun saveLocationConfig(config: LocationProviderConfig, apiKey: String) {
    if (apiKey.isNotBlank()) {
      CryptoStore.putSecret(context, "location_tomtom_api_key", apiKey.trim())
    }
    val updated = config.copy(updatedAtEpochMs = System.currentTimeMillis())
    val payload = json.encodeToString(updated)
    dao.upsertConfigBlob(AppConfigBlobEntity(id = "location_config", payloadJson = payload))
    stageOutbox(FirestoreCollections.LOCATION_CONFIG, "singleton", OutboxOperation.UPSERT, payload)
  }

  suspend fun testTomTomConnection(config: LocationProviderConfig, apiKey: String): Result<String> {
    val effectiveKey = apiKey.trim().ifBlank { getLocationApiKey() }
    val res = TomTomIntegrationClient.validateApiKey(effectiveKey)
    val updated = config.copy(
      isTomTomEnabled = if (res.isSuccess) true else config.isTomTomEnabled,
      lastCheckSuccess = res.isSuccess,
      lastCheckMessage = res.getOrElse { it.message ?: "Verification failed" },
      updatedAtEpochMs = System.currentTimeMillis(),
    )
    saveLocationConfig(updated, effectiveKey)
    return res
  }

  fun hasAiApiKey(provider: AiProviderType): Boolean =
    CryptoStore.getSecret(context, "ai_api_key_${provider.id}").isNotBlank()

  fun getAiApiKey(provider: AiProviderType): String =
    CryptoStore.getSecret(context, "ai_api_key_${provider.id}")

  suspend fun saveAiConfig(
    config: AiIntegrationConfig,
    providerToUpdate: AiProviderType? = null,
    apiKey: String = "",
  ) {
    if (providerToUpdate != null && apiKey.isNotBlank()) {
      CryptoStore.putSecret(context, "ai_api_key_${providerToUpdate.id}", apiKey.trim())
    }
    val updated = config.copy(updatedAtEpochMs = System.currentTimeMillis())
    val payload = json.encodeToString(updated)
    dao.upsertConfigBlob(AppConfigBlobEntity(id = "ai_config", payloadJson = payload))
    stageOutbox(FirestoreCollections.AI_CONFIG, "singleton", OutboxOperation.UPSERT, payload)
  }

  suspend fun verifyAiProvider(
    config: AiIntegrationConfig,
    provider: AiProviderType,
    apiKey: String,
    customEndpoint: String,
  ): Result<String> {
    val effectiveKey = apiKey.trim().ifBlank { getAiApiKey(provider) }
    val res = AiIntegrationClient.verifyProvider(provider, effectiveKey, customEndpoint)
    val currentSettings = config.settingsFor(provider)
    val updatedSettings = res.fold(
      onSuccess = { (msg, models) ->
        currentSettings.copy(
          customEndpointUrl = customEndpoint.trim(),
          selectedModel = currentSettings.selectedModel.takeIf { it in models }
            ?: models.firstOrNull().orEmpty(),
          isVerified = true,
          lastStatusMessage = msg,
          availableModels = models,
        )
      },
      onFailure = { err ->
        currentSettings.copy(
          customEndpointUrl = customEndpoint.trim(),
          isVerified = false,
          lastStatusMessage = err.message ?: "Verification failed",
        )
      },
    )
    val nextConfig = config.copy(
      activeProvider = config.activeProvider,
      providers = config.providers + (provider to updatedSettings),
    )
    saveAiConfig(nextConfig, providerToUpdate = provider, apiKey = effectiveKey)
    return res.map { it.first }
  }

  suspend fun exportLocalDatabaseSnapshot(): File =
    LocalDbMigrationHelper.exportSnapshotFile(context, dao)

  suspend fun attemptFirebaseBackfill(): Result<Int> {
    val pending = dao.getPendingOutboxOnce()
    val gid = _activeGroupId.value
    val grp = groups.value.firstOrNull { it.id == gid }
    val remoteReady = gid.isNotBlank() && (
      AppFirebaseBridge.isMainAppFirebaseReady(context) ||
        (grp != null && DynamicGroupFirebaseManager.hasCredentials(grp))
      )
    if (remoteReady) {
      if (pending.isEmpty()) return Result.success(0)
      var synced = 0
      val syncedKeys = mutableListOf<String>()
      for (item in pending) {
        val opRes = if (item.operation == OutboxOperation.DELETE.name) {
          twoWaySync.deleteGroupDocument(gid, item.collectionName, item.documentId)
        } else {
          twoWaySync.pushGroupDocument(gid, item.collectionName, item.documentId, item.payloadJson)
        }
        if (opRes.isSuccess) {
          synced++
          syncedKeys.add(item.outboxKey)
        } else {
          if (syncedKeys.isNotEmpty()) {
            dao.updateOutboxState(syncedKeys, OutboxSyncState.SYNCED.name)
          }
          return Result.failure(opRes.exceptionOrNull() ?: IllegalStateException("Sync paused after $synced item(s)."))
        }
      }
      if (syncedKeys.isNotEmpty()) {
        dao.updateOutboxState(syncedKeys, OutboxSyncState.SYNCED.name)
      }
      return Result.success(synced)
    }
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
    mainDao.upsertBlob(AppConfigBlobEntity(id = "app_settings", payloadJson = payload))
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
    if (!sender.isSuperAdmin && sender.id !in grp.memberIds && sender.id !in grp.allAdminIds()) {
      return ChatSendResult.Rejected("Only active group members can post in ${grp.name}.")
    }
    val isAdmin = GroupPermissions.isGroupAdmin(sender, grp)
    val lastSenderMs = chatMessages.value
      .filter { it.groupId == grp.id && it.senderId == sender.id && !it.isDeletedByAdmin }
      .maxOfOrNull { it.createdAtEpochMs }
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
      lastSenderMessageEpochMs = lastSenderMs,
    )
    if (result is ChatSendResult.Sent) {
      val payload = json.encodeToString(result.message)
      dao.upsertChatMessages(listOf(ChatMessageEntity(result.message.id, result.message.roomId, result.message.createdAtEpochMs, payload)))
      stageOutbox(FirestoreCollections.CHAT_MESSAGES, result.message.id, OutboxOperation.UPSERT, payload)
    }
    return result
  }

  suspend fun sendChatPoll(
    roomId: String,
    roomTitle: String,
    question: String,
    optionTexts: List<String>,
    allowMultipleVotes: Boolean,
  ): ChatSendResult {
    val sender = currentUser.value ?: return ChatSendResult.Rejected("Sign in required to create polls.")
    val grp = activeGroup.value ?: return ChatSendResult.Rejected("No active group selected.")
    if (!sender.isSuperAdmin && sender.id !in grp.memberIds && sender.id !in grp.allAdminIds()) {
      return ChatSendResult.Rejected("Only active group members can post polls in ${grp.name}.")
    }
    val isAdmin = GroupPermissions.isGroupAdmin(sender, grp)
    val mod = chatModeration.value
    if (!mod.chatEnabled && !isAdmin) {
      return ChatSendResult.Rejected("Group chat is currently paused by an Admin.")
    }
    if (sender.id in mod.blockedUserIds) {
      return ChatSendResult.Rejected("You are muted from posting in ${grp.name}.")
    }
    val qCheck = com.rider.app.core.domain.ChatModerationEngine.moderateTextOnly(question, isAdmin, mod)
      .getOrElse { return ChatSendResult.Rejected(it.message ?: "Poll question blocked by moderation.") }
    val cleanQ = qCheck.first
    val cleanOptions = mutableListOf<String>()
    for (rawOpt in optionTexts) {
      val t = rawOpt.trim()
      if (t.isNotBlank()) {
        val oCheck = com.rider.app.core.domain.ChatModerationEngine.moderateTextOnly(t, isAdmin, mod)
          .getOrElse { return ChatSendResult.Rejected(it.message ?: "Poll option blocked by moderation.") }
        if (cleanOptions.none { it.equals(oCheck.first, ignoreCase = true) }) {
          cleanOptions += oCheck.first
        }
      }
    }
    if (cleanQ.isBlank()) return ChatSendResult.Rejected("Poll question is required.")
    if (cleanOptions.size < 2) return ChatSendResult.Rejected("Provide at least 2 unique poll options.")

    val now = System.currentTimeMillis()
    val pollPayload = ChatPollPayload(
      pollId = "cpoll_${UUID.randomUUID().toString().take(8)}",
      question = cleanQ,
      options = cleanOptions.mapIndexed { idx, optText ->
        ChatPollOption(id = "opt_${idx}_${UUID.randomUUID().toString().take(4)}", text = optText)
      },
      allowMultipleVotes = allowMultipleVotes,
      isClosed = false,
      createdBy = sender.id,
      createdAt = now,
    )
    val msg = ChatMessage(
      id = "msg_${UUID.randomUUID().toString().take(8)}",
      groupId = grp.id,
      roomId = roomId,
      roomTitle = roomTitle,
      senderId = sender.id,
      senderName = sender.name,
      senderRole = sender.role,
      type = ChatMessageType.POLL,
      text = cleanQ,
      pollPayload = pollPayload,
      createdAtEpochMs = now,
    )
    val payload = json.encodeToString(msg)
    dao.upsertChatMessages(listOf(ChatMessageEntity(msg.id, msg.roomId, msg.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.CHAT_MESSAGES, msg.id, OutboxOperation.UPSERT, payload)
    return ChatSendResult.Sent(msg)
  }

  suspend fun voteOnChatPoll(messageId: String, optionId: String): Result<Unit> {
    val voter = currentUser.value ?: return Result.failure(IllegalStateException("Sign in required to vote."))
    val grp = activeGroup.value ?: return Result.failure(IllegalStateException("No active group selected."))
    val existing = chatMessages.value.firstOrNull { it.id == messageId }
      ?: return Result.failure(IllegalStateException("Poll message not found."))
    val currentPoll = existing.pollPayload ?: return Result.failure(IllegalStateException("Message is not a poll."))
    if (currentPoll.isClosed) return Result.failure(IllegalStateException("This poll is closed."))

    // Optimistic local update
    val optimisticPoll = ChatPollRules.toggleVote(currentPoll, optionId, voter.id)
    val optimisticMsg = existing.copy(pollPayload = optimisticPoll, editedAtEpochMs = System.currentTimeMillis())
    dao.upsertChatMessages(listOf(ChatMessageEntity(optimisticMsg.id, optimisticMsg.roomId, optimisticMsg.createdAtEpochMs, json.encodeToString(optimisticMsg))))

    if (AppFirebaseBridge.isMainAppFirebaseReady(context)) {
      val txResult = twoWaySync.runChatPollTransaction(grp.id, messageId) { remoteMsg ->
        val remotePoll = remoteMsg.pollPayload ?: currentPoll
        val updatedPoll = ChatPollRules.toggleVote(remotePoll, optionId, voter.id)
        remoteMsg.copy(pollPayload = updatedPoll, editedAtEpochMs = System.currentTimeMillis())
      }
      return txResult.fold(
        onSuccess = { syncedMsg ->
          dao.upsertChatMessages(listOf(ChatMessageEntity(syncedMsg.id, syncedMsg.roomId, syncedMsg.createdAtEpochMs, json.encodeToString(syncedMsg))))
          Result.success(Unit)
        },
        onFailure = { err ->
          // Rollback optimistic update on server failure
          dao.upsertChatMessages(listOf(ChatMessageEntity(existing.id, existing.roomId, existing.createdAtEpochMs, json.encodeToString(existing))))
          Result.failure(err)
        },
      )
    }
    return Result.success(Unit)
  }

  suspend fun closeChatPoll(messageId: String): Result<Unit> {
    val actor = currentUser.value ?: return Result.failure(IllegalStateException("Sign in required."))
    val grp = activeGroup.value ?: return Result.failure(IllegalStateException("No active group selected."))
    val existing = chatMessages.value.firstOrNull { it.id == messageId }
      ?: return Result.failure(IllegalStateException("Poll message not found."))
    val poll = existing.pollPayload ?: return Result.failure(IllegalStateException("Message is not a poll."))
    val isAdmin = GroupPermissions.isGroupAdmin(actor, grp)
    val closedPoll = ChatPollRules.closePoll(poll, actor.id, isAdmin)
      .getOrElse { return Result.failure(it) }
    val updatedMsg = existing.copy(pollPayload = closedPoll, editedAtEpochMs = System.currentTimeMillis())
    val payload = json.encodeToString(updatedMsg)
    dao.upsertChatMessages(listOf(ChatMessageEntity(updatedMsg.id, updatedMsg.roomId, updatedMsg.createdAtEpochMs, payload)))
    stageOutbox(FirestoreCollections.CHAT_MESSAGES, updatedMsg.id, OutboxOperation.UPSERT, payload)
    return Result.success(Unit)
  }

  suspend fun editOwnChatMessage(messageId: String, newText: String): Result<Unit> {
    val sender = currentUser.value ?: return Result.failure(IllegalStateException("Sign in required."))
    val msg = chatMessages.value.firstOrNull { it.id == messageId }
      ?: return Result.failure(IllegalStateException("Message not found."))
    if (msg.senderId != sender.id) {
      return Result.failure(IllegalStateException("You can only edit your own messages."))
    }
    val isAdmin = GroupPermissions.isGroupAdmin(sender, activeGroup.value)
    val check = com.rider.app.core.domain.ChatModerationEngine.moderateTextOnly(newText, isAdmin, chatModeration.value)
      .getOrElse { return Result.failure(it) }
    val (finalText, flagged) = check
    val updated = msg.copy(
      text = finalText,
      isFlagged = msg.isFlagged || flagged,
      editedAtEpochMs = System.currentTimeMillis(),
    )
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

  private fun defaultGroups(): List<RiderGroup> = emptyList()

  fun switchActiveGroup(groupId: String) {
    _activeGroupId.value = groupId
    scope.launch {
      sessionPrefs.saveActiveGroup(groupId)
      ensureGroupDbSeeded(groupId)
      twoWaySync.startGroupListeners(groupId)
    }
  }

  suspend fun createGroup(
    name: String,
    description: String,
    defaultLocation: String,
    assignedAdmins: List<RiderUser>,
  ): Result<RiderGroup> {
    val actor = currentUser.value
    if (!GroupPermissions.canCreateOrDisableGroup(actor)) {
      return Result.failure(IllegalStateException("Only Super Admin can create rider groups."))
    }
    if (assignedAdmins.isEmpty()) {
      return Result.failure(IllegalArgumentException("Select at least one Group Admin."))
    }
    val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(24).ifBlank { "group" }
    val primaryAdmin = assignedAdmins.first()
    val newGroup = RiderGroup(
      id = "grp_${UUID.randomUUID().toString().take(8)}",
      name = name.trim(),
      description = description.trim().ifBlank { "Community riding group" },
      defaultLocation = defaultLocation.trim().ifBlank { "Kolkata" },
      assignedAdminId = primaryAdmin.id,
      assignedAdminName = primaryAdmin.name,
      adminIds = assignedAdmins.map { it.id }.distinct(),
      adminNames = assignedAdmins.map { it.name }.distinct(),
      status = ProvisioningStatus.PENDING,
      namedDatabaseId = "rider-$slug",
      firebaseRegion = "asia-south1",
      memberIds = assignedAdmins.map { it.id }.distinct(),
      createdAtEpochMs = System.currentTimeMillis(),
      provisioningMessage = "Created by Super Admin; awaiting Group Admin provisioning",
    )
    val updated = groups.value + newGroup
    saveGroups(updated)
    ensureGroupDbSeeded(newGroup.id)
    appendProvisioningAudit(
      groupId = newGroup.id,
      action = "GROUP_CREATED",
      actorName = actor?.name ?: "Super Admin",
      status = ProvisioningStatus.PENDING,
      detail = "Assigned ${assignedAdmins.size} Group Admin(s): ${newGroup.allAdminNames().joinToString(", ")} • Named DB: ${newGroup.namedDatabaseId}",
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

  suspend fun editGroup(
    groupId: String,
    name: String,
    description: String,
    defaultLocation: String,
  ): Result<RiderGroup> {
    val actor = currentUser.value
    if (!GroupPermissions.canCreateOrDisableGroup(actor)) {
      return Result.failure(IllegalStateException("Only Super Admin can edit rider groups."))
    }
    val trimmedName = name.trim()
    if (trimmedName.isBlank()) {
      return Result.failure(IllegalArgumentException("Group name cannot be empty."))
    }
    val target = groups.value.firstOrNull { it.id == groupId }
      ?: return Result.failure(IllegalStateException("Group not found."))
    val edited = target.copy(
      name = trimmedName,
      description = description.trim().ifBlank { target.description },
      defaultLocation = defaultLocation.trim().ifBlank { target.defaultLocation },
    )
    saveGroups(groups.value.map { if (it.id == groupId) edited else it })
    appendProvisioningAudit(
      groupId = groupId,
      action = "GROUP_EDITED",
      actorName = actor?.name ?: "Super Admin",
      status = edited.status,
      detail = "Updated group '${edited.name}' (${edited.defaultLocation})",
    )
    return Result.success(edited)
  }

  suspend fun deleteGroup(groupId: String): Result<Unit> {
    val actor = currentUser.value
    if (!GroupPermissions.canCreateOrDisableGroup(actor)) {
      return Result.failure(IllegalStateException("Only Super Admin can delete rider groups."))
    }
    val target = groups.value.firstOrNull { it.id == groupId }
      ?: return Result.failure(IllegalStateException("Group not found."))
    val remaining = groups.value.filterNot { it.id == groupId }
    saveGroups(remaining)
    if (AppFirebaseBridge.isMainAppFirebaseReady(context)) {
      AppFirebaseBridge.deleteGroup(context, groupId)
    }
    if (_activeGroupId.value == groupId) {
      val nextId = remaining.firstOrNull()?.id.orEmpty()
      if (nextId.isNotBlank()) switchActiveGroup(nextId) else _activeGroupId.value = ""
    }
    appendProvisioningAudit(
      groupId = groupId,
      action = "GROUP_DELETED",
      actorName = actor?.name ?: "Super Admin",
      status = ProvisioningStatus.DISABLED,
      detail = "Deleted group '${target.name}'",
    )
    return Result.success(Unit)
  }

  suspend fun updateGroupAdmins(groupId: String, admins: List<RiderUser>): Result<Unit> {
    val actor = currentUser.value
    if (!GroupPermissions.canAssignGroupAdmin(actor)) {
      return Result.failure(IllegalStateException("Only Super Admin can manage Group Admins."))
    }
    if (admins.isEmpty()) {
      return Result.failure(IllegalArgumentException("A group must have at least one Group Admin."))
    }
    val primary = admins.first()
    val adminIds = admins.map { it.id }.distinct()
    val adminNames = admins.map { it.name }.distinct()
    val updated = groups.value.map {
      if (it.id == groupId) {
        it.copy(
          assignedAdminId = primary.id,
          assignedAdminName = primary.name,
          adminIds = adminIds,
          adminNames = adminNames,
          memberIds = (it.memberIds + adminIds).distinct(),
        )
      } else it
    }
    saveGroups(updated)
    appendProvisioningAudit(
      groupId = groupId,
      action = "ADMINS_UPDATED",
      actorName = actor?.name ?: "Super Admin",
      status = groups.value.firstOrNull { it.id == groupId }?.status ?: ProvisioningStatus.PENDING,
      detail = "Group Admins (${adminNames.size}): ${adminNames.joinToString(", ")}",
    )
    return Result.success(Unit)
  }

  suspend fun addGroupAdmin(groupId: String, admin: RiderUser): Result<Unit> {
    val actor = currentUser.value
    val target = groups.value.firstOrNull { it.id == groupId }
      ?: return Result.failure(IllegalStateException("Group not found."))
    val updatedGroup = com.rider.app.core.model.GroupAdminRules.addAdmin(actor, target, admin)
      .getOrElse { return Result.failure(it) }
    saveGroups(groups.value.map { if (it.id == groupId) updatedGroup else it })
    appendProvisioningAudit(
      groupId = groupId,
      action = "ADMIN_ADDED",
      actorName = actor?.name ?: "Super Admin",
      status = updatedGroup.status,
      detail = "Added Group Admin: ${admin.name} (total: ${updatedGroup.allAdminIds().size})",
    )
    return Result.success(Unit)
  }

  suspend fun removeGroupAdmin(groupId: String, adminId: String): Result<Unit> {
    val actor = currentUser.value
    val target = groups.value.firstOrNull { it.id == groupId }
      ?: return Result.failure(IllegalStateException("Group not found."))
    val removedName = target.allAdminNames().getOrNull(target.allAdminIds().indexOf(adminId)) ?: adminId
    val updatedGroup = com.rider.app.core.model.GroupAdminRules.removeAdmin(actor, target, adminId)
      .getOrElse { return Result.failure(it) }
    saveGroups(groups.value.map { if (it.id == groupId) updatedGroup else it })
    appendProvisioningAudit(
      groupId = groupId,
      action = "ADMIN_REMOVED",
      actorName = actor?.name ?: "Super Admin",
      status = updatedGroup.status,
      detail = "Removed Group Admin: $removedName (remaining: ${updatedGroup.allAdminIds().size})",
    )
    return Result.success(Unit)
  }

  fun isMainAppFirebaseReady(): Boolean = AppFirebaseBridge.isMainAppFirebaseReady(context)

  suspend fun syncMainAppDatabaseToFirebase(): Result<Unit> {
    val usersRes = AppFirebaseBridge.pushUsers(context, users.value, userAdminRepository.buildGroupIdsByUserId(groups.value))
    if (usersRes.isFailure) return usersRes
    return AppFirebaseBridge.pushGroups(context, groups.value)
  }

  suspend fun initiateGroupDatabaseProvisioning(
    groupId: String,
    region: String,
    firebaseProjectId: String = "rider-club-app",
    namedDatabaseId: String? = null,
    realtimeDbUrl: String = "",
    firebaseAppId: String = "",
    firebaseApiKey: String = "",
    firebaseStorageBucket: String = "",
  ): Result<RiderGroup> {
    val actor = currentUser.value
    val target = groups.value.firstOrNull { it.id == groupId }
      ?: return Result.failure(IllegalStateException("Group not found."))
    if (!GroupPermissions.canInitiateDatabaseSetup(actor, target)) {
      return Result.failure(IllegalStateException("Only the assigned Group Admin for '${target.name}' can initiate DB setup."))
    }
    if (target.status == ProvisioningStatus.DISABLED) {
      return Result.failure(IllegalStateException("Disabled group cannot be provisioned until re-enabled by Super Admin."))
    }
    val effectiveDbId = namedDatabaseId?.trim()?.ifBlank { null } ?: target.namedDatabaseId
    val effectiveProject = firebaseProjectId.trim().ifBlank { target.firebaseProjectId }
    val configuring = target.copy(
      status = ProvisioningStatus.CONFIGURING,
      namedDatabaseId = effectiveDbId,
      firebaseProjectId = effectiveProject,
      firebaseAppId = firebaseAppId.trim(),
      firebaseApiKey = firebaseApiKey.trim(),
      firebaseStorageBucket = firebaseStorageBucket.trim(),
      realtimeDbUrl = realtimeDbUrl.trim(),
      firebaseRegion = region,
      provisioningMessage = "Configuring dynamic Group FirebaseApp for $effectiveProject ($effectiveDbId)",
    )
    saveGroups(groups.value.map { if (it.id == groupId) configuring else it })
    ensureGroupDbSeeded(groupId)
    appendProvisioningAudit(
      groupId = groupId,
      action = "PROVISIONING_INITIATED",
      actorName = actor?.name ?: "Group Admin",
      status = ProvisioningStatus.CONFIGURING,
      detail = "Dynamic DB setup for $effectiveProject / $effectiveDbId in $region",
    )

    val dynamicInitMsg = if (DynamicGroupFirebaseManager.hasCredentials(configuring)) {
      DynamicGroupFirebaseManager.getGroupFirestore(context, configuring)
        .fold(
          onSuccess = { "Dynamic FirebaseApp connected ($effectiveProject -> $effectiveDbId)" },
          onFailure = { return Result.failure(it) },
        )
    } else {
      "Local Group DB '${GroupDatabaseManager.dbFileName(groupId)}' staged; add App ID & API Key (or import google-services.json) to connect live Firestore"
    }

    val completedStatus = ProvisioningStatus.ACTIVE
    val finalized = configuring.copy(
      status = completedStatus,
      provisioningMessage = dynamicInitMsg,
    )
    val updatedGroups = groups.value.map { if (it.id == groupId) finalized else it }
    saveGroups(updatedGroups)
    if (AppFirebaseBridge.isMainAppFirebaseReady(context)) {
      AppFirebaseBridge.pushGroups(context, updatedGroups)
    }
    if (groupId == _activeGroupId.value) {
      twoWaySync.stopGroupListeners()
      twoWaySync.startGroupListeners(groupId)
    }
    appendProvisioningAudit(
      groupId = groupId,
      action = "PROVISIONING_STAGED",
      actorName = actor?.name ?: "Group Admin",
      status = completedStatus,
      detail = dynamicInitMsg,
    )
    return Result.success(finalized)
  }

  private suspend fun saveGroups(list: List<RiderGroup>) {
    val payload = json.encodeToString(list)
    mainDao.upsertBlob(AppConfigBlobEntity(id = "rider_groups_list", payloadJson = payload))
    if (AppFirebaseBridge.isMainAppFirebaseReady(context)) {
      AppFirebaseBridge.pushGroups(context, list)
    }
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
    mainDao.upsertBlob(AppConfigBlobEntity(id = "provisioning_audit", payloadJson = payload))
  }

  suspend fun setLocationOptIn(tourId: String, memberId: String, optedIn: Boolean) {
    val actor = currentUser.value ?: return
    if (actor.id != memberId && !canManageActiveGroupTours()) return
    mutateTourSelfAction(tourId) { t ->
      t.copy(members = t.members.map { if (it.id == memberId) it.copy(isLocationOptedIn = optedIn) else it })
    }
  }

  fun publishSelfLiveBeacon(beacon: LiveRiderBeacon) {
    val gid = _activeGroupId.value
    if (gid.isBlank() || !AppFirebaseBridge.isMainAppFirebaseReady(context)) return
    scope.launch { twoWaySync.pushLiveLocation(gid, beacon) }
  }

  fun clearSelfLiveBeacon() {
    val gid = _activeGroupId.value
    val uid = currentUser.value?.id.orEmpty()
    if (gid.isBlank() || uid.isBlank() || !AppFirebaseBridge.isMainAppFirebaseReady(context)) return
    scope.launch { twoWaySync.clearLiveLocation(gid, uid) }
  }

  fun buildLiveBeaconsForTour(
    tour: Tour,
    selfLat: Double,
    selfLng: Double,
    selfSpeed: Float,
    selfHeading: Float,
    selfBattery: Int,
    selfUpdatedAtEpochMs: Long = 0L,
  ): List<LiveRiderBeacon> {
    val user = currentUser.value
    val selfBeacon = if (selfUpdatedAtEpochMs > 0L && (selfLat != 0.0 || selfLng != 0.0) && user != null) {
      val selfMember = tour.members.firstOrNull { it.id == user.id }
      LiveRiderBeacon(
        memberId = user.id,
        memberName = selfMember?.name ?: user.name,
        lat = selfLat,
        lng = selfLng,
        headingDeg = selfHeading,
        speedKmh = selfSpeed.coerceAtLeast(0f),
        accuracyMeters = 10f,
        batteryPercent = selfBattery.coerceIn(0, 100),
        source = "APP",
        tier = ConnectionTier.LIVE,
        distanceFromLeaderKm = 0.0,
        updatedAtEpochMs = selfUpdatedAtEpochMs,
      )
    } else null

    val remoteOptedIn = LiveRideTelemetryRules.filterOptedInParticipantBeacons(tour, liveLocations.value)
      .filter { it.memberId != user?.id }

    val combined = (listOfNotNull(selfBeacon) + remoteOptedIn).distinctBy { it.memberId }
    val leaderId = tour.members.firstOrNull { it.role == MemberRole.LEADER }?.id ?: combined.firstOrNull()?.memberId
    val leaderBeacon = combined.firstOrNull { it.memberId == leaderId }
    if (leaderBeacon == null || (leaderBeacon.lat == 0.0 && leaderBeacon.lng == 0.0)) {
      return combined
    }
    return combined.map { b ->
      if (b.memberId == leaderBeacon.memberId || (b.lat == 0.0 && b.lng == 0.0)) {
        b.copy(distanceFromLeaderKm = 0.0)
      } else {
        val r = 6371.0
        val dLat = Math.toRadians(leaderBeacon.lat - b.lat)
        val dLng = Math.toRadians(leaderBeacon.lng - b.lng)
        val sinLat = kotlin.math.sin(dLat / 2.0)
        val sinLng = kotlin.math.sin(dLng / 2.0)
        val a = sinLat * sinLat +
          kotlin.math.cos(Math.toRadians(b.lat)) *
          kotlin.math.cos(Math.toRadians(leaderBeacon.lat)) *
          sinLng * sinLng
        val rawKm = r * 2.0 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt((1.0 - a).coerceAtLeast(0.0)))
        val distKm = kotlin.math.round(rawKm * 100.0) / 100.0
        b.copy(distanceFromLeaderKm = distKm)
      }
    }
  }

  fun currentTomTomApiKey(): String = activeTomTomKey()

  private fun activeTomTomKey(): String {
    val cfg = locationConfig.value
    val key = getLocationApiKey()
    return if (cfg.isTomTomEnabled || (cfg.updatedAtEpochMs == 0L && key.isNotBlank())) key else ""
  }

  suspend fun detectCurrentOriginPlace(context: Context): com.rider.app.core.platform.PlaceSuggestion? {
    val coords = com.rider.app.location.RidingLocationService.getCurrentCoordinates(context) ?: return null
    val name = TourLocationAndRoutingClient.reverseGeocode(coords.first, coords.second, activeTomTomKey())
      ?: com.rider.app.location.RidingLocationService.detectCurrentCity(context).takeIf { it.isNotBlank() }
      ?: return null
    val shortTitle = name.substringBefore(",").trim().ifBlank { name }
    return com.rider.app.core.platform.PlaceSuggestion(
      title = shortTitle,
      subtitle = name,
      lat = coords.first,
      lng = coords.second,
      source = if (activeTomTomKey().isNotBlank()) "GPS • TomTom" else "GPS • Nominatim",
    )
  }

  suspend fun searchStaysOrSpotsNear(
    query: String,
    nearLat: Double,
    nearLng: Double,
    isHotel: Boolean,
  ): List<PlaceSuggestion> =
    if (!locationConfig.value.enableFuzzySearch) {
      emptyList()
    } else {
      TourLocationAndRoutingClient.searchPlacesNear(
        query = query,
        nearLat = nearLat,
        nearLng = nearLng,
        isHotel = isHotel,
        countrySet = locationConfig.value.defaultCountrySet,
        tomTomKey = activeTomTomKey(),
      )
    }

  suspend fun searchPlacesRemote(query: String): List<PlaceSuggestion> =
    if (!locationConfig.value.enableFuzzySearch) {
      TourPlanningEngine.searchCities(query).map {
        PlaceSuggestion(it.name, "${it.state} • ${it.tagline}", it.lat, it.lng, "Offline")
      }.take(6)
    } else {
      TourLocationAndRoutingClient.searchPlaces(
        query = query,
        countrySet = locationConfig.value.defaultCountrySet,
        tomTomKey = activeTomTomKey(),
      )
    }

  suspend fun geocodeTourPlace(query: String): Pair<Double, Double>? =
    TourLocationAndRoutingClient.geocodePlace(
      query = query,
      countrySet = locationConfig.value.defaultCountrySet,
      tomTomKey = activeTomTomKey(),
    )

  suspend fun parseGoogleMapsUrl(rawUrl: String): Result<ParsedMapPin> =
    TourLocationAndRoutingClient.parseGoogleMapsUrl(
      rawUrl = rawUrl,
      tomTomKey = activeTomTomKey(),
    )

  suspend fun calculateTourRoute(waypoints: List<Pair<Double, Double>>, mode: TransitMode): RouteGeometryResult =
    TourLocationAndRoutingClient.calculateRoute(
      waypoints = waypoints,
      mode = mode,
      tomTomKey = activeTomTomKey(),
      cacheDir = context.filesDir,
      useLiveRouting = locationConfig.value.enableLiveRouting,
    )

  suspend fun optimizeTourSpots(tour: Tour): Result<Tour> = runCatching {
    val optimized = TourLocationAndRoutingClient.optimizeWaypoints(
      origin = tour.originLat to tour.originLng,
      spots = tour.spots,
      destination = tour.destinationLat to tour.destinationLng,
      tomTomKey = activeTomTomKey(),
    )
    var updatedTour = tour.copy(spots = optimized, updatedAtEpochMs = System.currentTimeMillis())
    updateTour(tour.id) { updatedTour }
    updatedTour
  }

  suspend fun generateTourPlanWithAi(tour: Tour, refinePrompt: String? = null): Pair<Tour, String> =
    TourAiPlannerClient.generateOrRefineWithAi(
      baseTour = tour,
      refinePrompt = refinePrompt,
      aiConfig = aiConfig.value,
      apiKeyProvider = { provider -> getAiApiKey(provider) },
      tomTomKey = activeTomTomKey(),
      countrySet = locationConfig.value.defaultCountrySet,
    )

  suspend fun fetchAiRidingAdvice(destination: String, weather: String, speedKmh: Float): String =
    TourAiPlannerClient.fetchQuickRiderAdvice(
      destination = destination,
      weather = weather,
      speedKmh = speedKmh,
      aiConfig = aiConfig.value,
      apiKeyProvider = { provider -> getAiApiKey(provider) },
    )

  suspend fun addRoadMarker(tourId: String, type: RoadMarkerType, title: String, lat: Double, lng: Double) {
    if (!canPostLiveRideEvent(tourId)) return
    val actorName = currentUser.value?.name ?: "Rider"
    val marker = RoadMarker(
      id = "rm_${UUID.randomUUID().toString().take(8)}",
      type = type,
      title = title.ifBlank { type.label },
      lat = lat,
      lng = lng,
      createdBy = actorName,
      timestampEpochMs = System.currentTimeMillis(),
    )
    mutateTourSelfAction(tourId) { t -> t.copy(roadMarkers = (t.roadMarkers + marker).takeLast(40)) }
  }

  suspend fun sendConvoyAlert(tourId: String, message: String) {
    if (!canPostLiveRideEvent(tourId)) return
    val trimmed = message.trim()
    if (trimmed.isBlank()) return
    val actorName = currentUser.value?.name ?: "Leader"
    val alert = ConvoyBroadcastAlert(
      id = "ca_${UUID.randomUUID().toString().take(8)}",
      senderName = actorName,
      message = trimmed,
      timestampEpochMs = System.currentTimeMillis(),
    )
    mutateTourSelfAction(tourId) { t -> t.copy(convoyAlerts = (t.convoyAlerts + alert).takeLast(20)) }
  }

  suspend fun saveMealPreferences(dietary: DietaryPreference, diningStyle: DiningStyle) {
    val payload = json.encodeToString(mapOf("dietary" to dietary.name, "dining" to diningStyle.name))
    dao.upsertConfigBlob(AppConfigBlobEntity(id = "wizard_meal_prefs", payloadJson = payload))
  }

  suspend fun loadMealPreferences(): Pair<DietaryPreference, DiningStyle>? {
    val raw = dao.getConfigBlobOnce("wizard_meal_prefs")?.payloadJson ?: return null
    val map = runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrNull() ?: return null
    val diet = map["dietary"]?.let { runCatching { DietaryPreference.valueOf(it) }.getOrNull() } ?: DietaryPreference.VEG
    val style = map["dining"]?.let { runCatching { DiningStyle.valueOf(it) }.getOrNull() } ?: DiningStyle.MID_RANGE_CAFE
    return diet to style
  }
}
