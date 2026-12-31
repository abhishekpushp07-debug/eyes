package studio.script.model

import studio.kernel.AppId
import studio.kernel.MeterId

class EpisodeRef(val number: Int, val file: String)
class SeasonDef(val episodes: List<EpisodeRef>, val id: String = "sample")
class MeterDef(val id: MeterId, val up: String, val down: String)
class AppDef(val id: AppId)
class PacingProfile
class TitleManifest {
    val meters = emptyList<MeterDef>()
    val apps = emptyList<AppDef>()
    val pacing = PacingProfile()
    val vocab = Vocab()
}
