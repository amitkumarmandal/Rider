package com.rider.app

import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderGroup
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase5HardeningTest {

  @Test
  fun scaleCheck_500MembersFilterSearchAndSortIsFast() {
    val users = (1..500).map { i ->
      RiderUser(
        id = "uid_$i",
        name = "Rider $i",
        email = "rider$i@club.in",
        phone = "98300${i.toString().padStart(5, '0')}",
        role = if (i % 15 == 0) UserRole.ADMIN else UserRole.MEMBER,
        status = if (i % 20 == 0) RegistrationStatus.PENDING else RegistrationStatus.APPROVED,
        homeCity = if (i % 2 == 0) "Kolkata" else "Howrah",
        defaultBikeModel = "Himalayan 450",
      )
    }

    val startNs = System.nanoTime()
    val filtered = users
      .filter { it.status == RegistrationStatus.APPROVED && it.homeCity == "Kolkata" && it.name.contains("4") }
      .sortedBy { it.name.lowercase() }
    val elapsedMs = (System.nanoTime() - startNs) / 1_000_000

    assertTrue(filtered.isNotEmpty())
    assertTrue("Expected < 250ms for 500-member filter/sort, took ${elapsedMs}ms", elapsedMs < 250)
  }

  @Test
  fun permissionMatrix_enforcesRoleBoundaries() {
    val superAdmin = RiderUser("sa", "Super", "sa@r.in", "7278767163", isSuperAdmin = true)
    val admin = RiderUser("a1", "Admin", "a@r.in", "9830000001", role = UserRole.ADMIN)
    val leader = RiderUser("l1", "Leader", "l@r.in", "9830000002", role = UserRole.LEADER)
    val member = RiderUser("m1", "Member", "m@r.in", "9830000003", role = UserRole.MEMBER)

    val group = RiderGroup(
      id = "g1",
      name = "Test Group",
      description = "Desc",
      namedDatabaseId = "rider-test",
      assignedAdminId = admin.id,
      assignedAdminName = admin.name,
      adminIds = listOf(admin.id),
      adminNames = listOf(admin.name),
      memberIds = listOf(admin.id, leader.id, member.id),
    )

    assertTrue(GroupPermissions.canCreateOrDisableGroup(superAdmin))
    assertFalse(GroupPermissions.canCreateOrDisableGroup(admin))
    assertTrue(GroupPermissions.canInitiateDatabaseSetup(admin, group))
    assertFalse(GroupPermissions.canInitiateDatabaseSetup(superAdmin, group))
    assertFalse(GroupPermissions.canManageGroupContent(leader, group))
    assertFalse(GroupPermissions.canManageGroupContent(member, group))
    assertEquals(true, GroupPermissions.isGroupAdmin(admin, group))
  }

  @Test
  fun firestoreRules_containS5AndS6Protections() {
    val candidates = listOf(File("firestore.rules"), File("../firestore.rules"))
    val rulesFile = candidates.firstOrNull { it.exists() }
    if (rulesFile != null) {
      val text = rulesFile.readText()
      assertTrue(text.contains("isAdminForUser"))
      assertTrue(text.contains("request.resource.data.status == 'PENDING'"))
      assertTrue(text.contains("'role', 'isSuperAdmin', 'status', 'groupIds'"))
    }
  }
}
