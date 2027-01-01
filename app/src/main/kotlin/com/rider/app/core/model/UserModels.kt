package com.rider.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class UserRole {
  ADMIN,
  LEADER,
  MEMBER,
}

@Serializable
enum class RegistrationStatus {
  PENDING,
  APPROVED,
  REJECTED,
  SUSPENDED,
}

@Serializable
data class RiderUser(
  val id: String,
  val name: String,
  val email: String,
  val phone: String,
  val username: String = "",
  val password: String = "",
  val photoUrl: String = "",
  val role: UserRole = UserRole.MEMBER,
  val isSuperAdmin: Boolean = false,
  val status: RegistrationStatus = RegistrationStatus.APPROVED,
  val homeCity: String = "Pune",
  val defaultBikeModel: String = "",
  val defaultBikeReg: String = "",
  val emergencyContactName: String = "",
  val emergencyContactPhone: String = "",
  val dlNumber: String = "",
  val dlExpiryIso: String = "",
  val bloodGroup: String = "",
  val decisionReason: String = "",
  val decidedBy: String = "",
  val avatarColorHex: Long = 0xFF0E7490,
)
