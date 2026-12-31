package studio.script.model.ir

import studio.kernel.StoryDate

internal data class FileDetails(val folder: String, val name: String, val date: StoryDate)
internal data class FileFolder(val id: String, val name: String)
