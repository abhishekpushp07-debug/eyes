package studio.script.compiler

import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Lowering
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.parse.RawItem
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.Vocab
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

private const val NO_LINE = 0
private val word = Regex("\\S+")
private val flag = Regex("\\{[A-Z0-9_]+}\\s*$")

/** Build-time metadata only. Neither the engine nor the APK needs the authoring grammar. */
internal fun main(args: Array<String>) {
    val dir = Path.of(args.first())
    val source = checkNotNull(ManifestReader.read(dir).getOrNull())
    val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
    val output = Path.of(args.last())
    Files.createDirectories(output)
    val rows = mutableListOf<String>()
    for (entry in tree.episodes) {
        val lowered = checkNotNull(Lowering.lower(source, tree, entry).getOrNull())
        val number = lowered.pack.header.episode
        Files.write(output.resolve("e$number.pack"), PackCodec.V1.encode(lowered.pack))
        val ast = checkNotNull(entry.ast)
        val file =
            lowered.sources.refs
                .first()
                .file
        val path = source.scripts.single { dir.relativize(it).invariantSeparatorsPathString == file }
        val lines = Files.readAllLines(path)
        val mapping = sourceKeys(lowered, ast)
        mapping.putAll(voiceKeys(lowered, lines, source.manifest.vocab))
        val header = lines.indexOfFirst { it.trimStart().startsWith("=") }.inc()
        require(header > NO_LINE)
        mapping[header] = "header"
        for ((line, key) in mapping.toSortedMap()) {
            val words = word.findAll(lines[line.dec()].replace(flag, "")).count()
            rows += "$number\t$key\t$line\t$words"
        }
    }
    Files.write(output.resolve("source.tsv"), rows)
}

private fun sourceKeys(
    lowered: LoweredEpisode,
    ast: EpisodeAst,
): MutableMap<Int, String> {
    val refs = lowered.sources.refs
    val ops = lowered.pack.ops
    check(ops.size == refs.size)
    val keys = mutableMapOf<Int, String>()
    val choices = ast.items.filterIsInstance<Item.Choice>().associateBy { it.ref }
    for ((pc, op) in ops.withIndex()) {
        val ref = refs[pc]
        if (op !is Op.JumpUnless && op !is Op.Jump) keys.putIfAbsent(ref.line, "op:$pc")
        if (op is Op.Ask) {
            choices.getValue(ref).options.forEachIndexed { index, option ->
                keys[option.ref.line] = "option:" + op.interaction + ":" + index
            }
        }
    }
    var page: String? = null
    for (item in ast.items) {
        val line = item.ref.line
        if (item is Item.LedgerLine) {
            page = keys[line] ?: checkNotNull(page)
            keys[line] = page
        } else {
            page = null
        }
        // Enter instructions may be coalesced. A switch belongs to the following executed point.
        if (item is Item.ThreadSwitch) {
            val next = refs.indexOfFirst { it.line >= line }
            check(next in refs.indices)
            keys[line] = "op:$next"
        }
    }
    return keys
}

/** VoicePairing folds a quoted transcript into the preceding voice op. Both source lines execute together. */
private fun voiceKeys(
    lowered: LoweredEpisode,
    lines: List<String>,
    vocab: Vocab,
): Map<Int, String> {
    val refs = lowered.sources.refs
    val raw = EpisodeParser.parse(Lexer.lines(lines.joinToString("\n")), refs.first().file, vocab)
    val items = checkNotNull(raw.getOrNull()).items.filterNot { it is RawItem.Note }
    val aliases = mutableMapOf<Int, String>()
    for ((pc, op) in lowered.pack.ops.withIndex()) {
        val body = (op as? Op.Say)?.body as? Body.Media ?: continue
        val transcript = body.transcript ?: continue
        val index = items.indexOfFirst { it.line == refs[pc].line }
        val voice = checkNotNull(items.getOrNull(index) as? RawItem.Message)
        val quote = checkNotNull(items.getOrNull(index.inc()) as? RawItem.Message)
        check(voice.who == quote.who && voice.time == quote.time)
        check(quote.text.trimEnd() == "\"$transcript\"")
        aliases[quote.line] = "op:$pc"
    }
    return aliases
}
