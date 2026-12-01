package com.studiostefan.mathslabstudio.core.favorites

/** Versioned little-endian population format: magic[4], version[4], count[8], packed cells[8 each]. */
object PopulationBinaryCodec {
    private val MAGIC = byteArrayOf('M'.code.toByte(), 'L'.code.toByte(), 'P'.code.toByte(), 'C'.code.toByte())
    const val VERSION = 1
    const val MAX_POPULATION = 1_000_000
    const val HEADER_BYTES = 16

    fun encode(packed: LongArray): ByteArray {
        require(packed.size <= MAX_POPULATION)
        val output = ByteArray(HEADER_BYTES + packed.size * 8)
        MAGIC.copyInto(output)
        putInt(output, 4, VERSION)
        putLong(output, 8, packed.size.toLong())
        packed.forEachIndexed { index, coordinate -> putLong(output, HEADER_BYTES + index * 8, coordinate) }
        return output
    }

    fun decode(bytes: ByteArray): LongArray {
        require(bytes.size >= HEADER_BYTES) { "En-tête de population tronqué" }
        require(MAGIC.indices.all { bytes[it] == MAGIC[it] }) { "Signature de population invalide" }
        require(getInt(bytes, 4) == VERSION) { "Version de population non prise en charge" }
        val count = getLong(bytes, 8)
        require(count in 0..MAX_POPULATION.toLong()) { "Nombre de cellules invalide" }
        require(bytes.size.toLong() == HEADER_BYTES + count * 8L) { "Taille de population incohérente" }
        return LongArray(count.toInt()) { getLong(bytes, HEADER_BYTES + it * 8) }
    }

    private fun putInt(target: ByteArray, offset: Int, value: Int) {
        repeat(4) { target[offset + it] = (value ushr (it * 8)).toByte() }
    }
    private fun putLong(target: ByteArray, offset: Int, value: Long) {
        repeat(8) { target[offset + it] = (value ushr (it * 8)).toByte() }
    }
    private fun getInt(source: ByteArray, offset: Int): Int {
        var result = 0
        repeat(4) { result = result or ((source[offset + it].toInt() and 0xff) shl (it * 8)) }
        return result
    }
    private fun getLong(source: ByteArray, offset: Int): Long {
        var result = 0L
        repeat(8) { result = result or ((source[offset + it].toLong() and 0xffL) shl (it * 8)) }
        return result
    }
}
