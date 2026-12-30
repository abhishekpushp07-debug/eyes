package studio.engine.files

import kotlinx.coroutines.delay
import studio.engine.FirstRight
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.DirectorSnapshot
import studio.engine.forTitle
import studio.engine.sample
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.session.compact
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/** A paper that somebody showed him last evening is still in his hands today, and nothing else is. */
@Suppress("MagicNumber") // Evenings and places of lines in a made-up script.
internal class KeptFilesTest {
    private val fixture = sample()
    private val header = fixture.second.header
    private val thread =
        fixture.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val peer =
        thread.members.first { id ->
            fixture.first.cast.contacts
                .none { it.id == id && it.kind == ContactKind.ME }
        }
    private val ticket = PinId("ticket")

    private fun say(text: String) = Op.Say(peer, Body.Text(text))

    /** Line 3 lies on a road that nobody takes, line 4 on every road. Each is [more] further down. The second evening asks. */
    private fun evening(
        number: Int,
        more: Int = 0,
    ): EpisodePack {
        val never = assertNotNull(FlagExpr.parse("NEVER").getOrNull())
        val start = listOf(Op.Enter(chat)) + List(more) { say("Again") }
        val road = listOf(say("Hello"), Op.JumpUnless(never, 4 + more), say("Nobody reads this"), say("Look at this"))
        val gift = listOfNotNull(Op.Grant(ticket, GrantMode.AUTO).takeIf { number == 1 })
        val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, listOf(OptionDef("Yes")))
        val asks = List(if (number == 2) 1 else 0) { Op.Ask(0) }
        val ops = start + road + gift + asks + Op.Lock("", true)
        val pins = listOf(PinDef(ticket, "", ""))
        return EpisodePack(header.copy(episode = number), ops, listOf(question), pins = pins).withHashes()
    }

    private fun at(
        episode: Int,
        line: Int,
    ) = FileVisibility.AtAnchor(FileOrigin(header.season, episode), line)

    private fun title(more: Int = 0): TitlePack {
        val gates =
            listOf(
                "open" to FileVisibility.Always,
                "missed" to at(1, 3 + more),
                "held" to at(1, 4 + more),
                "ticket" to FileVisibility.Granted(ticket, header.season),
                "later" to at(2, 4),
            )
        val files =
            gates.map { (id, gate) ->
                val source = FileContent.Document(id, FileOrigin(header.season, 1), 0)
                FileDef(AssetId(id), FileDetails("box", id, header.date), source, gate)
            }
        return fixture.first.copy(files = FileDirectory(listOf(FileFolder("box", "Box")), files))
    }

    private fun packs(more: Int = 0): PackSource =
        SamplePacks { _, number -> title(more) to evening(number, if (number == 1) more else 0) }

    private fun SaveRig.begin(
        session: TitleSession,
        number: Int,
    ) {
        session.intent(Intent.StartEpisode(number))
        look(session)
        assertEquals(number, session.state.value.episode.episode)
    }

    private fun SaveRig.look(session: TitleSession) {
        session.intent(Intent.Unlock())
        time.advance(0)
    }

    private fun SaveRig.read(session: TitleSession) {
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(chat))
        time.advanceUntilIdle()
    }

    private fun SaveRig.finish(session: TitleSession) {
        read(session)
        if (session.state.value.interaction != null) session.intent(Intent.Play(Input.Choose(0, 0)))
        time.advanceUntilIdle()
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
    }

    private fun TitleSession.held(): List<String> = assertNotNull(revealedFiles(state.value)).files.map { it.id.value }

    @Test
    fun whatHeSawLastEveningIsStillThereAndWhatHeMissedIsNot() {
        SaveRig(AtomicStore(MemoryFileSpace()), source = packs()).use { rig ->
            var session = rig.open()
            rig.look(session)
            assertEquals(listOf("open"), session.held())
            rig.finish(session)
            rig.begin(session, 2)
            assertEquals(listOf("open", "held", "ticket"), session.held())
            rig.close(session)
            session = rig.open()
            rig.look(session)
            assertEquals(listOf("open", "held", "ticket"), session.held(), "the same after the app was closed")
            rig.finish(session)
            rig.begin(session, 3)
            assertEquals(listOf("open", "held", "ticket", "later"), session.held())
        }
    }

    /** The disk is slow, and the list of papers may already lie open. It has to hear of them without a touch. */
    @Test
    fun aLateAnswerReachesTheListThatIsAlreadyOpen() {
        val store = AtomicStore(MemoryFileSpace())
        SaveRig(store, source = packs()).use { rig ->
            val session = rig.open()
            rig.finish(session)
            rig.begin(session, 2)
            rig.read(session)
            rig.close(session)
        }
        val slow =
            object : PackSource by packs() {
                override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
                    if (key.episode == 1) delay(DISK_MS)
                    return Outcome.Ok(evening(key.episode))
                }
            }
        SaveRig(store, source = slow).use { rig ->
            val session = rig.open()
            rig.look(session)
            val lists = mutableListOf<List<String>>()
            rig.time.observe(session.state) { lists.add(session.held()) }
            assertEquals(listOf(listOf("open", "ticket", "later")), lists)
            rig.time.advance(DISK_MS)
            assertEquals(listOf(listOf("open", "ticket", "later"), listOf("open", "held", "ticket", "later")), lists)
        }
    }

    @Test
    fun anEveningBegunAgainKnowsOnlyWhatCameBeforeIt() {
        SaveRig(AtomicStore(MemoryFileSpace()), source = packs()).use { rig ->
            val session = rig.open()
            rig.finish(session)
            rig.begin(session, 2)
            rig.read(session)
            assertEquals(listOf("open", "held", "ticket", "later"), session.held())
            session.intent(Intent.View(ViewState(route = "title")))
            session.intent(Intent.RestartEpisode)
            rig.look(session)
            assertEquals(listOf("open", "held", "ticket"), session.held(), "not yet what this evening brings")
        }
    }

    /** The build after his first evening has one line more, so the line he saw has the number of another now. */
    @Test
    fun aCorrectedScriptIsAskedByItsOwnLines() {
        assertNotEquals(evening(1).header.structureHash, evening(1, more = 1).header.structureHash)
        for (old in listOf(true, false)) {
            val store = AtomicStore(MemoryFileSpace())
            SaveRig(store, source = packs()).use { rig ->
                val session = rig.open()
                rig.finish(session)
                rig.close(session)
            }
            val corrected =
                object : PackSource by packs(more = 1) {
                    override suspend fun earlier(
                        key: EpisodeKey,
                        structure: String,
                    ): EpisodePack? = evening(key.episode).takeIf { old && it.header.structureHash == structure }
                }
            SaveRig(store, source = corrected).use { rig ->
                val session = rig.open()
                rig.begin(session, 2)
                assertEquals(listOf("open", "held", "ticket"), session.held(), "the script he played is here: $old")
            }
        }
    }

    /** Only a title with a file that opened earlier reads its finished evenings at the start. */
    @Test
    fun nobodyAsksForAnEveningWithoutNeed() {
        val files = RevealedFiles.start(title())
        val key = EpisodeKey(fixture.first.manifest.id, header.season, 1)
        assertEquals(emptySet(), files.before(key))
        assertEquals(setOf(at(1, 3), at(1, 4)), files.before(key.copy(episode = 2)))
        assertEquals(setOf(at(1, 3), at(1, 4), at(2, 4)), files.before(key.copy(episode = 3)))
        assertEquals(emptySet(), RevealedFiles.start(fixture.first).before(key.copy(episode = 3)))
        assertEquals(emptySet(), files.before(key.copy(season = SeasonId("another"), episode = 3)), "not his season")
    }

    /** Found on `p61`: Harm sent the label of the bag on the second evening, and on the third it was gone. */
    @Test
    fun theLabelOfTheBagIsThereOnTheThirdEvening() {
        val (title, last) = seasonUntil("p61", 2)
        val store = AtomicStore(MemoryFileSpace())
        checkNotNull(store.save(last).getOrNull())
        SaveRig(store, title.manifest.id, SamplePacks(::sample)).use { rig ->
            val session = rig.open()
            rig.begin(session, 3)
            assertEquals(listOf("bag-31"), session.held())
        }
    }

    /** The save after [evenings] played to their end, always with the first option that is right. */
    private fun seasonUntil(
        id: String,
        evenings: Int,
    ): Pair<TitlePack, SaveFile> {
        var journal = Journal()
        val driver = EngineDriver.forTitle(id) { _, input -> if (input != null) journal = journal.append(input) }
        val title = sample(id).first
        var file = SaveFile(title.manifest.id, title.manifest.version)
        for (number in 1..evenings) {
            journal = Journal()
            driver.start(number)
            val world = driver.runPolicy(FirstRight).world
            val pack = driver.fixture.second
            val current =
                CurrentEpisode(
                    world.episode,
                    pack.header.contentHash,
                    pack.header.structureHash,
                    carry =
                        file.season.results
                            .lastOrNull()
                            ?.carry ?: Carry(),
                    journal = journal,
                    director = DirectorSnapshot(revealed = world.seq, ended = true),
                )
            file = file.copy(current = current).compact(title, pack, world)
        }
        return title to file
    }

    private companion object {
        const val DISK_MS = 1_000L
    }
}
