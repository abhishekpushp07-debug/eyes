package studio.build

import SeamCheck
import SeamEvidence
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.security.MessageDigest
import java.util.HexFormat

private val contracts =
    mapOf(
        "engine-version" to
            listOf(
                "kernel/src/main/kotlin/studio/kernel/Versions.kt",
            ),
        "selectors" to
            listOf(
                "engine/src/main/kotlin/studio/engine/query/Selectors.kt",
                "engine/src/main/kotlin/studio/engine/session/SessionState.kt",
            ),
        "session-input" to
            listOf(
                "engine/src/main/kotlin/studio/engine/vm/Input.kt",
            ),
        "phone-host" to
            listOf(
                "ui/phone/src/main/kotlin/studio/ui/phone/plugin/PhoneHost.kt",
            ),
        "app-plugin" to
            listOf(
                "ui/phone/src/main/kotlin/studio/ui/phone/plugin/AppPlugin.kt",
            ),
        "surface-plugin" to
            listOf(
                "ui/phone/src/main/kotlin/studio/ui/phone/plugin/SurfacePlugin.kt",
            ),
        "body-renderer" to
            listOf(
                "apps/chat/src/main/kotlin/studio/apps/chat/media/BodyRenderers.kt",
            ),
        "effect" to
            listOf(
                "render/fx/src/main/kotlin/studio/render/fx/Fx.kt",
                "render/fx/src/main/kotlin/studio/render/fx/FxRegistry.kt",
            ),
        "pack-format" to
            listOf(
                "script/model/src/main/kotlin/studio/script/model/pack/PackCodec.kt",
                "script/model/src/main/kotlin/studio/script/model/pack/PackHeader.kt",
                "script/model/src/main/kotlin/studio/script/model/pack/PackReader.kt",
                "script/model/src/main/kotlin/studio/script/model/ir/EpisodePack.kt",
                "script/model/src/main/kotlin/studio/script/model/pack/TitlePack.kt",
            ),
        "save-format" to
            listOf(
                "engine/src/main/kotlin/studio/engine/save/SaveCodec.kt",
                "engine/src/main/kotlin/studio/engine/save/SavedJournal.kt",
                "engine/src/main/kotlin/studio/engine/save/SaveSerializers.kt",
                "engine/src/main/kotlin/studio/engine/save/SaveFile.kt",
                "engine/src/main/kotlin/studio/engine/save/Migrator.kt",
            ),
        "title-manifest" to
            listOf(
                "script/model/src/main/kotlin/studio/script/model/TitleManifest.kt",
                "script/compiler/src/main/kotlin/studio/script/compiler/read/ManifestSchema.kt",
            ),
        "cast" to
            listOf(
                "script/model/src/main/kotlin/studio/script/model/Cast.kt",
            ),
        "script" to
            listOf(
                "script/model/src/main/kotlin/studio/script/model/Vocab.kt",
                "script/compiler/src/main/kotlin/studio/script/compiler/lex/Lexer.kt",
                "script/compiler/src/main/kotlin/studio/script/compiler/sem/DefaultGrammar.kt",
                "script/compiler/src/main/kotlin/studio/script/compiler/sem/EventGrammar.kt",
            ),
        "bindings" to
            listOf(
                "script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt",
            ),
        "sounds" to
            listOf(
                "script/compiler/src/main/kotlin/studio/script/compiler/bind/SoundsBinding.kt",
            ),
        "files" to
            listOf(
                "script/compiler/src/main/kotlin/studio/script/compiler/bind/FilesBinding.kt",
            ),
        "targets" to
            listOf(
                "script/model/src/main/kotlin/studio/script/model/ir/Target.kt",
                "script/model/src/main/kotlin/studio/script/model/ir/ArgumentTargets.kt",
                "script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetBinding.kt",
            ),
        "cue-ids" to
            listOf(
                "engine/src/main/kotlin/studio/engine/director/Cues.kt",
                "ui/kit/src/main/kotlin/studio/ui/kit/tokens/Sounds.kt",
            ),
        "haptic-ids" to
            listOf(
                "ui/kit/src/main/kotlin/studio/ui/kit/tokens/Haptics.kt",
            ),
        "lexicon" to
            listOf(
                "script/model/src/main/kotlin/studio/script/model/LexKeys.kt",
                "script/compiler/src/main/kotlin/studio/script/compiler/read/LexiconReader.kt",
            ),
    )

private val modules = listOf("kernel", "engine", "script/model")

public fun Project.installSeamCheck() {
    tasks.register<SeamCheckTask>("seamCheck") {
        group = "verification"
        description = "Compare current Book 1 contracts with reviewed schemas and JVM signatures."
        dependsOn(modules.map { ":${it.replace('/', ':')}:apiBuild" })
        repository.set(layout.projectDirectory)
    }
}

@DisableCachingByDefault(because = "Always compare the current tree with independent API outputs")
public abstract class SeamCheckTask : DefaultTask() {
    @get:Internal
    public abstract val repository: DirectoryProperty

    @TaskAction
    public fun compare() {
        val root = repository.get().asFile
        val abi =
            modules.map { module ->
                val folder = root.resolve(module)
                val dump = "api/${folder.name}.api"
                SeamEvidence("$module JVM API", folder.resolve(dump), folder.resolve("build/$dump"))
            }
        val differences = SeamCheck.differences(abi.map { it.name }.toSet(), abi)
        val schema = root.resolve("docs/seams.sha256").readLines()
        val checked = currentContracts(root)
        val fresh = root.resolve("build/reports/seams/current.sha256")
        fresh.parentFile.mkdirs()
        fresh.writeText(checked.joinToString("\n", postfix = "\n"))
        val problems = differences + changedContracts(schema, checked)
        check(problems.isEmpty()) { problems.joinToString("\n") }
        logger.lifecycle("Checked {} seams, {} files and {} JVM signatures", contracts.size, checked.size, abi.size)
    }
}

internal fun currentContracts(root: File): List<String> =
    contracts
        .flatMap { (name, paths) ->
            paths.map { path ->
                val input = root.resolve(path)
                check(
                    input.isFile && input.canonicalFile == input.absoluteFile,
                ) { "$name missing $path" }
                val bytes =
                    input
                        .readLines()
                        .joinToString("\n")
                        .trimEnd()
                        .toByteArray()
                check(bytes.isNotEmpty()) { "$name empty $path" }
                val digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
                "$name $path $digest"
            }
        }.sorted()

internal fun changedContracts(
    reviewed: List<String>,
    current: List<String>,
): List<String> {
    val baseline = reviewed.groupBy { it.substringBefore(' ') }
    val fresh = current.groupBy { it.substringBefore(' ') }
    return (contracts.keys + baseline.keys + fresh.keys).mapNotNull { key ->
        if (key in contracts && fresh[key] != null && baseline[key] == fresh[key]) null else "$key contract changed"
    }
}
