package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorSnapshot
import studio.engine.query.pinOrigin
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.vm.evidenceId
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Saves of the episode with a typed log and a photo, opened after its second look, when it has a film and a room. */
internal class SecondLookSaveTest {
    private val old = compiled("$CART/before/p69")
    private val new = compiled("$CART/after/p69")
    private val rae = checkNotNull(ThreadId.of("rae").getOrNull())

    private class Point(
        val step: Step,
        val journal: Journal,
    ) {
        fun then(
            pack: EpisodePack,
            input: Input,
        ): Point {
            val next = checkNotNull(Vm.apply(pack, step.world, input).getOrNull()) { "$input was refused" }
            return Point(next, journal.append(input, step.world, next))
        }
    }

    private fun first(fixture: EngineFixture): Point {
        val (title, pack) = fixture
        return Point(Vm.run(pack, World.start(title, pack)), Journal())
    }

    /** What a player can do here: every option by its own answer, or his next line. Nothing at the end. */
    private fun Point.ways(pack: EpisodePack): List<Input> =
        when (val block = step.block) {
            is Block.NeedsChoice -> {
                val question = block.interaction
                val open = pack.interactions[question].options.filterIndexed { option, _ -> option !in tried(question) }
                open.map { Input.Submit(question, it.targets.last()) }
            }

            Block.NeedsSend -> {
                listOf(Input.Send)
            }

            else -> {
                emptyList()
            }
        }

    /** A wrong answer leaves the question open, and nobody gives it twice. */
    private fun Point.tried(question: Int): Set<Int> =
        step.world.pending
            .attempt(question)
            .tried

    private fun Point.marked(
        pack: EpisodePack,
        part: Target? = null,
    ): Point {
        val row = checkNotNull(step.world.threads[rae]).items.last { it.seq !in held() }
        return then(pack, Input.SavePin(rae, row.seq, part))
    }

    private fun Point.held(): List<Int> =
        step.world.inventory.playerPins
            .map { it.seq }

    /** Every place where a player can lay the phone away, each with and without a bookmark. */
    private fun places(
        pack: EpisodePack,
        from: Point,
    ): List<Point> {
        val ways = from.ways(pack)
        if (ways.isEmpty()) return emptyList()
        return listOf(from, from.marked(pack)) + ways.flatMap { places(pack, from.then(pack, it)) }
    }

    private fun Point.end(pack: EpisodePack): World =
        ways(pack).firstOrNull()?.let { then(pack, it).end(pack) } ?: step.world

    private fun reopened(
        saved: Point,
        from: EngineFixture,
        update: EngineFixture,
        check: (TitleSession) -> Unit,
    ) {
        val manifest = from.first.manifest
        val header = from.second.header
        val shown = DirectorSnapshot(step(saved).seq, completedEmits = saved.step.emits.size, locked = false)
        val current =
            CurrentEpisode(
                step(saved).episode,
                header.contentHash,
                header.structureHash,
                journal = saved.journal,
                director = shown,
            )
        val store = AtomicStore(MemoryFileSpace())
        val view = ViewState(player = seen)
        checkNotNull(store.save(SaveFile(manifest.id, manifest.version, current = current, view = view)).getOrNull())
        SaveRig(store, manifest.id, SamplePacks { _, _ -> update }).use { rig ->
            val session = rig.open()
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            assertNull(session.state.value.notice, "the episode began again")
            assertEquals(saved.journal, session.journal)
            assertEquals(shown.revealed, session.state.value.view.revealed)
            assertEquals(seen, session.state.value.viewState.player)
            check(session)
            rig.close(session)
        }
    }

    private fun step(saved: Point): World = saved.step.world

    @Test
    fun aSaveFromAnyPlaceOfTheOldEpisodeGoesOnInTheNewOne() {
        val places = places(old.second, first(old))
        assertTrue(places.size >= ENOUGH, "${places.size} places")
        for (place in places) {
            reopened(place, old, new) { session ->
                assertEquals(WorldHash.of(place.step.world), WorldHash.of(session.world))
                assertEquals(place.step.world.inventory, session.world.inventory)
                val ways = place.ways(old.second)
                for (way in ways) {
                    val before = place.then(old.second, way).end(old.second)
                    val after = Point(place.step, place.journal).then(new.second, way).end(new.second)
                    assertEquals(WorldHash.of(before), WorldHash.of(after))
                }
            }
        }
    }

    /** The next update takes the film out again, and nobody loses the line that he has marked in it. */
    @Test
    fun aBookmarkOnAPictureThatIsGoneBecomesItsPlainCard() {
        val part = Moment(AssetId("gate"), LAMP)
        val marked = first(new).marked(new.second, part)
        val photo = marked.then(new.second, marked.ways(new.second).first())
        val both = photo.marked(new.second)
        for (update in listOf(new.second, new.second.withAnotherFilm())) {
            val bare = update.run { withAssets(header.release, emptyList()) }.withHashes()
            reopened(both, new, new.first to bare) { session ->
                val pins = session.world.inventory.playerPins
                assertEquals(listOf(part, null), pins.map { it.part })
                for (pin in pins) {
                    val card = assertNotNull(session.state.value.pinOrigin(pin.evidenceId))
                    assertEquals(pin.seq, card.seq)
                    assertNull(card.image)
                }
            }
        }
    }

    /** The message stays and shows something else. */
    private fun EpisodePack.withAnotherFilm(): EpisodePack {
        val said =
            ops.map { op ->
                val film = ((op as? Op.Say)?.body as? Body.Media)?.takeIf { AssetId("gate") in it.assets }
                if (film == null) {
                    op
                } else {
                    (op as Op.Say).copy(
                        body =
                            with(film) {
                                Body.Media(kind, count, seconds, caption, transcript, listOf(AssetId("yard")))
                            },
                    )
                }
            }
        assertNotEquals(ops, said)
        return EpisodePack(header, said, interactions, pages, pins, places, assets, direction, infoPages, tables)
    }

    private companion object {
        const val CART = "script/compiler/build/fixtures/cart"
        const val ENOUGH = 20
        const val LAMP = 56
        val seen = ViewState.Player(laid = persistentListOf(Target.Text("21:32")))
    }
}
