package com.rider.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class GroupRole(val label: String) {
  SUPER_ADMIN("Super Admin"),
  GROUP_ADMIN("Group Admin"),
  MEMBER("Member"),
}

@Serializable
enum class ProvisioningStatus(val label: String) {
  PENDING("Pending"),
  CONFIGURING("Configuring"),
  ACTIVE("Active"),
  FAILED("Failed"),
  DISABLED("Disabled"),
}

@Serializable
data class RiderGroup(
  val id: String,
  val name: String,
  val description: String,
  val defaultLocation: String = "Kolkata",
  val assignedAdminId: String,
  val assignedAdminName: String,
  val adminIds: List<String> = emptyList(),
  val adminNames: List<String> = emptyList(),
  val status: ProvisioningStatus = ProvisioningStatus.ACTIVE,
  val namedDatabaseId: String,
  val firebaseProjectId: String = "rider-club-app",
  val firebaseAppId: String = "",
  val firebaseApiKey: String = "",
  val firebaseStorageBucket: String = "",
  val realtimeDbUrl: String = "",
  val firebaseRegion: String = "asia-south1",
  val memberIds: List<String> = emptyList(),
  val createdAtEpochMs: Long = 0L,
  val provisioningMessage: String = "Local Room mirror active; ready for backend provisioning",
) {
  fun allAdminIds(): List<String> = (adminIds + assignedAdminId).filter { it.isNotBlank() }.distinct()
  fun allAdminNames(): List<String> = (adminNames + assignedAdminName).filter { it.isNotBlank() }.distinct()
}

@Serializable
data class ProvisioningAuditEntry(
  val id: String,
  val groupId: String,
  val action: String,
  val actorName: String,
  val status: ProvisioningStatus,
  val timestampEpochMs: Long,
  val detail: String,
)

data class GroupTaggedTour(
  val group: RiderGroup,
  val tour: Tour,
)

data class GroupTaggedPoll(
  val group: RiderGroup,
  val poll: TourPoll,
)

object GroupPermissions {
  fun effectiveRole(user: RiderUser?, group: RiderGroup?): GroupRole {
    if (user == null) return GroupRole.MEMBER
    if (group != null && user.id in group.allAdminIds()) return GroupRole.GROUP_ADMIN
    if (user.isSuperAdmin) return GroupRole.SUPER_ADMIN
    return if (user.role == UserRole.ADMIN) GroupRole.GROUP_ADMIN else GroupRole.MEMBER
  }

  fun isGroupAdmin(user: RiderUser?, group: RiderGroup?): Boolean =
    user != null && (
      if (group != null) user.id in group.allAdminIds()
      else !user.isSuperAdmin && user.role == UserRole.ADMIN
      )

  fun hasAnyGroupAdminAccess(user: RiderUser?, groups: List<RiderGroup>): Boolean =
    user != null && (
      if (groups.isNotEmpty()) groups.any { user.id in it.allAdminIds() }
      else !user.isSuperAdmin && user.role == UserRole.ADMIN
      )

  fun canCreateOrDisableGroup(user: RiderUser?): Boolean = user?.isSuperAdmin == true

  fun canAssignGroupAdmin(user: RiderUser?): Boolean = user?.isSuperAdmin == true

  fun canInitiateDatabaseSetup(user: RiderUser?, group: RiderGroup?): Boolean =
    user != null && group != null && user.id in group.allAdminIds()

  fun canManageGroupContent(user: RiderUser?, group: RiderGroup?): Boolean =
    isGroupAdmin(user, group)
}

object GroupAdminRules {
  fun addAdmin(actor: RiderUser?, group: RiderGroup, newAdmin: RiderUser): Result<RiderGroup> {
    if (!GroupPermissions.canAssignGroupAdmin(actor)) {
      return Result.failure(IllegalStateException("Only Super Admin can add Group Admins."))
    }
    if (newAdmin.status != RegistrationStatus.APPROVED) {
      return Result.failure(IllegalArgumentException("Only approved members can be assigned as Group Admin."))
    }
    val currentPairs = group.allAdminIds().zip(
      group.allAdminNames().let { names ->
        if (names.size == group.allAdminIds().size) names else group.allAdminIds()
      },
    ).toMutableList()
    if (currentPairs.any { it.first == newAdmin.id }) {
      return Result.success(group)
    }
    currentPairs.add(newAdmin.id to newAdmin.name)
    val primary = currentPairs.first()
    return Result.success(
      group.copy(
        assignedAdminId = primary.first,
        assignedAdminName = primary.second,
        adminIds = currentPairs.map { it.first },
        adminNames = currentPairs.map { it.second },
        memberIds = (group.memberIds + newAdmin.id).distinct(),
      ),
    )
  }

  fun removeAdmin(actor: RiderUser?, group: RiderGroup, adminIdToRemove: String): Result<RiderGroup> {
    if (!GroupPermissions.canAssignGroupAdmin(actor)) {
      return Result.failure(IllegalStateException("Only Super Admin can remove Group Admins."))
    }
    val currentIds = group.allAdminIds()
    if (adminIdToRemove !in currentIds) {
      return Result.failure(IllegalArgumentException("User is not a Group Admin of ${group.name}."))
    }
    if (currentIds.size <= 1) {
      return Result.failure(IllegalStateException("A group must have at least one Group Admin."))
    }
    val currentPairs = currentIds.mapIndexed { idx, id ->
      val name = group.allAdminNames().getOrNull(idx) ?: id
      id to name
    }.filterNot { it.first == adminIdToRemove }
    val primary = currentPairs.first()
    return Result.success(
      group.copy(
        assignedAdminId = primary.first,
        assignedAdminName = primary.second,
        adminIds = currentPairs.map { it.first },
        adminNames = currentPairs.map { it.second },
      ),
    )
  }
}
