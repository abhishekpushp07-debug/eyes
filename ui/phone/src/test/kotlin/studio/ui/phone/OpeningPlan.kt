// Script indices, the bot seed and virtual delays are fixed test inputs.
@file:Suppress("MagicNumber")

package studio.ui.phone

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

/** Build independent expected data locally. Only the six checks and aggregate results leave memory. */
internal class OpeningPlan {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val path = "build/titles/$id"
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$path/title.pack")).getOrNull())
    val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$path/s1/e01.pack")).getOrNull())
    val hosts = title.cast.threads.associate { it.id to it.host }
    val start = World.start(title, pack)
    val events = mutableListOf<Emit.ItemAdded>()
    private val markers = linkedSetOf<Int>()
    val routes = mutableListOf<Int>()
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
                if (events.lastOrNull()?.context != event.context) routes += event.item.seq
                events.add(event)
                val row = event.item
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
                        Input.Choose(block.interaction, 0)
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

    fun minute(through: Int): StoryInstant =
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

    private fun author(
        body: Item.Bubble?,
        fields: Map<String, String>,
    ) = body?.let { line -> title.cast.contacts.find { it.id == line.from } }
        ?: (fields["who"] ?: fields["who2"])?.let(title.cast::resolve)

    private fun message(body: Body?): String? =
        when (body) {
            null -> {
                null
            }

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

    fun expected(seq: Int): Arrival<Ctx> {
        val event = events.single { it.item.seq == seq }
        val ctx = event.context as OpContext.InThread
        val thread = title.cast.threads.single { it.id == ctx.id }
        val item = event.item
        val body = item as? Item.Bubble
        val fields = (item as? Item.Pill)?.event?.fields.orEmpty()
        val author = author(body, fields)
        val sender = if (thread.kind == ThreadKind.GROUP) thread.title else author?.name ?: thread.title
        val text = message(body?.body) ?: fields["label"] ?: fields["text"] ?: thread.title
        val prefix =
            if (thread.kind == ThreadKind.GROUP && author != null) {
                author.name.trim().substringBefore(" ") + ": "
            } else {
                ""
            }
        val preview = prefix + Graphemes.take(text, 80).replace(Regex("[\\r\\n]+"), " ")
        return Arrival(seq.toLong() shl 32, ctx, sender, preview)
    }
}
