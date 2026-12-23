package com.nuvio.tv.livetv.data

import com.nuvio.tv.livetv.model.LiveChannel
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class GuideMergedHitsTest {
    private fun channel(name: String): LiveChannel = mockk(relaxed = true) { every { key } returns name }

    @Test
    fun `merged matches keep the index lists and reach every channel`() {
        val a = channel("a"); val b = channel("b"); val c = channel("c")
        val first = listOf(a, b); val second = listOf(b, c)
        val merged = LiveTvRepository.MergedHits(first).apply { parts.add(second) }
        assertSame("no copy of the index list", first, merged.parts[0])
        assertSame(second, merged.parts[1])
        assertEquals(setOf("a", "b", "c"), merged.mapTo(HashSet()) { it.key })
        assertEquals("an overlap counts twice; readers go by key", 4, merged.size)
        assertEquals("the index list is not changed", 2, first.size)
    }

    @Test
    fun `a list is shared when no country is asked for`() {
        val list = listOf(channel("a"))
        assertSame(list, LiveTvRepository.sameCountry(list, null))
    }
}
