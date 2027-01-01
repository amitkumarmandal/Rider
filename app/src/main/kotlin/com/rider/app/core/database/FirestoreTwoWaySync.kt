package com.rider.app.core.database

import android.content.Context
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.rider.app.core.model.ChatMessage
import com.rider.app.core.model.LiveRiderBeacon
import com.rider.app.core.model.MediaFolder
import com.rider.app.core.model.MediaItem
import com.rider.app.core.model.PollVote
import com.rider.app.core.model.RegionalHoliday
import com.rider.app.core.model.RiderGroup
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.Tour
import com.rider.app.core.model.TourPoll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Two-way Firestore sync engine supporting both:
 * - Main App Firebase (`rider-d3e86` via `google-services.json`) for `app_users` & `app_rider_groups`
 * - Dynamic per-group Firebase instances via [DynamicGroupFirebaseManager] when configured by a Group Admin
 *   (falling back to `groups/{groupId}/...` on the Main App Firebase when unconfigured).
 */
class FirestoreTwoWaySync(
  private val context: Context,
  private val scope: CoroutineScope,
  private val mainDao: AppMainDao,
  private val groupDaoProvider: (String) -> RiderDao,
  private val groupResolver: (String) -> RiderGroup? = { null },
) {
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val mainListeners = mutableListOf<ListenerRegistration>()
  private val groupListeners = mutableListOf<ListenerRegistration>()
  private var listeningGroupId: String? = null

  private val _liveLocations = MutableStateFlow<List<LiveRiderBeacon>>(emptyList())
  val liveLocations: StateFlow<List<LiveRiderBeacon>> = _liveLocations.asStateFlow()

  private fun firestoreOrNull(): FirebaseFirestore? {
    if (!AppFirebaseBridge.isMainAppFirebaseReady(context)) return null
    return runCatching { FirebaseFirestore.getInstance() }.getOrNull()
  }

  private fun resolveGroupFirestore(groupId: String): FirebaseFirestore? {
    val group = groupResolver(groupId)
    if (group != null && DynamicGroupFirebaseManager.hasCredentials(group)) {
      val dynamicFs = DynamicGroupFirebaseManager.getGroupFirestore(context, group).getOrNull()
      if (dynamicFs != null) return dynamicFs
    }
    return firestoreOrNull()
  }

  private fun resolveGroupDocRef(groupId: String): DocumentReference? {
    val fs = resolveGroupFirestore(groupId) ?: return null
    return fs.collection("groups").document(groupId)
  }

  fun startMainAppListeners() {
    val fs = firestoreOrNull() ?: return
    if (mainListeners.isNotEmpty()) return

    mainListeners += fs.collection("app_users").addSnapshotListener { snap, err ->
      if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
      scope.launch {
        val remoteUsers = snap.documents.mapNotNull { doc ->
          val raw = doc.getString("payloadJson") ?: return@mapNotNull null
          val parsed = runCatching { json.decodeFromString<RiderUser>(raw) }.getOrNull() ?: return@mapNotNull null
          // Top-level Firestore fields are authoritative over payloadJson (S5)
          val topRole = doc.getString("role")?.let { r -> runCatching { com.rider.app.core.model.UserRole.valueOf(r) }.getOrNull() }
          val topStatus = doc.getString("status")?.let { s -> runCatching { com.rider.app.core.model.RegistrationStatus.valueOf(s) }.getOrNull() }
          val topSuper = doc.getBoolean("isSuperAdmin")
          val topPhoto = doc.getString("photoUrl")
          parsed.copy(
            role = topRole ?: parsed.role,
            status = topStatus ?: parsed.status,
            isSuperAdmin = topSuper ?: parsed.isSuperAdmin,
            photoUrl = topPhoto?.takeIf { it.isNotBlank() } ?: parsed.photoUrl,
          )
        }
        if (remoteUsers.isNotEmpty()) {
          val localById = mainDao.getAllUsersOnce()
            .mapNotNull { runCatching { json.decodeFromString<RiderUser>(it.payloadJson) }.getOrNull() }
            .associateBy { it.id }
          val merged = remoteUsers.map { remote ->
            val local = localById[remote.id]
            val resolvedPhone = local?.phone?.takeIf { it.isNotBlank() } ?: remote.phone
            val resolvedUsername = local?.username?.takeIf { it.isNotBlank() } ?: remote.username
            val resolvedPassword = local?.password?.takeIf { it.isNotBlank() } ?: remote.password
            val cleanRemote = remote.copy(
              phone = resolvedPhone,
              username = resolvedUsername,
              password = resolvedPassword,
            )
            UserEntity(cleanRemote.id, json.encodeToString(cleanRemote))
          }
          mainDao.upsertUsers(merged)
          if (!snap.metadata.isFromCache) {
            val remoteIds = remoteUsers.map { it.id }.toSet()
            localById.values
              .filter { it.id !in remoteIds && !it.isSuperAdmin }
              .forEach { mainDao.deleteUserById(it.id) }
          }
        }
      }
    }

    mainListeners += fs.collection("app_rider_groups").addSnapshotListener { snap, err ->
      if (err != null || snap == null) return@addSnapshotListener
      if (snap.isEmpty && snap.metadata.isFromCache) return@addSnapshotListener
      scope.launch {
        val remoteGroups = snap.documents.mapNotNull { doc ->
          val raw = doc.getString("payloadJson") ?: return@mapNotNull null
          runCatching { json.decodeFromString<RiderGroup>(raw) }.getOrNull()
        }
        if (remoteGroups.isNotEmpty() || !snap.metadata.isFromCache) {
          mainDao.upsertBlob(AppConfigBlobEntity("rider_groups_list", json.encodeToString(remoteGroups)))
        }
      }
    }
  }

  fun startGroupListeners(groupId: String) {
    if (groupId.isBlank() || listeningGroupId == groupId) return
    stopGroupListeners()
    val groupRef = resolveGroupDocRef(groupId) ?: return
    listeningGroupId = groupId
    val gDao = groupDaoProvider(groupId)

    groupListeners += groupRef.collection(FirestoreCollections.TOURS).addSnapshotListener { snap, err ->
      if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
      scope.launch {
        val entities = snap.documents.mapNotNull { doc ->
          val raw = doc.getString("payloadJson") ?: return@mapNotNull null
          val t = runCatching { json.decodeFromString<Tour>(raw) }.getOrNull() ?: return@mapNotNull null
          TourEntity(t.id, t.title, t.status.name, t.isDeleted, t.startDateIso, t.updatedAtEpochMs, json.encodeToString(t))
        }
        if (entities.isNotEmpty()) gDao.upsertTours(entities)
      }
    }

    groupListeners += groupRef.collection(FirestoreCollections.POLLS).addSnapshotListener { snap, err ->
      if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
      scope.launch {
        val entities = snap.documents.mapNotNull { doc ->
          val raw = doc.getString("payloadJson") ?: return@mapNotNull null
          val p = runCatching { json.decodeFromString<TourPoll>(raw) }.getOrNull() ?: return@mapNotNull null
          PollEntity(p.id, p.createdAtEpochMs, json.encodeToString(p))
        }
        if (entities.isNotEmpty()) gDao.upsertPolls(entities)
      }
    }

    groupListeners += groupRef.collection(FirestoreCollections.CHAT_MESSAGES).addSnapshotListener { snap, err ->
      if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
      scope.launch {
        val entities = snap.documents.mapNotNull { doc ->
          val raw = doc.getString("payloadJson") ?: return@mapNotNull null
          val m = runCatching { json.decodeFromString<ChatMessage>(raw) }.getOrNull() ?: return@mapNotNull null
          ChatMessageEntity(m.id, m.roomId, m.createdAtEpochMs, json.encodeToString(m))
        }
        if (entities.isNotEmpty()) gDao.upsertChatMessages(entities)
      }
    }

    groupListeners += groupRef.collection(FirestoreCollections.HOLIDAYS).addSnapshotListener { snap, err ->
      if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
      scope.launch {
        val entities = snap.documents.mapNotNull { doc ->
          val raw = doc.getString("payloadJson") ?: return@mapNotNull null
          val h = runCatching { json.decodeFromString<RegionalHoliday>(raw) }.getOrNull() ?: return@mapNotNull null
          HolidayEntity(h.id, h.regionCode, h.dateIso, json.encodeToString(h))
        }
        if (entities.isNotEmpty()) gDao.upsertHolidays(entities)
      }
    }

    groupListeners += groupRef.collection(FirestoreCollections.MEDIA_FOLDERS).addSnapshotListener { snap, err ->
      if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
      scope.launch {
        val entities = snap.documents.mapNotNull { doc ->
          val raw = doc.getString("payloadJson") ?: return@mapNotNull null
          val f = runCatching { json.decodeFromString<MediaFolder>(raw) }.getOrNull() ?: return@mapNotNull null
          MediaFolderEntity(f.id, f.tourId, f.createdAtEpochMs, json.encodeToString(f))
        }
        if (entities.isNotEmpty()) gDao.upsertMediaFolders(entities)
      }
    }

    groupListeners += groupRef.collection(FirestoreCollections.MEDIA_ITEMS).addSnapshotListener { snap, err ->
      if (err != null || snap == null || snap.isEmpty) return@addSnapshotListener
      scope.launch {
        val entities = snap.documents.mapNotNull { doc ->
          val raw = doc.getString("payloadJson") ?: return@mapNotNull null
          val m = runCatching { json.decodeFromString<MediaItem>(raw) }.getOrNull() ?: return@mapNotNull null
          MediaItemEntity(m.id, m.tourId, m.folderId, m.createdAtEpochMs, json.encodeToString(m))
        }
        if (entities.isNotEmpty()) gDao.upsertMediaItems(entities)
      }
    }

    groupListeners += groupRef.collection(FirestoreCollections.CHAT_MODERATION).document("chat_moderation").addSnapshotListener { snap, err ->
      if (err != null) return@addSnapshotListener
      val raw = snap?.getString("payloadJson") ?: return@addSnapshotListener
      scope.launch { gDao.upsertConfigBlob(AppConfigBlobEntity("chat_moderation", raw)) }
    }

    groupListeners += groupRef.collection(FirestoreCollections.STORAGE_CONFIG).document("singleton").addSnapshotListener { snap, err ->
      if (err != null) return@addSnapshotListener
      val raw = snap?.getString("payloadJson") ?: return@addSnapshotListener
      scope.launch { gDao.upsertStorageConfig(StorageConfigEntity("singleton", raw)) }
    }

    groupListeners += groupRef.collection(FirestoreCollections.LOCATION_CONFIG).document("singleton").addSnapshotListener { snap, err ->
      if (err != null) return@addSnapshotListener
      val raw = snap?.getString("payloadJson") ?: return@addSnapshotListener
      scope.launch { gDao.upsertConfigBlob(AppConfigBlobEntity("location_config", raw)) }
    }

    groupListeners += groupRef.collection(FirestoreCollections.AI_CONFIG).document("singleton").addSnapshotListener { snap, err ->
      if (err != null) return@addSnapshotListener
      val raw = snap?.getString("payloadJson") ?: return@addSnapshotListener
      scope.launch { gDao.upsertConfigBlob(AppConfigBlobEntity("ai_config", raw)) }
    }

    groupListeners += groupRef.collection("live_locations").addSnapshotListener { snap, err ->
      if (err != null || snap == null) return@addSnapshotListener
      val beacons = snap.documents.mapNotNull { doc ->
        val raw = doc.getString("payloadJson") ?: return@mapNotNull null
        runCatching { json.decodeFromString<LiveRiderBeacon>(raw) }.getOrNull()
      }
      _liveLocations.value = beacons
    }
  }

  fun stopGroupListeners() {
    groupListeners.forEach { runCatching { it.remove() } }
    groupListeners.clear()
    _liveLocations.value = emptyList()
    listeningGroupId = null
  }

  suspend fun pushLiveLocation(groupId: String, beacon: LiveRiderBeacon): Result<Unit> = runCatching {
    val groupRef = resolveGroupDocRef(groupId) ?: error("Firebase not connected.")
    groupRef.collection("live_locations").document(beacon.memberId)
      .set(mapOf("memberId" to beacon.memberId, "payloadJson" to json.encodeToString(beacon), "updatedAt" to beacon.updatedAtEpochMs))
      .await()
    Unit
  }

  suspend fun clearLiveLocation(groupId: String, memberId: String): Result<Unit> = runCatching {
    val groupRef = resolveGroupDocRef(groupId) ?: error("Firebase not connected.")
    groupRef.collection("live_locations").document(memberId)
      .delete()
      .await()
    Unit
  }

  suspend fun pushGroupDocument(groupId: String, collection: String, documentId: String, payloadJson: String): Result<Unit> =
    runCatching {
      val groupRef = resolveGroupDocRef(groupId) ?: error("Firebase not connected.")
      groupRef.collection(collection).document(documentId)
        .set(mapOf("id" to documentId, "groupId" to groupId, "payloadJson" to payloadJson, "updatedAt" to System.currentTimeMillis()))
        .await()
      Unit
    }

  suspend fun deleteGroupDocument(groupId: String, collection: String, documentId: String): Result<Unit> =
    runCatching {
      val groupRef = resolveGroupDocRef(groupId) ?: error("Firebase not connected.")
      groupRef.collection(collection).document(documentId)
        .delete()
        .await()
      Unit
    }

  suspend fun pushVoteDocument(groupId: String, pollId: String, vote: PollVote): Result<Unit> =
    runCatching {
      val groupRef = resolveGroupDocRef(groupId) ?: error("Firebase not connected.")
      groupRef.collection(FirestoreCollections.POLLS).document(pollId)
        .collection("votes").document(vote.userId)
        .set(mapOf("userId" to vote.userId, "payloadJson" to json.encodeToString(vote), "updatedAt" to System.currentTimeMillis()))
        .await()
      Unit
    }

  /**
   * Atomically updates a POLL ChatMessage inside a Firestore transaction so concurrent votes
   * from multiple group members never overwrite each other.
   */
  suspend fun runChatPollTransaction(
    groupId: String,
    messageId: String,
    transform: (ChatMessage) -> ChatMessage,
  ): Result<ChatMessage> = runCatching {
    val fs = resolveGroupFirestore(groupId) ?: error("Firebase not connected.")
    val groupRef = resolveGroupDocRef(groupId) ?: error("Firebase not connected.")
    val docRef = groupRef.collection(FirestoreCollections.CHAT_MESSAGES).document(messageId)
    fs.runTransaction { tx ->
      val snap = tx.get(docRef)
      val raw = snap.getString("payloadJson") ?: error("Poll message not found on server.")
      val current = json.decodeFromString<ChatMessage>(raw)
      val updated = transform(current)
      tx.set(
        docRef,
        mapOf(
          "id" to messageId,
          "groupId" to groupId,
          "payloadJson" to json.encodeToString(updated),
          "updatedAt" to System.currentTimeMillis(),
        ),
      )
      updated
    }.await()
  }
}
