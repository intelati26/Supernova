package com.supernova.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// The top row's measure: launches, each worth less the longer ago it was.
class FrecencyTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_000 * day

    private fun launches(vararg daysAgo: Int): Long =
        daysAgo.sortedDescending().fold(null as Long?) { value, ago -> Frecency.launched(value, now - ago * day) }!!

    @Test
    fun aHabitOutranksOneOpenJustNow() {
        assertTrue(launches(1, 2, 3, 4, 5) > launches(0))
    }

    @Test
    fun equallyOftenGoesToTheMoreRecent() {
        assertTrue(launches(0, 1, 2) > launches(3, 4, 5))
    }

    @Test
    fun aDroppedHabitFallsBehindANewOne() {
        assertTrue(launches(0, 1, 2) > launches(*(60..90).toList().toIntArray()))
    }

    // Two launches at once score 2, which takes one half-life to reach 1.
    @Test
    fun theValueIsWhenTheScoreReachesOne() {
        assertEquals(now, launches(0))
        assertEquals(now + Frecency.HALF_LIFE_MS, launches(0, 0))
    }

    // A clock once set far ahead must not produce a value that breaks the sort.
    @Test
    fun farApartTimesStayFinite() {
        assertEquals(now, Frecency.launched(0L, now))
        assertEquals(now * 1_000, Frecency.launched(now * 1_000, now))
    }

    @Test
    fun anAppWithNoValueStartsFromItsCountAndLastLaunch() {
        val values = Frecency.values(
            stored = setOf("0/kept/Main=${now + day}"),
            launchCounts = setOf("0/kept/Main=900", "0/often/Main=8", "0/huge/Main=5000", "0/old/Main=3"),
            recentLaunches = setOf(
                "0/kept/Main=$now", "0/often/Main=$now", "0/huge/Main=${now - 60 * day}", "0/once/Main=$now"
            )
        )
        assertEquals(now + day, values["0/kept/Main"])
        assertEquals(now + 3 * Frecency.HALF_LIFE_MS, values["0/often/Main"])
        assertEquals(
            listOf("0/often/Main", "0/kept/Main", "0/once/Main", "0/huge/Main"),
            Frecency.ranked(values)
        )
    }

    @Test
    fun valuesSurviveStorageAndABrokenEntryIsDropped() {
        val values = mapOf("0/a/Main" to now, "10/b/Main=x" to now + 5)
        assertEquals(values, Frecency.values(Frecency.encode(values) + "0/c/Main=oops", emptySet(), emptySet()))
    }
}
