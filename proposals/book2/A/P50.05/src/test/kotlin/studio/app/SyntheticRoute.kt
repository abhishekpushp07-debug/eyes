package studio.app

import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

// A small synthetic script. Each stop has one action in progress and a distinct completion.
private data class Stop(val activity: CheckpointKind, val details: String) {
    val focus = "$activity/$details"
}

private val episodes = listOf(
    Stop(CheckpointKind.RECORDING, "live/4800-samples"),
    Stop(CheckpointKind.RINGING, "ringing/3/850-ms-left"),
    Stop(CheckpointKind.DEADLINE, "running/2783-ms-left"),
    Stop(CheckpointKind.EVENING, "real-time/72912-s"),
    Stop(CheckpointKind.PHONES_AWAY, "hidden/beat-7"),
    Stop(CheckpointKind.PARTIAL_CASE, "slots/2,5/empty-1,3,4"),
    Stop(CheckpointKind.MARKED_PHRASE, "draft/1..3/unconfirmed"),
    Stop(CheckpointKind.ZOOMED_PAPER, "240-percent/anchor-40,70"),
    Stop(CheckpointKind.HALF_DOWNLOAD, "512/1024-bytes"),
    Stop(CheckpointKind.PENDING_PURCHASE, "pending/request-17"),
    Stop(CheckpointKind.UPLOADING, "sending/192/768-bytes"),
)

private val mini = listOf(
    Stop(CheckpointKind.OPENING_FILM, "playing/10000-ms"),
    Stop(CheckpointKind.PAUSED_CLIP, "paused/frame-137"),
)

private fun InterruptionPoint.script() = if (episode == null) mini else episodes

// Independently pinned for the six synthetic end states. These do not attest to game routes.
private val hashes = mapOf(
    2 to "a32a5e593d8a7273e3dfd32384c1997426824415aa1b04cd9f8e1aa8fc4fb020",
    3 to "ec7a9b89bdf62feb09f7da9fb9c9e48f6678a0faeabb809716f13104cf0a00ec",
    4 to "8ac11f47c86a4350405a553858f979a37a669c0dc8f4c7df26cfd8e839f4215c",
    5 to "bd05f3a412bff967df23c19175f4c40b62da0e85fdd4c967420eb909161c4133",
    6 to "fbd4d43e2087bd3f5184ff2461eb5a092ed75e27bd22131071bc4472d53c19e2",
    null to "d22be8064ce4173e6660b9e3bb58fd014c5b3a0fe79aaf234bcc6846e5e96e70",
)

internal fun syntheticReference(point: InterruptionPoint): RouteReference<SyntheticState> {
    val steps = point.script()
    val cut = steps.indexOfFirst { it.activity == point.activity }
    require(cut >= 0)
    val effects = steps.indices.flatMap { listOf("open/$it", "arrival/$it", "finish/$it") }
    // Derive the expected cut directly from the script, without advancing a Session.
    val state = SyntheticState(
        route = point.episode?.toString() ?: "mini",
        cursor = cut,
        elapsedMs = cut * 1_000L + 250L,
        focus = steps[cut].focus,
        inventory = steps.take(cut).map { it.focus },
    )
    return RouteReference(state, effects.take(3 * cut + 2), effects, hashes.getValue(point.episode))
}

internal data class SyntheticState(
    val route: String,
    val cursor: Int = 0,
    val elapsedMs: Long = 0,
    val focus: String = "",
    val inventory: List<String> = emptyList(),
) {
    fun encode() = listOf(route, cursor, elapsedMs, focus, *inventory.toTypedArray()).joinToString("\n")

    companion object {
        fun decode(lines: List<String>) = SyntheticState(
            lines[0], lines[1].toInt(), lines[2].toLong(), lines[3], lines.drop(4),
        )
    }
}

private class Session(initial: SyntheticState, private val dir: File) {
    private val delivered = File(dir, "observer")
    var state = initial
        private set

    var attached = true
    var hasFocus = true
    var online = true

    private val interactive get() = attached && hasFocus && online

    fun observe() = Observation(state, delivered.readLines())

    fun tick(ms: Long) {
        if (interactive) state = state.copy(elapsedMs = state.elapsedMs + ms)
    }

