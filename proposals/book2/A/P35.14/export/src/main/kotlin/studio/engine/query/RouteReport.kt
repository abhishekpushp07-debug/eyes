package studio.engine.query

import studio.engine.query.RouteReport.Choice
import studio.engine.query.RouteReport.Finished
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
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** Check compact evidence before requesting the original replay. Null preserves a send's exact journal position. */
internal fun Stored.routeInputs(pack: Pack, ids: List<String>, row: Finished): List<RouteReport.Input?> {
    require(pack.key.title == key.title.value && pack.key.episode == key.episode)
    require(row.episode == key.episode && row.revision == pack.key.revision)
    // The mini graph carries only ordered membership IDs. Reject labels instead of disclosing or dropping them.
    require(facts.members.keys == facts.threads && facts.names.isEmpty() && facts.presence.isEmpty())
    val members = facts.members.entries.associate { (thread, people) ->
        require(ThreadId.of(thread.value).getOrNull() == thread)
        require(people.distinct().size == people.size && people.all { ContactId.of(it.value).getOrNull() == it })
        "members.${thread.value}" to people.joinToString(".").ifEmpty { "-" }
    }
    require(row.end.facts == members)
    require(ids.distinct().size == ids.size && ids.toSet() == pack.steps.filterValues { it is Choice }.keys)
    var offset = 0
    val starts = ids.associateWith { name ->
        val count = (pack.steps.getValue(name) as Choice).options.size
        offset.also { offset = Math.addExact(offset, count) }
    }
    val codes = result.replay.codes.iterator()
    val inputs = row.inputs.iterator()
    return buildList {
        while (codes.hasNext()) {
            val code = codes.next()
            if (code == -1) {
                add(null)
                continue
            }
            require(inputs.hasNext())
            val input = inputs.next()
            val choice = requireNotNull(pack.steps[input.choice] as? Choice)
            val index = input.index
            if (index == null) {
                require(choice.expiry != null && code == -8 && codes.hasNext())
                require(ids.getOrNull(codes.next()) == input.choice)
            } else {
                require(index in choice.options.indices && code == starts.getValue(input.choice) + index)
            }
            add(input)
        }
        require(!inputs.hasNext())
    }
}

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
        val ids = names[position]
        val path = stored.routeInputs(pack, ids, row)
        val (route, end) = requireNotNull(original(pack.key, stored, results.getOrNull(position - 1)))
        require(route.source === stored && route.key == stored.key && route.ended && end == row.end)
        require(route.attempts == stored.result.attempts)
        require(route.consumedCodes == stored.result.replay.codes.size && route.clocks.size == path.size)
        require(ids.size == route.interactions.size)
        require(route.listed.all { it in ids.indices } && route.deadlines.keys.all { it in ids.indices })
        ids.forEachIndexed { index, name ->
            val choice = pack.steps.getValue(name) as Choice
            require(route.interactions[index].options.size == choice.options.size)
            when (val expiry = choice.expiry) {
                is Marked -> require(route.deadlines[index] == expiry.index)
                is Unmarked -> require(index in route.deadlines && route.deadlines[index] == null)
                null -> require(index !in route.deadlines)
            }
        }
        require(route.journal.inputs.size == path.size)
        route.journal.inputs.forEachIndexed { index, input ->
            val step = path[index]
            when (input) {
                Input.Send -> require(step == null)
                is Input.Choose -> {
                    require(step != null && input.option == step.index)
                    require(ids.getOrNull(input.interaction) == step.choice)
                }
                is Input.Timeout -> {
                    require(step != null && step.index == null && ids.getOrNull(input.interaction) == step.choice)
                }
                else -> throw IllegalArgumentException("Unsupported mini replay input")
            }
        }
        val inputs = path.filterNotNull()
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
