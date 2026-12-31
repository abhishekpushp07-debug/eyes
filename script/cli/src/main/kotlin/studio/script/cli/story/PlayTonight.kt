package studio.script.cli.story

import studio.kernel.ProblemCode
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.sim.SimRequest
import studio.sim.SimStudio
import studio.sim.SimSummary
import java.io.IOException
import java.nio.file.Path

/**
 * The last step before the owner's phone. The title is packed in its plain form, with a stand-in for whatever is still to be
 * made, into the folder from which the app is built. A robot opens the packs as a phone does and plays them to the end.
 */
internal class PlayTonight(
    private val root: Path,
    private val id: String,
) {
    /** The one line that puts it on a phone. The build that has always done this reads the same title. */
    val install: String get() = "./gradlew :app:installDebug -Pstudio.solo=$id"

    fun reachesTheEnd(): Boolean {
        val packed =
            ManifestReader.read(root.resolve("titles/$id")).flatMap { Emitter.emit(it, root.resolve("build/titles")) }
        // Then the disk is at fault, and no question has to be answered anew.
        if (packed.problemsOrEmpty().any { it.code == ProblemCode.IO_PACK_WRITE }) {
            throw IOException(
                "The disk is full or shut",
            )
        }
        if (packed.getOrNull() == null) return false
        val report = root.resolve("build/reports/titles/$id/played")
        // The search of every road (P55.15) takes the place of this one line.
        val played = SimStudio(root).run(SimRequest(id, EVENINGS, SEED, null), report)
        return cameToItsEnd(played)
    }

    internal companion object {
        /** Meets a road that one evening in a hundred takes nineteen times out of twenty. The longest chapter needs 7 seconds. */
        private const val EVENINGS = 300
        private const val SEED = 1L
        private const val NONE = 0

        /** A robot that had nothing to play has shown nothing. The writer's own rules for her story keep nobody from playing it. */
        fun cameToItsEnd(played: SimSummary): Boolean =
            played.episodes > NONE && played.faults + played.softLocks + played.failures.invariants == NONE
    }
}
