package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Kit sends a recording to Ash, and the question about it is asked while he holds Kit's phone. */
@Suppress("MagicNumber") // Seconds of the recording.
internal class RecordingsOnPhonesTest {
    @get:Rule
    val rig = PhoneRig()

    /** The bench opens with the question and holds what came to any of his phones: `Bench.revealed` asks for no phone. */
    @Test
    fun aRecordingLiesOnTheBenchWhereverItCame() {
        val note = "09:01 Kit: [voice note, 0.14]\n09:01 Kit: \"I am up here.\""
        val question = "09:22 Nana: Good.\n? Which one?\n- [ok] This => You listen.\n- [x] That => You wait."
        val hour = PhoneRig.HOUR.replace("09:01 Kit: Where?", note).replace("09:22 Nana: Good.", question)
        val root = rig.source(hour, bind = BIND).titleDir
        BenchFixture(root, "attic", sides = SoundTitle.VOICES).write()
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val found = Emitter.prepare(source, CompileOptions()).compilation.problems
        assertEquals(emptyList(), found.filter { it.code.name.startsWith("BIND") }, "every row is understood")
        assertEquals(emptyList(), found.filter { it.code == ProblemCode.STORY_PHONE_NOT_HELD }.map { it.message })
    }

    private companion object {
        val BIND =
            """
            [[art]]
            at = 'message(ash-kit, 09:01, "[voice note")'
            assets = ["attic"]
            [[bench]]
            note = "attic"
            [[bench.mark]]
            id = "low"
            from = 0.5
            to = 6.1
            layer = "VOICE"
            side = "LEFT"
            text = "A low voice"
            [[bench.mark]]
            id = "hum"
            from = 0
            to = 14
            layer = "ROOM"
            text = "A deep hum"
            [[bench.mark]]
            id = "whistle"
            from = 8.2
            to = 11.0
            layer = "BEHIND"
            text = "A long high tone"
            [[choice]]
            at = "Which one?"
            present = "tool"
            tool = "bench"
            reference = "attic"
            form = "moment"
            [[choice.option]]
            at = "This"
            targets = ["heard(attic, 8.2)"]
            [[choice.option]]
            at = "That"
            targets = ["heard(attic, 0.5)"]
            """
    }
}
