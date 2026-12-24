package studio.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.model.CanonicalJson
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class MigratorTest {
    @Test
    fun aVersionZeroTitleFieldIsUpgradedBeforeTypedDecoding() {
        val file = miniSave()
        val tree =
            Json
                .parseToJsonElement(
                    CanonicalJson.encode(SaveFile.serializer(), file).decodeToString(),
                ).jsonObject
        val old =
            JsonObject(
                tree - "titleId" + ("title" to tree.getValue("titleId")) + ("formatVersion" to JsonPrimitive(OLD)),
            )
        val bytes = SaveCodec.envelope(OLD, old.toString().encodeToByteArray())
        val restored = assertIs<Outcome.Ok<SaveFile>>(SaveCodec.decode(bytes))
        assertEquals(CURRENT, restored.value.formatVersion)
        assertEquals(file, restored.value)
    }

    @Test
    fun newerSavesCannotBeReplacedEvenWithAGoodBackup() {
        val file = miniSave()
        val files = MemoryFileSpace()
        val bytes = SaveCodec.encode(file.copy(formatVersion = FUTURE))
        files.files[AtomicStore.MAIN] = bytes.copyOf()
        files.files[AtomicStore.BACKUP] = SaveCodec.encode(file)
        val store = AtomicStore(files)
        val error = assertIs<Outcome.Err>(store.load())
        assertEquals(ProblemCode.SAVE_FORMAT_TOO_NEW, error.problems.single().code)
        assertIs<Outcome.Err>(store.save(file))
        assertContentEquals(bytes, files.files[AtomicStore.MAIN])
    }

    private companion object {
        const val OLD = 0
        const val CURRENT = 1
        const val FUTURE = 99
    }
}
