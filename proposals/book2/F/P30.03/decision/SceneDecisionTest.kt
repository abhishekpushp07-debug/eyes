package studio.script.compiler

import java.nio.file.Files
import kotlin.test.*
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.*
import studio.script.compiler.CompileOptions
import studio.engine.vm.*
import studio.engine.world.World
import studio.script.model.pack.TitlePack
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.SceneEdition
import studio.script.compiler.bind.bindSceneBatch
import studio.script.compiler.bind.sceneInventory
import studio.script.compiler.bind.SceneBinding
import studio.script.compiler.bind.bindVerified
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.*
import studio.script.model.*
import studio.script.model.ir.*
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec

class SceneDecisionTest {
    @get:Rule val folder = TemporaryFolder()

    private fun source(reverse: Boolean, toolAt: String): TitleSource {
        val root = folder.newFolder().toPath()
        val dir = Files.createDirectories(root.resolve("seasons/test"))
        val entry = EpisodeRef(EpisodeId("e1"), 1, "probe.story")
        val season = SeasonDef(SeasonId("test"), "Test", listOf(entry))
        val manifest = TitleManifest(TitleId("sample"), "Sample", 1, 1, seasons = listOf(season),
            eventPatterns = listOf(EventPatternDef("cue", "Cue (?<thread>Room)")))
        val thread = ThreadDef(ThreadId("room"), "Room", ThreadKind.GROUP, "Room", manifest.apps.first().id)
        val cast = Cast(listOf(Contact(ContactId("self"), "Self", kind = ContactKind.ME)), listOf(thread))
        val script = """
            = EP 1 | Sample | 2 Jan 2027 | Test
            + P01 | Frame | Picture
            ? Choose
            - [ok] A
            - [ok] B
            - [ok] C

            * Cue Room
            ? Inspect
            - [ok] A
            - [ok] B
            - [ok] C

            ! Done
        """.trimIndent()
        Files.writeString(dir.resolve(entry.file), script)
        Files.writeString(dir.resolve("e1.bind.toml"), buildString {
            appendLine("[[art]]\nat='pin(P01)'\nassets=['wide']")
            for ((i, region) in regions.withIndex()) {
                appendLine("[[art.regions]]\nid='$region'\ncoords=[0.$i,0.1,0.08,0.2]")
            }
            for (at in listOf("Choose", "Inspect")) {
                appendLine("[[choice]]\nat='$at'\nroute='scene'")
                if (at == toolAt) appendLine("present='tool'\ntool='focus'")
                for (i in 2 downTo 0) {
                    val region = regions[if (at == "Inspect" && reverse) 2 - i else i]
                    appendLine("[[choice.option]]\nat='${"ABC"[i]}'\ntargets=['hotspot(wide,$region)']")
                }
            }
        })
        return TitleSource(root, manifest, cast, emptyMap(), TitleWalker.files(root))
    }
    private val regions = listOf("red", "blue", "grey")
    private val place = PlaceDef(PlaceId("room"), "Room", AssetId("wide"))
    private fun disk(toolAt: String = "Inspect", cue: Boolean = false): TitleSource {
        val input = source(false, toolAt)
        val root = input.titleDir
        if (!cue) {
            val file = root.resolve("seasons/test/probe.story")
            Files.writeString(file, Files.readString(file).replace("* Cue Room", "* Cue Room · Second"))
        }
        Files.writeString(root.resolve("title.toml"), """
            id='sample'
            name='Sample'
            version=1
            engineApi=1
            [[seasons]]
            id='test'
            name='Test'
            [[seasons.episodes]]
            id='e1'
            number=1
            file='probe.story'
            [[eventPatterns]]
            kind='cue'
            pattern='Cue (?<thread>Room)'
        """.trimIndent())
        Files.writeString(root.resolve("cast.toml"), """
            [[contacts]]
            id='self'
            name='Self'
            kind='ME'
            [[threads]]
            id='room'
            written='Room'
            kind='GROUP'
            title='Room'
            host='${input.manifest.apps.first().id.value}'
        """.trimIndent())
        return ManifestReader.read(root).flatMap(ManifestRules::validate).checked()
    }


