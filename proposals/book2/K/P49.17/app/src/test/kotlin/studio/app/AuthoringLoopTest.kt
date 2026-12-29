package studio.app

import java.io.File
import java.nio.file.FileSystems
import java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY
import java.util.concurrent.TimeUnit.MILLISECONDS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.app.dev.HotReload
import studio.app.dev.HotReload.Accepted
import studio.app.dev.HotReload.Active
import studio.app.dev.HotReload.Edition
import studio.app.dev.HotReload.Entry
import studio.app.dev.HotReload.Frame
import studio.app.dev.HotReload.Pack
import studio.app.dev.HotReload.Row
import studio.platform.dev.DevPacks
import studio.platform.dev.DevPacks.Snapshot
import studio.script.cli.WatchDraft
import studio.script.cli.WatchDraft.Event
import studio.script.compiler.incremental.CompileCache
import studio.script.compiler.incremental.CompiledEpisode
import studio.script.compiler.incremental.EpisodeSource
import studio.script.compiler.incremental.EpisodeSummary
import studio.script.compiler.incremental.InputHashes

class AuthoringLoopTest {
    @get:Rule val temp = TemporaryFolder()
    private val episode = "s1/e01.pack"
    private val original = "q1=A\nq2=B\nrow=one"
    private val journal = listOf(Entry("q1", 1, "A"), Entry("q2", 2, "B"))

    // Synthetic opcodes only. A question consumes one input and a row has no world effect.
    private fun decode(bytes: ByteArray): Pack<Int, Int, String> {
        val text = bytes.decodeToString(throwOnInvalidSequence = true)
        val rows = text.lines().mapIndexed { i, line -> Row(line.substringBefore('='), i + 1, line.substringAfter('=')) }
        val shape = rows.map { if (it.anchor.startsWith("q")) it.words else it.anchor }
        val edition = Edition("demo/s1/e01", InputHashes.sha256(bytes).toHexString(), shape.joinToString("/"))
        fun frame(n: Int) = Frame(n, 17L + n, if (n < 2) rows.take(n + 1) else rows)
        return Pack(edition, { frame(0) }, { n, input ->
            if (n >= 2 || input != n + 1) null else Accepted(rows[n].anchor, rows[n].words, frame(input))
        }, { rows[2].words })
    }

