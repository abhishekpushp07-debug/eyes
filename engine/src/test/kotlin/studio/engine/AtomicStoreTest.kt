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
import kotlin.test.assertContentEquals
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
    fun acknowledgedBytesSurvivePowerLossButUnsyncedOnesDoNot() {
        assertIs<Outcome.Ok<Unit>>(store.save(first))
        assertIs<Outcome.Ok<Unit>>(store.save(second))
        files.writeTemp(AtomicStore.TEMP, SaveCodec.encode(first))
        assertTrue(AtomicStore.TEMP in files.list())
        files.kill()
        assertFalse(AtomicStore.TEMP in files.list())
        assertEquals(second, store.load().getOrNull())
    }

    @Test
    fun failedInstallationAfterRotatingTheBackupIsReportedAsAWriteFailure() {
        assertIs<Outcome.Ok<Unit>>(store.save(first))
        val blocked =
            object : FileSpace by files {
                override fun rename(
                    from: String,
                    to: String,
                ): Boolean {
                    assertContentEquals(SaveCodec.encode(second), files.files[AtomicStore.TEMP])
                    return from != AtomicStore.TEMP && files.rename(from, to)
                }
            }
        val failure = assertIs<Outcome.Err>(AtomicStore(blocked).save(second))
        assertEquals(ProblemCode.SAVE_WRITE_FAILED, failure.problems.single().code)
        files.kill()
        assertFalse(AtomicStore.MAIN in files.list())
        assertEquals(first, store.load().getOrNull())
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
    private val unsynced = mutableMapOf<String, ByteArray>()

    fun kill() = unsynced.clear()

    override fun read(name: String): ByteArray? = path(name).let { unsynced[it] ?: files[it] }?.copyOf()

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        unsynced[path(name)] = bytes.copyOf()
    }

    override fun sync(name: String) {
        val target = path(name)
        unsynced.remove(target)?.let { files[target] = it }
        check(target in files)
    }

    override fun rename(
        from: String,
        to: String,
    ): Boolean {
        val source = path(from)
        val target = path(to)
        val dirty = unsynced.remove(source)
        val stored = files.remove(source)
        if (dirty == null && stored == null) return false
        unsynced.remove(target)
        files.remove(target)
        if (dirty != null) unsynced[target] = dirty else files[target] = checkNotNull(stored)
        return true
    }

    override fun delete(name: String) {
        val target = path(name)
        unsynced.remove(target)
        files.remove(target)
    }

    override fun list(): PersistentList<String> {
        paths.add(prefix)
        return (files.keys + unsynced.keys)
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
            .sorted()
            .toPersistentList()
    }

    private fun path(name: String): String = (prefix + name).also { paths.add(it) }
}
