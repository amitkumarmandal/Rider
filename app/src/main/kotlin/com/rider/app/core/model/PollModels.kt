package com.rider.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class PollVoteMode {
  TOUR_CHOICE,
  YES_NO_MAYBE,
}

@Serializable
enum class VoteResponse(val label: String) {
  YES("Yes"),
  NO("No"),
  MAYBE("Maybe"),
  INTERESTED("Interested"),
}

@Serializable
data class PollTourOption(
  val id: String,
  val title: String,
  val origin: String,
  val destination: String,
  val highlightSpots: List<String>,
  val durationDays: Int,
  val distanceKm: Int,
  val estimatedCostInr: Int,
  val proposedDates: String,
)

@Serializable
data class PollVote(
  val userId: String,
  val userName: String,
  val selectedOptionIds: List<String>,
  val response: VoteResponse,
  val note: String = "",
  val updatedAtEpochMs: Long,
)

@Serializable
data class PollComment(
  val id: String,
  val authorId: String,
  val authorName: String,
  val text: String,
  val mentionedUserIds: List<String> = emptyList(),
  val mentionedUserNames: List<String> = emptyList(),
  val createdAtEpochMs: Long,
)

@Serializable
data class TourPoll(
  val id: String,
  val title: String,
  val description: String,
  val createdById: String,
  val createdByName: String,
  val voteMode: PollVoteMode = PollVoteMode.TOUR_CHOICE,
  val deadlineIso: String,
  val isClosed: Boolean = false,
  val allowMultipleChoices: Boolean = false,
  val allowVoteChanges: Boolean = true,
  val groupId: String = "grp_kolkata",
  val convertedTourId: String? = null,
  val options: List<PollTourOption>,
  val votes: List<PollVote> = emptyList(),
  val comments: List<PollComment> = emptyList(),
  val createdAtEpochMs: Long,
)

object PollRules {
  fun validateAndRecordVote(
    poll: TourPoll,
    userId: String,
    userName: String,
    selectedOptionIds: List<String>,
    response: VoteResponse,
    note: String,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Result<TourPoll> {
    if (poll.isClosed) {
      return Result.failure(IllegalStateException("This poll is closed."))
    }
    val distinctSelected = selectedOptionIds.distinct()
    if (poll.options.isNotEmpty() && distinctSelected.isEmpty()) {
      return Result.failure(IllegalArgumentException("Select at least one tour option."))
    }
    if (!poll.allowMultipleChoices && distinctSelected.size > 1) {
      return Result.failure(IllegalArgumentException("Single-choice poll allows only 1 option."))
    }
    val alreadyVoted = poll.votes.any { it.userId == userId }
    if (alreadyVoted && !poll.allowVoteChanges) {
      return Result.failure(IllegalStateException("Vote changes are locked for this poll."))
    }
    val newVote = PollVote(
      userId = userId,
      userName = userName,
      selectedOptionIds = distinctSelected,
      response = response,
      note = note.trim(),
      updatedAtEpochMs = nowEpochMs,
    )
    val updatedVotes = poll.votes.filterNot { it.userId == userId } + newVote
    return Result.success(poll.copy(votes = updatedVotes))
  }
}
