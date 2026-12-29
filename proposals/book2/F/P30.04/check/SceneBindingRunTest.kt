package check

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.engine.director.SceneRun
import studio.kernel.PlaceId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.SceneBinding
import studio.script.model.AttentionMode
import studio.script.model.PlaceDef

class SceneBindingRunTest {
    @Test fun resolvedBindingsPreserveTheFiveOriginalItemsInBothAttentionModes() {
        val ref = SourceRef("scene", 1)
        val id = PlaceId("hall")
        val places = mapOf(id to PlaceDef(id, "Hall"))
        val items = listOf(
            Item.Event("A", ref), Item.Message("08:00", "x", "B", false, ref), Item.Event("C", ref),
            Item.Message("08:01", "x", "D", false, ref), Item.Event("E", ref),
        )
        val source = items.toList()
        val thread = ThreadId("test")
        for (attention in AttentionMode.entries) {
            val first = SceneBinding(0, 1, id, null, "in-hand", attention.name.lowercase(), "first-beat", ref)
            val second = first.copy(from = 2, to = 4)
            val runs = checkNotNull(
                SceneBinding.bind(items, places, listOf(first, second), emptyMap()) { it.text }.getOrNull(),
            )
            val route = items.indices.map { index ->
                val run = runs.single { index in it.span }
                val binding = run.binding
                SceneRun(
                    binding.place, binding.spot, SceneRun.Phone.IN_HAND, run.title,
                    AttentionMode.valueOf(binding.attention.uppercase()),
                )
            }
            val emitted = mutableListOf<SceneRun.Signal>()
            val shown = mutableListOf<Item>()
            for (index in route.indices) {
                val target = thread.takeIf { items[index] is Item.Message }
                fun step(focus: ThreadId?, pending: Int?) = route[index].step(
                    shown.size, route.getOrNull(index - 1), route.getOrNull(index + 1), target, focus, pending,
                )
                val batch = step(null, null)
                emitted += batch
                val notice = batch.filterIsInstance<SceneRun.Notice>().singleOrNull()
                if (notice != null) emitted += step(notice.thread, notice.seq)
                val reveal = emitted.filterIsInstance<SceneRun.Reveal>().last()
                shown += items[reveal.seq - 1]
            }
            assertEquals(source, shown)
            assertEquals("A", emitted.filterIsInstance<SceneRun.SceneStarts>().single().heading)
            assertEquals(1, emitted.count { it == SceneRun.SceneEnds })
            assertEquals(5, emitted.count { it is SceneRun.Reveal })
            assertEquals(if (attention == AttentionMode.FREE) 2 else 0, emitted.count { it is SceneRun.Banner })
            assertEquals(if (attention == AttentionMode.FOLLOW) 2 else 0, emitted.count { it is SceneRun.Notice })
        }
    }
}
