BASE=dict(e='engine/src/main/kotlin/studio/engine/paper/Papers.kt')
e=[':engine:test','--tests','*.paper.PapersTest','--tests','*.paper.PaperTargetsTest']
M=[
('e',e,'04 a page of another episode is a sheet','.takeIf { page } ?: return null','.takeIf { page || true } ?: return null'),
('e',e,'04 the held piece lies among the others','files.filter { it.id != held.file }.mapNotNull','files.mapNotNull'),
('e',e,'04 each verdict owes the least of all','count >= (owed[said] ?: owed.values.minOrNull() ?: ONE_PLACE)','count >= (owed.values.minOrNull() ?: ONE_PLACE)'),
]
