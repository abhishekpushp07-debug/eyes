package studio.ui.phone

import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.ui.phone.notify.Badges
import studio.ui.phone.notify.ReadDwell
import studio.ui.phone.notify.ThreadReadState
import java.nio.file.Files
import kotlin.test.Test

internal fun replayPack(id: String): Pair<TitlePack, EpisodePack> {
    val title = TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull()
    val pack = PackCodec.V1.decode(Fixtures.bytes("build/titles/$id/s1/e01.pack")).getOrNull()
    return checkNotNull(title) to checkNotNull(pack)
}

internal fun writeCounts(group: String, counts: Map<String, Int>) {
    val root = Fixtures.repoRoot().resolve("build/policy-counters")
    Files.createDirectories(root)
    Files.writeString(root.resolve("$group.tsv"), counts.entries.joinToString("\n", postfix = "\n") { (name, n) -> "$name\t$n" })
}

internal class SeedBadgeProbeTest {
    @Test
    fun realHistoryCannotRaiseUnreadCounts() {
        val (title, pack) = replayPack("mini")
        val world = World.start(title, pack)
        val states = title.cast.threads.map { def ->
            val seqs = world.threads[def.id]?.items.orEmpty().map { it.seq.toLong() }
            ThreadReadState(def.host, def.id, seqs)
        }
        val history = states.sumOf { it.revealed.size }
        check(history > 0)
        val badges = Badges.counts(states)
        val raised = badges.threads.values.sum()
        val marked = states.count {
            val visible = it.revealed.toSet()
            val start = ReadDwell(it.thread).observe(0L, it.thread, visible, Long.MIN_VALUE)
            start.state.observe(300L, it.thread, visible, Long.MIN_VALUE).markThrough != null
        }
        writeCounts("seed-policy", mapOf("seeds" to history, "raised" to raised, "marks" to marked))
        check(raised == 0 && marked == 0) { "history escaped read policy" }
    }
}
