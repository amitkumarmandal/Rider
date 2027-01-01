package com.rider.app.core.domain

import com.rider.app.core.model.ChatMessage
import com.rider.app.core.model.ChatModerationConfig
import com.rider.app.core.model.ChatSendResult
import com.rider.app.core.model.KeywordModerationAction
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.UserRole
import java.util.UUID

object ChatModerationEngine {
  /**
   * Applies chat moderation keyword rules to arbitrary user-entered text (messages, edits, polls).
   * Returns Pair(sanitizedText, isFlagged) or failure reason if blocked.
   */
  fun moderateTextOnly(
    rawText: String,
    isGroupAdmin: Boolean,
    moderation: ChatModerationConfig,
  ): Result<Pair<String, Boolean>> {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) {
      return Result.failure(IllegalArgumentException("Message cannot be empty."))
    }
    val matchedKeywords = moderation.blockedKeywords
      .map { it.trim() }
      .filter { it.isNotEmpty() && trimmed.contains(it, ignoreCase = true) }
      .sortedByDescending { it.length }

    var finalText = trimmed
    var flagged = false
    if (matchedKeywords.isNotEmpty() && !isGroupAdmin) {
      when (moderation.keywordAction) {
        KeywordModerationAction.BLOCK_MESSAGE -> {
          return Result.failure(
            IllegalStateException("Blocked by Chat Policy: restricted keyword '${matchedKeywords.first()}'."),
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
    return Result.success(finalText to flagged)
  }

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
    lastSenderMessageEpochMs: Long? = null,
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
    if (moderation.slowModeSeconds > 0 && !isGroupAdmin && lastSenderMessageEpochMs != null) {
      val elapsedMs = nowEpochMs - lastSenderMessageEpochMs
      val cooldownMs = moderation.slowModeSeconds * 1000L
      if (elapsedMs in 0L until cooldownMs) {
        val remainSec = ((cooldownMs - elapsedMs + 999L) / 1000L).coerceAtLeast(1L)
        return ChatSendResult.Rejected("Slow mode active: wait ${remainSec}s before sending another message.")
      }
    }

    val textCheck = moderateTextOnly(trimmed, isGroupAdmin, moderation)
      .getOrElse { return ChatSendResult.Rejected(it.message ?: "Blocked by Chat Policy.") }
    val (finalText, flagged) = textCheck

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
