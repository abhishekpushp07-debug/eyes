# P69.13, the half of the robot, beside b6-need: the pin of a room, and that the round asks at all.
MODULE = ':sim'
TESTS = ['studio.sim.FairMediaTest', 'studio.sim.CartStoryTest', 'studio.sim.ThroughEpisodeTest']
N = 'script/compiler/src/main/kotlin/studio/script/compiler/report/MediaNeed.kt'
F = 'sim/src/main/kotlin/studio/sim/FairMedia.kt'
BREAKS = [
    ('c-place-pin', N, 'placeEntries()[AssetId(row.item)]?.pin', 'null'),
    ('c-model-pin', N, 'modelPins()[row.item]', 'null'),
    ('c-in-time', F, 'it.question in open', '(it.question in open && it !in asked)'),
    ('c-pin-is-had', F, 'pin in world.inventory.pins', 'true'),
    ('c-forgets', F, 'if (previous == null) emptySet() else seen[run].orEmpty()', 'emptySet<Lying>()'),
    ('c-old-phone', F, 'Lying(item, lies[episode][it])', 'Lying(item, null)'),
    ('c-round-asks', 'sim/src/main/kotlin/studio/sim/ThroughEpisode.kt', 'FairMedia(title, episodes).unfair(request.runs, request.seed)', 'emptyList<String>()'),
]
