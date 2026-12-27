import com.android.tools.build.bundletool.androidtools.Aapt2Command
import com.android.tools.build.bundletool.commands.BuildApksCommand
import com.android.tools.build.bundletool.commands.GetSizeCommand
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@DisableCachingByDefault(because = "Local release diagnostics use AGP's host AAPT2 executable")
abstract class SizeReportTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val bundle: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val aapt2: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun measure() {
        val input = bundle.get().asFile
        val base = temporaryDir.resolve("base.aab")
        stripTitles(input, base)
        val rows =
            listOf("arm64-v8a", "armeabi-v7a").map { abi ->
                val device = Device(abi, temporaryDir, aapt2.get().asFile)
                val full = device.build(input, "full")
                Measurement(
                    abi,
                    device.download(full),
                    device.download(device.build(base, "base")),
                    sizeEntries(full),
                )
            }
        val output = report.get().asFile
        output.parentFile.mkdirs()
        output.writeText(markdown(rows))
        rows.forEach { logger.lifecycle("{} download {} bytes, base {} bytes", it.abi, it.total, it.base) }
    }
}

internal fun deviceSpec(abi: String): String =
    """{"sdkVersion":35,"screenDensity":420,"supportedAbis":["$abi"],"supportedLocales":["en-US"]}"""

internal class Device(
    abi: String,
    private val directory: File,
    private val executable: File,
) {
    private val spec =
        directory.resolve("$abi.json").apply {
            writeText(deviceSpec(abi))
        }

    fun build(
        input: File,
        name: String,
    ): File {
        val archive = directory.resolve("$name-${spec.nameWithoutExtension}.apks")
        BuildApksCommand
            .builder()
            .setBundlePath(input.toPath())
            .setOutputFile(archive.toPath())
            .setDeviceSpec(spec.toPath())
            .setAapt2Command(Aapt2Command.createFromExecutablePath(executable.toPath()))
            .setOverwriteOutput(true)
            .build()
            .execute()
        return archive
    }

    fun download(archive: File): Long {
        val size =
            GetSizeCommand
                .builder()
                .setApksArchivePath(archive.toPath())
                .setDeviceSpec(spec.toPath())
                .setGetSizeSubCommand(GetSizeCommand.GetSizeSubcommand.TOTAL)
                .build()
        val bytes = ByteArrayOutputStream()
        PrintStream(bytes, true, Charsets.UTF_8).use { size.getSizeTotal(it) }
        return maximumDownload(bytes.toString(Charsets.UTF_8))
    }
}

private const val ZERO_BYTES = 0L

internal fun maximumDownload(csv: String): Long {
    val rows = csv.trim().lineSequence().iterator()
    val header = rows.next().split(',')
    val index = header.indexOf("MAX")
    require(index in header.indices) { "Missing MAX column in bundletool output" }
    return rows.asSequence().maxOf { it.split(',')[index].toLong() }.also { require(it > ZERO_BYTES) }
}

private fun ZipFile.copyBaseTo(target: ZipOutputStream) {
    for (entry in entries()) {
        val name = entry.name
        if (entry.isDirectory || name.startsWith("base/assets/titles/") || name.startsWith("META-INF/")) continue
        target.putNextEntry(ZipEntry(name))
        getInputStream(entry).use { it.copyTo(target) }
        target.closeEntry()
    }
}

// Only the temporary analysis copy changes. Drop the original JAR signatures along with title assets.
internal fun stripTitles(
    bundle: File,
    base: File,
) {
    ZipFile(bundle).use { source ->
        ZipOutputStream(base.outputStream().buffered()).use(source::copyBaseTo)
    }
}

internal data class SizeEntry(
    val split: String,
    val name: String,
    val bytes: Long,
) {
    val category: String
        get() =
            when {
                name.endsWith(".dex") && '/' !in name -> "Dex"
                name.startsWith("lib/") -> "Native · ${name.substringAfterLast('/')}"
                name.startsWith("res/") || name == "resources.arsc" -> "Resources"
                name.startsWith("assets/titles/") -> titleCategory(name.removePrefix("assets/titles/"))
                else -> "Other"
            }

    private fun titleCategory(relative: String): String =
        if ('/' in relative) "Title · ${relative.substringBefore('/')}" else "Title catalog"
}

internal fun sizeEntries(archive: File): List<SizeEntry> =
    buildList {
        ZipFile(archive).use { source ->
            for (split in source.entries()) {
                if (!split.name.endsWith(".apk")) continue
                ZipInputStream(source.getInputStream(split).buffered()).use { apk ->
                    while (true) {
                        val entry = apk.nextEntry ?: break
                        // Data descriptors can carry the final compressed length only after the file contents.
                        apk.closeEntry()
                        if (!entry.isDirectory) {
                            check(entry.compressedSize >= ZERO_BYTES)
                            add(SizeEntry(split.name.substringAfterLast('/'), entry.name, entry.compressedSize))
                        }
                    }
                }
            }
        }
        check(isNotEmpty()) { "No APK contents found in ${archive.name}" }
    }

private data class Measurement(
    val abi: String,
    val total: Long,
    val base: Long,
    val entries: List<SizeEntry>,
)

private fun markdown(rows: List<Measurement>): String =
    buildString {
        appendLine("# Release download")
        appendLine()
        appendLine("Bundletool estimates for API 35, 420 dpi, en-US. All sizes are bytes.")
        appendLine()
        appendLine("| ABI | Total | Base without titles |")
        appendLine("| --- | ---: | ---: |")
        rows.forEach { appendLine("| ${it.abi} | ${it.total} | ${it.base} |") }
        appendLine()
        appendLine("The tables below use compressed APK entry sizes. Headers and transport compression differ.")
        for (row in rows) {
            appendLine()
            appendLine("## ${row.abi}")
            appendLine()
            appendLine("| Category | Bytes |")
            appendLine("| --- | ---: |")
            for ((label, items) in row.entries.groupBy { it.category }.toSortedMap()) {
                appendLine("| ${label.cell()} | ${items.sumOf { it.bytes }} |")
            }
            appendLine()
            appendLine("### Ten largest files")
            appendLine()
            appendLine("| Split | File | Bytes |")
            appendLine("| --- | --- | ---: |")
            val descending = compareByDescending<SizeEntry> { it.bytes }.thenBy { it.name }.thenBy { it.split }
            row.entries.sortedWith(descending).take(LARGEST).forEach {
                appendLine("| ${it.split.cell()} | ${it.name.cell()} | ${it.bytes} |")
            }
        }
    }

private fun String.cell(): String = replace('|', '/').replace('\n', ' ').replace('\r', ' ')

private const val LARGEST = 10
