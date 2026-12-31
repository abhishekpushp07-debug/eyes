package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.director.DirectorSnapshot
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.ReplayCodes
import studio.engine.session.SessionNotice
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.session.ViewState.Look
import studio.engine.session.ViewState.Ordering
import studio.engine.session.ViewState.PhoneView
import studio.engine.session.ViewState.Writing
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.vm.evidenceId
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.Hash
import studio.kernel.PhoneId
import studio.kernel.SaveFormat
import studio.script.model.ir.Details
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Moment
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Actual primary files captured from practice sessions. Add new versions here, never rewrite older files. */
internal class HistoricalSaveTest {
    @Test
    fun everyPublishedFormatOpensInLateEpisodes() {
        // v1 c1f140d8 removed a carried bookmark in episode four. v2 ab95e62e with repair 40 removed it in episode one.
        // v3 plays the inputs of v2 once more in live sessions. Its episode six also has every optional field of format 3.
        val versions =
            listOf(
                listOf(
                    "2437138be6b393a3e0b35a91ab63925f1fbad58d3dffaf79a63511c70f8dec03",
                    "a4f876b00a616c8b246755ce878479860051ac9c1d453dcaac48ae23fc57df85",
                ),
                listOf(
                    "05cac235390c8a7967fe2dc22d947e063fd8fe72404caecf5ebdb73f0e0f66ce",
                    "c780f3a6e209bb31238bdebd6155f78a0836aa5b0de08c39ce2e07cdf6bfc4cb",
                ),
                listOf(
                    "6be923c7313b4f71e69bd0df48e5f74382fa2b63f9aa1e84d86b42558835a8bd",
                    "d20ecbbcff05fcca92518392ed83d5023acf9bcf80e0e3d75da445d688c32679",
                ),
            )
        assertEquals(SaveFormat.CURRENT, versions.size)
        val worlds =
            versions.mapIndexed { index, digests ->
                listOf(
                    resume(index.inc(), FOUR, REVEAL_FOUR, digests.first()),
                    resume(index.inc(), SIX, REVEAL_SIX, digests.last()),
                )
            }
        // Version one took another route. The later ones hold the same inputs, so every migration ends in one world.
        assertEquals(worlds.last(), worlds.drop(FIRST).distinct().single())
    }

    /** A save without any of the new fields is the save of format 2 but for its number. */
    @Test
    fun theNewFieldsCostNothingUntilTheyAreUsed() {
        for (episode in listOf(FOUR, SIX)) {
            val old = json(bytes(FORMAT_THREE.dec(), episode))
            val now = json(SaveCodec.encode(decode(FORMAT_THREE.dec(), episode)))
            assertEquals(old.replace("\"formatVersion\":2", "\"formatVersion\":3"), now)
        }
    }

    /** A save says nothing of stretches on other phones until there is one, whether a clock runs or not. */
    @Test
    fun aSaveOfThisFormatKeepsEveryByte() {
        for (episode in listOf(FOUR, SIX)) {
            val old = decode(FORMAT_THREE, episode)
            assertEquals(json(bytes(FORMAT_THREE, episode)), json(SaveCodec.encode(old)))
            val current = assertNotNull(old.current)
            val clocks = DirectorSnapshot.Clocks(question = FIRST, questionMs = SIX.toLong())
            val clocked = old.copy(current = current.copy(director = current.director.copy(clocks = clocks)))
            val now = json(SaveCodec.encode(clocked))
            assertTrue("\"questionMs\":6" in now && "elsewhere" !in now, now)
        }
    }

    @Test
    fun everyOptionalFieldOfFormatThreeComesBackFromDisk() {
        val view = decode(FORMAT_THREE, SIX).view
        val row = LogRowTarget(AssetId("register"), ROW)
        val thread = view.player.phones[OTHER]?.thread
        assertTrue(thread in view.readThrough)
        val places = mapOf(HAND to PhoneView("home"), OTHER to PhoneView("app/chat", thread, row))
        val expected =
            ViewState.Player(
                phones = places.toPersistentMap(),
                rowPins = persistentListOf(row),
                watched = persistentSetOf("post-two", "reel-one"),
                reelAt = ROW,
                callsThrough = SIX,
                looks = persistentListOf(Look("s1", FOUR, OTHER, row), Look("s1", FOUR, OTHER, Target.Text("0000"))),
                laid = persistentListOf(Target.File(row.file), row),
                writing = Writing(NONE, persistentListOf("saw", "~nine")),
                ordering = Ordering(FIRST, row, given = true),
            )
        assertEquals(expected, view.player)
        assertEquals(ViewState.Player(), decode(FORMAT_THREE, FOUR).view.player)
    }

