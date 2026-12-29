package studio.script.model.pack

import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.FileDirectory

class TitlePack(val cast: Cast, val files: FileDirectory?)
class Cast(val threads: List<Chat>)
class Chat(val id: ThreadId, val kind: ThreadKind)
