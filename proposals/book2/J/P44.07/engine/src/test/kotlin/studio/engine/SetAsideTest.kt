package studio.engine

import java.io.IOException
import org.junit.Test
import studio.engine.save.SetAside
import studio.engine.session.FileSpace

class SetAsideTest {
    private val disk = mutableMapOf<String, ByteArray>()
    private var fail = false
    private val files = object : FileSpace {
        override fun list() = disk.keys.toList()
        override fun read(name: String) = disk[name]
        override fun writeTemp(name: String, bytes: ByteArray) { disk[name] = bytes }
        override fun sync(name: String) { check(name in disk) }
        override fun rename(from: String, to: String): Boolean {
            if (fail) return false
            disk[to] = disk.remove(from) ?: return false
            return true
        }
        override fun delete(name: String) { disk.remove(name) }
    }
    private val shelf = SetAside(files)
    private val day = 86_400_000L

    @Test fun sameTickSurvivesRestartAndAgeLimitIsInclusive() {
        disk["slot.save"] = byteArrayOf(7)
        for (i in 1..4) shelf.retain(1, byteArrayOf(i.toByte()))
        val fresh = SetAside(files)
        check(fresh.list(30 * day + 1).map { disk.getValue(it.name).single().toInt() } == listOf(4, 3, 2))
        check(fresh.list(30 * day + 2).isEmpty())
        check(disk.keys == setOf("slot.save"))
    }

    @Test fun swapKeepsBothAndRetiresTheSelection() {
        var local = byteArrayOf(2)
        shelf.retain(0, byteArrayOf(1))
        val chosen = shelf.list(0).single()
        check(shelf.restore(1, chosen, local, { true }, { it.single() == 1.toByte() }) {
            check(disk.values.any { bytes -> bytes.contentEquals(local) })
            local = it
        })
        check(local.single() == 1.toByte())
        check(disk.getValue(shelf.list(1).single().name).single() == 2.toByte())
        check(!shelf.restore(1, chosen, local, { true }, { true }) { error("spent") })
    }

    @Test fun rejectsChangedPageOrMissingProofAtEveryBoundary() {
        shelf.retain(0, byteArrayOf(1))
        for (stop in 0..3) {
            var count = 0
            val chosen = shelf.list(0).single()
            check(!shelf.restore(0, chosen, byteArrayOf(2), { ++count != stop }, { stop != 0 }) { error("stale") })
            check(disk.keys == setOf(chosen.name))
        }
    }

    @Test fun failedRenameNeverInstallsOrCommitsTemp() {
        shelf.retain(0, byteArrayOf(1))
        val chosen = shelf.list(0).single()
        fail = true
        val result = runCatching {
            shelf.restore(0, chosen, byteArrayOf(2), { true }, { true }) { error("unsafe") }
        }
        check(result.exceptionOrNull() is IOException)
        check(runCatching { shelf.list(0) }.isFailure)
        check(SetAside(files).list(0).single().name == chosen.name)
    }

    @Test fun coldScanCannotDiscardOldestDuringUncertainSwap() {
        for (i in 1..3) shelf.retain(0, byteArrayOf(i.toByte()))
        val oldest = shelf.list(0).last()
        val result = runCatching {
            shelf.restore(1, oldest, byteArrayOf(4), { true }, { true }) { throw IOException() }
        }
        check(result.exceptionOrNull() is IOException)
        check(runCatching { SetAside(files).list(31 * day) }.isFailure)
        check(disk.size == 4 && oldest.name in disk)
    }
}