    private inner class Build(reverse: Boolean, toolAt: String = "Inspect") {
        val input = source(reverse, toolAt)
        val result = Emitter.prepare(input, CompileOptions())
        val tree = result.seasons.single().tree
        val episode = tree.episodes.single()
        val pack = PackCodec.V1.decode(result.compilation.packs.single()).checked()
        val title = TitlePack.decode(result.files.getValue("title.pack")).checked()

        fun bind(mode: String, decoded: EpisodePack = pack): Outcome<List<SceneBinding.Run>> {
            val fields = mapOf("from" to "event(\"Cue Room\")", "to" to "Inspect", "phone" to mode,
                "heading" to "none", "attention" to "free", "place" to "room")
            val scene = SceneBinding.decode(episode.ast!!.items, fields, SourceRef("probe", 1),
                Anchors(tree, episode)::at).checked()
            return listOf(scene).bindVerified(input, tree, episode, decoded, mapOf(place.id to place),
                emptyMap()) { error("no heading") }
        }

        fun openTool(): Step {
            assertEquals(setOf(3), bind("in-hand").checked().single().choices.keys)
            val first = Vm.run(pack, World.start(title, pack))
            assertEquals(Block.NeedsChoice(0), first.block)
            val card = Input.Choose(0, 1)
            val second = Vm.apply(pack, first.world, card).checked()
            assertEquals(listOf<Input>(card), Journal().append(card, first.world, second).inputs.toList())
            assertEquals(setOf(1), second.world.pending.attempt(0).tried.toSet())
            assertEquals(Block.NeedsChoice(1), second.block)
            assertEquals(Op.Ask(1), pack.ops[second.world.cursor.pc])
            return second
        }
    }

    private fun <T> Outcome<T>.checked(): T = getOrNull() ?: error(problemsOrEmpty())
    private val tap = Input.Submit(1, Target.Hotspot(AssetId("wide"), "red"))

    @Test fun sameSubmitResolvesDifferentOptions() {
        for ((reverse, expected) in listOf(false to 0, true to 2)) {
            val build = Build(reverse)
            val before = build.openTool().world
            val after = Vm.apply(build.pack, before, tap).checked()
            assertEquals(Block.Ended, after.block)
            assertEquals(listOf<Input>(tap), Journal().append(tap, before, after).inputs.toList())
            assertTrue(before.pending.attempt(1).tried.isEmpty())
            assertEquals(setOf(expected), after.world.pending.attempt(1).tried.toSet())
            assertTrue(after.emits.none { it is Emit.ToolMiss })
            assertNull(Vm.apply(build.pack, after.world, tap).getOrNull())
        }
    }

    @Test fun acceptedMissDoesNotProveSelection() {
        val build = Build(false)
        val before = build.openTool().world
        val miss = Input.Submit(1, Target.Hotspot(AssetId("wide"), "outside"))
        val after = Vm.apply(build.pack, before, miss).checked()
        assertEquals(listOf<Input>(miss), Journal().append(miss, before, after).inputs.toList())
        assertEquals(Block.NeedsChoice(1), after.block)
        assertTrue(after.world.pending.attempt(1).tried.isEmpty())
        assertEquals(1, after.world.pending.attempt(1).misses)
        assertEquals(1, after.emits.filterIsInstance<Emit.ToolMiss>().size)
    }

    @Test fun movingToolOnlyInBindingChangesAwayEligibility() {
        val first = Build(false, "Choose")
        val second = Build(false)
        assertEquals(2..3, first.bind("away").checked().single().span)
        assertEquals("BIND_SCENE_AWAY_TOOL", second.bind("away").problemsOrEmpty().single().message)
        assertEquals("BIND_SCENE_TOOL_MAP", second.bind("away", first.pack).problemsOrEmpty().single().message)
    }

