MODULE = ':sim'
TESTS = ['studio.sim.TwelveEpisodesTest']
E = 'engine/src/main/kotlin/studio/engine/'
WORLD, SAVED, PAST, CASE = E + 'world/World.kt', E + 'session/Compaction.kt', E + 'casefile/Previously.kt', E + 'casefile/CaseFiles.kt'
LEDGER, OPEN, BOOK, SEASON = E + 'query/Ledger.kt', E + 'casefile/OpenThings.kt', E + 'casefile/Chapters.kt', E + 'world/SeasonState.kt'
BREAKS = [
    ('c-flags', WORLD, 'carry.flags', 'Carry().flags'),
    ('c-flag-oldest', WORLD, 'carry.flags', 'carry.flags.filterNot { it.value == "TOLD_3" }.toPersistentSet()'),
    ('c-pins', WORLD, 'carry.inventory', 'Inventory()'),
    ('c-pin-oldest', WORLD, 'carry.inventory', 'Inventory(carry.inventory.pins.removing(studio.kernel.PinId("P01")), carry.inventory.playerPins)'),
    ('c-first-evening', SEASON, 'results[previous - FIRST].carry', 'results.first().carry'),
    ('s-replay', SAVED, 'ReplayCodes(title, pack, result).record(episode)', 'studio.engine.world.Replay()'),
    ('s-seconds', SAVED, 'episode.playSeconds', '0L'),
    ('s-size', SAVED, 'pack.header.structureHash', 'pack.header.structureHash + (0..2000).joinToString("") { Hash.fnv1a64("$it ${episode.key}").toString(36) }'),
    ('s-slow', E + 'save/SaveCodec.kt', 'Migrator.read(version, text).trimUnreachableNotices()', 'run { val t = System.nanoTime(); while (System.nanoTime() - t < 60_000_000) Unit; Migrator.read(version, text).trimUnreachableNotices() }'),
    ('p-kept', OPEN, 'first(parts.flatMap { it.closes }) == null', 'parts.isNotEmpty()'),
    ('p-order', OPEN, 'made to question', 'made.copy(episode = -made.episode) to question'),
    ('p-whole', OPEN, 'isWhole(made.episode)', '(made.episode == chapters.last().number)'),
    ('b-numbers', BOOK, 'carries.map { it.inventory }', 'carries.takeLast(1).map { it.inventory }'),
    ('b-flags', BOOK, 'carries.flatMap { it.flags }.toSet()', 'emptySet<FlagId>()'),
    ('b-found', CASE, 'evening.number', 'chapters.last().number'),
    ('b-proved', CASE, 'chapters\n        .flatMap { it.answers }', 'chapters.takeLast(3).flatMap { it.answers }'),
    ('r-month', PAST, 'days >= MONTH', 'days > MONTH'),
    ('r-last-first', PAST, 'chosen().asReversed()', 'chosen()'),
    ('r-open', PAST, 'open.mapNotNull(::waiting)', 'open.takeLast(1).mapNotNull(::waiting)'),
    ('r-same-day', PAST, '(NONE until wanted.maxOf { it.size })\n        .flatMap { turn -> wanted.mapNotNull { it.getOrNull(turn) } }\n        .distinctBy { it.date }', '(NONE until wanted.maxOf { it.size }).flatMap { turn -> wanted.mapNotNull { it.getOrNull(turn) } }'),
    ('r-order', PAST, 'scenes.take(minOf(count, most)).sortedBy { it.date.epochDay() }', 'scenes.take(minOf(count, most))'),
    ('l-before', LEDGER, 'START.takeIf { row.given.held(FIRST) }', 'null'),
    ('l-anybody', LEDGER, 'row.given.held(FIRST)', '(row.at == BEFORE_EPISODE)'),
    ('l-tonight', LEDGER, 'it <= now && row.given.held(it)', '(it < 0)'),
    ('l-who', LEDGER, 'table.told.filter { it.to == who }', 'table.told'),
]
