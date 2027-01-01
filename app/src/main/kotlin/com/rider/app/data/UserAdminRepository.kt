package com.rider.app.data

import android.content.Context
import com.rider.app.core.database.AppConfigBlobEntity
import com.rider.app.core.database.AppFirebaseBridge
import com.rider.app.core.database.AppMainDao
import com.rider.app.core.database.ChatMessageEntity
import com.rider.app.core.database.PollEntity
import com.rider.app.core.database.RiderDao
import com.rider.app.core.database.TourEntity
import com.rider.app.core.database.UserEntity
import com.rider.app.core.model.ChatMessage
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderGroup
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.Tour
import com.rider.app.core.model.TourPoll
import com.rider.app.core.model.UserRole
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Dedicated repository for user registration, approval/status transitions,
 * deletion cleanup, and auth-UID migration.
 */
class UserAdminRepository(
  private val context: Context,
  private val mainDao: AppMainDao,
  private val groupDaoProvider: (String) -> RiderDao,
  private val json: Json,
) {

  fun normalizePhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return if (digits.length > 10) digits.takeLast(10) else digits
  }

  fun buildGroupIdsByUserId(groups: List<RiderGroup>): Map<String, List<String>> {
    val map = mutableMapOf<String, MutableList<String>>()
    groups.forEach { g ->
      (g.memberIds + g.allAdminIds()).distinct().forEach { uid ->
        map.getOrPut(uid) { mutableListOf() }.add(g.id)
      }
    }
    return map
  }

  suspend fun syncUserToFirestore(user: RiderUser, groups: List<RiderGroup>) {
    AppFirebaseBridge.pushUsers(context, listOf(user), buildGroupIdsByUserId(groups))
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
    existingUsers: List<RiderUser>,
    existingGroups: List<RiderGroup>,
    preferredId: String? = null,
  ): Result<RiderUser> {
    val trimmedName = name.trim()
    val trimmedUsername = username.trim()
    val normPhone = normalizePhone(phone)
    if (trimmedName.isBlank() || normPhone.length < 10) {
      return Result.failure(IllegalArgumentException("Full Name and a valid 10-digit Phone Number are required."))
    }
    val duplicate = existingUsers.firstOrNull { normalizePhone(it.phone) == normPhone }
    if (duplicate != null) {
      return Result.failure(IllegalArgumentException("Phone number $phone is already registered (${duplicate.name})."))
    }
    if (trimmedUsername.isNotBlank()) {
      val dupUser = existingUsers.firstOrNull { it.username.equals(trimmedUsername, ignoreCase = true) }
      if (dupUser != null) {
        return Result.failure(IllegalArgumentException("Username '@$trimmedUsername' is already taken."))
      }
    }
    val newId = preferredId?.takeIf { it.isNotBlank() } ?: "u_${UUID.randomUUID().toString().take(8)}"
    val newUser = RiderUser(
      id = newId,
      name = trimmedName,
      email = email.trim(),
      phone = normPhone,
      username = trimmedUsername,
      password = password.trim(),
      photoUrl = photoUrl.trim(),
      role = role,
      isSuperAdmin = isSuperAdmin,
      status = initialStatus,
      homeCity = homeCity.trim().ifBlank { "Kolkata" },
      defaultBikeModel = bikeModel.trim(),
      defaultBikeReg = bikeReg.trim().uppercase(),
      emergencyContactName = emergencyContactName.trim(),
      emergencyContactPhone = emergencyContactPhone.trim(),
      dlNumber = dlNumber.trim(),
      dlExpiryIso = dlExpiryIso.trim(),
      bloodGroup = bloodGroup.trim(),
    )
    mainDao.upsertUsers(listOf(UserEntity(newUser.id, json.encodeToString(newUser))))

    var updatedGroups = existingGroups
    if (!groupId.isNullOrBlank()) {
      updatedGroups = existingGroups.map { g ->
        if (g.id == groupId) {
          val nextMembers = (g.memberIds + newUser.id).distinct()
          if (role == UserRole.ADMIN) {
            val nextAdminIds = (g.allAdminIds() + newUser.id).distinct()
            val nextAdminNames = (g.allAdminNames() + newUser.name).distinct()
            g.copy(
              adminIds = nextAdminIds,
              adminNames = nextAdminNames,
              memberIds = nextMembers,
            )
          } else {
            g.copy(memberIds = nextMembers)
          }
        } else {
          g
        }
      }
      if (updatedGroups != existingGroups) {
        mainDao.upsertBlob(AppConfigBlobEntity("rider_groups_list", json.encodeToString(updatedGroups)))
        AppFirebaseBridge.pushGroups(context, updatedGroups)
      }
    }
    syncUserToFirestore(newUser, updatedGroups)
    return Result.success(newUser)
  }

  suspend fun deleteUser(
    actor: RiderUser?,
    userId: String,
    currentUserId: String,
    existingUsers: List<RiderUser>,
    existingGroups: List<RiderGroup>,
  ): Result<Unit> {
    if (actor?.isSuperAdmin != true && !GroupPermissions.hasAnyGroupAdminAccess(actor, existingGroups)) {
      return Result.failure(IllegalStateException("Only Group Admin or Super Admin can delete members."))
    }
    val target = existingUsers.firstOrNull { it.id == userId }
      ?: return Result.failure(IllegalStateException("User not found."))
    if (target.isSuperAdmin) {
      return Result.failure(IllegalStateException("Super Admin account cannot be deleted."))
    }
    if (target.id == currentUserId) {
      return Result.failure(IllegalStateException("Cannot delete the currently signed-in user."))
    }
    val soleAdminGroup = existingGroups.firstOrNull { g ->
      val admins = g.allAdminIds()
      target.id in admins && admins.size <= 1
    }
    if (soleAdminGroup != null) {
      return Result.failure(IllegalStateException("Cannot delete ${target.name}; they are the last admin of '${soleAdminGroup.name}'."))
    }

    val nextGroups = existingGroups.map { g ->
      val nextMembers = g.memberIds.filterNot { it == userId }
      val currentAdmins = g.allAdminIds()
      if (userId in currentAdmins) {
        val pairs = currentAdmins.mapIndexed { idx, id ->
          id to (g.allAdminNames().getOrNull(idx) ?: id)
        }.filterNot { it.first == userId }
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
    if (nextGroups != existingGroups) {
      mainDao.upsertBlob(AppConfigBlobEntity("rider_groups_list", json.encodeToString(nextGroups)))
      AppFirebaseBridge.pushGroups(context, nextGroups)
    }
    mainDao.deleteUserById(userId)
    if (AppFirebaseBridge.isMainAppFirebaseReady(context)) {
      AppFirebaseBridge.deleteUser(context, userId)
    }
    return Result.success(Unit)
  }

  /**
   * One-time idempotent migration from legacy `u_*` user IDs to Firebase Auth UIDs
   * across users, groups, tours, polls/votes, and chat messages.
   */
  suspend fun migrateUserIdToAuthUid(
    oldId: String,
    authUid: String,
    existingUsers: List<RiderUser>,
    existingGroups: List<RiderGroup>,
  ): RiderUser? {
    if (oldId.isBlank() || authUid.isBlank() || oldId == authUid) {
      return existingUsers.firstOrNull { it.id == oldId }
    }
    val legacy = existingUsers.firstOrNull { it.id == oldId } ?: return null
    val migrated = legacy.copy(id = authUid)
    mainDao.upsertUsers(listOf(UserEntity(migrated.id, json.encodeToString(migrated))))
    mainDao.deleteUserById(oldId)
    AppFirebaseBridge.deleteUser(context, oldId)

    val nextGroups = existingGroups.map { g ->
      val replacedMembers = g.memberIds.map { if (it == oldId) authUid else it }.distinct()
      val replacedAdmins = g.allAdminIds().map { if (it == oldId) authUid else it }.distinct()
      val replacedAssigned = if (g.assignedAdminId == oldId) authUid else g.assignedAdminId
      g.copy(
        assignedAdminId = replacedAssigned,
        adminIds = replacedAdmins,
        memberIds = replacedMembers,
      )
    }
    if (nextGroups != existingGroups) {
      mainDao.upsertBlob(AppConfigBlobEntity("rider_groups_list", json.encodeToString(nextGroups)))
      AppFirebaseBridge.pushGroups(context, nextGroups)
    }
    syncUserToFirestore(migrated, nextGroups)

    nextGroups.forEach { g ->
      val dao = groupDaoProvider(g.id)
      val tours = dao.getAllToursOnce().mapNotNull { runCatching { json.decodeFromString<Tour>(it.payloadJson) }.getOrNull() }
      val updatedTours = tours.mapNotNull { t ->
        var changed = false
        val nextMembers = t.members.map { m ->
          if (m.id == oldId) { changed = true; m.copy(id = authUid) } else m
        }
        val nextDues = t.participantDues.map { d ->
          if (d.memberId == oldId) { changed = true; d.copy(memberId = authUid) } else d
        }
        val nextPayments = t.manualPayments.map { p ->
          var pChanged = false
          val mId = if (p.memberId == oldId) { pChanged = true; authUid } else p.memberId
          val recId = if (p.recordedById == oldId) { pChanged = true; authUid } else p.recordedById
          if (pChanged) { changed = true; p.copy(memberId = mId, recordedById = recId) } else p
        }
        if (changed) t.copy(members = nextMembers, participantDues = nextDues, manualPayments = nextPayments) else null
      }
      if (updatedTours.isNotEmpty()) {
        dao.upsertTours(updatedTours.map { TourEntity(it.id, it.title, it.status.name, it.isDeleted, it.startDateIso, it.updatedAtEpochMs, json.encodeToString(it)) })
      }

      val polls = dao.getAllPollsOnce().mapNotNull { runCatching { json.decodeFromString<TourPoll>(it.payloadJson) }.getOrNull() }
      val updatedPolls = polls.mapNotNull { p ->
        var changed = false
        val nextCreator = if (p.createdById == oldId) { changed = true; authUid } else p.createdById
        val nextVotes = p.votes.map { v ->
          if (v.userId == oldId) { changed = true; v.copy(userId = authUid) } else v
        }
        if (changed) p.copy(createdById = nextCreator, votes = nextVotes) else null
      }
      if (updatedPolls.isNotEmpty()) {
        dao.upsertPolls(updatedPolls.map { PollEntity(it.id, it.createdAtEpochMs, json.encodeToString(it)) })
      }

      val messages = dao.getAllChatMessagesOnce().mapNotNull { runCatching { json.decodeFromString<ChatMessage>(it.payloadJson) }.getOrNull() }
      val updatedMsgs = messages.mapNotNull { m ->
        if (m.senderId == oldId) m.copy(senderId = authUid) else null
      }
      if (updatedMsgs.isNotEmpty()) {
        dao.upsertChatMessages(updatedMsgs.map { ChatMessageEntity(it.id, it.roomId, it.createdAtEpochMs, json.encodeToString(it)) })
      }
    }
    return migrated
  }
}
