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

object GroupPermissions {
  fun effectiveRole(user: RiderUser?, group: RiderGroup?): GroupRole {
    if (user == null) return GroupRole.MEMBER
    if (group != null && user.id in group.allAdminIds()) return GroupRole.GROUP_ADMIN
    if (user.isSuperAdmin) return GroupRole.SUPER_ADMIN
    return if (user.role == UserRole.ADMIN) GroupRole.GROUP_ADMIN else GroupRole.MEMBER
  }

  fun canCreateOrDisableGroup(user: RiderUser?): Boolean = user?.isSuperAdmin == true

  fun canAssignGroupAdmin(user: RiderUser?): Boolean = user?.isSuperAdmin == true

  fun canInitiateDatabaseSetup(user: RiderUser?, group: RiderGroup?): Boolean =
    user != null && group != null && user.id in group.allAdminIds()

  fun canManageGroupContent(user: RiderUser?, group: RiderGroup?): Boolean =
    user != null && group != null && (user.id in group.allAdminIds() || (!user.isSuperAdmin && user.role == UserRole.ADMIN))
}
