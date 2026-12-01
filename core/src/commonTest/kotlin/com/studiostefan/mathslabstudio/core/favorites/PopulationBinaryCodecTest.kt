package com.studiostefan.mathslabstudio.core.favorites

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class PopulationBinaryCodecTest {
    @Test fun roundTripsPackedCoordinatesIncludingNegativeValues() {
        val coordinates = longArrayOf(0L, -1L, Long.MIN_VALUE, Long.MAX_VALUE, 0x12345678ABCDEF01L)
        assertContentEquals(coordinates, PopulationBinaryCodec.decode(PopulationBinaryCodec.encode(coordinates)))
    }

    @Test fun rejectsBadSignatureVersionAndTruncatedPayload() {
        val bytes = PopulationBinaryCodec.encode(longArrayOf(17L))
        assertFailsWith<IllegalArgumentException> { PopulationBinaryCodec.decode(bytes.copyOf().apply { this[0] = 0 }) }
        assertFailsWith<IllegalArgumentException> { PopulationBinaryCodec.decode(bytes.copyOf().apply { this[4] = 2 }) }
        assertFailsWith<IllegalArgumentException> { PopulationBinaryCodec.decode(bytes.copyOf(bytes.size - 1)) }
    }
}
