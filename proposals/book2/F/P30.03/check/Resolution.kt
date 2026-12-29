package studio.script.compiler.resolve

import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst

// The bare JVM harness supplies only the season fields read by the real anchor resolver.
class SeasonEpisode(val ast: EpisodeAst?)
class SeasonTree(val resolved: Resolved)
class Resolved(val contexts: Map<SourceRef, Context>)
