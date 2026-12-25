package studio.engine

import kotlinx.collections.immutable.PersistentList
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.FileSpace
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.testkit.FaultyFileSpace
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class CrashConsistencyTest {
    @Test
    fun everyInterruptedWriteLeavesThePreviousOrNewCommit() {
        val original = MemoryFileSpace()
        var last = SaveFile(TitleId("mini"), FIRST)
        assertIs<Outcome.Ok<Unit>>(AtomicStore(original).save(last))
        var cases = ZERO
        for (revision in FIRST..SAVES) {
            val before = original.files.toMap()
            val next = last.copy(updatedMs = revision.toLong())
            val counter = FaultyFileSpace()
            assertIs<Outcome.Ok<Unit>>(AtomicStore(faultyFiles(original, counter)).save(next))
            for (crash in listOf(false, true)) {
                for (at in FIRST..counter.operations) {
                    recover(before, last, next, FaultyFileSpace(at, crash), crash)
                    cases++
                }
                val partial = FaultyFileSpace(counter.writeAt, crash, partial = true)
                recover(before, last, next, partial, crash)
                cases++
            }
            last = next
        }
        System.out.appendLine("$cases crash and I/O failure cases across $SAVES saves")
        assertTrue(cases > MINIMUM)
    }

    private fun recover(
        before: Map<String, ByteArray>,
        last: SaveFile,
        next: SaveFile,
        fault: FaultyFileSpace,
        crash: Boolean,
    ) {
        val files = MemoryFileSpace(before.toMutableMap())
        val store = AtomicStore(faultyFiles(files, fault))
        if (crash) {
            assertFailsWith<FaultyFileSpace.Crash> { store.save(next) }
            files.kill()
        } else {
            assertIs<Outcome.Err>(store.save(next))
        }
        val restored = AtomicStore(files).load().getOrNull()
        assertTrue(restored == last || restored == next, "Revision ${next.updatedMs}, operation ${fault.operations}")
    }

    private companion object {
        const val FIRST = 1
        const val ZERO = 0
        const val SAVES = 30
        const val MINIMUM = 300
    }
}

internal fun faultyFiles(
    base: FileSpace,
    faults: FaultyFileSpace,
): FileSpace =
    object : FileSpace {
        override fun read(name: String): ByteArray? = faults.perform { base.read(name) }

        override fun writeTemp(
            name: String,
            bytes: ByteArray,
        ) = faults.write(bytes) { base.writeTemp(name, it) }

        override fun sync(name: String) = faults.perform { base.sync(name) }

        override fun rename(
            from: String,
            to: String,
        ): Boolean = faults.perform { base.rename(from, to) }

        override fun delete(name: String) = faults.perform { base.delete(name) }

        override fun list(): PersistentList<String> = faults.perform { base.list() }
    }
