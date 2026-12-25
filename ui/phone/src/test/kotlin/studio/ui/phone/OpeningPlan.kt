// Script indices, the bot seed and virtual delays are fixed test inputs.
@file:Suppress("MagicNumber")

package studio.ui.phone

import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContentHash
import studio.kernel.Graphemes
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup

internal data class OpeningRoute(
    val through: Int,
    val source: Int?,
    val row: Arrival<Ctx>,
)

/** Build independent expected data locally. Only the six checks and aggregate results leave memory. */
internal class OpeningPlan {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val path = "build/titles/$id"
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$path/title.pack")).getOrNull())
    val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$path/s1/e01.pack")).getOrNull())
    val hosts = title.cast.threads.associate { it.id to it.host }
    val start = World.start(title, pack)
    private val events = mutableListOf<Emit.ItemAdded>()
    private val markers = linkedSetOf<Int>()
    val routes = mutableListOf<OpeningRoute>()
    var journal = Journal()
    val world: ContentHash
    val stop get() = markers.last()
    val first get() = checkNotNull(events.firstNotNullOfOrNull { it.item.at })

    init {
        var step = Vm.run(pack, start)
        val groups =
            title.cast.threads
                .filter { it.kind == ThreadKind.GROUP }
                .map { OpContext.InThread(it.id) }
                .toSet()
        val joined = linkedSetOf<Ctx>()
        while (true) {
            for (event in step.emits.filterIsInstance<Emit.ItemAdded>()) {
                val row = event.item
                if (routes.lastOrNull()?.row?.context != event.context) {
                    routes += OpeningRoute(row.seq - 1, row.seq, expected(event))
                }
                events.add(event)
                val firstGroup = event.context in groups && joined.add(event.context) && joined.size == 1
                val secondGroup =
                    row is Item.Pill && row.event.kind == "group.created" &&
                        joined.elementAtOrNull(1) == event.context
                if (markers.isEmpty() || firstGroup || secondGroup) {
                    markers += row.seq
                }
                if (markers.size == 3) break
            }
            if (markers.size == 3) break
            check(journal.inputs.size < 30)
            val input =
                when (val block = step.block) {
                    Block.NeedsSend -> {
                        Input.Send
                    }

                    is Block.NeedsChoice -> {
                        val index = block.interaction
                        firstChoice(checkNotNull(step.world.interactionView(pack, index)).context, index)
                    }

                    else -> {
                        error(
                            "Unexpected interaction at opening marker ${markers.size}",
                        )
                    }
                }
            step = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
            journal = journal.append(input)
        }
        val replay = Replayer.replay(pack, start, journal)
        check(replay is ReplayResult.Finished)
        world = ContentHash(WorldHash.of(replay.step.world))
        check(world == ContentHash(WorldHash.of(step.world)))
        check(first.clock.format() == "06:00")
    }

    /** A question can change chats before the first item there. Only its destination is public. */
    private fun firstChoice(
        context: Ctx,
        index: Int,
    ): Input.Choose {
        if (context != routes.lastOrNull()?.row?.context && context is OpContext.InThread) {
            val through = events.last().item.seq
            val key = (through.toLong() shl Int.SIZE_BITS) + Int.MAX_VALUE
            val thread = title.cast.threads.single { it.id == context.id }
            routes += OpeningRoute(through, null, Arrival(key, context, thread.title, "", yourTurn = true))
        }
        return Input.Choose(index, 0)
    }

    fun checkpoint(
        index: Int,
        wentHome: Boolean,
        marks: Map<ThreadId, Int>,
    ): OpeningCheckpoint<Ctx> {
        val route = routes[index]
        val onLock = index == 0
        val locked = if (onLock) listOf(NoticeGroup(route.row, 1)) else emptyList()
        val prior = routes.getOrNull(index - 1)
        val focus = if (wentHome) null else prior?.row?.context
        return OpeningCheckpoint(
            focus,
            locked,
            route.row.takeUnless { onLock || route.source == null },
            unread(route.through, marks),
            minute(route.through).clock,
        )
    }

    private fun minute(through: Int): StoryInstant =
        events.lastOrNull { it.item.seq <= through && it.item.at != null }?.item?.at ?: first

    fun unread(
        through: Int,
        marks: Map<ThreadId, Int>,
    ): Map<ThreadId, Int> =
        events
            .mapNotNull { event ->
                val thread = (event.context as? OpContext.InThread)?.id ?: return@mapNotNull null
                val row = event.item as? Item.Bubble ?: return@mapNotNull null
                thread.takeIf {
                    row.seq <= through && row.seq > (marks[thread] ?: 0) && row.from != start.player
                }
            }.groupingBy { it }
            .eachCount()

    // The opening has two membership announcements. Derive them without the notice or pill formatter.
    private fun membership(item: Item.Pill): String {
        val fields = item.event.fields
        val (speaker, key) =
            when (item.event.kind) {
                "group.added" -> {
                    check(fields.getValue("target").equals("you", ignoreCase = true))
                    val alias = fields.getValue("actor").trimStart { it.isDigit() || it in "+•* " }
                    alias to LexKeys.CHAT_MEMBER_ADDED_YOU
                }

                "group.created" -> {
                    fields.getValue("who") to LexKeys.CHAT_MEMBER_CREATED
                }

                else -> {
                    error("Unexpected opening announcement")
                }
            }
        val actor = checkNotNull(title.cast.resolve(speaker)).name
        return (title.lexicon[key] ?: Lexicons.defaults.text(key)).replace("{actor}", actor)
    }

    private fun message(body: Body): String =
        when (body) {
            is Body.Text -> {
                body.text
            }

            is Body.Media -> {
                check(body.kind == "photo")
                title.lexicon[LexKeys.NOTICE_PHOTO] ?: Lexicons.defaults.text(LexKeys.NOTICE_PHOTO)
            }

            else -> {
                error("Unexpected opening preview type")
            }
        }

    private fun expected(event: Emit.ItemAdded): Arrival<Ctx> {
        val ctx = event.context as OpContext.InThread
        val thread = title.cast.threads.single { it.id == ctx.id }
        val item = event.item
        val body = item as? Item.Bubble
        val author = body?.let { line -> title.cast.contacts.single { it.id == line.from } }
        val sender = if (thread.kind == ThreadKind.GROUP) thread.title else author?.name ?: thread.title
        val text = if (item is Item.Pill) membership(item) else message(checkNotNull(body).body)
        val prefix =
            if (thread.kind == ThreadKind.GROUP && author != null) {
                author.name.trim().substringBefore(" ") + ": "
            } else {
                ""
            }
        val preview = prefix + Graphemes.take(text, 80).replace(Regex("[\\r\\n]+"), " ")
        return Arrival(item.seq.toLong() shl Int.SIZE_BITS, ctx, sender, preview)
    }
}
