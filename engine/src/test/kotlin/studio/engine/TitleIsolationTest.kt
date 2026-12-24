package studio.engine

import kotlinx.coroutines.launch
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class TitleIsolationTest {
    private val tree = mutableMapOf<String, ByteArray>()
    private val firstId = sample().first.manifest.id
    private val secondId = sample(referenceId).first.manifest.id
    private val first = MemoryFileSpace(tree, prefix(firstId))
    private val second = MemoryFileSpace(tree, prefix(secondId))

    @Test
    fun alternatingTitlesNeverCrossPrefixesAndClearingOneDoesNotTouchTheOther() {
        SaveRig(AtomicStore(first), firstId).use { a ->
            SaveRig(AtomicStore(second), secondId).use { b ->
                val left = a.open()
                assertTrue(second.paths.isEmpty())
                val right = b.open()
                assertRefused(a, ProblemCode.SAVE_SESSION_OPEN)
                a.play(left)
                b.play(right)
                a.play(left)
                b.play(right)
                a.close(left)
                b.close(right)
                assertTrue(first.paths.isNotEmpty() && second.paths.isNotEmpty())
                val saved = tree.filterKeys { it.startsWith(prefix(secondId)) }.mapValues { it.value.copyOf() }
                assertTrue(saved.isNotEmpty())
                a.store.clear()
                assertEquals(saved.keys, tree.keys)
                for ((name, bytes) in saved) assertContentEquals(bytes, tree.getValue(name))
            }
        }
        assertTrue(first.paths.all { it.startsWith(prefix(firstId)) })
        assertTrue(second.paths.all { it.startsWith(prefix(secondId)) })
    }

    @Test
    fun aValidSlotCopiedUnderAnotherTitleIsRejectedAndPreserved() {
        val store = AtomicStore(first)
        val copied = SaveFile(secondId, sample(referenceId).first.manifest.version)
        assertIs<Outcome.Ok<Unit>>(store.save(copied))
        SaveRig(store, firstId).use { assertRefused(it, ProblemCode.SAVE_CORRUPT) }
        assertEquals(copied, store.load().getOrNull())
    }

    private fun assertRefused(
        rig: SaveRig,
        expected: ProblemCode,
    ) {
        var result: Outcome<TitleSession>? = null
        rig.time.scope.launch { result = rig.time.director.open(firstId) }
        rig.time.advance(NOW)
        assertEquals(expected, assertIs<Outcome.Err>(result).problems.single().code)
    }

    private fun SaveRig.play(session: TitleSession) {
        val screen = session.state.value.director
        val notice = screen.notices.lastOrNull()
        val intent =
            when {
                screen.locked -> Intent.Unlock(notice)
                notice != null -> Intent.Focus(notice.context)
                else -> Intent.Hurry
            }
        session.intent(intent)
        time.advanceUntilIdle()
    }

    private fun prefix(id: TitleId) = "${id.value}/"

    private companion object {
        const val NOW = 0L
    }
}