    @Test fun replacingBindingAtSamePathInvalidatesOldAwayPermission() {
        val old = disk("Choose")
        val file = old.bindings.single()
        val pack = emitted(old)
        fun current(decoded: EpisodePack) = bindSceneBatch(
            old.titleDir, sceneInventory(old.titleDir), CompileOptions(), decoded,
            listOf(noHeading()), mapOf(place.id to place), emptyMap()
        ) { error("no heading requested") }
        assertEquals(2..3, current(pack).checked().single().span)
        Files.write(file, Files.readAllBytes(source(false, "Inspect").bindings.single()))
        assertEquals("BIND_SCENE_STALE_INPUT", current(pack).problemsOrEmpty().single().message)
        assertEquals("BIND_SCENE_AWAY_TOOL", current(emitted(old)).problemsOrEmpty().single().message)
    }

    private fun emitted(input: TitleSource): EpisodePack =
        PackCodec.V1.decode(Emitter.prepare(input, CompileOptions()).compilation.packs.single()).checked()

    private fun row(phone: String) = SourceRef("probe", 1) to mapOf(
        "from" to "event(\"Cue Room\")", "to" to "Inspect", "phone" to phone,
        "heading" to "first-beat", "attention" to "free", "place" to "room",
    )

    @Test fun samePathsAndSameEpisodeBytesDoNotAuthorizeChangedInputs() {
        val input = disk()
        val root = input.titleDir
        val pins = sceneInventory(root)
        val pack = emitted(input)
        var calls = 0
        fun batch() = bindSceneBatch(root, pins, CompileOptions(), pack, listOf(row("in-hand")),
            mapOf(place.id to place), emptyMap()) { calls++ }
        for (name in listOf("title.toml", "cast.toml")) {
            val file = root.resolve(name)
            val original = Files.readString(file)
            Files.writeString(file, original + "\n# change")
            assertEquals("BIND_SCENE_STALE_INPUT", batch().problemsOrEmpty().single().message)
            Files.writeString(file, original)
        }
        assertEquals(0, calls)
        assertEquals(2..3, batch().checked().single().span)
        assertEquals(1, calls)
    }

    @Test fun batchRejectsOverlapAndChangesDuringHeadingLookup() {
        val input = disk()
        val root = input.titleDir
        val pins = sceneInventory(root)
        val pack = emitted(input)
        val original = row("in-hand")
        val fields = original.second.toMutableMap()
        val row = original.first to fields
        fun batch(count: Int, lookup: () -> Unit) = bindSceneBatch(
            root, pins, CompileOptions(), pack, List(count) { row }, mapOf(place.id to place), emptyMap()
        ) { lookup() }
        assertEquals("BIND_SCENE_OVERLAP", batch(2) {}.problemsOrEmpty().single().message)
        fields["to"] = "Absent"
        assertNull(batch(1) { error("unexpected heading") }.getOrNull())
        fields["to"] = "Inspect"
        val retargeted = batch(1) {
            fields["phone"] = "away"
        }
        assertEquals("BIND_SCENE_STALE_INPUT", retargeted.problemsOrEmpty().single().message)
        fields["phone"] = "in-hand"
        val changed = batch(1) {
            Files.writeString(root.resolve("files.toml"), "# added")
        }
        assertEquals("BIND_SCENE_STALE_INPUT", changed.problemsOrEmpty().single().message)
    }

    private fun noHeading() = row("away").let { (at, fields) -> at to (fields + ("heading" to "none")) }

