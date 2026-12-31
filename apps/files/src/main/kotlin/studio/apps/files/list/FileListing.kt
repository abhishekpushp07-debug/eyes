package studio.apps.files.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.apps.files.evidenceButton
import studio.apps.files.play.FoundPapers
import studio.apps.files.play.foundPapers
import studio.apps.files.play.paperRows
import studio.apps.files.withFileVisit
import studio.script.model.LexKeys
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.Target
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.LocalArgumentLinks

/** FileDirectory freezes its contents when constructed or decoded. */
@Immutable
internal data class FileCatalog(
    val directory: FileDirectory,
    val narration: ImmutableList<String> = persistentListOf(),
)

/** Keep the last visible rows during a lookup. A replaced directory always starts with its own rows. */
@Stable
internal class FileListingState(
    directory: FileDirectory,
    queries: FileQueries,
    initialQuery: String = "",
) {
    val input = TextFieldState(initialQuery)
    private val all = directory.files.groupBy({ it.details.folder }, { FileHit(it) })
    private val none = directory.folders.isEmpty()
    private val lookup = queries.forDirectory(directory)
    private var last by mutableStateOf("")
    private var matches by mutableStateOf<FileGroups>(all)
    private val blank: Boolean get() = input.text.isBlank()
    val ready: Boolean get() = blank || last == input.text.toString()
    val empty: Boolean get() = ready && !blank && matches.isEmpty()

    /** He looks for nothing, and there is nothing. */
    val bare: Boolean get() = none && blank

    /** A folder of the list without a file is a locked one. No search finds it. */
    operator fun get(folder: String): List<FileHit>? = if (blank) all[folder].orEmpty() else matches[folder]

    fun accepts(hit: FileHit): Boolean = ready && this[hit.file.details.folder]?.any { it === hit } == true

    suspend fun refresh() {
        val query = input.text.toString()
        if (query.isBlank() || query == last) return
        val found = lookup(query)
        if (input.text.toString() == query) {
            matches = found
            last = query
        }
    }
}

@Composable
internal fun fileListing(
    catalog: FileCatalog,
    queries: FileQueries,
    open: (FileHit) -> Boolean,
) {
    val state = remember(catalog.directory, queries) { FileListingState(catalog.directory, queries) }
    catalogScreen(catalog, state, open)
}

@Composable
internal fun catalogScreen(
    catalog: FileCatalog,
    state: FileListingState,
    open: (FileHit) -> Boolean,
) {
    val directory = catalog.directory
    // A new frame can replace a stale action while reusing the same directory and search text.
    var obsolete by remember(directory, open) { mutableStateOf(false) }
    if (obsolete) return
    val scope = rememberCoroutineScope()
    var opening by remember(open) { mutableStateOf(false) }
    LaunchedEffect(state, state.input.text.toString()) { state.refresh() }
    val written = foundPapers(state.input.text.toString())
    Column(
        Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space16),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Text(Studio.lexicon.text(LexKeys.FILES_TITLE), style = Studio.type.title)
        fileField(state.input)
        withFileVisit { active ->
            LazyColumn {
                items(catalog.narration, contentType = { "narration" }) {
                    Text(it, Modifier.padding(vertical = Studio.dimens.space8), color = Studio.colors.onSurfaceMedium)
                }
                for (folder in directory.folders) {
                    val children = state[folder.id] ?: continue
                    item(key = "folder:${folder.id}", contentType = "folder") { folderHeading(folder.name, children) }
                    items(children, key = { it.file.id.value }, contentType = { "entry" }) { hit ->
                        val current = { active() && !obsolete && !opening && state.accepts(hit) }
                        fileRow(hit.file, state.ready, current) {
                            opening = true
                            scope.launch { withFrameNanos { opening = false } }
                            obsolete = !open(hit)
                        }
                    }
                }
                belowTheFiles(state, written, silent = catalog.narration.isEmpty())
            }
        }
    }
}

private fun LazyListScope.belowTheFiles(
    state: FileListingState,
    written: FoundPapers,
    silent: Boolean,
) {
    paperRows(written)
    if (!written.empty) return
    val none = if (state.empty) LexKeys.SEARCH_EMPTY else LexKeys.FILES_EMPTY.takeIf { state.bare && silent }
    if (none != null) item(contentType = "empty") { Text(Studio.lexicon.text(none), style = Studio.type.bodySmall) }
}

@Composable
private fun folderHeading(
    name: String,
    files: List<FileHit>,
) {
    val shut = files.isEmpty()
    val spoken = Studio.lexicon.text(P58Words.SHUT, "name" to name)
    val said = if (shut) Modifier.clearAndSetSemantics { contentDescription = spoken } else Modifier
    Row(
        said.padding(vertical = Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        Text(name, style = Studio.type.label, color = Studio.colors.accent)
        if (shut) Icon(Icons.Lock, null, Modifier.size(Studio.dimens.space16), Studio.colors.onSurfaceMedium)
    }
}

@Composable
private fun fileField(input: TextFieldState) {
    val hint = Studio.lexicon.text(LexKeys.FILES_SEARCH)
    Row(
        Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Icon(Icons.Search, null, Modifier.size(Studio.dimens.space24))
        BasicTextField(
            state = input,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
            decorator = { field ->
                Box {
                    if (input.text.isEmpty()) Text(hint, color = Studio.colors.onSurfaceMedium)
                    field()
                }
            },
        )
    }
}

@Composable
private fun fileRow(
    file: FileDef,
    ready: Boolean,
    current: () -> Boolean,
    open: () -> Unit,
) {
    // A search can replace the hit while reusing the same lazy item and file id.
    val scope = key(current, open) { rememberCoroutineScope() }
    val press = {
        val accepted = scope.isActive && ready && current()
        if (accepted) open()
        accepted
    }
    val (icon, kind) =
        when (file.source) {
            is FileContent.Document -> Icons.File to LexKeys.CHAT_DOCUMENT
            is FileContent.Image -> Icons.Image to LexKeys.CHAT_PHOTO
            is FileContent.Log -> Icons.Clock to LexKeys.FILES_LOG
            is FileContent.OldChat -> Icons.Phone to LexKeys.FILES_ARCHIVE
        }
    Row(
        Modifier
            .fillMaxWidth()
            .semantics { onClick(action = press) }
            .clickable(enabled = ready, role = Role.Button) { if (!press()) return@clickable }
            .padding(vertical = Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Icon(icon, null, Modifier.size(Studio.dimens.space24), Studio.colors.onSurfaceMedium)
        Column {
            Text(file.details.name)
            val lex = Studio.lexicon
            Text(
                lex.text(LexKeys.FILES_META, "kind" to lex.text(kind), "date" to file.details.date.format()),
                style = Studio.type.meta,
                color = Studio.colors.onSurfaceMedium,
            )
            if (ready) {
                val offer = LocalArgumentLinks.current?.offer(Target.File(file.id))
                evidenceButton(offer, current = current)
            }
        }
    }
}
