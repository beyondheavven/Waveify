package com.beyondheavven.waveify.core.player

import kotlin.random.Random

enum class RepeatMode { OFF, ALL, ONE }

/**
 * Play order of a list of tracks with shuffle and repeat. Pure Kotlin and immutable, so it is
 * trivial to test and can move to a shared KMP module as is.
 *
 * [order] holds indices into [items]; with shuffle off it is simply 0, 1, 2, ...
 */
data class PlaybackQueue<T>(
    val items: List<T> = emptyList(),
    val order: List<Int> = emptyList(),
    val position: Int = -1,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
) {
    val current: T? get() = order.getOrNull(position)?.let { items[it] }

    /** Tracks that will play after the current one, in play order. */
    val upNext: List<T> get() = if (position < 0) emptyList() else order.drop(position + 1).map { items[it] }

    val hasNext: Boolean get() = position + 1 < order.size || (repeat == RepeatMode.ALL && order.isNotEmpty())
    val hasPrevious: Boolean get() = position > 0 || (repeat == RepeatMode.ALL && order.isNotEmpty())

    /** Starts a new list at [startIndex], keeping the shuffle and repeat settings. */
    fun start(newItems: List<T>, startIndex: Int, random: Random = Random.Default): PlaybackQueue<T> {
        if (newItems.isEmpty()) return copy(items = emptyList(), order = emptyList(), position = -1)
        val start = startIndex.coerceIn(0, newItems.size - 1)
        val newOrder = if (shuffle) shuffledOrder(newItems.size, start, random) else newItems.indices.toList()
        return copy(items = newItems, order = newOrder, position = newOrder.indexOf(start))
    }

    /**
     * Next track. [auto] is true when the current track finished by itself: then repeat-one
     * replays it. A manual skip always moves on. Returns null at the end with repeat off.
     */
    fun next(auto: Boolean = false): PlaybackQueue<T>? {
        if (order.isEmpty()) return null
        if (auto && repeat == RepeatMode.ONE) return this
        return when {
            position + 1 < order.size -> copy(position = position + 1)
            repeat != RepeatMode.OFF -> copy(position = 0)
            else -> null
        }
    }

    fun previous(): PlaybackQueue<T>? {
        if (order.isEmpty()) return null
        return when {
            position > 0 -> copy(position = position - 1)
            repeat != RepeatMode.OFF -> copy(position = order.size - 1)
            else -> null
        }
    }

    /** Shuffle keeps the current track playing and reorders only what comes after it. */
    fun withShuffle(enabled: Boolean, random: Random = Random.Default): PlaybackQueue<T> {
        if (enabled == shuffle) return this
        if (order.isEmpty()) return copy(shuffle = enabled)
        val currentIndex = order[position.coerceAtLeast(0)]
        val newOrder = if (enabled) shuffledOrder(items.size, currentIndex, random) else items.indices.toList()
        return copy(shuffle = enabled, order = newOrder, position = newOrder.indexOf(currentIndex))
    }

    fun withRepeat(mode: RepeatMode): PlaybackQueue<T> = copy(repeat = mode)

    fun cycleRepeat(): PlaybackQueue<T> = withRepeat(
        when (repeat) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
    )

    /** Jumps to the [upNextIndex]-th track of [upNext]. */
    fun skipTo(upNextIndex: Int): PlaybackQueue<T>? {
        val target = position + 1 + upNextIndex
        return if (upNextIndex >= 0 && target < order.size) copy(position = target) else null
    }

    /** Removes the [upNextIndex]-th track of [upNext] from the queue. */
    fun removeUpNext(upNextIndex: Int): PlaybackQueue<T> {
        val target = position + 1 + upNextIndex
        if (upNextIndex < 0 || target >= order.size) return this
        val removedItem = order[target]
        val newItems = items.filterIndexed { i, _ -> i != removedItem }
        val newOrder = order.filterIndexed { i, _ -> i != target }.map { if (it > removedItem) it - 1 else it }
        return copy(items = newItems, order = newOrder)
    }

    /** Puts [item] right after the current track. */
    fun playNext(item: T): PlaybackQueue<T> {
        if (order.isEmpty()) return start(listOf(item), 0)
        val newItems = items + item
        val newOrder = order.toMutableList().apply { add(position + 1, newItems.lastIndex) }
        return copy(items = newItems, order = newOrder)
    }

    private fun shuffledOrder(size: Int, first: Int, random: Random): List<Int> =
        listOf(first) + (0 until size).filter { it != first }.shuffled(random)
}
