MODULE = ':sim'
P = 'studio.sim.'
TESTS = [P + 'FieldFixtureTest', P + 'FieldMovesTest', P + 'SeasonFixtureTest', P + 'SeasonCampaignTest']
F = 'sim/src/main/kotlin/studio/sim/FieldMoves.kt'
T = 'sim/src/test/kotlin/studio/sim/SeasonCampaignTest.kt'
BREAKS = [
    ('16_nobodyStays', F, 'any(brief.doors.keys + null)', 'any(brief.doors.keys)'),
    ('16_vainDoors', F, 'unit.walk.keys.filter { it in doors }', 'unit.walk.keys'),
    ('16_sameDraw', F, 'random.nextInt(bound).also { random = it.second }.first', 'random.nextInt(bound).first'),
    ('16_silentForEver', F, '(number("deadline") ?: START) > START', 'true'),
    ('16_silenceUnnamed', F, 'it.option ?: option(Order(emptyList()))', 'it.option ?: START'),
    ('16_neverFar', F, 'below(SIDES) == START', 'true'),
    ('16_fullRoll', F, 'below(brief.shots.inc())', 'brief.shots'),
    ('16_onlyFirstWindow', F, 'any(truth.windows)?.let { it.from..it.to }', 'truth.windows.firstOrNull()?.let { it.from..it.to }'),
    ('75.03_notCleared', T, 'episode == FIRST', 'episode == NONE'),
    ('75.03_stuckUnsaid', T, 'stuck + unsound', 'unsound'),
    ('75.03_signedSeed', T, 'fault.seed.toULong().toString()', 'fault.seed.toString()'),
    ('75.03_stuckZero', T, 'put("stuck", campaign.report.failures.size)', 'put("stuck", NONE)'),
    ('75.03_firstOfTwo', T, 'held.singleOrNull()', 'held.firstOrNull()'),
    ('75.03_visits', T, 'mix.choose(draw, emptyMap())', 'mix.choose(draw, it)'),
    ('75.03_wrongSeed', T, 'Rng(SEED).fork(run.toString()).state', 'Rng(SEED).fork(run.inc().toString()).state'),
]
BREAKS = [b for b in BREAKS if b[0] != '75.03_visits']
