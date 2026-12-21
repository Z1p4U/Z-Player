package com.zplayer.offline.media

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class PlayOrderTest {
    private val ids = listOf("one", "two", "three", "four")
    @Test fun wrapsOnlyWhenLooping() {
        assertEquals("one", PlayOrder.ALL.neighbor(ids, "four", 1))
        assertEquals("four", PlayOrder.ALL.neighbor(ids, "one", -1))
        assertNull(PlayOrder.NORMAL.neighbor(ids, "four", 1))
        assertNull(PlayOrder.ALL.neighbor(ids, "missing", 1))
        assertTrue(PlayOrder.ALL.repeatSingle(1))
        assertFalse(PlayOrder.ALL.repeatSingle(4))
        assertTrue(PlayOrder.ONE.repeatSingle(4))
        assertFalse(PlayOrder.ONE.advance(true))
    }

    @Test fun shufflePlaysEveryItemOnceAndCanRetrace() {
        val mode = PlayOrder.SHUFFLE
        val order = mode.arrange(ids, "two", Random(9))
        assertEquals(ids.sorted(), order.sorted())
        assertEquals("two", order.first())
        assertEquals("two", mode.neighbor(order, order[1], -1))
        assertNull(mode.neighbor(order, order.last(), 1))
        assertTrue(mode.advance(false))
        assertFalse(PlayOrder.NORMAL.advance(false))
    }
}
