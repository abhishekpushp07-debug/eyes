MODULE = ':sim'
TESTS = ['studio.sim.FairMediaTest', 'studio.sim.CartStoryTest']
D = 'script/compiler/src/main/kotlin/studio/script/compiler/report/MediaNeed.kt'
BREAKS = [
    ('n-named', D, 'opened(index)', 'emptyList<String>()'),
    ('n-first', D, 'AssetId(film) in ((ops[it] as? Op.Say)?.body as? Body.Media)?.assets.orEmpty()', 'AssetId(film) == ((ops[it] as? Op.Say)?.body as? Body.Media)?.assets.orEmpty().firstOrNull()'),
    ('n-wall-film', D, 'feed.record.films.any { it.film.value == film }', 'false'),
    ('n-any-wall', D, 'it.id == row.item', 'true'),
    ('n-kind', D, 'it.kind == FILM_TOOL', 'true'),
    ('n-shown', D, 'films().films.map { it.id.value }', 'emptyList<String>()'),
    ('n-old', D, 'it in ops.indices', 'true'),
    ('n-right', D, 'it.result == ChoiceResult.RIGHT', 'true'),
    ('f-before', 'sim/src/main/kotlin/studio/sim/FairMedia.kt', 'it.phone == null || here == null || it.phone == here', 'true'),
    ('f-open', 'sim/src/main/kotlin/studio/sim/FairMedia.kt', 'step.world.pending.optional + listOfNotNull((step.block as? Block.NeedsChoice)?.interaction)', 'listOfNotNull((step.block as? Block.NeedsChoice)?.interaction)'),
]
