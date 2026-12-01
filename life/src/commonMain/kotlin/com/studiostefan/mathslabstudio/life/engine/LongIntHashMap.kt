package com.studiostefan.mathslabstudio.life.engine

/** Primitive Long-to-Int counter map used for neighbor counts. */
internal class LongIntHashMap(
    expectedSize: Int = 16,
    private val maximumSize: Int = Int.MAX_VALUE,
) {
    private var keys = LongArray(initialCapacity(expectedSize))
    private var values = ByteArray(keys.size)
    private var occupied = ByteArray(keys.size)
    var size: Int = 0
        private set

    fun clear() {
        occupied.fill(0)
        size = 0
    }

    fun getOrZero(key: Long): Int {
        var index = hash(key) and (keys.size - 1)
        while (occupied[index].toInt() != 0) {
            if (keys[index] == key) return values[index].toInt() and 0xff
            index = (index + 1) and (keys.size - 1)
        }
        return 0
    }

    fun increment(key: Long) {
        if ((size + 1) * LOAD_DENOMINATOR > keys.size * LOAD_NUMERATOR) grow()
        var index = hash(key) and (keys.size - 1)
        while (occupied[index].toInt() != 0) {
            if (keys[index] == key) {
                val count = values[index].toInt() and 0xff
                check(count < 8) { "Un compte de voisins ne peut pas dépasser huit" }
                values[index] = (count + 1).toByte()
                return
            }
            index = (index + 1) and (keys.size - 1)
        }
        if (size >= maximumSize) throw MemoryBudgetExceededException(0)
        occupied[index] = 1
        keys[index] = key
        values[index] = 1
        size++
    }

    fun forEach(action: (key: Long, value: Int) -> Unit) {
        for (i in keys.indices) if (occupied[i].toInt() != 0) action(keys[i], values[i].toInt() and 0xff)
    }

    private fun grow() {
        val oldKeys = keys
        val oldValues = values
        val oldOccupied = occupied
        if (oldKeys.size >= MAX_CAPACITY || size >= maximumSize) throw MemoryBudgetExceededException(0)
        keys = LongArray(oldKeys.size * 2)
        values = ByteArray(keys.size)
        occupied = ByteArray(keys.size)
        size = 0
        for (i in oldKeys.indices) if (oldOccupied[i].toInt() != 0) set(oldKeys[i], oldValues[i])
    }

    private fun set(key: Long, value: Byte) {
        var index = hash(key) and (keys.size - 1)
        while (occupied[index].toInt() != 0) index = (index + 1) and (keys.size - 1)
        occupied[index] = 1
        keys[index] = key
        values[index] = value
        size++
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
            val target = expectedSize.coerceIn(0, 4_096)
            while (capacity < MAX_CAPACITY && target * LOAD_DENOMINATOR > capacity * LOAD_NUMERATOR) capacity *= 2
            return capacity
        }
    }
}
