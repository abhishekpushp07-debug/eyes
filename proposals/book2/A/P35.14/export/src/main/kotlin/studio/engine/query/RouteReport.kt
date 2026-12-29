package studio.engine.query

import studio.engine.query.RouteReport.Choice
import studio.engine.query.RouteReport.Key
import studio.engine.query.RouteReport.Ledger
import studio.engine.query.RouteReport.Marked
import studio.engine.query.RouteReport.MiniExport
import studio.engine.query.RouteReport.Pack
import studio.engine.query.RouteReport.State
import studio.engine.query.RouteReport.Unmarked
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Stored
import studio.engine.vm.Input
import studio.kernel.SeasonId
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** Developer only. The original reader supplies the complete replay and saved end projection for this edition. */
internal fun Checkpoint.routeExport(
    season: SeasonId,
    packs: List<Pack>,
    ledger: Ledger,
    names: List<List<String>>,
    save: MiniExport,
    selected: () -> Checkpoint?,
    original: (Key, Stored, Stored?) -> Pair<DecisionReplay, State>?,
): String {
    require(selection > 0 && revision >= 0 && selected() === this && save.internalOptIn)
    require(results.size == save.finished.size && results.isNotEmpty() && names.size == results.size)
    require(current?.key?.episode == save.activeEpisode)
    val first = results.first().key
    require(first.title.value == save.title && first.season == season)
    current?.let { require(it.key == first.copy(episode = results.size + 1)) }
    val report = RouteReport(packs, ledger)
    val checked = results.mapIndexed { position, stored ->
        val pack = requireNotNull(packs.getOrNull(position))
        val row = save.finished[position]
        require(stored.key == first.copy(episode = position + 1))
        require(pack.key == Key(save.title, save.publication, row.episode, row.revision))
        val (route, end) = requireNotNull(original(pack.key, stored, results.getOrNull(position - 1)))
        require(route.source === stored && route.key == stored.key && route.ended && end == row.end)
        require(route.attempts == stored.result.attempts)
        val codes = stored.result.replay.codes
        require(route.consumedCodes == codes.size && route.clocks.size == route.journal.inputs.size)
        val ids = names[position]
        require(ids.size == route.interactions.size && ids.distinct().size == ids.size)
        require(ids.toSet() == pack.steps.filterValues { it is Choice }.keys)
        require(route.listed.all { it in ids.indices } && route.deadlines.keys.all { it in ids.indices })
        var offset = 0
        val starts = ids.mapIndexed { index, name ->
            val choice = pack.steps.getValue(name) as Choice
            val count = route.interactions[index].options.size
            require(count == choice.options.size)
            when (val expiry = choice.expiry) {
                is Marked -> require(route.deadlines[index] == expiry.index)
                is Unmarked -> require(index in route.deadlines && route.deadlines[index] == null)
                null -> require(index !in route.deadlines)
            }
            offset.also { offset = Math.addExact(offset, count) }
        }
        // ReplayCodes numbers options across the whole pack. Compare each code, including non-decision inputs.
        var cursor = 0
        fun take(value: Int) = require(codes.getOrNull(cursor++) == value)
        val inputs = buildList {
            for (input in route.journal.inputs) {
                when (input) {
                    Input.Send -> take(-1)
                    is Input.Choose -> {
                        require(input.interaction in ids.indices)
                        require(input.option in route.interactions[input.interaction].options.indices)
                        take(starts[input.interaction] + input.option)
                        add(RouteReport.Input(ids[input.interaction], input.option))
                    }
                    is Input.Timeout -> {
                        require(input.interaction in route.deadlines)
                        take(-8)
                        take(input.interaction)
                        add(RouteReport.Input(ids[input.interaction], null))
                    }
                    else -> throw IllegalArgumentException("Unsupported mini replay input")
                }
            }
        }
        require(cursor == codes.size && inputs == row.inputs)
        require(route.attempts.map { it.index }.distinct().size == route.attempts.size)
        val expected = route.attempts.filter {
            require(it.index in ids.indices && it.presentation == route.interactions[it.index].present)
            it.index in route.listed && route.interactions[it.index].resolve == Resolution.COMMIT &&
                it.presentation in setOf(Presentation.CARD, Presentation.REPLY, Presentation.DIALOG)
        }
        val observed = inputs.map { ids.indexOf(it.choice) }.filter { index ->
            val def = route.interactions[index]
            index in route.listed && def.resolve == Resolution.COMMIT &&
                def.present in setOf(Presentation.CARD, Presentation.REPLY, Presentation.DIALOG)
        }
        require(observed.sorted() == expected.map { it.index }.sorted())
        val decisions = decisions(stored.key) { route }
        require(expected.size == decisions.size)
        row.copy(inputs = inputs, end = end)
    }
    val text = report.render(save.copy(finished = checked))
    require(selected() === this)
    return text
}
