package studio.script.compiler

import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What `abilities.tsv` says of the phone is true of the phone (decision 136). */
@Suppress("MagicNumber", "TitleFileWalk") // Groups of a pattern, and the sources of the app, no title.
internal class AbilitiesTest {
    /**
     * The phone is Android, so its wiring is read here as text. A tool that is ready and not mounted is a question nobody can
     * answer, and one that is mounted and waits gives all its answers away at once. The row that lies is named.
     */
    @Test
    fun aToolIsReadyWhenThePhoneMountsItAndOnlyThen() {
        val mounted = mounted() + WORDS
        assertTrue(mounted.containsAll(listOf("card", "dialog", "exhibit", "chain", "envelope", "devices")), "$mounted")
        val rows = Abilities.rows.filter { it.kind == NeedKind.PROMPT }
        val ready = rows.filter { it.state == NeedState.Ready }.mapTo(sortedSetOf()) { it.name }
        val asleep = mounted - ready - UNFINISHED
        assertEquals(emptySet(), asleep, "The phone has these tools. Set their PROMPT rows in abilities.tsv to ready")
        assertEquals(emptySet(), ready - mounted, "No wiring mounts these tools. Give their PROMPT rows a phase")
        assertEquals(UNFINISHED, UNFINISHED - ready, "This tool is finished. Take it out of UNFINISHED")
    }

    /** The kind of every tool that the wiring of the app makes, `FilmPlugin(..)` or `clockSurface(..)`. */
    private fun mounted(): Set<String> {
        val folder = root.resolve("app/src/main/kotlin/studio/app")
        val files =
            folder.resolve("book3").listDirectoryEntries("P*Wiring.kt") + listOf(folder.resolve("PluginWiring.kt"))
        val wiring =
            files.flatMap(Path::readLines).map { it.substringBefore("//").trim() }.filterNot { line ->
                listOf("import ", "*", "/*").any(line::startsWith)
            }
        val made = wiring.flatMap { line -> MAKES.findAll(line).map { it.groupValues[1] } }.distinct()
        val tools = made.map(::declaring).filter { ": SurfacePlugin" in it }
        // One room may ask several kinds of question. The wiring lists them.
        val alike =
            wiring.filter { "ALIKE = " in it }.flatMap { line ->
                QUOTED.findAll(line).map { it.groupValues[1] }
            }
        return (tools + wiring.joinToString("\n")).flatMap(::kinds).toSortedSet() + alike
    }

    private val root = Fixtures.repoRoot()

    private val code: List<String> by lazy {
        listOf("surfaces", "apps", "engine", "script/model").flatMap { module ->
            val files =
                root
                    .resolve(module)
                    .toFile()
                    .walk()
                    .onEnter { it.name != "build" && it.name != "test" }
            files.filter { it.extension == "kt" }.map { it.readText() }
        }
    }

    /** A page may be called like the rows it draws, so [holds] says which of the files is meant. */
    private fun declaring(
        name: String,
        holds: String = "",
    ): String {
        val declares = Regex("""\b(?:class|object|fun) $name\b""")
        return assertNotNull(code.find { holds in it && declares in it }, "Nobody declares $name $holds")
    }

    /** What the file calls its tools, `override val kind = ..`, by its word or by the name of a constant. */
    private fun kinds(file: String): List<String> =
        KIND
            .findAll(file)
            .map { it.groupValues[1] }
            .map { word(it, file) }
            .toList()

    private fun word(
        name: String,
        file: String,
    ): String {
        if (name.startsWith('"')) return name.trim('"')
        val constant = "const val ${name.substringAfter('.')}"
        val home = if ('.' in name) declaring(name.substringBefore('.'), constant) else file
        val value = Regex("""$constant(?:: String)? = (\S+)""").find(home)
        return word(assertNotNull(value, "No constant $name").groupValues[1], home)
    }

