package studio.script.compiler

import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import studio.kernel.AssetId
import studio.kernel.PlaceId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.CheckedChoice
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.SceneBinding
import studio.script.compiler.bind.SceneTargetBinding
import studio.script.model.PlaceDef
import studio.script.model.ir.Target.Hotspot

class SceneTargetBindingTest {
    private val ref = SourceRef("sample", 8)
    private val main = AssetId("wide")
    private val detail = AssetId("detail")
    private val place = PlaceDef(PlaceId("room"), "Room", main)
    private val scene = SceneBinding(0, null, place.id, null, "in-hand", "free", "none", ref)
    private val labels = listOf("right", "left", "centre")
    private val picks = labels.map { Hotspot(main, it) }

    private val options = labels.map {
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, it, "", emptyList(), ref)
    }
    private val items = listOf(Item.Note("", false, ref), Item.Choice("?", options, ref))

    private fun bind(
        block: SceneBinding = scene,
        asset: AssetId? = null,
        targets: List<Hotspot> = picks,
        art: Set<AssetId> = emptySet(),
        threads: Map<Int, ThreadId> = emptyMap(),
        declared: List<String> = labels,
        source: List<Item> = items,
    ) = SceneTargetBinding.bind(
        SceneBinding.bind(
            items, mapOf(place.id to place), listOf(block), threads,
        ) { null }.getOrNull()!!.single(),
        source, 1, place, asset, targets, mapOf(main to declared, detail to listOf("right", "top", "bottom")), art, ref,
    )

    @Test fun requireOneTargetPerSourceOptionBeforeMappingRows() {
        for (targets in listOf(emptyList(), picks.drop(1), picks + Hotspot(main, "extra"))) {
            val failure = bind(targets = targets).problemsOrEmpty().single()
            assertEquals("BIND_SCENE_TARGET_COUNT", failure.message)
            assertEquals(ref, failure.ref)
        }
        for (source in listOf(items.take(1), items.reversed())) {
            assertEquals("BIND_SCENE_TARGET_CONTEXT", bind(source = source).problemsOrEmpty().single().message)
        }
    }

    @Test fun missingArtRetainsOptionZeroAndAllRows() {
        val expected = mapOf("right" to 0, "left" to 1, "centre" to 2)
        assertEquals(SceneTargetBinding.Bound(expected, true), bind().getOrNull())
        assertEquals(SceneTargetBinding.Bound(expected, false), bind(art = setOf(main)).getOrNull())
    }

    @Test fun overrideReplacesBothPictureAndRegionTable() {
        assertEquals("BIND_SCENE_HOTSPOT_ASSET", bind(asset = detail).problemsOrEmpty().single().message)
        val close = listOf("right", "top", "bottom").map { Hotspot(detail, it) }
        val result = bind(asset = detail, targets = close, art = setOf(main))
        assertEquals(SceneTargetBinding.Bound(mapOf("right" to 0, "top" to 1, "bottom" to 2), true), result.getOrNull())
        val wrong = bind(asset = detail, targets = labels.map { Hotspot(detail, it) })
        assertEquals("BIND_SCENE_HOTSPOT_REGION", wrong.problemsOrEmpty().single().message)
    }

    @Test fun awayAndReroutedChoicesAreIneligible() {
        assertEquals("BIND_SCENE_AWAY_TARGETS", bind(scene.copy(phone = "away")).problemsOrEmpty().single().message)
        val chat = bind(threads = mapOf(1 to ThreadId("chat")))
        assertEquals("BIND_SCENE_TARGET_CONTEXT", chat.problemsOrEmpty().single().message)
    }

    @Test fun aRegionMustResolveExactlyOnceEvenWithoutPixels() {
        for (table in listOf(labels.drop(1), labels + "right")) {
            assertEquals("BIND_SCENE_HOTSPOT_REGION", bind(declared = table).problemsOrEmpty().single().message)
        }
        assertEquals("BIND_TARGET_SHARED", bind(targets = picks.dropLast(1) + picks.first()).problemsOrEmpty().single().message)
    }

    @Test fun targetsStayWithTheOriginalQuestionAfterReorderingOrReparsing() {
        val first = items[1] as Item.Choice
        val second = first.copy(options = options.reversed(), ref = ref.copy(line = 9))
        val episode = mutableListOf(items.first(), first, second)
        val run = SceneBinding.bind(episode, mapOf(place.id to place), listOf(scene), emptyMap()) {
            null
        }.getOrNull()!!.single()
        fun resolve(index: Int, targets: List<Hotspot>) = SceneTargetBinding.bind(
            run, episode, index, place, null, targets, mapOf(main to labels), emptySet(), ref,
        )

        assertEquals(0, resolve(1, picks).getOrNull()!!.byRegion["right"])
        assertEquals(2, resolve(2, picks.reversed()).getOrNull()!!.byRegion["right"])
        episode[1] = second
        episode[2] = first
        for (index in 1..2) {
            val problem = resolve(index, picks).problemsOrEmpty().single()
            assertEquals("BIND_SCENE_TARGET_CONTEXT", problem.message)
            assertEquals(ref, problem.ref)
        }
        episode[1] = first.copy()
        assertEquals("BIND_SCENE_TARGET_CONTEXT", resolve(1, picks).problemsOrEmpty().single().message)
    }

    private fun question(line: Int) = Item.Choice(
        "?", options.mapIndexed { i, row -> row.copy(ref = ref.copy(line = line + i + 1)) }, ref.copy(line = line),
    )

    @Test fun declarationOrderCannotChangeTheSelectedOption() {
        val first = question(10)
        val second = question(20)
        val episode = listOf(items.first(), first, second)
        val run = SceneBinding.bind(episode, mapOf(place.id to place), listOf(scene), emptyMap()) {
            null
        }.getOrNull()!!.single()
        val rows = first.options.zip(picks) + second.options.zip(picks.reversed())
        for (order in listOf(rows, rows.reversed())) {
            val targets = order.associate { (option, target) -> option.ref to listOf(target) }
            fun resolve(node: Item.Choice) = SceneTargetBinding.bind(
                run, episode, node, place, null, targets, mapOf(main to labels), emptySet(), ref,
            )
            assertEquals(0, resolve(first).getOrNull()!!.byRegion["right"])
            assertEquals(2, resolve(second).getOrNull()!!.byRegion["right"])
            assertEquals("BIND_SCENE_TARGET_CONTEXT", resolve(first.copy()).problemsOrEmpty().single().message)
        }
    }

    @Test fun duplicateSourceKeysCannotBorrowAnOverride() {
        val first = question(10)
        val other = question(20)
        val targets = first.options.zip(picks).associate { (row, target) -> row.ref to listOf(target) }
        for (second in listOf(other.copy(ref = first.ref), other.copy(options = first.options), first)) {
            val episode = listOf(first, second)
            val run = SceneBinding.bind(episode, mapOf(place.id to place), listOf(scene), emptyMap()) {
                null
            }.getOrNull()!!.single()
            val result = SceneTargetBinding.bind(
                run, episode, first, place, null, targets, mapOf(main to labels), emptySet(), ref,
            )
            assertEquals("BIND_SCENE_TARGET_CONTEXT", result.problemsOrEmpty().single().message)
        }
    }

    @Test fun missingOrMultipleTargetsDoNotShiftLaterRows() {
        val first = question(10)
        val episode = listOf(first)
        val run = SceneBinding.bind(episode, mapOf(place.id to place), listOf(scene), emptyMap()) {
            null
        }.getOrNull()!!.single()
        val targets = first.options.zip(picks).associate { (row, target) -> row.ref to listOf(target) }
        val middle = first.options[1].ref
        for (bad in listOf(targets - middle, targets + (middle to picks))) {
            val result = SceneTargetBinding.bind(
                run, episode, first, place, null, bad, mapOf(main to labels), emptySet(), ref,
            )
            assertEquals("BIND_SCENE_TARGET_COUNT", result.problemsOrEmpty().single().message)
        }
    }

    private fun interaction(node: Item.Choice) =
        InteractionBinding(node, null, null, emptyMap(), null, BindingBlock(JsonObject(emptyMap()), ref))

    private fun resolveChecked(
        current: InteractionBinding,
        checked: CheckedChoice,
        source: List<Item> = listOf(current.item),
    ) = SceneTargetBinding.bind(
        SceneBinding.bind(source, mapOf(place.id to place), listOf(scene), emptyMap()) {
            null
        }.getOrNull()!!.single(),
        source, checked, place, null, mapOf(main to labels), emptySet(), ref, current,
    )

    @Test fun staleResolutionCannotFollowAnEqualBindingOnTheSameAst() {
        val old = interaction(question(10))
        val current = old.copy()
        val rows = picks.indices.reversed().associateWith { listOf(picks[it]) }
        val prior = CheckedChoice(old, rows)
        assertEquals(0, resolveChecked(old, prior).getOrNull()!!.byRegion["right"])
        assertEquals("BIND_SCENE_TARGET_CONTEXT", resolveChecked(current, prior).problemsOrEmpty().single().message)
        val fresh = CheckedChoice(current, rows.mapValues { (i, _) -> listOf(picks[2 - i]) })
        assertEquals(2, resolveChecked(current, fresh).getOrNull()!!.byRegion["right"])
    }

    @Test fun checkedRowsRequireTheExactOptionDomain() {
        val current = interaction(question(10))
        val rows = picks.indices.associateWith { listOf(picks[it]) }
        for (bad in listOf(rows - 1, rows + (3 to picks), rows - 0 + (-1 to listOf(picks.first())))) {
            val result = resolveChecked(current, CheckedChoice(current, bad))
            assertEquals("BIND_SCENE_TARGET_COUNT", result.problemsOrEmpty().single().message)
        }
    }

    @Test fun rejectCollidingOptionsBeforeFlattening() {
        val first = question(10)
        val current = interaction(first)
        val checked = CheckedChoice(current, picks.indices.associateWith { listOf(picks[it]) })
        val other = question(20)
        val shared = other.copy(options = other.options.dropLast(1) + first.options.last())
        for (source in listOf(listOf(first, shared), listOf(shared, first))) {
            val result = resolveChecked(current, checked, source)
            assertEquals("BIND_SCENE_TARGET_CONTEXT", result.problemsOrEmpty().single().message)
        }
    }
}
