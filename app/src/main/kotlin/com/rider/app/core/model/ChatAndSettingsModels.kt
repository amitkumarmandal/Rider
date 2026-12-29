package com.rider.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class KeywordModerationAction(val label: String) {
  BLOCK_MESSAGE("Block Sending"),
  MASK_KEYWORDS("Mask with ***"),
  WARN_ONLY("Allow with Flag"),
}

@Serializable
enum class AppThemeMode(val label: String) {
  SYSTEM("System Default"),
  LIGHT("Light Mode"),
  DARK("Dark Mode"),
}

@Serializable
data class ChatModerationConfig(
  val chatEnabled: Boolean = true,
  val slowModeSeconds: Int = 0,
  val blockedUserIds: List<String> = emptyList(),
  val blockedKeywords: List<String> = listOf("spam", "scam", "abuse"),
  val keywordAction: KeywordModerationAction = KeywordModerationAction.BLOCK_MESSAGE,
  val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class ChatMessage(
  val id: String,
  val groupId: String = "grp_kolkata",
  val roomId: String = "club_lounge",
  val roomTitle: String = "Club Lounge",
  val senderId: String,
  val senderName: String,
  val senderRole: UserRole = UserRole.MEMBER,
  val text: String,
  val mentionedUserNames: List<String> = emptyList(),
  val replyToMessageId: String? = null,
  val replyToPreview: String? = null,
  val isPinned: Boolean = false,
  val isFlagged: Boolean = false,
  val isDeletedByAdmin: Boolean = false,
  val editedAtEpochMs: Long? = null,
  val createdAtEpochMs: Long,
)

@Serializable
data class AppSettingsConfig(
  val appTitle: String = "Rider",
  val appSubtitle: String = "Club Touring & Ride Companion",
  val defaultHubCity: String = "Kolkata",
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val enablePollNotifications: Boolean = true,
  val enableChatNotifications: Boolean = true,
  val updatedAtEpochMs: Long = 0L,
)

sealed interface ChatSendResult {
  data class Sent(val message: ChatMessage) : ChatSendResult
  data class Rejected(val reason: String) : ChatSendResult
}
