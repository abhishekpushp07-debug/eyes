package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.script.compiler.assets.DepthCheck
import studio.script.compiler.assets.DepthCheck.Art
import studio.script.compiler.assets.DepthCheck.DepthMap
import studio.script.compiler.assets.DepthCheck.Diagnostic
import studio.script.compiler.assets.DepthCheck.Severity

class DepthCheckTest {
    private val validator = DepthCheck(maxEncodedBytes = 64, minimumSampleRange = 8)
    private val art = Art(width = 6, height = 4)

    private fun map(
        width: Int = 3,
        height: Int = 2,
        channels: Int = 1,
        bits: Int = 8,
        bytes: Long = 64,
    ) = DepthMap(width, height, channels, bits, bytes)

    private fun check(
        image: Art,
        depth: DepthMap?,
        strength: Float,
        samples: ByteArray = byteArrayOf(0, 1, 2, 3, 4, -1),
    ) = validator.check(image, depth, strength) { samples }

    private fun assertError(expected: Diagnostic, result: DepthCheck.Result) {
        assertNull(result.binding)
        assertEquals(expected, result.diagnostic)
        assertEquals(Severity.ERROR, result.diagnostic?.severity)
    }

    @Test
    fun requiresExactlyHalfOfEachDimensionWithoutRounding() {
        for (image in listOf(art.copy(width = 7), art.copy(height = 5), Art(4, 6))) {
            assertError(Diagnostic.ASSET_DEPTH_SIZE, check(image, map(), 0.5f))
        }
        assertError(Diagnostic.ASSET_DEPTH_SIZE, check(art, map(width = 4), 0.5f))
        assertError(Diagnostic.ASSET_DEPTH_SIZE, check(art, map(height = 4), 0.5f))
        assertError(Diagnostic.ASSET_DEPTH_SIZE, check(Art(0, 4), map(width = 0), 0.5f))
    }

    @Test
    fun rejectsOversizeOrInconsistentLengths() {
        for (bytes in listOf(-1L, 0L, 65L, Long.MAX_VALUE)) {
            assertError(Diagnostic.ASSET_DEPTH_SIZE, check(art, map(bytes = bytes), 0.5f))
        }
        for (count in listOf(5, 7)) {
            assertError(Diagnostic.ASSET_DEPTH_SIZE, check(art, map(), 0.5f, ByteArray(count)))
        }
    }

    @Test
    fun requiresOneEightBitChannel() {
        for (depth in listOf(map(channels = 3), map(bits = 16))) {
            assertError(Diagnostic.ASSET_DEPTH_FORMAT, check(art, depth, 0.5f))
        }
    }

    @Test
    fun flatAndNearlyFlatMapsAreDroppedWithInformation() {
        val nearFlat = byteArrayOf(125, 126, 127, -128, -127, -124)
        for (samples in listOf(ByteArray(6) { 42 }, nearFlat)) {
            val result = check(art, map(), 0.5f, samples)
            assertNull(result.binding)
            assertEquals(Diagnostic.ASSET_DEPTH_FLAT, result.diagnostic)
            assertEquals(Severity.INFO, result.diagnostic?.severity)
        }
    }

    @Test
    fun acceptsInclusiveByteAndUnsignedRangeLimitsAndInheritsTitleStrength() {
        val depth = map()
        val result = check(art, depth, 0.375f, byteArrayOf(-1, -1, -1, -1, -1, -9))
        assertNull(result.diagnostic)
        assertEquals(DepthCheck.Binding(depth, 0.375f), result.binding)
    }

    @Test
    fun artStrengthOverridesTitleAcrossTheClosedUnitInterval() {
        val depth = map()
        for (strength in listOf(0f, 0.25f, 1f)) {
            val result = check(art.copy(depthStrength = strength), depth, 0.5f)
            assertEquals(DepthCheck.Result(DepthCheck.Binding(depth, strength)), result)
        }
    }

    @Test
    fun rejectsInvalidResolvedStrength() {
        for (value in listOf(-0.1f, 1.1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertError(Diagnostic.BIND_DEPTH_STRENGTH, check(art, map(), value))
            val result = check(art.copy(depthStrength = value), map(), 0.5f)
            assertError(Diagnostic.BIND_DEPTH_STRENGTH, result)
        }
    }

    @Test
    fun depthOnQuestionRegionsRequiresFreeze() {
        val target = art.copy(questionUsesRegions = true)
        val depth = map()
        assertError(Diagnostic.BIND_DEPTH_REGIONS_FREEZE, check(target, depth, 0.5f))
        val frozen = check(target.copy(freezeDuringQuestion = true), depth, 0.5f)
        assertEquals(DepthCheck.Result(DepthCheck.Binding(depth, 0.5f)), frozen)
    }

    @Test
    fun absenceIsSilentEvenWithQuestionRegions() {
        val target = art.copy(questionUsesRegions = true, depthStrength = Float.NaN)
        assertEquals(DepthCheck.Result(null), validator.check(target, null, 0.5f) { error("absent") })
    }

    @Test
    fun invalidHeadersAndStrengthNeverStartDecode() {
        val unread = { _: Int -> error("unexpected decode") }
        for (side in listOf(1025, 65536, Int.MAX_VALUE)) {
            val image = Art(side * 2, side * 2)
            val depth = map(width = side, height = side)
            assertError(Diagnostic.ASSET_DEPTH_SIZE, validator.check(image, depth, 0.5f, unread))
        }
        assertError(Diagnostic.ASSET_DEPTH_SIZE, validator.check(art, map(bytes = 65), 0.5f, unread))
        assertError(Diagnostic.ASSET_DEPTH_FORMAT, validator.check(art, map(bits = 16), 0.5f, unread))
        assertError(Diagnostic.BIND_DEPTH_STRENGTH, validator.check(art, map(), Float.NaN, unread))
    }

    @Test
    fun largestIntakeDecodesOnceWithExactSampleBudget() {
        val depth = map(width = 1024, height = 1024)
        var reads = 0
        val result = validator.check(Art(2048, 2048), depth, 1f) { count ->
            reads++
            assertEquals(1_048_576, count)
            ByteArray(count).apply { this[lastIndex] = -1 }
        }
        assertEquals(1, reads)
        assertEquals(DepthCheck.Result(DepthCheck.Binding(depth, 1f)), result)
    }

    @Test
    fun anUnreadableMapIsAnErrorEvenWhenDepthIsOptional() {
        assertError(Diagnostic.ASSET_DEPTH_FORMAT, validator.check(art, map(), 1f) { null })
    }

    @Test
    fun aDroppedMapLeavesNoMovingTarget() {
        val result = check(art.copy(questionUsesRegions = true), map(), 1f, ByteArray(6))
        assertEquals(DepthCheck.Result(null, Diagnostic.ASSET_DEPTH_FLAT), result)
    }
}
