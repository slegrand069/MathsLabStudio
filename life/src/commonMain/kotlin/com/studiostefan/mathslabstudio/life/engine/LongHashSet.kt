package com.studiostefan.mathslabstudio.life.engine

/** Open-addressed primitive set; occupancy is separate so every Long value remains usable. */
internal class LongHashSet(
    expectedSize: Int = 16,
    private val maximumSize: Int = Int.MAX_VALUE,
) {
    private var keys = LongArray(initialCapacity(expectedSize))
    private var occupied = ByteArray(keys.size)
    var size: Int = 0
        private set

    fun clear() {
        occupied.fill(0)
        size = 0
    }

    fun contains(key: Long): Boolean {
        var index = hash(key) and (keys.size - 1)
        while (occupied[index].toInt() != 0) {
            if (keys[index] == key) return true
            index = (index + 1) and (keys.size - 1)
        }
        return false
    }

    fun add(key: Long): Boolean {
        if ((size + 1) * LOAD_DENOMINATOR > keys.size * LOAD_NUMERATOR) grow()
        var index = hash(key) and (keys.size - 1)
        while (occupied[index].toInt() != 0) {
            if (keys[index] == key) return false
            index = (index + 1) and (keys.size - 1)
        }
        if (size >= maximumSize) throw MemoryBudgetExceededException(0)
        occupied[index] = 1
        keys[index] = key
        size++
        return true
    }

    fun toLongArray(): LongArray {
        val result = LongArray(size)
        var next = 0
        for (i in keys.indices) if (occupied[i].toInt() != 0) result[next++] = keys[i]
        return result
    }

    fun forEach(action: (Long) -> Unit) {
        for (i in keys.indices) if (occupied[i].toInt() != 0) action(keys[i])
    }

    private fun grow() {
        val oldKeys = keys
        val oldOccupied = occupied
        if (oldKeys.size >= MAX_CAPACITY || size >= maximumSize) throw MemoryBudgetExceededException(0)
        keys = LongArray(oldKeys.size * 2)
        occupied = ByteArray(keys.size)
        size = 0
        for (i in oldKeys.indices) if (oldOccupied[i].toInt() != 0) add(oldKeys[i])
    }

    private fun hash(value: Long): Int {
        var mixed = value
        mixed = (mixed xor (mixed ushr 33)) * -49064778989728563L
        mixed = (mixed xor (mixed ushr 33)) * -4265267296055464877L
        mixed = mixed xor (mixed ushr 33)
        return mixed.toInt()
    }

    companion object {
        private const val LOAD_NUMERATOR = 7
        private const val LOAD_DENOMINATOR = 10
        private const val MAX_CAPACITY = 1 shl 29

        private fun initialCapacity(expectedSize: Int): Int {
            var capacity = 16
            val target = expectedSize.coerceAtLeast(0)
            while (capacity < MAX_CAPACITY && target * LOAD_DENOMINATOR > capacity * LOAD_NUMERATOR) capacity *= 2
            return capacity
        }
    }
}