    @Test fun aSystemCueDoesNotSupplyNarration() {
        val a = Selection(cue = true)
        val outcome = a.edition.bind(a.root, "A", a.options, a.pack, a.fields, a.places, emptyMap())
        assertEquals("BIND_SCENE_BEAT", outcome.problemsOrEmpty().single().message)
        val rows = listOf(noHeading())
        val edition = SceneEdition("A", sceneInventory(a.root), a.options, a.pack, rows, a.places, emptyMap())
        val run = edition.bind(a.root, "A", a.options, a.pack, rows, a.places, emptyMap()) {
            error("no heading requested")
        }.checked().single()
        assertNull(run.title)
        assertEquals(mapOf<Int, ThreadId?>(3 to null), run.choices)
    }

    private inner class Selection(val count: Int = 1, cue: Boolean = false) {
        val source = disk("Choose", cue)
        val root = source.titleDir
        val pack = emitted(source)
        val options = CompileOptions()
        val fields = List(count) { row("away") }
        val places = mapOf(place.id to place)
        val edition = SceneEdition("A", sceneInventory(root), options, pack, fields, places, emptyMap())

        fun bind(lookup: () -> Unit = {}) =
            edition.bind(root, "A", options, pack, fields, places, emptyMap()) { lookup() }
    }

    @Test fun approvedSnapshotKeepsTheOriginalAwayDecisionAcrossAReplacement() {
        val a = Selection()
        val file = a.source.bindings.single()
        val original = Files.readAllBytes(file)
        val replacement = Files.readAllBytes(disk("Inspect").bindings.single())
        assertFalse(original.contentEquals(replacement))
        val result = a.bind {
            Files.write(file, replacement)
            try {
                // A second reader sees B and must reject it. The first reader finishes against A.
                assertNull(a.bind { error("unapproved heading") }.getOrNull())
            } finally {
                Files.write(file, original)
            }
        }
        val run = result.checked().single()
        assertEquals(2..3, run.span)
        assertEquals("Cue Room", run.title)
        // Keep B installed past return. Rereading the live directory at exit would lose A.
        assertEquals(2..3, a.bind {
            Files.write(file, replacement)
        }.checked().single().span)
        assertNull(a.bind().getOrNull())
        assertEquals("BIND_SCENE_OVERLAP", Selection(2).bind().problemsOrEmpty().single().message)
    }

    @Test fun incompleteExtraAndLinkedInputsNeverReachHeadingResolution() {
        val a = Selection()
        val file = a.root.resolve("cast.toml")
        val saved = Files.move(file, folder.root.toPath().resolve("saved"))
        fun rejected() = assertNull(a.bind { error("unexpected heading") }.getOrNull())
        rejected()
        Files.createSymbolicLink(file, saved)
        rejected()
        Files.delete(file)
        Files.move(saved, file)
        val extra = Files.createFile(a.root.resolve("unexpected"))
        rejected()
        Files.delete(extra)
        val dir = Files.createDirectory(a.root.resolve("unused"))
        rejected()
        Files.delete(dir)
        assertEquals(2..3, a.bind().checked().single().span)
    }

    @Test fun equalPacksDoNotAuthorizeAnotherSelectionOrScene() {
        val a = Selection()
        val stale = listOf(row("away").let { (at, fields) -> at to (fields + ("attention" to "follow")) })
        fun denied(id: String, rows: List<Pair<SourceRef, Map<String, String?>>>, routes: Map<Int, ThreadId>) =
            assertNull(a.edition.bind(a.root, id, a.options, a.pack, rows, a.places, routes) {
                error("unexpected heading")
            }.getOrNull())
        denied("B", a.fields, emptyMap())
        denied("A", stale, emptyMap())
        denied("A", a.fields, mapOf(3 to ThreadId("room")))
        val wrong = mapOf(3 to ThreadId("room"))
        val conflict = SceneEdition("A", sceneInventory(a.root), a.options, a.pack, a.fields, a.places, wrong)
        val result = conflict.bind(a.root, "A", a.options, a.pack, a.fields, a.places, wrong)
        assertEquals("BIND_SCENE_TOOL_MAP", result.problemsOrEmpty().single().message)
    }

