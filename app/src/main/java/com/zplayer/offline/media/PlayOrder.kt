package com.zplayer.offline.media

import kotlin.random.Random

internal enum class PlayOrder(val label: String) {
    NORMAL("Normal"), ONE("Loop one"), ALL("Loop all"), SHUFFLE("Shuffle");

    fun arrange(queue: List<String>, current: String, random: Random = Random.Default): List<String> {
        if (this != SHUFFLE || current !in queue) return queue
        return listOf(current) + queue.filterNot { it == current }.shuffled(random)
    }

    fun neighbor(order: List<String>, current: String, step: Int): String? {
        val index = order.indexOf(current)
        if (index < 0 || order.size < 2) return null
        val next = index + step
        return if (this == ALL) order[next.mod(order.size)] else order.getOrNull(next)
    }

    fun repeatSingle(size: Int) = this == ONE || (this == ALL && size <= 1)
    fun advance(autoNext: Boolean) = this == ALL || this == SHUFFLE || (this == NORMAL && autoNext)
}
