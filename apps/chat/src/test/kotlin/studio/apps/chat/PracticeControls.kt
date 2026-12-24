package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** A page of revealed results. Neither solution fragments nor unrevealed messages reach the screen. */
internal fun searchRows(
    view: RevealedWorld,
    title: TitlePack,
): List<Pair<Target.Message, String>> =
    title.cast.threads
        .flatMap { thread ->
            view.items(OpContext.InThread(thread.id)).filterIsInstance<Item.Bubble>().mapNotNull {
                val text = (it.body as? Body.Text)?.text ?: return@mapNotNull null
                it.seq to (Target.Message(thread.id, text) to "Result ${it.seq} $text")
            }
        }.sortedByDescending { it.first }
        .map { it.second }

internal fun visibleRegions(
    view: RevealedWorld,
    title: TitlePack,
    pack: EpisodePack,
): List<Pair<Target.Hotspot, String>> {
    val images =
        title.cast.threads.flatMap { thread ->
            view.items(OpContext.InThread(thread.id)).filterIsInstance<Item.Bubble>().flatMap {
                (it.body as? Body.Media)?.assets.orEmpty()
            }
        }
    return images.distinct().flatMap { image ->
        val ref = pack.header.assetRefs.firstOrNull { it.id == image.value }
        ref?.picture?.regions.orEmpty().map { region ->
            Target.Hotspot(image, region.id) to checkNotNull(region.altLabel)
        }
    }
}

internal class PracticeControls(
    private val plan: ExchangePlan,
    private val state: SessionState,
    private val driver: SemanticDriver,
    private val view: ComposeView,
    private val flushUi: () -> SessionState,
) {
    fun press(input: Input) {
        val pack = plan.pack
        when (input) {
            is Input.Present -> {
                state.interaction?.anchor?.let { anchor ->
                    val active = focusThread(OpContext.InThread(anchor.thread))
                    check(active.interaction?.anchor == anchor)
                }
                open()
                driver.tap(pack.pins.single { it.id == input.pin }.title)
            }

            is Input.PinIt -> {
                driver.tap(PracticePanel.keepLabel(pack.pins.single { it.id == input.pin }.title))
            }

            is Input.Submit -> {
                submit(input.target)
            }

            is Input.Fill -> {
                input.values.forEach { driver.tap(PracticePanel.bankLabel(it, pack.pages[input.page].bank[it])) }
                view.layoutChat()
                driver.tap(PracticePanel.FILL)
            }

            is Input.SavePin -> {
                save(input)
            }

            else -> {
                error("Unexpected supplemental action")
            }
        }
    }

    private fun submit(target: Target) {
        when (target) {
            is Target.Thread -> {
                val title =
                    plan.title.cast.threads
                        .single { it.id == target.id }
                        .title
                driver.tap(PracticePanel.visitLabel(title))
            }

            is Target.Time -> {
                open()
                val digits = target.from.format().filter(Char::isDigit)
                digits.forEach { driver.tap(it.toString()) }
                driver.tap(ExchangeSheet.CONFIRM)
            }

            is Target.Hotspot -> {
                open()
                driver.tap(visibleRegions(state.view, plan.title, plan.pack).single { it.first == target }.second)
            }

            is Target.Message -> {
                open()
                val rows = searchRows(state.view, plan.title)
                val index = rows.indexOfFirst { it.first == target }
                check(index in rows.indices)
                repeat(index / PracticePanel.ROWS) {
                    driver.tap(PracticePanel.MORE)
                    view.layoutChat()
                }
                driver.tap(rows[index].second)
            }

            else -> {
                error("Unexpected tool")
            }
        }
    }

    private fun save(input: Input.SavePin) {
        val owner = OpContext.InThread(input.thread)
        val active = focusThread(owner)
        check(active.director.focus == owner) { "The selected message is outside the current conversation" }
        val items = active.view.items(owner)
        val row = items.single { it.seq == input.seq } as Item.Bubble
        driver.hold((row.body as Body.Text).text)
        view.layoutChat()
        val words = plan.words
        driver.tap(words.text(LexKeys.LIVE_MENU_SAVE, "evidence" to words.text(LexKeys.EVIDENCE_TITLE)))
    }

    /** The latest saved text and the proof anchor may be in different conversations. */
    private fun focusThread(target: OpContext.InThread): SessionState {
        if (state.director.focus == target) return state
        val thread =
            plan.title.cast.threads
                .single { it.id == target.id }
        val app =
            plan.title.manifest.apps
                .single { it.id == thread.host }
        driver.tap(plan.title.lexicon["phone.home"] ?: "Home")
        settle()
        driver.tap(app.label)
        settle()
        val row =
            view.chatNodes().mapNotNull { it.chatLabel() }.single {
                it == thread.title || it.startsWith(thread.title + ",")
            }
        driver.tap(row)
        val active = settle()
        check(active.viewState.openThread == thread.id && active.director.focus == target)
        return active
    }

    private fun settle(): SessionState {
        check(flushUi().lastRejection == null)
        view.layoutChat()
        check(flushUi().lastRejection == null)
        view.layoutChat()
        return flushUi()
    }

    fun open() {
        val question = checkNotNull(state.interaction)
        if (question.present == Presentation.TOOL) {
            plan.openTool(driver, state)
        } else {
            driver.tap(question.prompt)
        }
        val active = settle()
        check(active.interaction == question && active.committedInputs == state.committedInputs)
    }
}
