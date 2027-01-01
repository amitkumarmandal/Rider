package com.rider.app

import com.rider.app.core.model.GroupAdminRules
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderGroup
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0UrgentPatchesTest {

  private val superAdmin = RiderUser(
    id = "u_superadmin",
    name = "Super Admin",
    email = "super@rider.in",
    phone = "7278767163",
    role = UserRole.MEMBER,
    status = RegistrationStatus.APPROVED,
    isSuperAdmin = true,
  )

  private val groupAdmin = RiderUser(
    id = "u_admin1",
    name = "Admin One",
    email = "a1@rider.in",
    phone = "9830000001",
    role = UserRole.ADMIN,
    status = RegistrationStatus.APPROVED,
  )

  private val secondAdmin = RiderUser(
    id = "u_admin2",
    name = "Admin Two",
    email = "a2@rider.in",
    phone = "9830000002",
    role = UserRole.ADMIN,
    status = RegistrationStatus.APPROVED,
  )

  private val leaderUser = RiderUser(
    id = "u_leader",
    name = "Road Captain",
    email = "leader@rider.in",
    phone = "9830000003",
    role = UserRole.LEADER,
    status = RegistrationStatus.APPROVED,
  )

  private val memberUser = RiderUser(
    id = "u_member",
    name = "Rider Member",
    email = "member@rider.in",
    phone = "9830000004",
    role = UserRole.MEMBER,
    status = RegistrationStatus.APPROVED,
  )

  @Test
  fun s7_leaderRoleDoesNotGrantGroupAdminAccess() {
    val group = RiderGroup(
      id = "grp_1",
      name = "Kolkata Riders",
      description = "Weekend riders",
      namedDatabaseId = "rider-kolkata",
      assignedAdminId = groupAdmin.id,
      assignedAdminName = groupAdmin.name,
      adminIds = listOf(groupAdmin.id),
      adminNames = listOf(groupAdmin.name),
      memberIds = listOf(groupAdmin.id, leaderUser.id, memberUser.id),
    )

    assertFalse(GroupPermissions.hasAnyGroupAdminAccess(leaderUser, listOf(group)))
    assertFalse(GroupPermissions.isGroupAdmin(leaderUser, group))
    assertFalse(GroupPermissions.hasAnyGroupAdminAccess(memberUser, listOf(group)))
    assertTrue(GroupPermissions.hasAnyGroupAdminAccess(groupAdmin, listOf(group)))
    assertTrue(GroupPermissions.isGroupAdmin(groupAdmin, group))
  }

  @Test
  fun f6_demotingOrRemovingAdminUpdatesGroupAdminListAndProtectsLastAdmin() {
    val groupWithTwoAdmins = RiderGroup(
      id = "grp_1",
      name = "Kolkata Riders",
      description = "Weekend riders",
      namedDatabaseId = "rider-kolkata",
      assignedAdminId = groupAdmin.id,
      assignedAdminName = groupAdmin.name,
      adminIds = listOf(groupAdmin.id, secondAdmin.id),
      adminNames = listOf(groupAdmin.name, secondAdmin.name),
      memberIds = listOf(groupAdmin.id, secondAdmin.id, memberUser.id),
    )

    val removedSecond = GroupAdminRules.removeAdmin(superAdmin, groupWithTwoAdmins, secondAdmin.id)
    assertTrue(removedSecond.isSuccess)
    val updatedGroup = removedSecond.getOrThrow()
    assertEquals(listOf(groupAdmin.id), updatedGroup.allAdminIds())

    val removedLast = GroupAdminRules.removeAdmin(superAdmin, updatedGroup, groupAdmin.id)
    assertTrue(removedLast.isFailure)
  }
}
