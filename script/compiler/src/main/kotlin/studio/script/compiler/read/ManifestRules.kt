package studio.script.compiler.read

import studio.kernel.Compat
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ValidationScope
import studio.kernel.validate
import kotlin.io.path.invariantSeparatorsPathString

/** Reader-verified models gain cross-reference and disk checks here. Never open a story. */
public object ManifestRules {
    public fun validate(source: TitleSource): Outcome<TitleSource> =
        validate {
            val manifest = source.manifest
            Compat.checkTitle(manifest.engineApi).problemsOrEmpty().forEach { issue ->
                check(false, issue.code, source.ref("engineApi")) { issue.message }
            }
            manifest.vocab.tools.forEach { (keyword, surface) ->
                check(surface.isNotBlank(), ProblemCode.SEMANTIC_TOOL_EMPTY, source.ref("vocab.tools.$keyword")) {
                    "Tool '$keyword' needs a surface kind"
                }
            }
            checkMembers(source)
            checkEpisodes(source)
            source
        }

    private fun ValidationScope.checkMembers(source: TitleSource) {
        val contacts =
            source.written.contacts
                .map { it.id }
                .toSet()
        source.written.threads.forEachIndexed { threadIndex, thread ->
            thread.members.forEachIndexed { index, member ->
                val field = "threads[$threadIndex].members[$index]"
                check(member in contacts, ProblemCode.SEMANTIC_CONTACT_UNKNOWN, source.ref(field)) {
                    "Thread '${thread.written}' names unknown contact '$member'"
                }
            }
        }
    }

    private fun ValidationScope.checkEpisodes(source: TitleSource) {
        val disk = source.scripts.map { source.titleDir.relativize(it).invariantSeparatorsPathString }.toSet()
        val listed = mutableSetOf<String>()
        source.manifest.seasons.forEachIndexed { seasonIndex, season ->
            season.episodes.forEachIndexed { index, episode ->
                val field = "seasons[$seasonIndex].episodes[$index]"
                check(
                    episode.number == index.inc(),
                    ProblemCode.SEMANTIC_EPISODE_SEQUENCE,
                    source.ref("$field.number"),
                ) {
                    "Expected episode ${index.inc()} in ${season.id}, found ${episode.number}"
                }
                val path = "seasons/${season.id}/${episode.file}"
                listed.add(path)
                check(path in disk, ProblemCode.SEMANTIC_SCRIPT_MISSING, source.ref("$field.file")) {
                    "Missing script '$path'"
                }
            }
        }
        for (path in disk - listed) {
            warn(false, ProblemCode.SEMANTIC_SCRIPT_UNLISTED, SourceRef(path, FIRST_LINE)) {
                if (HIDDEN_END in path) {
                    "'$path' ends in .txt, so nobody reads its bindings. Windows hides that end: take it away"
                } else {
                    "Script '$path' is absent from title.toml"
                }
            }
        }
    }

    private const val FIRST_LINE = 1
    private const val HIDDEN_END = ".bind.toml."
}