    fun open(stop: Stop) {
        check(interactive && state.focus.isEmpty())
        delivered.appendText("open/${state.cursor}\n")
        state = state.copy(focus = stop.focus)
        tick(250)
        delivered.appendText("arrival/${state.cursor}\n")
        File(dir, "save").writeText(state.encode())
    }

    fun finish() {
        check(interactive && state.focus.isNotEmpty())
        delivered.appendText("finish/${state.cursor}\n")
        tick(750)
        state = state.copy(
            cursor = state.cursor + 1,
            inventory = state.inventory + state.focus,
            focus = "",
        )
        File(dir, "save").writeText(state.encode())
    }
}

private fun playToCut(point: InterruptionPoint, dir: File): Session {
    val session = Session(SyntheticState(point.episode?.toString() ?: "mini"), dir)
    for (stop in point.script()) {
        session.open(stop)
        if (stop.activity == point.activity) return session
        session.finish()
    }
    error("No such checkpoint $point")
}

/** Runs only in a disposable child JVM. Halt without any shutdown hooks or resume callbacks. */
internal object SyntheticWriter {
    @JvmStatic
    fun main(args: Array<String>) {
        val point = InterruptionPoint(args[0].toIntOrNull(), CheckpointKind.valueOf(args[1]))
        val dir = File(args[2])
        val session = playToCut(point, dir)
        // The live projection is observed separately from the bytes selected by the new host.
        File(dir, "last-screen").writeText(session.observe().state.encode())
        Runtime.getRuntime().halt(72)
    }
}

private fun killAtCut(point: InterruptionPoint, dir: File): Session {
    // A Gradle test worker's java.class.path can contain only the worker launcher.
    val classpath = listOf(SyntheticWriter::class.java, Unit::class.java)
        .map { File(it.protectionDomain.codeSource.location.toURI()) }
        .distinct().joinToString(File.pathSeparator)
    val output = File(dir, "writer.log")
    val process = ProcessBuilder(
        File(System.getProperty("java.home"), "bin/java").path,
        "-cp", classpath, SyntheticWriter::class.java.name,
        point.episode?.toString() ?: "mini", point.activity.name, dir.absolutePath,
    ).redirectErrorStream(true).redirectOutput(output).start()
    try {
        check(process.waitFor(15, TimeUnit.SECONDS)) { "Timed out at $point" }
        check(process.exitValue() == 72) { "Writer failed at $point: ${output.readText()}" }
    } finally {
        if (process.isAlive) process.destroyForcibly().waitFor()
    }
    return Session(SyntheticState.decode(File(dir, "save").readLines()), dir)
}

internal class SyntheticRoute(private val root: File) : RouteDriver<SyntheticState> {
    override fun run(point: InterruptionPoint, interruption: Interruption?): RouteTrace<SyntheticState> {
        val dir = File(root, interruption?.name ?: "control")
        check(dir.mkdir())
        var session = if (interruption == Interruption.KILL) killAtCut(point, dir) else playToCut(point, dir)
        val atCut = if (interruption == Interruption.KILL) {
            Observation(SyntheticState.decode(File(dir, "last-screen").readLines()), File(dir, "observer").readLines())
        } else {
            session.observe()
        }
        when (interruption) {
            Interruption.FOLD -> session.attached = false
            Interruption.INCOMING_CALL -> session.hasFocus = false
            Interruption.NETWORK_DROP -> session.online = false
            else -> Unit
        }
        if (interruption != null && interruption != Interruption.KILL) session.tick(86_400_000)
        val away = session.observe()
        when (interruption) {
            Interruption.FOLD -> session = Session(session.state, dir)
            Interruption.INCOMING_CALL -> session.hasFocus = true
            Interruption.NETWORK_DROP -> session.online = true
            else -> Unit
        }
        val resumed = session.observe()
        val steps = point.script()
        session.finish()
        while (session.state.cursor < steps.size) {
            session.open(steps[session.state.cursor])
            session.finish()
        }
        val end = session.observe()
        val hash = MessageDigest.getInstance("SHA-256").digest(end.state.encode().toByteArray())
            .joinToString("") { "%02x".format(it) }
        return RouteTrace(atCut, away, resumed, end, hash)
    }
}
