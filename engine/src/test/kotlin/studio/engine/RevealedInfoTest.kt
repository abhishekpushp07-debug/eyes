package studio.engine

import studio.engine.query.infoAt
import studio.engine.world.World
import studio.kernel.StoryInstant
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InfoPage
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Story times and explicit display boundaries deliberately differ in these scenarios.
@Suppress("MagicNumber")
internal class RevealedInfoTest {
    private val title = sample().first
    private val header = sample().second.header
    private val group =
        title.cast.threads
            .first { it.kind == ThreadKind.GROUP }
            .id
    private val creator = title.cast.contacts.first()
    private val other = title.cast.contacts.last()
    private val info = InfoPage(group, creator.id, StoryInstant(10), "Group", emptyList(), emptyList(), 1)
    private val start = Op.Enter(OpContext.InThread(group))
    private val stop = Op.Lock("End", true)
    private val created = SysEvent("group.created", mapOf("who" to creator.name))
    private val add = SysEvent("group.added", mapOf("target" to other.id.value))
    private val left = SysEvent("group.left", mapOf("who" to other.name))

    @Test
    fun currentMembershipCannotLeakLaterRemovalThroughAnEarlierSnapshot() {
        val ops =
            listOf(
                start,
                Op.Sys(created, StoryInstant(10)),
                Op.Sys(add, StoryInstant(20)),
                Op.Sys(left, StoryInstant(30)),
                stop,
            )
        val pack = EpisodePack(header, ops, infoPages = listOf(info))
        val world = CheckedVm.run(pack, World.start(title, pack)).world
        assertNull(world.infoAt(pack, group, 0))
        val first = checkNotNull(world.infoAt(pack, group, 1))
        assertEquals(setOf(creator.id), first.members.keys)
        val after = checkNotNull(world.infoAt(pack, group, 3))
        assertEquals(setOf(creator.id), after.members.keys)
        val previous = after.previous.single()
        assertEquals(StoryInstant(20), previous.added)
        assertEquals(StoryInstant(30), previous.removed)
        assertEquals("event-3", after.target(previous.row)?.row)
        val earlier = checkNotNull(world.infoAt(pack, group, 2))
        assertEquals(StoryInstant(20), earlier.members[other.id])
        assertTrue(earlier.previous.isEmpty())
        assertNull(earlier.target(previous.row))
        assertNull(world.infoAt(EpisodePack(header.copy(episode = 2), ops, infoPages = listOf(info)), group, 3))
        assertNull(
            world.infoAt(
                pack,
                title.cast.threads
                    .first { it.id != group }
                    .id,
                3,
            ),
        )
    }

    @Test
    fun undatedEventsChangeMembershipWithoutInventingEvidence() {
        val ops = listOf(start, Op.Sys(created), Op.Sys(add), Op.Sys(left), stop)
        val pack = EpisodePack(header, ops, infoPages = listOf(info))
        val world = CheckedVm.run(pack, World.start(title, pack)).world
        val joined = checkNotNull(world.infoAt(pack, group, 2))
        assertTrue(other.id in joined.members)
        assertNull(joined.members[other.id])
        val after = checkNotNull(world.infoAt(pack, group, Int.MAX_VALUE))
        assertTrue(other.id !in after.members)
        assertTrue(after.previous.isEmpty())
    }
}
