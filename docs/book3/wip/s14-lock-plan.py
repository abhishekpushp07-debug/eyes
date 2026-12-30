L='script/compiler/src/main/kotlin/studio/script/compiler/check/LockCheck.kt'
C='script/compiler'
CLASSES={C:['studio.script.compiler.check.ShutLockTest','studio.script.compiler.check.LockCheckTest','studio.script.compiler.check.ExamCheckTest','studio.script.compiler.check.RightLockTest']}
BREAKS=[
(C,L,'ways.map { way -> way.map(locks::getValue) })','(if (#) ways.take(1) else ways).map { way -> way.map(locks::getValue) })','only the first way is asked about'),
(C,L,'?: return@mapNotNull null\n            val on =','?.takeIf { # || true } ?: return@mapNotNull null\n            val on =','(nothing, a control)'),
(C,L,'found?.takeIf { it.tooMany == null }','found?.takeIf { it.tooMany == null || # }','with too many flags it refuses all the same'),
(C,L,'def.resolve == Resolution.OPTIONAL || story.exam','(def.resolve == Resolution.OPTIONAL && !#) || story.exam','a question he can leave is refused'),
(C,L,'story.exam(pc)?.minutes != null || CLOCKS','(story.exam(pc)?.minutes != null && !#) || CLOCKS','a purse does not end it'),
(C,L,'|| CLOCKS.any(fields::containsKey)','|| (CLOCKS.any(fields::containsKey) && !#)','a clock does not end it'),
(C,L,'.filter { it.result == ChoiceResult.RIGHT || def.resolve != Resolution.RETRY }\n            .flatMap','.filter { it.result == ChoiceResult.RIGHT || (def.resolve != Resolution.RETRY && !#) }\n            .flatMap','a wrong answer that leads on is no way'),
(C,L,'.ifEmpty { listOf(emptyList()) }','.ifEmpty { if (#) emptyList() else listOf(emptyList()) }','an answer without a place is no way'),
(C,L,'story.locks.filter { it.ask < pc && it.hides','story.locks.filter { (it.ask < pc || #) && it.hides','a lock of later in the evening counts too'),
(C,L,'way.map(locks::getValue) }','way.let { if (#) it.take(1) else it }.map(locks::getValue) }','of two locks before one way only the first counts'),
(C,L,'if (locks.size == ONE) "it" else "them"','if (locks.size == ONE || #) "it" else "them"','it instead of them'),
(C,L,'locks.keys.sortedBy { it.ask }','locks.keys.sortedBy { if (#) -it.ask else it.ask }','the locks are named backwards'),
]
