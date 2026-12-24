package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.script.compiler.bind.Overrides
import studio.script.compiler.bind.StagingBinding
import studio.script.compiler.lower.PackTimeline
import studio.script.compiler.lower.direct
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SayMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class LockPreviewBindingTest {
    @Test
    fun retentionRequiresAnExplicitMessageBindingAndKeepsExistingMetadata() {
        val sender = ContactId("peer")
        val op = Op.Say(sender, Body.Text("Earlier"), meta = SayMeta(forwarded = true))
        val timeline = PackTimeline(listOf(op), emptyList(), emptyList())

        fun directed(setting: Boolean): Op.Say {
            val stage = block("stage", """at='message(rhea-dmello,16.05,"[photo]")'""" + "\nlockKeeps=$setting")
            val value = assertNotNull(StagingBinding.read(firstAnchors, stage).getOrNull())
            val ref = value.item.ref
            val overrides = Overrides(stage = mapOf(ref to value))
            return timeline.direct(overrides, listOf(ref), sender).ops.single() as Op.Say
        }
        assertFalse(op.meta.lockKeeps)
        assertEquals(op, directed(false))
        val retained = directed(true)
        assertTrue(retained.meta.lockKeeps)
        assertTrue(retained.meta.forwarded)
        assertEquals(op.body, retained.body)
    }

    @Test
    fun aNonMessageCannotRetainAPreview() {
        val stage = block("stage", """at='event("22:21 · ~Khata removed")'""" + "\nlockKeeps=true")
        val failure = StagingBinding.read(firstAnchors, stage).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_INVALID, failure.code)
    }
}
