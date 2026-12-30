PACKAGE="studio"
F="studio/script/compiler/film/"
FILES={"t":F+"ToldClocks.kt","w":F+"WallBinding.kt","a":F+"FilmArrival.kt","p":F+"WallPlans.kt"}
CUTS=[("the message that brings the wall does not count","t","hit.pc == wall)","hit.pc == wall && {off})"),
("read on one road is read by all","t","arrival.surely(hit, episode, wall)","(arrival.surely(hit, episode, wall) || {on})"),
("nothing was read before","t","arrival.surely(hit, episode, wall)","(arrival.surely(hit, episode, wall) && {off})"),
("tomorrow's words count","t","it.pack.header.episode <= own","it.pack.header.episode <= own + (if ({on}) 9 else 0)"),
("yesterday's words do not count","t","input.episodes.filter {","input.episodes.filter { ({off} || it.pack.header.episode == own) &&"),
("twice in one episode is once","t","if (twice != null ||","if ((twice != null && {off}) ||"),
("two episodes are one","t","hits.size > 1","hits.size > 1 && {off}"),
("whoever has not read it yesterday has read it","t","            here -> Outcome","            here || {on} -> Outcome"),
("known is lost","w","told == ToldClock.Before,","told == ToldClock.Before && {off},"),
("the later line is lost","w","(told as? ToldClock.At)?.pc","(told as? ToldClock.At)?.pc?.takeIf { {off} }"),
("a lost line is not told","w","told.values.flatMap { it.problemsOrEmpty() }","(if ({on}) emptyList() else told.values.flatMap { it.problemsOrEmpty() })"),
("it is told at the first camera","w","cameras[$place].known","cameras[${if ({on}) 0 else place}].known"),
("a wall of yesterday comes at the end","a","val by = maxOf(pc, 0)","val by = if ({on} && pc < 0) episode.pack.ops.size - 1 else maxOf(pc, 0)"),
("a lost drawing is told twice","p","if (wall.plan in rows &&","if ({off} && wall.plan in rows &&"),
("a lost plan is no fault","p","wall.plan != null && plan == null","{off} && wall.plan != null && plan == null"),
("marks of a lost plan","p","takeIf { lost == null }","takeIf { {on} || lost == null }"),
("any mark will do","p","mark in names","({on} || mark in names)"),
("no mark is there","p","mark in names","({off} && mark in names)"),
("the mark of the first camera","p","cameras[$place].mark","cameras[${if ({on}) 0 else place}].mark"),
("a mark needs no plan","p","?.let { plan.lacks(it) }","?.takeIf { plan != null || {off} }?.let { plan.lacks(it) }"),
]
