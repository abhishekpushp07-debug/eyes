package studio.script.compiler

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.CheckedChoice
import studio.script.compiler.bind.ClockBinding
import studio.script.compiler.bind.DocBinding
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.FileLink
import studio.script.compiler.bind.InfoPages
import studio.script.compiler.bind.OptionBinding
import studio.script.compiler.bind.TargetBinding
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.lower.Lowering
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.assertContains

/** Keep failures about binding codes and avoid recording any story text. */
internal class ClockBindingTest {
    private var mark = OptionResult.RIGHT

    @Test
    fun realPageAndThreeListOptionsReachTheLoweredEpisode() {
        val pages = InfoPages.forEpisode(source.cast, tree, episode).checked()
        val pack =
            Lowering
                .lower(source, tree, episode)
                .checked()
                .pack
                .withInfoPages(pages.values)
        check(pack.infoPages.single { it.thread == thread } == pages.getValue(thread))
        val expected = JsonPrimitive("info(${thread.value})")
        val pc = pack.ops.indices.single { pack.direction["choice.$it"]?.get("artifact") == expected }
        val metadata = pack.direction.getValue("choice.$pc")
        check(metadata["clockDeduction"] == JsonPrimitive(true))
        check(metadata["clockRows"] == JsonPrimitive(false))
        check(metadata["clockIntervals"] == JsonPrimitive(false))
        check("at" !in metadata && "option" !in metadata)
        val interaction = pack.interactions[(pack.ops[pc] as Op.Ask).interaction]
        check(interaction.present == Presentation.TOOL && interaction.tool == "clock")
        check(interaction.options.size == COUNT)
        interaction.options.forEachIndexed { index, option -> check(option.targets == listOf(Target.Pick(index))) }
    }

    @Test
    fun absentRowFailsAtTheChoice() {
        val problem = resolve(FIRST to "info(${thread.value},event-0)").problemsOrEmpty().single()
        check(problem.code == ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT)
        check(problem.ref == clock.block.ref)
    }

    @Test
    fun mixedQuestionKeepsBothAuthoredRowAndListAlternatives() {
        val bound = resolve(FIRST to created).checked()
        check(bound.targets.getValue(FIRST) == listOf(InfoTarget(thread, "created")))
        check(bound.targets.getValue(NEXT) == listOf(Target.Pick(NEXT)))
        check(bound.choice.block["clockRows"] == "true")
        check(bound.choice.block["clockDeduction"] == "false")
    }

    @Test
    fun twoOptionsCannotClaimTheSameRow() {
        val problem = resolve(FIRST to created, NEXT to created).problemsOrEmpty().single()
        check(problem.code == ProblemCode.BIND_TARGET_SHARED)
    }

    @Test
    fun crossingMidnightNeedsTwoDistinctSelectablePointsInOrder() {
        val rows = stamps("2 Jan 2020 · 00:15")
        val bound = resolve(FIRST to RANGE, documents = rows).checked()
        check(bound.choice.block["clockIntervals"] == "true")
        check(bound.choice.block["clockRows"] == "false")
        check(bound.targets.getValue(FIRST).single() is Target.Time)
        for (invalid in listOf("time(00:05,23:55)", "time(23:55,23:55)", "time(23:55,00:10)")) {
            resolve(FIRST to invalid, documents = rows).outside()
        }
    }

    /** Two came and went at the same minutes of one night. These are the same hours, and no book of two nights. */
    @Test
    fun theHoursOfTwoMembersAreOneAnswer() {
        val rows = stamps("2 Jan 2020 · 00:15", "2 Jan 2020 · 00:15")
        resolve(FIRST to "time(00:05,00:15)", documents = rows).checked()
    }

    @Test
    fun oneDaySpanCannotBeEncodedByMinuteOfDay() {
        resolve(FIRST to RANGE, documents = stamps("2 Jan 2020 · 23:55")).outside()
    }

