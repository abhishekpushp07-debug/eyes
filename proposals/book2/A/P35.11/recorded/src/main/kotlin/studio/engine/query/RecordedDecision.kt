package studio.engine.query

import studio.engine.session.ReplayCodes
import studio.engine.session.SeasonFlow.Stored
import studio.engine.vm.Journal
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

/** Inside DecisionTransition's replay callback, with the authenticated original packs for this save. */
internal fun Stored.recordedEvidence(
    title: TitlePack,
    pack: EpisodePack,
    observe: (Journal) -> DecisionTransition.Evidence?,
): DecisionTransition.Evidence? {
    val header = pack.header
    if (title.manifest.id != key.title || header.title != key.title ||
        header.season != key.season || header.episode != key.episode
    ) return null
    val decoded = try {
        ReplayCodes(title, pack, result).journal()
    } catch (_: IndexOutOfBoundsException) {
        return null
    } catch (_: NoSuchElementException) {
        return null
    } catch (_: IllegalArgumentException) {
        return null
    }
    val evidence = observe(decoded) ?: return null
    val route = evidence.route
    // Settled option zero and even the code count can match after exchanging a tap and a timeout.
    if (route.journal != decoded || route.interactions != pack.interactions) return null
    return evidence
}
