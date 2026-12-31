package studio.script.cli

import java.util.Locale
import org.junit.Test
import studio.script.cli.ArtStatus.State
import studio.script.compiler.check.AltText
import studio.script.compiler.titles.ArtOwed

/** Isolated sibling check only. The compiler must never depend on the CLI. */
internal class ArtStatusParityTest {
    private val keys = (1..6).map { ArtOwed.Key(it, "a") } + ArtOwed.Key(1, "b")
    private val rows = ArtOwed.resolve(
        keys.map { ArtOwed.Use(it, ArtOwed.Kind.PHOTO) },
        keys.associateWith { ArtOwed.Block(3, 4, false, "k1") },
        keys.associateWith { ArtOwed.Supply.PLACEHOLDER },
    )

    private fun status(approved: Set<ArtOwed.Key>, release: Boolean): Pair<Int, List<ArtOwed.Key>> {
        val pictures = rows.groupBy({ it.key.episode }) {
            val state = if (it.approved(approved)) State.APPROVED_PLACEHOLDER else State.PLACEHOLDER
            ArtStatus.Picture(it.key.id, state, emptySet(), null)
        }
        val script = ArtStatus.Script(setOf("en"), keys.groupBy({ it.episode }, { it.id }))
        val policy = AltText(Locale.ENGLISH, "image of", "picture of")
        val uses = rows.map { ArtStatus.Use(it.key.episode, it.key.id, 0, null) }
        val checks = uses.map { use ->
            val photo = AltText.Image(use.id, AltText.Kind.CHAT_PHOTOGRAPH, null, alt = "X")
            val result = policy.check(listOf(photo), release = true)
            check(result.errors.isEmpty() && result.writingBrief.isEmpty())
            ArtStatus.AltCheck(use, "en", result.errors.map { it.code.name })
        }
        val alt = ArtStatus.AltInventory(setOf("en"), uses.toSet(), checks, script)
        val output = StringBuilder()
        val args = arrayOf("art", "status")
        val code = ArtStatus.run(
            if (release) args + "--release" else args, pictures.mapValues { emptyList() },
            pictures, output, StringBuilder(), emptyMap(), emptyMap(), alt, script,
        )
        val reported = output.lines().filter { "Replace the placeholder" in it }.map {
            val (episode, id) = it.split('\t')
            ArtOwed.Key(episode.toInt(), id)
        }
        return code to reported
    }

    @Test fun approvalSubsetsMatchCliProblemsAndExitAcrossRepeatedIds() {
        for (mask in 0 until (1 shl keys.size)) {
            val approved = keys.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.toSet()
            val expected = rows.filter { it.blocked(approved) }.map { it.key }
            check(expected.toSet() == keys.toSet() - approved)
            check(status(approved, true) == (if (expected.isEmpty()) 0 else 1) to expected)
            check(status(approved, false) == 0 to expected)
        }
    }
}
