package studio.script.compiler

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import javax.imageio.ImageIO
import java.awt.image.BufferedImage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.compiler.assets.Provenance
import studio.script.compiler.report.AssetsLedger

class IntakeReleaseTest {
    @get:Rule val temp = TemporaryFolder()

    private fun digest(file: Path) =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)))

    @Test fun lockedIntakeRechecksTheLatestCreditsAndBytes() {
        val stage = temp.root.toPath()
        val output = stage.resolve("build")
        val input = stage.resolve("source.png")
        val path = "assets/img/e2/sample.webp"
        val image = stage.resolve(path)
        val sidecar = stage.resolve("provenance/img/e2/sample.asset.toml")
        val pin = digest(Path.of("P36.23/tools/art/tools.lock"))
        val pixels = BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB)
        check(ImageIO.write(pixels, "png", input.toFile()))
        fun intake(licence: String, id: String = "sample") = ProcessBuilder(
            "python3", "-B", "P36.02/tools/art/intake.py", stage.toString(), input.toString(),
            "--episode", "2", "--as", id, "--source", "generated", "--tool", "offline", "--model", "sample",
            "--by", "test \"α\"", "--licence", licence, "--date", "2026-01-01",
        ).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start().waitFor()

        check(intake("first") == 0)
        val sha = digest(image)
        val fact = AssetsLedger.Image(path, "fixture", Files.size(image), 8, 8, sha, true, false, false)
        fun release(extra: Map<String, String> = emptyMap()) = AssetsLedger.verifyRelease(
            output, stage, listOf(fact), mapOf(path to sha), mapOf("sample" to sha),
            sequenceOf(mapOf("path" to path, "width" to 8, "regions" to listOf(extra))), pin,
        )
        check(release())
        for (key in Files.readAllLines(sidecar).map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }) {
            check(!release(mapOf(key to "sample"))) { key }
        }
        Files.delete(image)
        check(!release())
        check(intake("second, revised") == 0 && digest(image) == sha)
        check(release())
        val csv = Files.readString(output.resolve("assets-ledger.csv"))
        check("\"second, revised\"" in csv && "first" !in csv && "test \"\"α\"\"" in csv)
        val credits = Files.readString(sidecar)
        check(pin in credits)
        Files.writeString(sidecar, credits.replace(pin, "0".repeat(64)))
        check(!release())
        Files.writeString(sidecar, credits)
        check(release())
        Files.write(image, byteArrayOf(1), java.nio.file.StandardOpenOption.APPEND)
        check(!release())
        check(intake("third") == 0 && release())
        Files.delete(sidecar)
        check(!release())
        for (key in listOf("maker", "model", "lock_sha256")) {
            check(intake("invalid", key) != 0)
            check(Provenance.read(stage, "assets/img/e2/$key.webp") == emptyMap<String, String>())
        }
    }
}