    @Test
    fun pinSelectionRequiresAUniqueDeclaredSubset() {
        val ids =
            tree.pins.pins.keys
                .iterator()
        val selected = ids.next()
        val other = ids.next()
        val reference = "pins(${selected.value})"
        val result = resolve(FIRST to "pin(${selected.value})", artifact = reference).checked()
        check(result.targets.getValue(FIRST).single() == Target.Pin(selected))
        resolve(FIRST to "pin(${other.value})", artifact = reference).outside()
        resolve(artifact = "pins(${selected.value},${selected.value})").outside()
    }

    @Test
    fun documentLinesBelongToOneFileAndStayInBounds() {
        val files = directory.files.filter { it.link.key == "doc" }
        val entry = files.first()
        val reference = "doc(${entry.id.value})"
        val doc =
            episode.bindings.overrides.documents
                .single { it.kind == "doc" && it.id == entry.link.value }
        val last = doc.block.strings("pages").sumOf { it.lines().size }
        val line = resolve(FIRST to "line(${entry.id.value},$last)", artifact = reference).checked()
        check(line.targets.getValue(FIRST).single() == Target.Line(entry.id, last))
        resolve(FIRST to "line(${entry.id.value},${last.inc()})", artifact = reference).outside()
        resolve(FIRST to "line(${files.last().id.value},1)", artifact = reference).outside()
        resolve(artifact = "log(${entry.id.value})").outside()
    }

    @Test
    fun aRegisterThatRunsPastMidnightKeepsItsOrder() {
        val night = register("22:00", "23:00", "00:00", "01:00")
        night("time(23:00,00:00)").checked()
        night("time(22:00,01:00)").checked()
        night("time(01:00,22:00)").outside()
    }

    /** A book of two nights. Whoever points at the empty hour of the wrong night would be told that he has found it. */
    @Test
    fun theSameTwoHoursOnTwoNightsAreNoAnswer() {
        val book = register("22:00", "23:00", "22:00", "23:00", "04:00")
        book("time(23:00,04:00)").checked()
        book("time(22:00,23:00)").outside()
        val message = book("time(22:00,23:00)").problemsOrEmpty().single().message
        assertContains(message, "rows 1 to 2 and rows 3 to 4")
    }

    /** Whoever is half right is told so, and on one of the two nights he is not. */
    @Test
    fun onlyAWrongAnswerMayStandOnBothNights() =
        OptionResult.entries.forEach {
            mark = it
            val answer = register("22:00", "23:00", "22:00", "23:00", "04:00")("time(22:00,23:00)")
            if (it == OptionResult.WRONG) answer.checked() else answer.outside()
        }

    @Test
    fun aLabelOfTwoDaysIsClearOnlyBetweenTwoRowsUnderEachOther() {
        val label = register("20:00", "08:00", "21:00", "09:30")
        label("time(21:00,09:30)").checked()
        label("time(08:00,09:30)").outside()
    }

    private fun register(vararg times: String): (String) -> Outcome<CheckedChoice> {
        val sample = directory.files.first().copy(link = FileLink("log", "sample"))
        val files = FileDeclarations(directory.folders, listOf(sample), checkNotNull(source.fileManifest.getOrNull()))
        val rows =
            times.map { time ->
                buildJsonObject {
                    put("time", time)
                    put("text", "sample")
                }
            }
        val data =
            buildJsonObject {
                put("id", "sample")
                put("rows", JsonArray(rows))
            }
        val logs =
            listOf(DocBinding.read(Anchors(tree, episode, files), "log", BindingBlock(data, clock.block.ref)).checked())
        return { resolve(FIRST to it, artifact = "log(${sample.id.value})", documents = logs, files = files) }
    }

    @Test
    fun syntheticLogSupportsListedTimesAndNeverAliasesDocumentLines() {
        val submit = register("08:05", "08:25")
        check(submit("time(08:05,08:25)").checked().choice.block["clockIntervals"] == "true")
        submit("time(08:05,09:05)").outside()
        submit("line(${sample.id.value},1)").outside()
        val row = submit("row(${sample.id.value},1)").checked()
        check(row.targets.getValue(FIRST).single() == LogRowTarget(sample.id, E1))
        submit("row(${sample.id.value},3)").outside()
        submit("row(${sample.id.value},0)").outside()
    }

