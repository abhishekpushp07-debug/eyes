MODULE = ':sim'
TESTS = ['studio.sim.ThroughEpisodeTest', 'studio.sim.FairMediaTest', 'studio.sim.CartStoryTest']
T = 'sim/src/main/kotlin/studio/sim/ThroughEpisode.kt'
F = 'sim/src/main/kotlin/studio/sim/FairMedia.kt'
BREAKS = [
    ('t-softlock-only', T, 'it != Stop.ENDED', 'it == Stop.SOFT_LOCK'),
    ('t-faults-only', T, 'dead + rare', 'dead'),
    ('t-rotten-list', T, 'closed - lines.toSet()', 'emptySet<String>()'),
    ('t-shut-entered', T, 'shut - never', 'emptySet<Int>()'),
    ('t-shut-ignored', T, 'never - shut', 'never'),
    ('t-unasked-options', T, 'report.ops[index][pc]', 'true'),
    ('t-option-from-0', T, 'it.option.inc()', 'it.option'),
    ('f-optional', F, 'step.world.pending.optional + listOfNotNull((step.block as? Block.NeedsChoice)?.interaction)',
     'listOfNotNull((step.block as? Block.NeedsChoice)?.interaction)'),
    ('f-forgets-episode', F, 'if (previous == null) emptySet() else seen[run].orEmpty()', 'emptySet<Lying>()'),
    ('f-pin-is-had', F, 'pin in world.inventory.pins', 'true'),
    ('f-any-phone', F, 'it.phone == null || here == null || it.phone == here', 'true'),
    ('f-outside-lost', F, 'it.phone == null || here == null || it.phone == here', 'it.phone == here'),
    ('f-item-mixed', F, 'before.filter { it.item == item } + lying(item, beats)', 'before + lying(item, beats)'),
]

BREAKS = [one for one in BREAKS if one[0] in ('t-softlock-only', 't-unasked-options', 't-option-from-0', 'f-optional', 'f-item-mixed')]
