package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaKeyHubTest {

    @Test
    fun `most recent registration wins and unregister restores`() {
        val calls = mutableListOf<String>()
        val ownerA = Any()
        val ownerB = Any()
        val unregisterA = MediaKeyHub.register(
            ownerA,
            MediaKeyHub.Handlers(onPlayPause = { calls += "a" })
        )
        val unregisterB = MediaKeyHub.register(
            ownerB,
            MediaKeyHub.Handlers(
                onPlayPause = { calls += "b" },
                onNext = { calls += "b-next" }
            )
        )
        MediaKeyHub.dispatch(MediaKeyAction.PLAY_PAUSE)
        MediaKeyHub.dispatch(MediaKeyAction.NEXT)
        unregisterB()
        MediaKeyHub.dispatch(MediaKeyAction.PLAY_PAUSE)
        unregisterA()
        MediaKeyHub.dispatch(MediaKeyAction.PLAY_PAUSE)
        assertEquals(listOf("b", "b-next", "a"), calls)
    }
}
