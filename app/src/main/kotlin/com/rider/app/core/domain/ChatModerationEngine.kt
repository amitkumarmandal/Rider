package com.rider.app.core.domain

import com.rider.app.core.model.ChatMessage
import com.rider.app.core.model.ChatModerationConfig
import com.rider.app.core.model.ChatSendResult
import com.rider.app.core.model.KeywordModerationAction
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.UserRole
import java.util.UUID

object ChatModerationEngine {
  fun evaluateAndBuildMessage(
    groupId: String,
    roomId: String,
    roomTitle: String,
    sender: RiderUser,
    isGroupAdmin: Boolean,
    rawText: String,
    mentionedNames: List<String>,
    replyTo: ChatMessage?,
    moderation: ChatModerationConfig,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): ChatSendResult {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) {
      return ChatSendResult.Rejected("Message cannot be empty.")
    }
    if (!moderation.chatEnabled && !isGroupAdmin && sender.role != UserRole.ADMIN) {
      return ChatSendResult.Rejected("Group chat is currently paused by an Admin.")
    }
    if (sender.id in moderation.blockedUserIds) {
      return ChatSendResult.Rejected("You have been blocked from posting in chat by an Admin.")
    }

    val matchedKeywords = moderation.blockedKeywords
      .map { it.trim() }
      .filter { it.isNotEmpty() && trimmed.contains(it, ignoreCase = true) }

    var finalText = trimmed
    var flagged = false
    if (matchedKeywords.isNotEmpty() && !isGroupAdmin) {
      when (moderation.keywordAction) {
        KeywordModerationAction.BLOCK_MESSAGE -> {
          return ChatSendResult.Rejected(
            "Blocked by Chat Policy: restricted keyword '${matchedKeywords.first()}'.",
          )
        }
        KeywordModerationAction.MASK_KEYWORDS -> {
          flagged = true
          matchedKeywords.forEach { kw ->
            finalText = finalText.replace(Regex(Regex.escape(kw), RegexOption.IGNORE_CASE), "***")
          }
        }
        KeywordModerationAction.WARN_ONLY -> {
          flagged = true
        }
      }
    }

    val msg = ChatMessage(
      id = "msg_${UUID.randomUUID().toString().take(8)}",
      groupId = groupId,
      roomId = roomId,
      roomTitle = roomTitle,
      senderId = sender.id,
      senderName = sender.name,
      senderRole = sender.role,
      text = finalText,
      mentionedUserNames = mentionedNames.distinct(),
      replyToMessageId = replyTo?.id,
      replyToPreview = replyTo?.let { "${it.senderName}: ${it.text.take(48)}" },
      isFlagged = flagged,
      createdAtEpochMs = nowEpochMs,
    )
    return ChatSendResult.Sent(msg)
  }

  fun filterMessagesForGroupAndRoom(
    messages: List<ChatMessage>,
    groupId: String,
    roomId: String,
  ): List<ChatMessage> {
    return messages.filter { it.groupId == groupId && it.roomId == roomId && !it.isDeletedByAdmin }
  }
}