    /** The one shape that two episodes share: pins of a part, held, shown and dropped, running and finished. */
    @Test
    fun partsOfAThingComeBackFromDisk() {
        val name = "/saves/v3-parts.sav"
        val bytes = assertNotNull(javaClass.getResourceAsStream(name), name).use { it.readBytes() }
        assertEquals(PARTS, Hash.sha256(bytes).hex)
        val file = assertNotNull(SaveCodec.decode(bytes).getOrNull())
        val (title, pack) = sample()
        val finished = ReplayCodes(title, pack, file.season.results.single()).journal().inputs
        val part = Moment(AssetId("clip"), ROW)
        val saved = finished.filterIsInstance<Input.SavePin>()
        assertEquals(listOf(part, null, Details(part)), saved.map { it.part })
        assertEquals(listOf<Target?>(part), finished.filterIsInstance<Input.DropPin>().map { it.part })
        val shown = saved.last().let { PlayerPin(it.thread, it.seq, FIRST, it.part) }
        assertEquals(shown.evidenceId, finished.filterIsInstance<Input.Present>().first().pin)
        val disk = MemoryFileSpace()
        disk.files[AtomicStore.MAIN] = bytes
        SaveRig(AtomicStore(disk)).use { rig ->
            val session = rig.open()
            assertEquals(assertNotNull(file.current).journal, session.journal)
            val pins = session.world.inventory.playerPins
            val held = listOf(null to FIRST, Details(part) to FIRST, part to FIRST.inc())
            assertEquals(held.toSet(), pins.map { it.part to it.episode }.toSet())
            rig.close(session)
        }
    }

    private fun json(bytes: ByteArray): String = assertNotNull(SaveCodec.checked(bytes) { _, text -> text }.getOrNull())

    private fun bytes(
        version: Int,
        episode: Int,
    ): ByteArray {
        val name = "/saves/v$version-e$episode.sav"
        return assertNotNull(javaClass.getResourceAsStream(name), name).use { it.readBytes() }
    }

    private fun decode(
        version: Int,
        episode: Int,
    ): SaveFile = assertNotNull(SaveCodec.decode(bytes(version, episode)).getOrNull())

    private fun resume(
        version: Int,
        episode: Int,
        revealed: Int,
        digest: String,
    ): String {
        val name = "v$version-e$episode"
        val bytes = bytes(version, episode)
        assertEquals(digest, Hash.sha256(bytes).hex, name)
        assertEquals(version, bytes[FORMAT_BYTE].toInt(), name)
        val file = decode(version, episode)
        val again = SaveCodec.encode(file)
        assertEquals(SaveFormat.CURRENT, again[FORMAT_BYTE].toInt(), name)
        assertEquals(file, SaveCodec.decode(again).getOrNull(), name)
        val saved = assertNotNull(file.current, name)
        assertEquals(INPUTS, saved.journal.inputs.size, name)
        assertEquals(revealed, saved.director.revealed, name)
        val results = file.season.results
        assertEquals(episode.dec(), results.size, name)
        val (title, pack) = sample(referenceId)
        val replay = ReplayCodes(title, pack, results.first()).journal()
        assertTrue(replay.inputs.any { it is Input.Fill }, name)
        val first = results.first().attempts
        assertTrue(first.any { it.presentation == Presentation.TOOL }, name)
        assertTrue(first.any { it.hints > NONE }, name)

        val disk = MemoryFileSpace()
        disk.files[AtomicStore.MAIN] = bytes
        return SaveRig(AtomicStore(disk), title.manifest.id).use { rig ->
            val session = rig.open()
            try {
                val frame = session.state.value
                assertEquals(SessionStatus.PLAYING, frame.status, name)
                assertEquals(episode, session.world.episode.episode, name)
                val inventory = session.world.inventory
                val proof = inventory.playerPins.single()
                assertEquals(FIRST, proof.episode, name)
                assertTrue(first.any { proof.evidenceId in it.pins }, name)
                verifyPosition(session, saved, version == FIRST && episode == SIX, name)
                assertEquals(file.view.player, frame.viewState.player, name)
                WorldHash.of(session.world)
            } finally {
                rig.close(session)
            }
        }
    }

    // Episode six changed structure after v1. Restart only that episode, retaining the carry.
    private fun verifyPosition(
        session: TitleSession,
        saved: CurrentEpisode,
        restart: Boolean,
        name: String,
    ) {
        val frame = session.state.value
        val installed = sample(referenceId, saved.key.episode).second
        // A save from before the split of the papers holds the hash of that time, and the pack remembers it.
        val known = setOf(installed.header.structureHash, installed.formerStructure)
        assertEquals(restart, saved.structureHash !in known, name)
        if (restart) {
            assertEquals(saved.carry.inventory.playerPins, session.world.inventory.playerPins, name)
            assertTrue(session.world.flags.containsAll(saved.carry.flags), name)
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, frame.notice, name)
            assertTrue(session.journal.inputs.isEmpty(), name)
        } else {
            assertNull(frame.notice, name)
            assertEquals(saved.journal, session.journal, name)
            assertEquals(saved.director.revealed, frame.director.revealed, name)
        }
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val FORMAT_THREE = 3
        const val FORMAT_BYTE = 4
        const val ROW = 3
        const val FOUR = 4
        const val SIX = 6
        const val INPUTS = 12
        const val REVEAL_FOUR = 71
        const val REVEAL_SIX = 74
        const val PARTS = "8aa2805e3d47ed98303874ebbdffc9849eca5b097750c19a2854f382fea044dd"
        val HAND = PhoneId("first")
        val OTHER = PhoneId("second")
    }
}