    @Test fun skipSystemCueAndReadOnlyTheFirstEmittedBeat() {
        val root = disk("Choose", cue = true).titleDir
        val file = root.resolve("seasons/test/probe.story")
        val first = "Before \"one · two\""
        Files.writeString(file, Files.readString(file).replace("* Cue Room", "* Cue Room\n* $first · After"))
        val pack = emitted(ManifestReader.read(root).checked())
        assertEquals(listOf(first, "After"), pack.ops.filterIsInstance<Op.Narrate>().single().beats)
        val fields = listOf(row("away"))
        val places = mapOf(place.id to place)
        val edition = SceneEdition("A", sceneInventory(root), CompileOptions(), pack, fields, places, emptyMap())
        val run = edition.bind(root, "A", CompileOptions(), pack, fields, places, emptyMap()).checked().single()
        assertEquals(first, run.title)
        assertEquals(2..4, run.span)
    }

    @Test fun approvedButIgnoredFilesCannotEnterTheCompilerEdition() {
        val a = Selection()
        val pins = sceneInventory(a.root)
        for (name in listOf(".extra", "unlisted.dat")) {
            val path = Files.createFile(a.root.resolve(name))
            assertEquals(pins, sceneInventory(a.root))
            val complete = pins + (name to "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
            val edition = SceneEdition("A", complete, a.options, a.pack, a.fields, a.places, emptyMap())
            val result = edition.bind(a.root, "A", a.options, a.pack, a.fields, a.places, emptyMap()) {
                error("unexpected heading")
            }
            assertEquals("BIND_SCENE_STALE_INPUT", result.problemsOrEmpty().single().message)
            Files.delete(path)
        }
        assertEquals("Cue Room", a.bind().checked().single().title)
    }

    @Test fun aThreadReplyCannotRecordABubbleDuringAway() {
        val root = disk("Choose").titleDir
        val dir = root.resolve("seasons/test")
        val file = dir.resolve("probe.story")
        val binding = dir.resolve("e1.bind.toml")
        Files.writeString(binding, Files.readString(binding).replace("at='Inspect'\nroute='scene'", "at='Inspect'\nroute='thread(room)'"))
        val plain = Files.readString(file).replace("! Done", "@ Room\n! Done")
        fun check(spoken: Boolean) {
            Files.writeString(file, if (spoken) plain.replace("? Inspect\n- [ok] A", "? Inspect\n- [ok] A: \"Ready\"") else plain)
            val prepared = Emitter.prepare(ManifestReader.read(root).checked(), CompileOptions())
            val pack = PackCodec.V1.decode(prepared.compilation.packs.single()).checked()
            val title = TitlePack.decode(prepared.files.getValue("title.pack")).checked()
            val room = ThreadId("room")
            val routes = mapOf(3 to room)
            val places = mapOf(place.id to place)
            fun bind(mode: String): Outcome<List<SceneBinding.Run>> {
                val fields = listOf(row(mode))
                val edition = SceneEdition("A", sceneInventory(root), CompileOptions(), pack, fields, places, routes)
                return edition.bind(root, "A", CompileOptions(), pack, fields, places, routes)
            }
            assertEquals(routes, bind("in-hand").checked().single().choices)
            val initial = Vm.run(pack, World.start(title, pack))
            val before = Vm.apply(pack, initial.world, Input.Submit(0, Target.Hotspot(AssetId("wide"), "red"))).checked()
            assertEquals(Block.NeedsChoice(1), before.block)
            val after = Vm.apply(pack, before.world, Input.Choose(1, 0)).checked()
            fun bubbles(world: World) = world.threads[room]?.items?.count { it is studio.engine.world.Item.Bubble } ?: 0
            assertEquals(if (spoken) 1 else 0, bubbles(after.world) - bubbles(before.world))
            if (spoken) assertEquals("BIND_SCENE_AWAY_HAS_MESSAGE", bind("away").problemsOrEmpty().single().message)
            else assertEquals(routes, bind("away").checked().single().choices)
        }
        check(false)
        check(true)
    }
}