    @Test
    fun aRegisterRunsOverMidnight() {
        val night = register("22:00", "23:00", "00:00", "01:00")
        for (stretch in listOf("time(22:00,23:00)", "time(23:00,00:00)", "time(23:00,01:00)")) {
            check(night(stretch).checked().choice.block["clockIntervals"] == "true") { stretch }
        }
        night("time(00:00,23:00)").outside()
        night("time(01:00,02:00)").outside()
    }

    /** A label on a bag runs over weeks. Two lines under each other still have one meaning, two far ones have not. */
    @Test
    fun onALongPageOnlyNeighboursAreAStretch() {
        val label = register("09:10", "18:40", "09:10", "07:30")
        for (stretch in listOf("time(09:10,18:40)", "time(18:40,09:10)", "time(09:10,07:30)")) label(stretch).checked()
        label("time(18:40,07:30)").outside()
    }

    private fun Outcome<CheckedChoice>.outside() {
        check(problemsOrEmpty().single().code == ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT)
    }

    private fun stamps(vararg ends: String): List<DocBinding> {
        val stamps =
            ends.mapIndexed { index, end ->
                buildJsonObject {
                    put("row", "interval$index")
                    put("member", "sample$index")
                    put("added", "2 Jan 2020 · 00:05")
                    put("removed", end)
                }
            }
        val info =
            buildJsonObject {
                put("thread", thread.value)
                put("createdBy", "sample")
                put("createdOn", "1 Jan 2020 · 23:55")
                put("pastMembers", JsonArray(stamps))
            }
        val anchors = Anchors(tree, episode, directory)
        return listOf(DocBinding.read(anchors, "info", BindingBlock(info, clock.block.ref)).checked())
    }

    private fun resolve(
        vararg entries: Pair<Int, String>,
        artifact: String = checkNotNull(clock.block["artifact"]),
        documents: List<DocBinding> = episode.bindings.overrides.documents,
        files: FileDeclarations = directory,
    ): Outcome<CheckedChoice> {
        val options = entries.associate { (index, raw) -> index to OptionBinding(false, null, listOf(raw)) }
        val fields = clock.block.data + ("artifact" to JsonPrimitive(artifact))
        val item = clock.item.copy(options = clock.item.options.map { it.copy(result = mark) })
        val choice = clock.copy(item, options = options, block = BindingBlock(JsonObject(fields), clock.block.ref))
        val anchors = Anchors(tree, episode, files)
        val parser = TargetBinding(anchors, file)
        return ClockBinding(anchors, documents).resolve(choice, parser)
    }

    private companion object {
        const val E1 = 1
        const val FIRST = 0
        const val NEXT = 1
        const val COUNT = 3
        const val RANGE = "time(23:55,00:05)"
        val source by lazy {
            val title = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
            ManifestReader.read(Fixtures.repoRoot().resolve("titles/$title")).checked()
        }
        val tree by lazy {
            val bound = Binder.bind(source, SeasonAssembler.assemble(source, source.manifest.seasons.first()))
            val errors = bound.problems.filter { it.severity == Severity.ERROR }
            check(errors.isEmpty()) { errors.map { it.code.name }.distinct().toString() }
            bound
        }
        val episode by lazy { tree.episodes.single { it.number == E1 } }
        val directory by lazy { checkNotNull(source.fileDeclarations().getOrNull()) }
        val file by lazy { Binder.read(source, tree).checked().getValue(episode.number) }
        val clock by lazy {
            episode.bindings.overrides.choices.values.single {
                it.block["tool"] == "clock" && it.block["artifact"]?.startsWith("info(") == true
            }
        }
        val thread by lazy { ThreadId(checkNotNull(clock.block["artifact"]).removePrefix("info(").removeSuffix(")")) }
        val sample by lazy { directory.files.first().copy(link = FileLink("log", "sample")) }
        val created get() = "info(${thread.value},created)"

        fun <T : Any> Outcome<T>.checked(): T =
            checkNotNull(getOrNull()) { problemsOrEmpty().map { it.code.name }.distinct().toString() }
    }
}
