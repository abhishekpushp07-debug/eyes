package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.casefile.FourDays
import studio.engine.director.DirectorSnapshot
import studio.engine.director.silent
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.SessionNotice
import studio.engine.session.rebuild
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.engine.world.seasonFacts
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What an evening writes down about the chats, and how the next one opens them. */
internal class SeasonChatsTest {
    private val title = FourDays().title
    private val group =
        title.cast.threads
            .single { it.kind == ThreadKind.GROUP }
    private val number =
        title.cast.threads
            .single { it.kind == ThreadKind.UNKNOWN_NUMBER }
            .id

    /** A chat that the title already had is no news, and neither is one that holds nothing but a silent row. */
    @Test
    fun onlyAConversationThatBeganIsWrittenDown() {
        val last =
            FourDays()
                .play()
                .evenings
                .last()
                .world
        val before = last.facts?.threads.orEmpty()
        assertTrue(number in before && group.id in before)
        val all =
            last
                .copy(cast = old.cast)
                .seasonFacts(null)
                ?.threads
                .orEmpty()
        assertTrue(all.isNotEmpty() && group.id !in all)
        val row = Item.Pill(FourDays.FIRST, null, SysEvent("fact", emptyMap()))
        val quiet =
            last.copy(
                cast = title.cast,
                threads = persistentMapOf(number to ThreadState(persistentListOf(row))),
            )
        assertTrue(row.silent)
        assertTrue(number !in quiet.seasonFacts(null)?.threads.orEmpty())
    }

    /** The title as if the group had been there before the first evening, so that it stands open in the morning. */
    private val old =
        title.copy(
            cast =
                Cast(
                    title.cast.contacts,
                    title.cast.threads.map {
                        if (it.id !=
                            group.id
                        ) {
                            it
                        } else {
                            it.run { ThreadDef(id, written, kind, title, host, members, true) }
                        }
                    },
                ),
        )

    @Test
    fun anOldGroupOpensWithoutWhoeverLeft() {
        val carry =
            FourDays()
                .play()
                .evenings
                .last()
                .carry
        val pack = FourDays.packs.last()
        assertEquals(
            group.members.toSet(),
            World
                .start(old, pack)
                .threads
                .getValue(group.id)
                .members,
        )
        val now =
            World
                .start(old, pack, carry)
                .threads
                .getValue(group.id)
                .members
        assertEquals(
            carry.facts
                ?.members
                ?.get(group.id)
                ?.toSet(),
            now.toSet(),
        )
        assertTrue(now.size < group.members.size)
    }

    /** Another wording lets him go on where he was, another build of the evening starts it again. Both know who left. */
    @Test
    fun anEveningPlayedAgainAfterACorrectionBeginsWithTheSameFacts() {
        val evening = FourDays().play().evenings.last()
        val header = evening.pack.header
        val began = assertNotNull(evening.carry.facts)
        val file = SaveFile(title.manifest.id, title.manifest.version)
        val at = DirectorSnapshot(revealed = evening.world.seq, ended = true)
        for (structure in listOf(header.structureHash, "another")) {
            val current =
                CurrentEpisode(
                    evening.world.episode,
                    "before",
                    structure,
                    evening.carry,
                    evening.seed,
                    evening.journal,
                    at,
                )
            val saved = assertNotNull(SaveCodec.decode(SaveCodec.encode(file.copy(current = current))).getOrNull())
            val back = assertNotNull(rebuild(title, evening.pack, saved, evening.seed).getOrNull())
            val again = structure != header.structureHash
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE.takeIf { again }, back.notice)
            assertEquals(began, back.step.world.facts)
            assertEquals(
                began,
                back.file
                    ?.current
                    ?.carry
                    ?.facts,
            )
        }
    }
}
