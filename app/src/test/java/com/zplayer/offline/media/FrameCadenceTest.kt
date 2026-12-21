package com.zplayer.offline.media

import org.junit.Assert.*
import org.junit.Test

class FrameCadenceTest {
    @Test fun ignoresMoviesSeeksAndIsolatedFastFrames() {
        val rate = FrameCadence()
        repeat(120) { assertEquals(0f, rate.sample(it * 41_667L)) }
        repeat(11) { assertEquals(0f, rate.sample(it * 16_667L)) }
        assertEquals(0f, rate.sample(70_000_000L))
    }
    @Test fun keepsTheFastCadenceAcrossSlowerSections() {
        val rate = FrameCadence()
        var t = 0L
        val changes = mutableListOf<Float>()
        fun feed(delta: Long) {
            repeat(80) {
                val update = rate.sample(t)
                if (update > 0) changes.add(update)
                t += delta
            }
        }
        feed(33_333)
        feed(16_667)
        feed(33_333)
        feed(16_667)
        feed(8_333)
        assertEquals(listOf(60f, 120f), changes)
    }
}
