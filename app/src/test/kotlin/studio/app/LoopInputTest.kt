package studio.app

import java.io.ByteArrayInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class LoopInputTest {
    @Test
    fun onlyExactNonEmptyBoundedStreamsReachTheDecoder() {
        val payload = ByteArray(LIMIT)
        assertContentEquals(payload, payload.inputStream().readBoundedLoop())
        for (size in listOf(EMPTY, LIMIT - DELTA, LIMIT + DELTA)) {
            val stream = ReportedSize(payload, size)
            assertNull(stream.readBoundedLoop())
            assertTrue(stream.closed)
        }
        val short = ReportedSize(ByteArray(DELTA), LIMIT)
        assertNull(short.readBoundedLoop())
        assertTrue(short.closed)
    }

    private class ReportedSize(
        payload: ByteArray,
        private val reported: Int,
    ) : ByteArrayInputStream(payload) {
        var closed = false

        override fun available(): Int = reported

        override fun close() {
            closed = true
            super.close()
        }
    }

    private companion object {
        const val LIMIT = 2_000_000
        const val EMPTY = 0
        const val DELTA = 1
    }
}
