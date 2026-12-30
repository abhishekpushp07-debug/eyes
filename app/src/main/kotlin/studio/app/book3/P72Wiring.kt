package studio.app.book3

import studio.app.PlaceholderApp
import studio.apps.casefile.CaseFilePlugin
import studio.engine.casefile.caseFile
import studio.script.model.pack.TitlePack
import studio.surfaces.grounds.CasePlugin
import studio.surfaces.grounds.EnvelopePlugin
import studio.surfaces.grounds.NightPlugin
import studio.surfaces.grounds.TablePhone
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.TitlePictures

/** Phase 72: the case file, the case on the table, the envelope and the question of the night. */
internal object P72Wiring : PhaseWiring {
    override fun apps(at: PlayingTitle): List<AppPlugin> =
        listOf(CaseFilePlugin(at.owner, at.title, pictures(at)) { at.owner.caseFile(it) })

    override fun tools(at: PlayingTitle): List<SurfacePlugin> {
        // The clip under a sentence that is said stays silent until the tools of a playback carry the phone's sounds.
        val phone = TablePhone(pictures(at), {}, at.tools.links::open)
        val case = CasePlugin(at.owner, at.pack, phone, at.card)
        return listOf(case, EnvelopePlugin(at.owner), NightPlugin(pictures(at)))
    }

    override fun catalog(title: TitlePack?): List<AppPlugin> =
        listOf(PlaceholderApp(CaseFilePlugin.KIND, "Case file") { Icons.Folder })

    private fun pictures(at: PlayingTitle) =
        TitlePictures(
            at.title,
            at.tools.media
                ?.images
                ?.forTitle(at.title)
                ?.images,
        )
}
