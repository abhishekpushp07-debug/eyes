package studio.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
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
    fun versionOnePreservesKnownEpisodesAndDropsUnplacedCarryEntries() {
        val bookmark = """{"thread":"nell","seq":1}"""
        val proof = """{"interaction":0,"result":"RIGHT"}"""
        val first = """{"playerPins":[$bookmark],"pins":{"P01":{"grantedSeq":1,"usedIn":[$proof]}}}"""
        val second = first.replace("[$proof]", "[$proof,$proof]")
        val start = second.replace("[$bookmark]", """[$bookmark,{"thread":"nell","seq":2}]""")
        val old =
            """
            {"formatVersion":1,"titleId":"mini","titleVersion":1,
             "season":{"results":[{"carry":{"inventory":$first},"stats":{}},
                                  {"carry":{"inventory":$second},"stats":{}}]},
             "current":{"key":{"title":"mini","season":"s1","episode":3},"contentHash":"","structureHash":"",
                        "carry":{"inventory":$start},"journal":{"inputs":[
                            {"type":"save","thread":"nell","seq":1},
                            {"type":"present","interaction":0,"pin":"saved:nell:1"}]}}}
            """.trimIndent()
        val bytes = SaveCodec.envelope(FIRST, old.encodeToByteArray())
        val file = assertIs<Outcome.Ok<SaveFile>>(SaveCodec.decode(bytes)).value
        assertEquals(CURRENT, file.formatVersion)
        val current = checkNotNull(file.current)
        val inventory = current.carry.inventory
        assertEquals(
            file.season.results
                .last()
                .carry.inventory,
            inventory,
        )
        val saved = PlayerPin(ThreadId("nell"), FIRST, FIRST)
        assertEquals(setOf(saved), inventory.playerPins)
        assertEquals(
            listOf(FIRST, SECOND),
            inventory.pins.values
                .single()
                .usedIn
                .map { it.episode },
        )
        assertEquals(Input.Present(OLD, saved.copy(episode = THIRD)), current.journal.inputs.last())
        assertEquals(file, SaveCodec.decode(SaveCodec.encode(file)).getOrNull())
    }

    @Test
    fun versionOneScopesSavedProofsInEveryFinishedEpisode() {
        val result =
            """
            {"carry":{},"stats":{},"attempts":[
                {"index":0,"presentation":"PROOF","state":"RESOLVED","tries":3,"settled":1,
                 "pins":["saved:nell:1","P01","saved:nell:2"],"hints":0}]}
            """.trimIndent()
        val old =
            """{"formatVersion":1,"titleId":"mini","titleVersion":1,"season":{"results":[$result,$result]}}"""
        val bytes = SaveCodec.envelope(FIRST, old.encodeToByteArray())
        val file = assertIs<Outcome.Ok<SaveFile>>(SaveCodec.decode(bytes)).value
        assertEquals(SECOND, file.season.results.size)
        file.season.results.forEachIndexed { index, finished ->
            val episode = index.inc()
            val pins = finished.attempts.single().pins
            assertEquals(
                listOf("saved:nell:1:$episode", "P01", "saved:nell:2:$episode"),
                pins.map { it.value },
            )
        }
    }

    @Test
    fun versionOneDropsEarlierBookmarksFromTheStartAndKeepsLocalPairs() {
        val prior = """{"thread":"nell","seq":1}"""
        val keep = """{"thread":"nell","seq":2}"""
        val carry = """{"inventory":{"playerPins":[$prior,$keep]}}"""
        val first = """{"inventory":{"playerPins":[$prior,$keep,{"thread":"nell","seq":3}]}}"""
        val old =
            """
            {"formatVersion":1,"titleId":"mini","titleVersion":1,
             "season":{"results":[{"carry":$first,"stats":{},"replay":{"codes":[-5,0,1,-5,0,2,-5,0,3]}},
                                  {"carry":$carry,"stats":{},"replay":{"codes":[-5,1,3,-6,0,3,-6,1,3,0,-1]}}]},
             "current":{"key":{"title":"mini","season":"s1","episode":3},"contentHash":"","structureHash":"",
                        "carry":$carry,"journal":{"inputs":[
                            {"type":"save","thread":"bob","seq":1},
                            {"type":"drop","thread":"nell","seq":1},
                            {"type":"drop","thread":"bob","seq":1},
                            {"type":"save","thread":"nell","seq":1}]}}}
            """.trimIndent()
        val bytes = SaveCodec.envelope(FIRST, old.encodeToByteArray())
        val file = assertIs<Outcome.Ok<SaveFile>>(SaveCodec.decode(bytes)).value
        val results = file.season.results
        val replay = results.last().replay
        assertEquals(listOf(SAVE, FIRST, THIRD, DROP, FIRST, THIRD, OLD, SEND), replay.codes.toList())
        val current = checkNotNull(file.current)
        val nell = ThreadId("nell")
        val bob = ThreadId("bob")
        val journal = current.journal
        assertEquals(setOf(PlayerPin(nell, SECOND, FIRST)), current.carry.inventory.playerPins)
        assertEquals(
            listOf(Input.SavePin(bob, FIRST), Input.DropPin(bob, FIRST), Input.SavePin(nell, FIRST)),
            journal.inputs.toList(),
        )
        assertEquals(file, SaveCodec.decode(SaveCodec.encode(file)).getOrNull())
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
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val CURRENT = 3
        const val FUTURE = 99
        const val SAVE = -5
        const val DROP = -6
        const val SEND = -1
    }
}
