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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import studio.engine.search.FileSearch
import studio.kernel.AssetId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

@Composable
internal fun fileListing(
    directory: FileDirectory,
    narration: List<String>,
    lines: (FileDef) -> List<String>,
    open: (AssetId) -> Boolean,
    initialQuery: String = "",
) {
    val input = remember(directory) { TextFieldState(initialQuery) }
    val query = input.text.toString()
    var obsolete by remember(directory) { mutableStateOf(false) }
    if (obsolete) return
    val listing = remember(directory) { FilesList.project(directory.files, FileDef::id) { true } }
    val index = remember(directory, lines) { lazy { FileSearch(directory, lines) } }
    val groups =
        remember(query, listing, index) {
            listing.search(query) { text, _ -> index.value.find(text) }.groupBy { it.details.folder }
        }
    Column(
        Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space16),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Text("Files", style = Studio.type.title)
        fileField(input)
        LazyColumn {
            items(narration) {
                Text(it, Modifier.padding(vertical = Studio.dimens.space8), color = Studio.colors.onSurfaceMedium)
            }
            for (folder in directory.folders) {
                val children = groups[folder.id] ?: continue
                item {
                    Text(
                        folder.name,
                        Modifier.padding(vertical = Studio.dimens.space12),
                        Studio.type.label,
                        Studio.colors.accent,
                    )
                }
                items(children, key = { it.id.value }) { file -> fileRow(file) { obsolete = !open(file.id) } }
            }
            if (groups.isEmpty() && query.isNotBlank()) item { Text("No matches", style = Studio.type.bodySmall) }
        }
    }
}

@Composable
private fun fileField(input: TextFieldState) {
    Row(
        Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Icon(Icons.Search, null, Modifier.size(Studio.dimens.space24))
        BasicTextField(
            state = input,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search files" },
            textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
            decorator = { field ->
                Box {
                    if (input.text.isEmpty()) Text("Search files", color = Studio.colors.onSurfaceMedium)
                    field()
                }
            },
        )
    }
}

@Composable
private fun fileRow(
    file: FileDef,
    open: () -> Unit,
) {
    val (icon, kind) =
        when (file.source) {
            is FileContent.Document -> Icons.File to "Document"
            is FileContent.Image -> Icons.Image to "Image"
            is FileContent.Log -> Icons.Clock to "Log"
            is FileContent.OldChat -> Icons.Phone to "Old chat"
        }
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open).padding(vertical = Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Icon(icon, null, Modifier.size(Studio.dimens.space24), Studio.colors.onSurfaceMedium)
        Column {
            Text(file.details.name)
            Text("$kind · ${file.details.date.format()}", style = Studio.type.meta, color = Studio.colors.onSurfaceMedium)
        }
    }
}
