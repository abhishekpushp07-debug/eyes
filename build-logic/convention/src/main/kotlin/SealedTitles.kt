import org.gradle.api.GradleException
import org.gradle.api.Project
import java.io.File

/**
 * With `-Pstudio.sealedTitles=<folder>` a release is made of what `studioc seal` wrote and not of what the compiler did:
 * one folder a title, and beside them the list of keys for the app, from `studioc keys trust`.
 */
internal fun StudioTitleAssets.takeSealedTitles(
    project: Project,
    release: Boolean,
) {
    val folder = project.providers.gradleProperty(SEALED_TITLES).orNull
    if (!release || folder == null) return
    compiled.set(project.file(folder))
    sealed.set(true)
}

/** Whatever else lies in the folder is somebody's private list or a title that anybody could read. */
internal fun requireSealedTitles(directory: File) {
    val (folders, files) = directory.listFiles().orEmpty().partition { it.isDirectory }
    val parts = listOf(ReleaseSeals.STATEMENT, ReleaseSeals.SIGNATURE)
    val open = folders.filterNot { folder -> parts.all { folder.resolve(it).isFile } }
    if (folders.isEmpty() || open.isNotEmpty()) {
        throw GradleException("studio.sealedTitles holds no sealed title ${open.map { it.name }.sorted()}")
    }
    val names = files.map { it.name }.sorted()
    if (names != listOf(KEY_LIST)) {
        throw GradleException("studio.sealedTitles must hold $KEY_LIST beside the titles and nothing else, not $names")
    }
}

internal const val KEY_LIST = "keys.txt"
internal const val SEALED_TITLES = "studio.sealedTitles"
