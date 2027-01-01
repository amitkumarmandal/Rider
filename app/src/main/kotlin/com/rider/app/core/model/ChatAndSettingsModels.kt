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
enum class ChatMessageType {
  TEXT,
  POLL,
  IMAGE,
}

@Serializable
data class ChatPollOption(
  val id: String,
  val text: String,
  val voterIds: List<String> = emptyList(),
)

@Serializable
data class ChatPollPayload(
  val pollId: String,
  val question: String,
  val options: List<ChatPollOption>,
  val allowMultipleVotes: Boolean = false,
  val isClosed: Boolean = false,
  val createdBy: String,
  val createdAt: Long,
  val expiresAt: Long? = null,
)

object ChatPollRules {
  fun toggleVote(poll: ChatPollPayload, optionId: String, userId: String): ChatPollPayload {
    if (poll.isClosed || userId.isBlank()) return poll
    val targetExists = poll.options.any { it.id == optionId }
    if (!targetExists) return poll
    val updatedOptions = if (poll.allowMultipleVotes) {
      poll.options.map { opt ->
        if (opt.id == optionId) {
          val next = if (userId in opt.voterIds) opt.voterIds.filterNot { it == userId } else (opt.voterIds + userId).distinct()
          opt.copy(voterIds = next)
        } else opt
      }
    } else {
      val alreadySelected = poll.options.firstOrNull { it.id == optionId }?.voterIds?.contains(userId) == true
      poll.options.map { opt ->
        val cleaned = opt.voterIds.filterNot { it == userId }
        if (opt.id == optionId && !alreadySelected) {
          opt.copy(voterIds = (cleaned + userId).distinct())
        } else {
          opt.copy(voterIds = cleaned)
        }
      }
    }
    return poll.copy(options = updatedOptions)
  }

  fun closePoll(poll: ChatPollPayload, actorId: String, isAdmin: Boolean): Result<ChatPollPayload> {
    if (poll.createdBy != actorId && !isAdmin) {
      return Result.failure(IllegalStateException("Only the poll creator or Group Admin can close this poll."))
    }
    return Result.success(poll.copy(isClosed = true))
  }

  fun winningOptionIds(poll: ChatPollPayload): Set<String> {
    val maxVotes = poll.options.maxOfOrNull { it.voterIds.size } ?: 0
    if (maxVotes <= 0) return emptySet()
    return poll.options.filter { it.voterIds.size == maxVotes }.map { it.id }.toSet()
  }
}

@Serializable
data class ChatMessage(
  val id: String,
  val groupId: String = "grp_kolkata",
  val roomId: String = "club_lounge",
  val roomTitle: String = "Club Lounge",
  val senderId: String,
  val senderName: String,
  val senderRole: UserRole = UserRole.MEMBER,
  val type: ChatMessageType = ChatMessageType.TEXT,
  val text: String,
  val pollPayload: ChatPollPayload? = null,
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
