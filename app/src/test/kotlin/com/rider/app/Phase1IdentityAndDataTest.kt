package com.rider.app

import com.rider.app.core.database.SeedData
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderGroup
import com.rider.app.core.model.RiderUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1IdentityAndDataTest {

  @Test
  fun s3_s4_seedDataSuperAdminUsesConfiguredCredentialAndSupportsRejectedStatus() {
    val superAdmin = SeedData.users.first()
    assertEquals("0000", superAdmin.phone)
    assertEquals("0000", superAdmin.password)
    val user = RiderUser(
      id = "uid_123",
      name = "Test Rider",
      email = "test@rider.in",
      phone = "9830000009",
      status = RegistrationStatus.REJECTED,
      bloodGroup = "O+",
      decisionReason = "Incomplete details",
      decidedBy = "u_admin1",
    )
    assertEquals(RegistrationStatus.REJECTED, user.status)
    assertEquals("O+", user.bloodGroup)
    assertEquals("Incomplete details", user.decisionReason)
  }

  @Test
  fun f10_groupMembershipMappingIncludesMembersAndAdmins() {
    val g1 = RiderGroup(
      id = "grp_1",
      name = "East Riders",
      description = "East",
      namedDatabaseId = "rider-east",
      assignedAdminId = "uid_admin",
      assignedAdminName = "Admin",
      adminIds = listOf("uid_admin"),
      adminNames = listOf("Admin"),
      memberIds = listOf("uid_admin", "uid_member1"),
    )
    val map = mutableMapOf<String, MutableList<String>>()
    listOf(g1).forEach { g ->
      (g.memberIds + g.allAdminIds()).distinct().forEach { uid ->
        map.getOrPut(uid) { mutableListOf() }.add(g.id)
      }
    }
    assertEquals(listOf("grp_1"), map["uid_admin"])
    assertEquals(listOf("grp_1"), map["uid_member1"])
  }
}
