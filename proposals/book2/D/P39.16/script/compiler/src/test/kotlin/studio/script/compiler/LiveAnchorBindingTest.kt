package studio.script.compiler

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import org.junit.Test
import studio.script.compiler.bind.LiveAnchorBinding
import studio.script.compiler.bind.LiveAnchorBinding.Anchor
import studio.script.compiler.bind.LiveAnchorBinding.Bound
import studio.script.compiler.bind.LiveAnchorBinding.Line
import studio.script.compiler.bind.LiveAnchorBinding.Rejected

class LiveAnchorBindingTest {
    private val notice = Line(2, beginsStretch = true, questionOpenBefore = false, message = false, writtenMinute = 1420)
    private val message = Line(4, beginsStretch = false, questionOpenBefore = false, message = true)
    private val road = listOf(notice, message)

    @Test fun requiresWrittenTimeEvenWhenDisabled() {
        val previous = notice.copy(number = 1)
        for (minute in listOf(null, -1, 1440)) {
            val code = if (minute == null) "BIND_ANCHOR_NO_TIME" else "BIND_ANCHOR_TIME"
            val lines = listOf(previous, notice.copy(writtenMinute = minute), message)
            assertEquals(Rejected(code), LiveAnchorBinding.bind(listOf(2), listOf(lines)))
        }
    }

    @Test fun refusesOpenQuestionOnEitherRoad() {
        val open = listOf(notice.copy(questionOpenBefore = true), message)
        for (roads in listOf(listOf(road, open), listOf(open, road))) {
            assertEquals(Rejected("BIND_ANCHOR_OPEN_QUESTION"), LiveAnchorBinding.bind(listOf(2), roads, true))
        }
    }

    @Test fun requiresOneUnambiguousStretchStart() {
        val mid = listOf(notice.copy(beginsStretch = false), message)
        assertEquals(Rejected("BIND_ANCHOR_STRETCH"), LiveAnchorBinding.bind(listOf(2), listOf(mid), true))
        assertEquals(Rejected("BIND_ANCHOR_MULTIPLE"), LiveAnchorBinding.bind(listOf(2, 2), listOf(road)))
        for (roads in listOf(emptyList(), listOf(road, listOf(message)), listOf(road + notice))) {
            assertEquals(Rejected("BIND_ANCHOR_LINE"), LiveAnchorBinding.bind(listOf(2), roads, true))
        }
    }

    @Test fun usesTheAnchorMessageItselfAtMidnight() {
        val direct = listOf(notice.copy(message = true, writtenMinute = 0), message)
        assertEquals(Bound(Anchor(2, 0, 2)), LiveAnchorBinding.bind(listOf(2), listOf(direct), true))
    }

    @Test fun rejectsMissingOrConditionalFirstMessageEvenIfALaterOneIsShared() {
        val branch = listOf(notice, message.copy(number = 3), message)
        assertEquals(Rejected("BIND_ANCHOR_CONDITIONAL"), LiveAnchorBinding.bind(listOf(2), listOf(road, branch)))
        assertEquals(Rejected("BIND_ANCHOR_NO_MESSAGE"), LiveAnchorBinding.bind(listOf(2), listOf(road.take(1))))
    }

    @Test fun allowsReconvergenceBeforeTheFirstMessage() {
        val other = listOf(message.copy(number = 1), notice, notice.copy(number = 3), message)
        val result = LiveAnchorBinding.bind(listOf(2), listOf(road, other), true)
        assertEquals(Bound(Anchor(2, 1420, 4)), result)
    }

    @Test fun disabledProducesNoBytesInFixture() {
        fun pack(targets: List<Int>, enabled: Boolean = false): ByteArray {
            val bound = LiveAnchorBinding.bind(targets, listOf(road), enabled) as Bound
            val bytes = ByteArrayOutputStream()
            DataOutputStream(bytes).use { out ->
                road.forEach { out.writeInt(it.number) }
                bound.anchor?.let {
                    out.writeInt(it.beforeLine)
                    out.writeInt(it.minute)
                    out.writeInt(it.notificationLine)
                }
            }
            return bytes.toByteArray()
        }
        val plain = pack(emptyList())
        assertEquals(8, plain.size)
        assertContentEquals(plain, pack(listOf(2)))
        assertEquals(plain.size + 12, pack(listOf(2), true).size)
    }
}
