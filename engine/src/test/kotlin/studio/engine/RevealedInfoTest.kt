package studio.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.query.infoAt
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InfoPage
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PinDef
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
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
    fun groupCreationAndChangesUseTheSameIdentitiesInTheVmAndVisibleHistory() {
        val guest = Contact(other.id, "Jo Hall")
        val host = title.cast.contacts.single { it != creator && it != other }
        val app =
            title.cast.threads
                .single { it.id == group }
                .host
        val empty = ThreadDef(group, "Group", ThreadKind.GROUP, "Group", app)
        val cast = Cast(listOf(creator, host, guest), listOf(empty))
        val fields = mapOf("who" to "+91 ••••• ••001 ${host.name}", "members" to "Jo, You")
        val create = SysEvent("group.created", fields)
        val remove = SysEvent("group.removed", mapOf("target" to "you"))
        val exit = SysEvent("group.left", mapOf("who" to "Jo"))
        val names = listOf(create, remove, exit).map { Op.Sys(it, StoryInstant(10)) }
        val pack = EpisodePack(header, listOf(start) + names + stop, infoPages = listOf(info))
        val world = CheckedVm.run(pack, World.start(title.copy(cast = cast), pack)).world

        fun members(seq: Int) = checkNotNull(world.infoAt(pack, group, seq)).members.keys
        assertEquals(setOf(host.id, creator.id, guest.id), members(1))
        assertEquals(setOf(host.id, guest.id), members(2))
        assertEquals(setOf(host.id), members(3))
        assertEquals(members(3), world.threads.getValue(group).members)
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

    @Test
    fun onlyTheDisplayedAutomaticGrantRevealsItsLinkedPage() {
        val pack = linkedPage(GrantMode.AUTO)
        val world = CheckedVm.run(pack, World.start(title, pack)).world
        assertNull(world.infoAt(pack, group, 1))
        assertNull(world.infoAt(pack, group, 2))
        assertEquals(info, world.infoAt(pack, group, 3)?.page)
        assertNull(world.infoAt(pack, group, 2))
    }

    @Test
    fun aManualPinCanBeCollectedFromAnAlreadyVisiblePage() {
        val pack = linkedPage(GrantMode.MANUAL)
        val world = CheckedVm.run(pack, World.start(title, pack)).world
        assertEquals(info, world.infoAt(pack, group, 1)?.page)
    }

    @Test
    fun selectorPublishesOnlyVisibleChangesAndClearsOnRewindOrClose() {
        val pack = linkedPage(GrantMode.AUTO)
        val world = CheckedVm.run(pack, World.start(title, pack)).world

        fun frame(through: Int) =
            SessionState(
                RevealedWorld(world, through, pack),
                DirectorState(revealed = through),
                SessionStatus.PLAYING,
            )
        val states = MutableStateFlow(frame(0))
        VirtualDirector({ _, _ -> states }, { it }).use { time ->
            val seen = mutableListOf<InfoPage?>()
            time.observe(Selectors(states).groupInfo(group)) { seen.add(it?.page) }
            states.value = frame(2)
            states.value = frame(3)
            states.value = frame(3).copy(playback = 1)
            states.value = frame(2)
            states.value = frame(3)
            states.value = frame(3).copy(status = SessionStatus.CLOSED)
            assertEquals(listOf(null, info, null, info, null), seen)
        }
    }

    private fun linkedPage(mode: GrantMode): EpisodePack {
        val pin = PinId("evidence")
        val sequence = listOf(start, Op.Sys(created), Op.Sys(add), Op.Grant(pin, mode), stop)
        return EpisodePack(
            header,
            sequence,
            pins = listOf(PinDef(pin, "Page", "Group")),
            infoPages = listOf(info),
            direction =
                mapOf(
                    "info.${group.value}" to buildJsonObject { put("pin", pin.value) },
                    "pin.3" to buildJsonObject { put("source", "info(${group.value})") },
                ),
        )
    }
}
