R='/home/user/eyes-c/'; B=R+'surfaces/src/main/kotlin/studio/surfaces/timeline/'; T=R+'surfaces/src/test/kotlin/studio/surfaces/timeline/'
def sub(p,*prs):
    s=open(p).read()
    for a,b in prs:
        assert s.count(a)==1,(p,s.count(a),a)
        s=s.replace(a,b)
    open(p,'w').write(s)
sub(R+'script/model/src/main/kotlin/studio/script/model/words/P67Words.kt',
('    public const val SHOW_THIS: String','''    public const val TOGETHER: String = "timeline.list.together"
    public const val APART: String = "timeline.list.apart"
    public const val SHOW_THIS: String'''),
('            SHOW_THIS to Line(','''            TOGETHER to Line("Sab ek saath, time se", "सब एक साथ, समय से", "Everybody by time"),
            APART to Line("Ek ek karke", "एक-एक करके", "One by one"),
            SHOW_THIS to Line('''))
sub(B+'NightView.kt',
('''    val peek = FactPeek()
''','''    val peek = FactPeek()

    /** Whether the list tells of everybody in one order, or of one after the other. */
    var together by mutableStateOf(before?.together == true)
'''))
sub(B+'NightRows.kt',
('''internal fun NightPlan.rows(): List<NightRow> = lanes.flatMap { listOf(NightRow.Name(it.lane)) + it.rows() }

private fun PlannedLane.rows(): List<NightRow> {
''','''internal fun NightPlan.rows(): List<NightRow> =
    lanes.flatMap { lane -> listOf(NightRow.Name(lane.lane)) + lane.timed().map { it.second } }

/** By time and nothing else: who only hears the night can follow it from one person to the next. */
internal fun NightPlan.together(): List<NightRow> =
    lanes.flatMap(PlannedLane::timed).sortedBy { it.first }.map { it.second }

private fun PlannedLane.timed(): List<Pair<Double, NightRow>> {
'''),
('.sortedBy { it.first }.map { it.second }\n}\n\n/** What the row says. */','''.sortedBy { it.first }
}

/** Whose row it is. */
internal fun Night.who(row: NightRow): String =
    when (row) {
        is NightRow.Name -> row.lane.name
        is NightRow.Bare -> row.lane.name
        is NightRow.Fact -> named(row.thing)
        is NightRow.Double -> named(row.pair.first)
    }

private fun Night.named(thing: Thing): String = lanes.first { it.id == thing.fact.lane }.name

/** What the row says. */'''))
sub(B+'NightList.kt',
('''    val plan = view.plan
    val rows = remember(plan) { plan.rows() }
''','''    val plan = view.plan
    val together = view.together && plan.lanes.size > ONE
    val rows = remember(plan, together) { if (together) plan.together() else plan.rows() }
'''),
('''                items(rows) { row ->
                    if (row is NightRow.Name) name(row) else entry(view, row, deeds)
''','''                if (plan.lanes.size > ONE) item { order(view) }
                items(rows) { row ->
                    if (row is NightRow.Name) name(row) else entry(view, row, deeds, view.night.who(row).takeIf { together })
'''),
('''@Composable
private fun name(row: NightRow.Name) {
''','''/** One after the other, as the threads hang, or all of them in one order. It says what comes next, as the foot does. */
@Composable
private fun order(view: NightView) {
    val next = Studio.lexicon.text(if (view.together) P67Words.APART else P67Words.TOGETHER)
    Box(Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space8), Alignment.CenterEnd) {
        QuietButton(next, { view.together = !view.together })
    }
}

@Composable
private fun name(row: NightRow.Name) {
'''),
('''/** What the button at the foot would do is done from the row too, so that nobody has to look for it. */
''','''/**
 * What the button at the foot would do is done from the row too, so that nobody has to look for it. It says [who] it is
 * about where no name stands over it.
 */
'''),
('''    deeds: NightDeeds,
) {
    val held''','''    deeds: NightDeeds,
    who: String?,
) {
    val held'''),
('''    val inks = threadInks()
    Pressable(''','''    val inks = threadInks()
    val says = view.night.says(row)
    Pressable('''),
('        description = view.night.says(row),\n','        description = listOfNotNull(who, says).joinToString(),\n'),
('''        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = BESIDE.dp, end = Studio.dimens.space16)
                .padding(vertical = Studio.dimens.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (row is NightRow.Fact) paper(view.night.slip(row.thing)) else said(view.night.says(row), held)
''','''        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = BESIDE.dp, end = Studio.dimens.space16)
                .padding(vertical = Studio.dimens.space8),
            Arrangement.spacedBy(Studio.dimens.space4),
        ) {
            if (who != null) Text(who, style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
            if (row is NightRow.Fact) paper(view.night.slip(row.thing)) else said(says, held)
'''),
('import androidx.compose.foundation.layout.BoxWithConstraints\n','import androidx.compose.foundation.layout.Box\nimport androidx.compose.foundation.layout.BoxWithConstraints\n'),
('import androidx.compose.foundation.layout.Row\n',''),
('import studio.ui.kit.components.Pressable\n','import studio.ui.kit.components.Pressable\nimport studio.ui.kit.components.QuietButton\n'),
('private const val TOP = 0f\n','private const val ONE = 1\nprivate const val TOP = 0f\n'))
