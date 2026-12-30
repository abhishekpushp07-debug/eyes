package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.SoundTitle.Companion.BINDING
import studio.script.compiler.SoundTitle.Companion.SCRIPT
import studio.script.compiler.SoundTitle.Companion.season
import studio.script.compiler.check.SeasonRules
import studio.script.model.pack.StructureHash
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** What a bench does to a pack, and what it must leave alone. */
internal class SoundPackTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun aTitleWithoutABenchHasTheBytesItHad() {
        val source = SoundTitle(temporary.newFolder().toPath()).plain()

        fun packs(rules: SeasonRules) = season(source, rules).episodes.map { it.pack.encode() }
        val now = packs(SeasonRules.all)
        val before = packs(SeasonRules(emptyList(), emptyList()))
        for ((old, new) in before.zip(now)) assertContentEquals(old, new)
        assertTrue(season(source).episodes.all { it.pack.tables.isEmpty() && "sound" !in it.pack.direction })
    }

    /** Who is in the middle of a question keeps it when the word for a sound is mended. */
    @Test
    fun aBetterWordForASoundRestartsNoSavedGame() {
        fun pack(binding: String) =
            season(SoundTitle(temporary.newFolder().toPath()).write(SCRIPT, binding, listOf(CUT)))
                .episodes
                .single()
                .pack
        val before = pack(BINDING)
        val after = pack(BINDING.replace("A low voice", "A deep voice"))
        assertNotEquals(before.direction["sound"], after.direction["sound"])
        assertEquals(StructureHash.of(before), StructureHash.of(after))
    }

    private companion object {
        const val CUT = 6_400L
    }
}
