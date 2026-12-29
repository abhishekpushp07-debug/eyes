package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.script.compiler.bind.VoicedBinding
import studio.script.compiler.bind.VoicedBinding.Block
import studio.script.compiler.bind.VoicedBinding.Group
import studio.script.compiler.bind.VoicedBinding.Issue
import studio.script.compiler.bind.VoicedBinding.Kind
import studio.script.compiler.bind.VoicedBinding.Path
import studio.script.compiler.bind.VoicedBinding.Recording
import studio.script.compiler.bind.VoicedBinding.Target
import studio.script.compiler.bind.VoicedBinding.VoiceNote
import studio.script.compiler.bind.VoicedBinding.Voiced
import studio.script.model.ir.SpokenMarks

class VoicedBindingTest {
    private val take = AssetId("take")
    private val recording = Target(Kind.RECORDING, "thread")
    private val note = Target(Kind.VOICE_NOTE, "message")
    private val call = Target(Kind.CALL, "one")
    private val scene = Target(Kind.SCENE, "one")
    private val stream = Target(Kind.STREAM, "feed")
    private val script = mapOf(
        recording to listOf(Path(listOf(1, 2, 5, 7))),
        note to listOf(Path(listOf(1, 2))),
        call to listOf(Path(listOf(5, 6, 7, 9, 10))),
        scene to listOf(Path(listOf(1))),
        stream to listOf(Path(listOf(1, 2), "left"), Path(listOf(1, 3, 4), "right")),
    )
    private val left = Group(listOf(0, 300), "left")
    private val right = Group(listOf(0, 400, 999), "right")
    private fun compile(vararg blocks: Block) = VoicedBinding.compile(script, mapOf(take to 1000), blocks.toList())

    private fun rejects(issue: Issue, vararg blocks: Block) {
        val result = compile(*blocks)
        assertEquals(issue, result.error?.issue)
        assertTrue(result.voiced.isEmpty())
    }

    @Test fun legacyMiniShapesAndVoicedEmitIdenticalMarks() {
        val four = listOf(0, 150, 300, 500)
        val two = listOf(30, 400)
        val legacy = compile(Recording("thread", take, listOf(Group(four))), VoiceNote("message", take, two))
        assertNull(legacy.error)
        assertEquals(
            mapOf(recording to listOf(SpokenMarks(take, four)), note to listOf(SpokenMarks(take, two))),
            legacy.voiced,
        )
        val modern = compile(Voiced(recording, take, listOf(Group(four))), Voiced(note, take, listOf(Group(two))))
        assertEquals(legacy, modern)
    }

    @Test fun legacyCountDiagnosticsRemainSpecific() {
        rejects(Issue.BIND_RECORDING_AUDIO_UNMARKED, Recording("thread", take, emptyList()))
        rejects(Issue.BIND_RECORDING_MARKS_COUNT, Recording("thread", take, listOf(Group(listOf(0, 10, 20)))))
        rejects(Issue.BIND_VOICE_MARKS_COUNT, VoiceNote("message", take, listOf(10)))
    }

    @Test fun threeOfFiveCallLinesRejectTheWholeBatch() {
        val valid = VoiceNote("message", take, listOf(0, 5))
        rejects(Issue.BIND_VOICED_PARTIAL, valid, Voiced(call, take, listOf(Group(listOf(0, 10, 20)))))
        rejects(Issue.BIND_VOICED_PARTIAL, Voiced(call, take, listOf(Group((0..5).toList()))))
    }

    @Test fun marksMustRiseAndStayInsideDuration() {
        for (last in listOf(20, 19)) {
            rejects(Issue.BIND_MARKS_ORDER, Voiced(note, take, listOf(Group(listOf(20, last)))))
        }
        rejects(Issue.BIND_MARKS_RANGE, VoiceNote("message", take, listOf(-1, 200)))
        rejects(Issue.BIND_MARKS_RANGE, VoiceNote("message", take, listOf(0, 1000)))
    }

    @Test fun noSceneOverrideAndNoChangeToResolvedPaths() {
        val before = script.getValue(scene).toList()
        assertEquals(VoicedBinding.Result(), compile())
        val voicedCall = Voiced(call, take, listOf(Group((0..4).toList())))
        assertEquals(setOf(call), compile(voicedCall).voiced.keys)
        assertEquals(before, script[scene])
    }

    @Test fun eachBranchUsesItsOwnTimelineInScriptOrder() {
        val result = compile(Voiced(stream, take, listOf(right, left)))
        assertEquals(
            listOf(SpokenMarks(take, left.startsMs, "left"), SpokenMarks(take, right.startsMs, "right")),
            result.voiced[stream],
        )
        val partial = Voiced(stream, take, listOf(left))
        assertEquals(VoicedBinding.Error(Issue.BIND_VOICED_PARTIAL, stream, "right"), compile(partial).error)
        rejects(Issue.BIND_VOICED_PARTIAL, partial.copy(marks = listOf(left, right.copy(startsMs = listOf(0)))))
        rejects(Issue.BIND_VOICED_BRANCH, partial.copy(marks = listOf(left, right, left)))
        rejects(Issue.BIND_VOICED_BRANCH, partial.copy(marks = listOf(left, right.copy(branch = "other"))))
        rejects(Issue.BIND_VOICED_BRANCH, partial.copy(marks = listOf(Group((0..4).toList()))))
    }

    @Test fun requireKnownTargetOneBindingAndResolvedAudio() {
        val block = Voiced(scene, take, listOf(Group(listOf(1))))
        rejects(Issue.BIND_VOICED_TARGET, block.copy(target = scene.copy(id = "missing")))
        rejects(Issue.BIND_VOICED_ASSET, block.copy(asset = AssetId("missing")))
        rejects(Issue.BIND_VOICED_DUPLICATE, block, block)
        val legacy = VoiceNote("message", take, listOf(0, 5))
        rejects(Issue.BIND_VOICED_DUPLICATE, legacy, Voiced(note, take, legacy.marks))
    }

    @Test fun emittedMarksDoNotAliasMutableInput() {
        val marks = mutableListOf(0, 200)
        val result = compile(VoiceNote("message", take, marks))
        marks[1] = -1
        assertEquals(listOf(0, 200), result.voiced.getValue(note).single().startsMs)
    }
}
