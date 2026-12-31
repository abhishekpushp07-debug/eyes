package studio.script.compiler.check

import studio.kernel.Outcome
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.DocBindingV2
import studio.script.compiler.bind.FileDeclarations
import studio.script.model.ir.Document

/** Pass the same fileDeclarations() result as the pin binder. No manifest means no declared files. */
internal fun BindingFile.transcribeFiles(
    episode: Transcription.Episode,
    templates: Map<String, DocBindingV2.Template>,
    legacy: Map<String, Document>,
    release: Boolean,
    declarations: Outcome<FileDeclarations?>,
): Outcome<Transcription.Table> =
    declarations.flatMap { directory ->
        val targets = directory?.files.orEmpty().associate { file ->
            file.id.value to file.link.value.takeIf { file.link.key == "doc" }
        }
        transcription(episode, templates, legacy, release, targets)
    }