    /**
     * Nobody can use a tool that waits, that has no row or that is misspelt, and so nobody misses with it. Whatever the writer
     * says of misses or of a while, all answers lie open: the phone lists after a while only what the tool takes, and this one
     * takes nothing. A tool that is there keeps them to itself.
     */
    @Test
    fun aToolThatIsNotThereNeverHidesItsAnswers() {
        val limit = "missLimit = 3\n"
        val never = "optionPolicy = \"never\"\n"
        val later = "optionDelayMs = 900\n"
        for (tool in listOf("timeline", "radar", "serach")) {
            for (rule in listOf("", limit, never, later)) assertEquals("always", policy(tool, rule), "$tool $rule")
        }
        assertEquals(null, policy("search", limit))
        assertEquals("never", policy("search", never))
        assertEquals(null, policy("leak", ""))
        assertEquals(null, policy("search", later), "Its list opens by itself")
    }

    /** The studio opens the list of the field, and does not then blame the writer for an open list. */
    @Test
    fun theFieldIsAskedAsAListUntilItIsOnThePhone() {
        val field = Fixtures.read("titles/_fixtures/p72/seasons/s1/e1.bind.toml") + "\n" + FIELD_BINDING
        val season = fieldTitle(field).season()
        assertEquals(emptyList(), fieldTitle(field).faults())
        val pack = season.episodes.first().pack
        val asked = pack.interactions.indices.filter { pack.interactions[it].tool == "field" }
        assertEquals(3, asked.size)
        assertEquals(listOf<String?>("always"), asked.map { pack.policy(it) }.distinct())
    }

    /** The options are the buttons of its own page, as docs/bindings/watch.md tells the writer, so nothing is missing. */
    @Test
    fun aToolWhosePageIsMadeOfItsOptionsNeedsNoTargets() {
        for ((tool, open) in listOf("devices" to false, "objection" to false, "night" to false, "leak" to true)) {
            val root = small(tool, "", targets = false)
            val source = assertNotNull(ManifestReader.read(root).getOrNull())
            val problems = Emitter.prepare(source, CompileOptions(release = true)).compilation.problems
            val held = problems.filter { it.code.name.startsWith("STORY_NEED_") && it.severity == Severity.ERROR }
            assertEquals(open, held.isNotEmpty(), "$tool: $held")
        }
    }

    private fun policy(
        tool: String,
        rule: String,
    ): String? {
        val source = assertNotNull(ManifestReader.read(small(tool, rule)).getOrNull())
        val pack = checkSeason(source, source.manifest.seasons.single()).episodes.single().pack
        assertEquals(tool, pack.interactions.single().tool)
        return pack.policy(0)
    }

    private fun EpisodePack.policy(question: Int): String? {
        val pc = ops.indexOfFirst { (it as? Op.Ask)?.interaction == question }
        val rule = direction["choice.$pc"]?.get("optionPolicy") ?: return null
        return "$rule".trim('"')
    }

    private fun small(
        tool: String,
        rule: String,
        targets: Boolean = true,
    ): Path {
        val rows =
            listOf("The key" to "thread(tove)", "A cup" to "contact(rask)").joinToString("") { (answer, target) ->
                "[[choice.option]]\nat = \"$answer\"\n" + if (targets) "targets = ['$target']\n" else ""
            }
        return SmallTitle(
            "@ Tove\n06:05 Tove: The key is gone\n? What is gone?\n- [ok] The key => Yes.\n- [ok] A cup => No.",
        ).bind(1, "[[choice]]\nat = \"What is gone\"\npresent = \"tool\"\ntool = \"$tool\"\n$rule$rows")
            .source.titleDir
    }

    private companion object {
        val MAKES = Regex("""\b([A-Za-z]+(?:Plugin|Surface))\(""")
        val KIND = Regex("""override val kind(?:: String)? = ([\w."]+)""")
        val QUOTED = Regex(""""([a-z]+)"""")

        /** What the conversation and the things themselves ask, without a tool. */
        val WORDS = setOf("action", "proof", "reply")

        /** The room of a hearing asks it on its card in words. Its own page is P70.19. */
        val UNFINISHED = setOf("plea")
    }
}
