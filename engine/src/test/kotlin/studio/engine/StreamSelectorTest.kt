package studio.engine

import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.director.SceneStarts
import studio.engine.director.restore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.StreamState
import studio.engine.session.rebuild
import studio.engine.session.stream
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.StreamCount
import studio.script.model.StreamCue
import studio.script.model.StreamDef
import studio.script.model.StreamEffect
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.StoryLine
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

@Suppress("MagicNumber")
internal class StreamSelectorTest {
    private val nine = StoryInstant(30_002_220)
    private val player = Contact(ContactId("self"), "Player", kind = ContactKind.ME)
    private val peer = Contact(ContactId("peer"), "Peer")
    private val live = AppId("live")
    private val room = OpContext.InThread(ThreadId("room"))
    private val people = listOf(player.id, peer.id)
    private val cast =
        Cast(listOf(player, peer), listOf(ThreadDef(room.id, "Room", ThreadKind.APP, "Room", live, people)))
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList())
    private val title =
        TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
    private val noEnd = FlagId("NO_END")

    private fun at(pc: Int) = StoryLine(SeasonId("s"), 1, pc)

    private val first = listOf("The gate opens", "the chat: 🎈🎈")
    private val ops =
        listOf(
            Op.Enter(OpContext.InScene),
            Op.Scene(PlaceId("yard"), emptyList(), nine),
            Op.Enter(room),
            Op.Sys(SysEvent("app.notice", mapOf("app" to "Live", "text" to "Gate is live · 1,204 watching")), nine + 1),
            Op.Narrate(first, nine + 2),
            Op.Say(player.id, Body.Text("Who holds the key?")),
            Op.Narrate(listOf("The lamps go out", "900 watching"), nine + 5),
            Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(noEnd, negated = true))), 9),
            Op.Narrate(listOf("The picture stops"), nine + 6),
            Op.Say(peer.id, Body.Text("Gone"), nine + 15),
            Op.Enter(OpContext.InScene),
            Op.Scene(PlaceId("hall"), emptyList(), nine + 17),
            Op.Narrate(listOf("Nobody speaks"), nine + 26),
            Op.Narrate(listOf("Somebody speaks"), nine + 27),
            Op.Lock("End", true),
        )
    private val gate =
        StreamDef(
            live,
            at(3),
            captions = listOf(at(4), at(6)),
            effects = listOf(StreamCue(at(6), StreamEffect.LightsDown)),
            end = at(8),
            counts =
                listOf(
                    StreamCount(at(3), viewers = 1_204),
                    StreamCount(at(4), 2, reactions = "🎈🎈"),
                    StreamCount(at(6), 2, viewers = 900),
                ),
        )

    private val opened = StreamState.Live(at(3), live, 1_204, first.take(0).toPersistentList(), null, null)
    private val told = opened.copy(caption = first.toPersistentList(), reactions = "🎈🎈")
    private val dark =
        StreamState.Live(
            at(3),
            live,
            900,
            listOf("The lamps go out", "900 watching").toPersistentList(),
            null,
            StreamEffect.LightsDown,
        )
    private val over = StreamState.Ended(at(3))

    /** Both steps of a road, with the operation behind every line as the session will index it. */
    private inner class Road(
        val pack: EpisodePack,
        flags: PersistentSet<FlagId> = persistentSetOf(),
    ) {
        val opening = CheckedVm.run(pack, World.start(title, pack).copy(flags = flags))
        val rest = assertNotNull(CheckedVm.apply(pack, opening.world, Input.Send).getOrNull())
        val lines: Map<Int, StoryLine?> =
            (opening.emits + rest.emits)
                .filterIsInstance<Emit.ItemAdded>()
                .associate { it.item.seq to it.pc?.let(::at) }

        fun at(
            world: World,
            screen: DirectorState,
            status: SessionStatus = SessionStatus.PLAYING,
            streams: List<StreamDef> = listOf(gate),
        ) = SessionState(RevealedWorld(world, screen.revealed, pack), screen, status)
            .stream(streams) { seq ->
                check(seq <= screen.revealed + 1) { "Line $seq is asked for after line ${screen.revealed}" }
                lines[seq]
            }

        /** The state after every line, from the first to the last. */
        fun states() = (1..rest.world.seq).map { at(rest.world, DirectorState(revealed = it)) }
    }

    private fun episode(script: List<Op> = ops) =
        EpisodePack(PackHeader(manifest.id, SeasonId("s"), 1, "", StoryDate(2027, 1, 16), ""), script)

    @Test
    fun theRoadWithTheLastLineEndsOnItAndTheNextPlaceClearsIt() {
        val none = StreamState.None
        assertEquals(listOf(none, opened, told, told, dark, over, over, none, none, none), Road(episode()).states())
    }

    @Test
    fun theRoadWithoutTheLastLineEndsWhenThePlaceIsLeftAndIsToldForTenMinutes() {
        val none = StreamState.None
        val states = Road(episode(), persistentSetOf(noEnd)).states()
        assertEquals(listOf(none, opened, told, told, dark, dark, over, over, none), states)
    }

    @Test
    fun tenMinutesAreEnoughAndAClockThatIsSetBackDoesNotBringTheEndBack() {
        val back = Op.Say(peer.id, Body.Text("Is it over?"), nine + 7)
        val later = Op.Say(peer.id, Body.Text("Gone"), nine + 16)
        val states = Road(episode(ops.take(9) + later + back + ops.last())).states()
        assertEquals(listOf(over, StreamState.None, StreamState.None), states.takeLast(3))
    }

    @Test
    fun theOneThatWasOpenedLastIsOn() {
        val road = Road(episode())
        val lamps = StreamDef(live, at(6), counts = listOf(StreamCount(at(6), 2, 900)))
        val other = StreamState.Live(at(6), live, 900, persistentListOf(), null, null)
        for (streams in listOf(listOf(gate, lamps), listOf(lamps, gate))) {
            val states =
                (4..5).map { road.at(road.rest.world, DirectorState(revealed = it), streams = streams) }
            assertEquals(listOf(told, other), states)
        }
    }

    /** A clock may go back in an evening. What was opened last is on, whatever the minute says. */
    @Test
    fun theOneThatWasOpenedLastIsOnAlsoAtAnEarlierMinute() {
        val back = Op.Narrate(listOf("The lamps go out"), nine)
        val road = Road(episode(ops.take(6) + back + ops.last()))
        val lamps = StreamDef(live, at(6))
        val last = DirectorState(revealed = road.rest.world.seq)
        val state = road.at(road.rest.world, last, streams = listOf(gate, lamps))
        assertEquals(StreamState.Live(at(6), live, null, persistentListOf(), null, null), state)
    }

    /** He is somewhere else, and the scene there has no clock. The broadcast cannot have come with him. */
    @Test
    fun aSceneWithoutAClockLeavesThePlaceToo() {
        val gone = listOf(Op.Enter(OpContext.InScene), Op.Scene(PlaceId("hall"), listOf("Nobody here"), null))
        val road = Road(episode(ops.take(7) + gone + ops.last()))
        assertEquals(listOf(dark, over), road.states().dropLast(1).takeLast(2))
    }

    @Test
    fun aSceneInTheSamePlaceDoesNotEndItButTheEndOfTheEpisodeDoes() {
        val again = listOf(Op.Enter(OpContext.InScene), Op.Scene(PlaceId("yard"), listOf("Still here"), nine + 9))
        val road = Road(episode(ops.take(9) + again + ops.last()), persistentSetOf(noEnd))
        assertEquals(listOf(dark, dark, dark), road.states().takeLast(3))
        val last = DirectorState(revealed = road.rest.world.seq)
        assertEquals(over, road.at(road.rest.world, last, SessionStatus.EPISODE_ENDED))
    }

    /** The evening begins in the yard before anybody told a minute, and comes back to it: he has not been elsewhere. */
    @Test
    fun aPlaceFromBeforeTheFirstMinuteIsAPlaceToo() {
        val early = listOf(ops.first(), Op.Scene(PlaceId("yard"), emptyList(), null))
        val again = listOf(Op.Enter(OpContext.InScene), Op.Scene(PlaceId("yard"), listOf("Still here"), nine + 9))
        val road = Road(episode(early + ops.subList(2, 9) + again + ops.last()), persistentSetOf(noEnd))
        assertEquals(listOf(dark, dark, dark), road.states().takeLast(3))
    }

    @Test
    fun theCaptionNeverHasMoreBeatsThanTheDirectorHasShown() {
        val road = Road(episode())
        val clock =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, title, road.pack, clock, locked = false) },
                { it.state },
            )
        clock.use { time ->
            val loop = time.director
            loop.focus(OpContext.InScene)
            loop.onStep(road.opening)
            time.advance(60_000)
            loop.focus(room)
            val seen = mutableListOf(road.at(road.opening.world, loop.state.value))
            repeat(200) {
                time.advance(50)
                seen.add(road.at(road.opening.world, loop.state.value))
            }
            val half = opened.copy(caption = first.take(1).toPersistentList())
            assertEquals(listOf(opened, half, told), seen.distinct())
        }
    }

    @Test
    fun halfALineShowsItsBeatsAndNothingElse() {
        val road = Road(episode())

        fun half(
            revealed: Int,
            beat: String,
        ): StreamState {
            val scene = SceneStarts(PlaceId("yard"), partialBeats = persistentListOf(beat))
            return road.at(road.rest.world, DirectorState(revealed = revealed, scene = scene))
        }
        assertEquals(opened.copy(caption = persistentListOf("The gate opens")), half(2, "The gate opens"))
        assertEquals(told, half(3, "A line that is no part of the broadcast"))
        val lamps = opened.copy(caption = persistentListOf("The lamps go out"))
        assertEquals(lamps, half(4, "The lamps go out"), "neither the new number nor the dark yet")
        assertEquals(dark, half(5, "The picture stops"), "the end is told with its last beat")
    }

    @Test
    fun aSavedEpisodeComesBackWithTheSameBroadcastAtEveryLine() {
        val road = Road(episode())
        for (revealed in 4..road.rest.world.seq) {
            val journal = Journal().append(Input.Send)
            val done = road.rest.emits.count { it is Emit.ItemAdded && it.item.seq <= revealed }
            val point = DirectorSnapshot(revealed = revealed, completedEmits = done)
            val key = road.opening.world.episode
            val current = CurrentEpisode(key, "", "", journal = journal, director = point)
            val file = SaveFile(manifest.id, manifest.version, current = current)
            val boot = assertNotNull(rebuild(title, road.pack, file, current.seed).getOrNull())
            val restored = road.at(boot.step.world, assertNotNull(boot.point).restore())
            assertEquals(road.states()[revealed - 1], restored, "after line $revealed")
        }
    }

    /** The numbers do not come from the words, so nothing is missing when the words are others. */
    @Test
    fun inASecondLanguageTheNumberAndTheSymbolsStay() {
        val other =
            ops.map { op ->
                when (op) {
                    is Op.Narrate -> {
                        Op.Narrate(op.beats.map { "Es ist etwas anderes" }, op.at)
                    }

                    is Op.Sys -> {
                        op.copy(
                            event = SysEvent(op.event.kind, mapOf("app" to "Live", "text" to "Gate ist da")),
                        )
                    }

                    else -> {
                        op
                    }
                }
            }

        fun shown(script: List<Op>) =
            Road(episode(script)).states().filterIsInstance<StreamState.Live>().map { it.viewers to it.reactions }
        assertEquals(listOf(1_204L to null, 1_204L to "🎈🎈", 1_204L to "🎈🎈", 900L to null), shown(other))
        assertEquals(shown(ops), shown(other))
    }

    @Test
    fun theLastOfTwoCountsNeitherSooner() {
        val twice =
            gate.copy(
                captions = listOf(at(4)),
                effects = listOf(StreamCue(at(4), StreamEffect.Cut), StreamCue(at(6), StreamEffect.LightsDown)),
                counts =
                    listOf(
                        StreamCount(at(4), 2, viewers = 8, reactions = "🔥"),
                        StreamCount(at(4), 1, viewers = 7, reactions = "🎈"),
                        StreamCount(at(3), viewers = 6, reactions = "🔑"),
                    ),
            )
        val road = Road(episode())

        fun live(
            revealed: Int,
            vararg beat: String,
        ): StreamState.Live {
            val scene =
                SceneStarts(
                    PlaceId("yard"),
                    partialBeats = persistentListOf(*beat),
                ).takeIf { beat.isNotEmpty() }
            val screen = DirectorState(revealed = revealed, scene = scene)
            return assertIs(road.at(road.rest.world, screen, streams = listOf(twice)))
        }
        assertEquals(
            listOf(6L to "🔑", 7L to "🎈", 8L to "🔥"),
            listOf(live(2), live(2, first[0]), live(3)).map {
                it.viewers to
                    it.reactions
            },
        )
        assertEquals(
            listOf(null, StreamEffect.Cut, StreamEffect.LightsDown),
            listOf(live(2), live(3), live(5)).map {
                it.effect
            },
        )
    }

    @Test
    fun theBeatsOfALineThatTheRoomDoesNotKnowYetBelongToNobody() {
        val road = Road(episode())
        val scene = SceneStarts(PlaceId("yard"), partialBeats = persistentListOf("The lamps go out"))
        val ahead = DirectorState(revealed = 4, scene = scene)
        val state = SessionState(RevealedWorld(road.rest.world, 2, road.pack), ahead, SessionStatus.PLAYING)
        assertEquals(opened, state.stream(listOf(gate)) { road.lines[it] })
    }

    @Test
    fun aSceneRightAfterTheEndClearsIt() {
        val soon = listOf(Op.Enter(OpContext.InScene), Op.Scene(PlaceId("yard"), emptyList(), nine + 8))
        assertEquals(
            listOf(over, StreamState.None),
            Road(episode(ops.take(9) + soon + ops.last())).states().takeLast(2),
        )
    }

    @Test
    fun onlyThePlaceInWhichItWasOpenedCounts() {
        fun scene(
            name: String,
            minute: StoryInstant,
        ) = Op.Scene(PlaceId(name), emptyList(), minute)
        val inScene = Op.Enter(OpContext.InScene)
        val arrived = listOf(inScene, scene("hall", nine), scene("yard", nine), Op.Enter(room), ops[3], ops[5])
        val script = arrived + inScene + scene("yard", nine + 8) + ops.last()
        val moved = StreamDef(live, at(4))
        val states =
            Road(episode(script)).run {
                (1..rest.world.seq).map { at(rest.world, DirectorState(revealed = it), streams = listOf(moved)) }
            }
        assertIs<StreamState.Live>(states.last(), "He came back to the place where he opened it")
    }

    /** An evening may begin with the broadcast. The first scene after it only says where he has been sitting. */
    @Test
    fun theFirstSceneOfAnEveningIsNoOtherPlace() {
        fun scene(
            name: String,
            minute: StoryInstant,
        ) = listOf(Op.Enter(OpContext.InScene), Op.Scene(PlaceId(name), emptyList(), minute))
        val opening = listOf(Op.Enter(room), ops[3], ops[4], ops[5])
        val script = opening + scene("yard", nine + 4) + Op.Enter(room) + ops[6] + scene("hall", nine + 8) + ops.last()
        val early = StreamDef(live, at(1))
        val states =
            Road(episode(script)).run {
                (1..rest.world.seq).map { at(rest.world, DirectorState(revealed = it), streams = listOf(early)) }
            }
        val live = states.map { it is StreamState.Live }
        assertEquals(listOf(true, true, true, true, true, false), live, "the hall is the first other place")
        assertIs<StreamState.Ended>(states.last())
    }

    @Test
    fun aTitleWithoutABroadcastHasNone() {
        val road = Road(episode())
        val screen = DirectorState(revealed = road.rest.world.seq)
        val frame = SessionState(RevealedWorld(road.rest.world, screen.revealed), screen, SessionStatus.PLAYING)
        assertEquals(StreamState.None, frame.stream(emptyList()) { error("Nothing to look up") })
    }
}