    @Test fun threeSuccessiveSavesThroughTheFakeFolder() {
        val root = temp.root
        val script = temp.newFolder("editor").resolve("demo.ops").apply { writeText(original) }
        val source = EpisodeSource(episode, script, temp.newFile("bindings"))
        val manifest = temp.newFile("manifest")
        val cast = temp.newFile("cast")
        val cache = CompileCache(root.resolve("packs"), "synthetic-v1")
        val incoming = temp.newFolder("incoming")
        check(incoming.resolve("s1").mkdir())
        val phone = temp.newFolder("phone").resolve("files/titles/demo")
        var grant = WatchDraft.Grant(1)
        val watch = WatchDraft({ grant })
        var pin: Snapshot? = null
        fun current() = pin?.takeIf { watch.pending?.let(watch::isCurrent) == true }
        val observer = DevPacks(::current, { phone.resolve(it).readBytes() }, { snapshot, name ->
            when (name) {
                "title.pack" -> snapshot.file(name).decodeToString() == "demo"
                "index.json" -> snapshot.file(name).decodeToString() == "[\"$episode\"]"
                episode -> snapshot.file(name).decodeToString().startsWith("q1=")
                else -> false
            }
        }, { generation, name -> error("Rejected $generation/$name") })

        val first = decode(script.readBytes())
        var active = Active(first.edition, journal, assertNotNull(first.advance(1, 2)).frame)
        val report = File(System.getProperty("java.io.tmpdir"), "loop.csv")
        report.writeText("edit,watch_ns,compile_ns,push_ns,observe_ns,reload_ns,total_ns\n")
        FileSystems.getDefault().newWatchService().use { events ->
            script.parentFile.toPath().register(events, ENTRY_MODIFY)
            fun edit(label: String, before: String, after: String): String {
                val text = script.readText()
                check(before in text)
                script.writeText(text.replace(before, after))
                val saved = System.nanoTime()
                var compiling = 0L
                var built = false
                watch.run({ delay ->
                    if (built) Event.CLOSED else {
                        val key = events.poll(delay ?: 5000L, MILLISECONDS)
                        if (key == null) {
                            check(delay != null) { "Missed save" }
                            Event.QUIET
                        } else {
                            val file = script.toPath().fileName
                            check(key.pollEvents().all { it.kind() == ENTRY_MODIFY && it.context() == file })
                            check(key.reset())
                            Event.SAVE
                        }
                    }
                }, {
                    compiling = System.nanoTime()
                    val packs = cache.build(manifest, cast, listOf(source), {
                        CompiledEpisode(it.script.bytes(), EpisodeSummary())
                    }, { check(it.keys == setOf(episode)) })
                    built = true
                    WatchDraft.Built(packs + mapOf(
                        "title.pack" to "demo".encodeToByteArray(),
                        "index.json" to "[\"$episode\"]".encodeToByteArray(),
                    ), listOf(episode))
                }, {}, System::nanoTime)
                val compiled = System.nanoTime()
                val attempt = assertNotNull(watch.prepare())
                val good = assertNotNull(watch.lastGood)
                val snapshot = Snapshot(good.number, good.ids.associateWith(good::pack))
                pin = snapshot
                assertSame(snapshot, current())
                snapshot.names.forEach { incoming.resolve(it).writeBytes(snapshot.file(it)) }
                val push = ProcessBuilder("bash", System.getProperty("studio.fakePush"), "--fake", "demo",
                    good.number.toString(), "title.pack", episode).directory(root).redirectErrorStream(true).start()
                val log = push.inputStream.bufferedReader().use { it.readText() }
                assertEquals(0, push.waitFor(), log)
                val pushed = System.nanoTime()
                val accepted = assertNotNull(observer.changed("generation"))
                assertSame(snapshot, accepted)
                val observed = System.nanoTime()
                val redraw = assertNotNull(HotReload.changed(accepted, ::current, active) { decode(it.file(episode)) })
                assertSame(accepted, current())
                active = redraw.active
                val shown = System.nanoTime()
                val stages = listOf(saved, compiling, compiled, pushed, observed, shown).zipWithNext { a, b -> b - a }
                assertTrue(stages.all { it >= 0L })
                report.appendText("$label,${stages.joinToString(",")},${shown - saved}\n")
                assertEquals("two", redraw.history)
                // The fake observer only inspected a copy. No receiver or real dispatch exists.
                pin = null
                grant = WatchDraft.Grant(grant.epoch + 1, attempt)
                assertTrue(watch.voidUndispatched(grant))
                return redraw.notice
            }

            val oldHash = active.frame.hash
            assertEquals("Updated wording at line 3.", edit("word", "one", "two"))
            assertEquals("two", active.frame.rows[active.frame.shown - 1].words)
            assertEquals(oldHash, active.frame.hash)
            assertEquals(journal, active.journal)
            assertEquals("Replayed 2 inputs at line 3.", edit("insert", "row=two", "row=two\nextra=three"))
            assertEquals(3, active.frame.shown)
            assertEquals("three", active.frame.rows[active.frame.shown].words)
            assertEquals(journal, active.journal)
            assertEquals("Stopped before input 2 at line 2.", edit("option", "q2=B", "q2=C"))
            assertEquals(journal.take(1), active.journal)
            assertEquals(1, active.frame.world)
            assertEquals("q2", active.frame.rows[active.frame.shown - 1].anchor)
            assertEquals(4, report.readLines().size)
        }
    }
}
