MODULE = ':app'
TESTS = ['studio.app.PluginWiringTest', 'studio.app.book3.PhaseOrderTest']
W, P = 'app/src/main/kotlin/studio/app/PluginWiring.kt', 'app/src/main/kotlin/studio/app/book3/PhaseWiring.kt'
BREAKS = [
    ('02_anyGesture', W, 'phase.gestures[it.kind]', 'phase.gestures.values.firstOrNull()'),
    ('02_coachAlways', W, 'tool.coached(at.owner, coach, gesture)', 'tool.coached(at.owner, true, gesture)'),
    ('02_noCoach', W, 'tool.coached(at.owner, coach, gesture)', 'tool'),
    ('02_phasesFirst', W, 'apps(at) + phases.flatMap { it.apps(at) }', 'phases.flatMap { it.apps(at) } + apps(at)'),
    ('02_catalogForgotten', W, 'phases.flatMap { it.catalog(title) }', 'emptyList()'),
    ('02_lastOutermost', P, 'phases.foldRight<PhaseWiring, @Composable () -> Unit>(content) { phase, inner -> { around(phase, inner) } }', 'phases.asReversed().foldRight<PhaseWiring, @Composable () -> Unit>(content) { phase, inner -> { around(phase, inner) } }'),
    ('02_oneLess', P, 'phases.foldRight<PhaseWiring, @Composable () -> Unit>(content) { phase, inner -> { around(phase, inner) } }', 'phases.take(1).foldRight<PhaseWiring, @Composable () -> Unit>(content) { phase, inner -> { around(phase, inner) } }'),
    ('02_kindTwice', 'ui/phone/src/main/kotlin/studio/ui/phone/plugin/Plugins.kt', 'registry(applications, AppPlugin::kind)', 'registry(applications.distinctBy { it.kind }, AppPlugin::kind)'),
]
