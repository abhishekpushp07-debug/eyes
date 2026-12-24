package studio.apps.chat

import studio.apps.chat.thread.ReadTracking
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.ui.phone.RestoredNoticeBridge
import kotlin.test.Test

internal class RestoredBadgeProbeTest {
    private fun episode(id: String): Pair<TitlePack, World> {
        val root = "build/titles/$id"
        val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
        val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e01.pack")).getOrNull())
        val initial = World.start(title, pack)
        if (id == "mini") return title to initial
        var step = Vm.run(pack, initial)
        repeat(4) {
            val input =
                when (val block = step.block) {
                    Block.NeedsSend -> Input.Send
                    is Block.NeedsChoice -> Input.Choose(block.interaction, 0)
                    else -> error("unexpected early stop")
                }
            step = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
        }
        check(step.block != Block.Faulted)
        return title to step.world
    }

    private fun World.incoming(): Map<ThreadId, List<Long>> =
        threads
            .mapValues { (_, state) ->
                state.items
                    .filterIsInstance<Item.Bubble>()
                    .filter { it.from != player }
                    .map { it.seq.toLong() }
            }.filterValues { it.isNotEmpty() }

    @Test
    fun restoringANoticeReusesTheRouteButCountsOnlyOutstandingUniqueReveals() {
        val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
        val (title, world) = episode(id)
        val views = world.incoming().filterValues { it.all { seq -> seq > 0L } }
        val target = views.entries.first { it.value.size >= 2 }
        val thread = target.key
        val rows = target.value
        val owners = title.cast.threads.associate { it.id to it.host }
        val links = ChatLinks(owners) { views[it].orEmpty() }
        val owner = owners.getValue(thread)
        val chat = ChatPlugin.fromManifest(owner, ChatKind.CHAT, title.cast.threads)

        fun restored(plugin: ChatPlugin) =
            RestoredNoticeBridge.roundTrip(
                thread to rows.last(),
                { key, seq -> checkNotNull(links.route(key, seq)).let { it.app to it.stack } },
                { app, route -> app == owner && plugin.route(route) == route },
                { app, route -> if (app == owner) (plugin.route(route) as? ChatRoute.Thread)?.threadId else null },
            )
        val (route, focused) = restored(chat)
        check(route is ChatRoute.Thread && route.at == rows.last() && focused == thread)
        val removed = ChatPlugin(owner, ChatKind.CHAT, owners - thread)
        check(restored(removed) == (null to null))
        val mark = rows[rows.lastIndex - 1]
        val marks = views.mapValues { (key, seqs) -> if (key == thread) mark else seqs.last() }
        val snapshots = views.toList() + (thread to (rows + rows))
        val (counts, badges) = RestoredNoticeBridge.counts(owners, snapshots, marks)
        check(counts[thread] == 1 && badges[owner] == 1 && badges.values.sum() == 1)
        check(chat.badge(counts) == badges[owner])
        val tracking = ReadTracking(thread, rows, rows.filter { it > mark }.toSet(), route.at, false)
        check(tracking.takeHighlight() == rows.last() && tracking.takeHighlight() == null)
        check(tracking.divider?.count == 1 && tracking.divider.first == rows.last())
        val shown = tracking.batch(rows.toSet(), true, 0L).visible
        val next = checkNotNull(RestoredNoticeBridge.dwell(thread, shown, mark))
        check(next == rows.last())
        val cleared = RestoredNoticeBridge.counts(owners, snapshots, marks + (thread to next))
        check(chat.badge(cleared.first) == 0 && cleared.second[owner] == 0)
        check(RestoredNoticeBridge.dwell(thread, shown, next) == null)
    }

    @Test
    fun restoringAnArchiveLinkKeepsTheHighlightWithoutCreatingReadActivity() {
        val (title, world) = episode("mini")
        val entry = checkNotNull(title.seeds).entries.first()
        val owners = title.cast.threads.associate { it.id to it.host }
        val rows =
            world.threads
                .getValue(entry.thread)
                .items
                .map { it.seq.toLong() }
        val link = checkNotNull(ChatLinks(owners) { rows }.route(entry.thread, entry.seq))
        val track = ReadTracking(entry.thread, rows, rows.toSet(), link.route.at, false)
        check(track.takeHighlight() == entry.seq && track.divider == null)
        val displayed = track.batch(rows.toSet(), true, 0L).visible
        check(displayed.isEmpty() && RestoredNoticeBridge.dwell(entry.thread, displayed, Long.MIN_VALUE) == null)
        val (_, badges) = RestoredNoticeBridge.counts(owners, listOf(entry.thread to rows), emptyMap())
        check(badges[link.app] == 0)
    }
}
