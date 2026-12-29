package com.pulsetv.twitch

import com.pulsetv.twitch.domain.model.TwitchStream
import com.pulsetv.twitch.ui.player.neighbourChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NeighbourChannelTest {

    private fun stream(login: String) = TwitchStream(
        id = login, userId = login, userLogin = login, userName = login, gameId = "", gameName = "",
        title = "", viewerCount = 0, startedAtIso = "", thumbnailUrlTemplate = "",
    )

    private val channels = listOf("a", "b", "c").map(::stream)

    @Test
    fun stepsAndWrapsAround() {
        assertEquals("b", neighbourChannel(channels, stream("a"), 1)?.userLogin)
        assertEquals("a", neighbourChannel(channels, stream("C"), 1)?.userLogin)
        assertEquals("c", neighbourChannel(channels, stream("a"), -1)?.userLogin)
    }

    @Test
    fun startsFromTheEdgeWhenCurrentIsNotMine() {
        assertEquals("a", neighbourChannel(channels, stream("x"), 1)?.userLogin)
        assertEquals("c", neighbourChannel(channels, stream("x"), -1)?.userLogin)
    }

    @Test
    fun nowhereToGo() {
        assertNull(neighbourChannel(emptyList(), stream("a"), 1))
        assertNull(neighbourChannel(listOf(stream("a")), stream("a"), 1))
    }
}
