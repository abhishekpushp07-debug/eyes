package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.casefile.Evening
import studio.engine.casefile.FourDays
import studio.engine.casefile.Season
import studio.engine.casefile.frame
import studio.engine.casefile.leaving
import studio.engine.casefile.walk
import studio.engine.casefile.with
import studio.engine.director.silent
import studio.engine.ending.Seasons
import studio.engine.query.threadRows
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.ReplayCodes
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.ContactId
import studio.script.model.CanonicalJson
import studio.script.model.ThreadKind
import studio.script.model.groupContact
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class SeasonFactsTest {
    private val title = FourDays().title
    private val group =
        title.cast.threads
            .single { it.kind == ThreadKind.GROUP }
    private val number =
        title.cast.threads
            .single { it.kind == ThreadKind.UNKNOWN_NUMBER }
            .id

    /** On the road where he named nobody, somebody else has to go. */
    private val silent =
        FourDays.packs.first().run {
            with(interactions.map { def -> def.with(def.options.map { it.leaving(emptyList()) }) })
        }

    private fun Evening.start(): World = World.start(title, pack, carry, seed)

    private fun Evening.group(): String =
        start()
            .cast.threads
            .single { it.id == group.id }
            .members
            .filter { it != world.player }
            .joinToString(" ") { it.value }

    @Test
    fun whoLeftIsGoneNextMorningAndOnlyOnThatRoad() {
        val named = FourDays().play()
        val nobody = FourDays(days = listOf(silent) + FourDays.packs.drop(FourDays.FIRST)).play()
        val all =
            group.members
                .filter {
                    it !=
                        named.evenings
                            .first()
                            .world.player
                }.joinToString(" ") { it.value }
        assertEquals(listOf(all, all, "olm tarn", "olm tarn"), named.evenings.map { it.group() })
        assertEquals(listOf(all, all, "olm wick", "olm wick"), nobody.evenings.map { it.group() })
        for (evening in named.evenings + nobody.evenings) {
            val state = evening.start().threads[group.id] ?: continue
            assertEquals(
                evening.group(),
                state.members.filter { it != evening.world.player }.joinToString(" ") { it.value },
            )
        }
    }

    @Test
    fun whatNobodyTouchedStaysAsItWas() {
        val carry =
            FourDays()
                .play()
                .evenings
                .last()
                .carry
        val facts = assertNotNull(carry.facts)
        // An evening in which nothing is written at all.
        val pack = FourDays.packs.first().ops { it.takeLast(FourDays.FIRST) }
        val after = FourDays(days = listOf(pack)).play()
        assertNull(
            after.evenings
                .single()
                .world.result
                ?.carry
                ?.facts,
        )
        val next = Vm.run(pack, World.start(title, pack, carry)).world
        assertEquals(facts, next.result?.carry?.facts)
    }

    @Test
    fun aConversationThatHasBegunIsThereNextMorning() {
        val lists =
            FourDays().play().evenings.map { evening ->
                val morning = evening.frame(NONE, NONE)
                morning.view.threadRows(title, morning.director, emptyMap()).map { it.id }
            }
        assertEquals(listOf(false, false, true, true), lists.map { number in it })
    }

    private fun EpisodePack.ops(change: (List<Op>) -> List<Op>): EpisodePack =
        EpisodePack(header, change(ops), interactions, pages, pins, places, assets, direction, infoPages, tables)

    @Test
    fun aReplayedSeasonLeavesTheSameBehind() {
        val seasons = Seasons("p72")
        var left = NONE
        repeat(SEASONS) { seed ->
            val live = seasons.walk(seed.toLong())
            val season = assertNotNull(SaveCodec.decode(SaveCodec.encode(live.file)).getOrNull()).season
            for ((index, evening) in live.evenings.withIndex()) {
                val result = season.results[index]
                val number = index.inc()
                assertEquals(
                    live.file.season.results[index]
                        .carry,
                    result.carry,
                )
                val journal = ReplayCodes(title, evening.pack, result).journal()
                val start = World.start(title, evening.pack, season.carryFor(number), result.replay.seed)
                val again = assertIs<ReplayResult.Finished>(Replayer.replay(evening.pack, start, journal)).step.world
                assertEquals(result.carry.facts, again.result?.carry?.facts, "$seed, evening $number")
                assertEquals(
                    live.gone(number),
                    group.members.toSet() -
                        (
                            result.carry.facts
                                ?.members
                                ?.get(group.id) ?: group.members
                        ).toSet(),
                )
            }
            left += live.gone(live.evenings.size).size
        }
        assertTrue(left > NONE)
    }

    @Test
    fun aRunningEveningOpensWithWhatTheLastOneLeft() {
        val season = FourDays().play()
        for (evening in season.evenings) {
            val number = evening.pack.header.episode
            val header = evening.pack.header
            val running =
                CurrentEpisode(
                    evening.world.episode,
                    header.contentHash,
                    header.structureHash,
                    evening.carry,
                    evening.seed,
                )
            val before =
                season.file.season.results
                    .take(number.dec())
            val file = season.file.copy(current = running, season = SeasonState(before.toPersistentList()))
            val opened = assertNotNull(SaveCodec.decode(SaveCodec.encode(file)).getOrNull())
            assertEquals(file, opened)
            assertEquals(before.lastOrNull()?.carry?.facts, opened.current?.carry?.facts)
        }
        val text = CanonicalJson.encode(SaveFile.serializer(), season.file).decodeToString()
        assertEquals(
            season.file.season.results
                .count { it.carry.facts != null },
            text.split("\"facts\"").size.dec(),
        )
    }

    /** Read off the rows themselves: whom the group has lost by the end of an evening. On some evenings nobody writes there. */
    private fun Season.gone(evening: Int): Set<ContactId> =
        evenings
            .take(evening)
            .flatMap {
                it.world.threads[group.id]
                    ?.items
                    .orEmpty()
            }.filterIsInstance<Item.Pill>()
            .filter { it.event.kind in setOf("group.left", "group.removed") }
            .mapNotNull { pill ->
                pill.event.fields
                    .let { it["target"] ?: it["who"] }
                    ?.let(title.cast::groupContact)
                    ?.id
            }.toSet()

    @Test
    fun aSeasonInWhichNothingChangedWritesNothing() {
        assertTrue("facts" !in CanonicalJson.encode(Carry.serializer(), Carry()).decodeToString())
        val pack = FourDays.packs.first()
        assertSame(title.cast, World.start(title, pack).cast)
        val stranger =
            SeasonFacts(
                persistentMapOf(group.id to group.members.plus(ContactId("nobody")).toPersistentList()),
            )
        assertEquals(
            group.members,
            World
                .start(title, pack, Carry(facts = stranger))
                .cast.threads
                .single {
                    it.id ==
                        group.id
                }.members,
        )
    }

    private companion object {
        const val SEASONS = 200
        const val NONE = 0
    }
}
