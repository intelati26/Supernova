package com.supernova.launcher.data

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow

// Frequency and recency in one measure, the way Firefox ranks its history
// (Places' CalculateFrecencyFunction): every launch is worth 1 and loses half
// its worth each HALF_LIFE_MS; an app's score is the sum over its launches.
//
// As Firefox does, what is stored is not the score but the time at which it
// will have decayed to 1. That never needs decaying, and since every score
// decays at the same rate, the later time is the higher score at any moment.
object Frecency {

    // Firefox gives a page 30 days. Apps are opened far more often than any
    // one page: at 30 days a dropped habit would hold its place for months.
    const val HALF_LIFE_MS = 7L * 24 * 60 * 60 * 1000

    // The most launches an app from before frecency was kept starts out with.
    // Its count is for all time, and says nothing of when they happened.
    const val SEED_MAX = 10

    // The app's new value after a launch at `now`; `current` is null for its
    // first. Adds 1 to the score without leaving the time scale, so no
    // value overflows however far apart the two are.
    fun launched(current: Long?, now: Long): Long {
        if (current == null) return now
        val apart = abs(current - now).toDouble() / HALF_LIFE_MS
        return max(current, now) + (HALF_LIFE_MS * log2(1 + 2.0.pow(-apart))).toLong()
    }

    // Every app's value by key: the stored one, or for an app with none yet a
    // start from its launch count, as if all were made when it was last opened.
    fun values(stored: Set<String>, launchCounts: Set<String>, recentLaunches: Set<String>): Map<String, Long> {
        val counts = decode(launchCounts)
        val seeds = decode(recentLaunches).mapValues { (key, openedAt) ->
            val launches = (counts[key] ?: 1L).coerceIn(1L, SEED_MAX.toLong())
            openedAt + (HALF_LIFE_MS * log2(launches.toDouble())).toLong()
        }
        return seeds + decode(stored)
    }

    fun encode(values: Map<String, Long>): Set<String> = values.map { (key, value) -> "$key=$value" }.toSet()

    // App keys, highest score first.
    fun ranked(values: Map<String, Long>): List<String> =
        values.entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .map { it.key }

    private fun decode(entries: Set<String>): Map<String, Long> = entries.mapNotNull { entry ->
        entry.substringAfterLast('=').toLongOrNull()?.let { entry.substringBeforeLast('=') to it }
    }.toMap()
}
