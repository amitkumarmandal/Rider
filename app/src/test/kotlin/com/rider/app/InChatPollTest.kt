package com.rider.app

import com.rider.app.core.model.ChatPollOption
import com.rider.app.core.model.ChatPollPayload
import com.rider.app.core.model.ChatPollRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InChatPollTest {

  private fun samplePoll(allowMultiple: Boolean = false, isClosed: Boolean = false) = ChatPollPayload(
    pollId = "p1",
    question = "Sunday ride destination?",
    options = listOf(
      ChatPollOption("o1", "Digha"),
      ChatPollOption("o2", "Mandarmani"),
      ChatPollOption("o3", "Shantiniketan"),
    ),
    allowMultipleVotes = allowMultiple,
    isClosed = isClosed,
    createdBy = "u1",
    createdAt = 1000L,
  )

  @Test
  fun singleChoice_switchesAndUnvotesWithoutDuplicates() {
    var poll = samplePoll(allowMultiple = false)
    poll = ChatPollRules.toggleVote(poll, "o1", "u2")
    assertEquals(listOf("u2"), poll.options[0].voterIds)

    // Switch to o2 removes u2 from o1
    poll = ChatPollRules.toggleVote(poll, "o2", "u2")
    assertEquals(emptyList<String>(), poll.options[0].voterIds)
    assertEquals(listOf("u2"), poll.options[1].voterIds)

    // Tapping o2 again unvotes
    poll = ChatPollRules.toggleVote(poll, "o2", "u2")
    assertEquals(emptyList<String>(), poll.options[1].voterIds)
  }

  @Test
  fun multiChoice_allowsMultipleSelectionsAndFindsWinnersOnClose() {
    var poll = samplePoll(allowMultiple = true)
    poll = ChatPollRules.toggleVote(poll, "o1", "u1")
    poll = ChatPollRules.toggleVote(poll, "o2", "u1")
    poll = ChatPollRules.toggleVote(poll, "o2", "u2")

    assertEquals(listOf("u1"), poll.options[0].voterIds)
    assertEquals(listOf("u1", "u2"), poll.options[1].voterIds)

    val unauthorizedClose = ChatPollRules.closePoll(poll, actorId = "u3", isAdmin = false)
    assertTrue(unauthorizedClose.isFailure)

    val closed = ChatPollRules.closePoll(poll, actorId = "u1", isAdmin = false).getOrThrow()
    assertTrue(closed.isClosed)
    assertEquals(setOf("o2"), ChatPollRules.winningOptionIds(closed))
  }
}
