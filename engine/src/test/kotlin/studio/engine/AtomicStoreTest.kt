package studio.engine

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.FileSpace
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class AtomicStoreTest {
    private val files = MemoryFileSpace()
    private val store = AtomicStore(files)
    private val first = SaveFile(TitleId("mini"), FIRST)
    private val second = first.copy(titleVersion = SECOND)

    @Test
    fun theLastGoodSaveSurvivesCorruptionAndANewWrite() {
        assertFalse(store.exists())
        assertIs<Outcome.Ok<Unit>>(store.save(first))
        assertTrue(store.exists())
        assertEquals(first, store.load().getOrNull())
        assertIs<Outcome.Ok<Unit>>(store.save(second))
        assertEquals(second, store.load().getOrNull())
        files.files[AtomicStore.MAIN] = byteArrayOf()
        assertEquals(first, store.load().getOrNull())
        assertIs<Outcome.Ok<Unit>>(store.save(second))
        files.delete(AtomicStore.MAIN)
        assertEquals(first, store.load().getOrNull())
        store.clear()
        assertTrue(files.list().isEmpty())
    }

    @Test
    fun bothFailuresAreExplained() {
        files.files[AtomicStore.MAIN] = byteArrayOf()
        files.files[AtomicStore.BACKUP] = byteArrayOf()
        val issue = assertIs<Outcome.Err>(store.load()).problems.single()
        assertEquals(ProblemCode.SAVE_UNRECOVERABLE, issue.code)
        assertTrue(AtomicStore.MAIN in issue.message)
        assertTrue(AtomicStore.BACKUP in issue.message)
    }

    @Test
    fun aNewerPrimaryOrBackupSurvivesBothReadAndWrite() {
        val future = SaveCodec.encode(second.copy(formatVersion = FUTURE))
        files.files[AtomicStore.MAIN] = future
        files.files[AtomicStore.BACKUP] = SaveCodec.encode(first)
        assertEquals(ProblemCode.SAVE_FORMAT_TOO_NEW, assertIs<Outcome.Err>(store.load()).problems.single().code)
        assertEquals(ProblemCode.SAVE_FORMAT_TOO_NEW, assertIs<Outcome.Err>(store.save(first)).problems.single().code)
        assertTrue(future.contentEquals(files.read(AtomicStore.MAIN)))
        files.rename(AtomicStore.MAIN, AtomicStore.BACKUP)
        assertEquals(ProblemCode.SAVE_FORMAT_TOO_NEW, assertIs<Outcome.Err>(store.load()).problems.single().code)
        assertIs<Outcome.Err>(store.save(first))
        assertTrue(future.contentEquals(files.read(AtomicStore.BACKUP)))
    }

    @Test
    fun failedRenameLeavesTheCommittedVersionReadable() {
        assertIs<Outcome.Ok<Unit>>(store.save(first))
        val blocked =
            object : FileSpace by files {
                override fun rename(
                    from: String,
                    to: String,
                ): Boolean = false
            }
        val failure = assertIs<Outcome.Err>(AtomicStore(blocked).save(second))
        assertEquals(ProblemCode.SAVE_WRITE_FAILED, failure.problems.single().code)
        assertEquals(first, store.load().getOrNull())
    }

    private companion object {
        const val FUTURE = 99
        const val FIRST = 1
        const val SECOND = 2
    }
}

internal class MemoryFileSpace(
    val files: MutableMap<String, ByteArray> = mutableMapOf(),
    private val prefix: String = "",
) : FileSpace {
    val paths = mutableListOf<String>()

    override fun read(name: String): ByteArray? = files[path(name)]?.copyOf()

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        files[path(name)] = bytes.copyOf()
    }

    override fun sync(name: String) {
        check(path(name) in files)
    }

    override fun rename(
        from: String,
        to: String,
    ): Boolean {
        val source = files.remove(path(from)) ?: return false
        files[path(to)] = source
        return true
    }

    override fun delete(name: String) {
        files.remove(path(name))
    }

    override fun list(): PersistentList<String> {
        paths.add(prefix)
        return files.keys
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .sorted()
            .toPersistentList()
    }

    private fun path(name: String): String = (prefix + name).also { paths.add(it) }
}
