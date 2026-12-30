package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.NamedAsset
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.invalid
import studio.script.compiler.bind.named
import studio.script.compiler.emit.unboundName
import studio.script.compiler.read.TitleWalker
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.nearestKey
import studio.script.model.story.Shows

/**
 * An answer that names a clip, a recording or a file nobody has can never be given. A clip may still be on its way, so it
 * warns here and stops the release that needs it. The files of the title are words of the title, so a strange one is a
 * mistake at once, as it is in `file(..)`.
 */
internal object AnswerFiles : SeasonCheck {
    private const val VOICE = "voice"
    private val timed = setOf("clip", VOICE)

    override fun check(input: SeasonInput): List<Problem> {
        val named = input.named()
        val answers = named.filter { it.answer }
        if (answers.isEmpty()) return emptyList()
        val shelf = input.shelf() + named.filter { !it.answer }.map { it.kind to it.id }
        val clips = shelf.filter { (kind) -> kind in timed }.map { it.second } + input.recordings() + input.sent()
        val files = shelf.map { it.second } + input.papers()
        return answers.mapNotNull { answer ->
            val known = if (answer.kind == Shows.PAPER) files else clips
            answer.takeIf { it.id !in known }?.missing(known)
        }
    }

    private fun NamedAsset.missing(known: List<String>): Problem {
        val near = nearestKey(id, known)?.let { ". Did you mean '$it'?" }
        if (kind == Shows.PAPER) return invalid(ref, "This title has no file or picture '$id'" + near.orEmpty())
        val home = ". A clip lies at assets/clip/e<N>/$id.mp4"
        val message = "This title has no clip or recording '$id'" + (near ?: home)
        return Problem(ProblemCode.ASSET_MISSING, Severity.WARNING, message, ref)
    }

    private fun SeasonInput.named(): List<NamedAsset> {
        val books =
            StoryTables.all.title.flatMap { table ->
                val path = source.book[table.table.name]
                path?.let { TomlSource.read(it).getOrNull() }?.let { table.named(path.toString(), it) }.orEmpty()
            }
        return books +
            tree.episodes.flatMap {
                it.bindings.overrides.file
                    ?.story
                    ?.named()
                    .orEmpty()
            }
    }

    /** Kind and name of every file that is there. */
    private fun SeasonInput.shelf(): List<Pair<String, String>> {
        val assets = source.titleDir.resolve("assets")
        return TitleWalker.files(source.titleDir).filter { it.startsWith(assets) }.map { file ->
            val folder = assets.relativize(file).map { it.toString() }
            val kind = if (VOICE in folder) VOICE else folder.first()
            kind to file.fileName.toString().substringBefore('.')
        }
    }

    /** The voice messages, whether their files are made or not. */
    private fun SeasonInput.recordings(): List<String> =
        episodes.flatMap { episode ->
            val number = episode.pack.header.episode
            val art =
                tree.episodes
                    .first { it.number == number }
                    .bindings.overrides.art
            episode.pack.ops.flatMapIndexed { pc, op ->
                val voice = ((op as? Op.Say)?.body as? Body.Media)?.takeIf { it.kind == VOICE }
                val ref = episode.sources.refs[pc]
                voice
                    ?.let { body ->
                        List(body.count) { art[ref]?.assets?.getOrNull(it) ?: unboundName(VOICE, number, ref.line, it) }
                    }.orEmpty()
            }
        }

    /** What files.toml and the pictures of the conversations are called. */
    private fun SeasonInput.papers(): List<String> =
        source
            .fileDeclarations()
            .getOrNull()
            ?.byId
            ?.keys
            .orEmpty()
            .map { it.value } + sent()

    /** What the messages carry. That a file of it is missing is told once, where it is sent. */
    private fun SeasonInput.sent(): List<String> =
        tree.episodes.flatMap { it.bindings.overrides.art.values }.flatMap { it.assets }
}
