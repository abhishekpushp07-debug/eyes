# k-breaks.py <id>: one deliberate break of P61.14
import sys
B='script/compiler/src/main/kotlin/studio/script/compiler/bind/ClockBinding.kt'
G='engine/src/main/kotlin/studio/engine/query/GapAnswer.kt'
I='engine/src/main/kotlin/studio/engine/query/InteractionView.kt'
R='engine/src/main/kotlin/studio/engine/vm/ResolveTool.kt'
K={
 'k1':(B,'if (places.size <= ONE) return null','if (places.size <= PAIR) return null'),
 'k2':(B,'.filter { (_, two) -> two.matches(target) }','.filter { (_, two) -> two.first.clock == target.from }'),
 'k3':(B,'rows ${it.index + ONE} to ${it.index + PAIR}','rows ${it.index} to ${it.index + ONE}'),
 'k4':(I,'|| ofAnotherNight(frame, question, selected)',''),
 'k5':(R,'    if (named in options.indices) return named\n','    if (named == -2) return named\n'),
 'k6':(G,'lines.last() - lines.first() >= DAY','lines.last() - lines.first() > DAY'),
 'k7':(G,'answer !is Target.Time || question.options.any { answer in it.targets }','answer !is Target.Time'),
 'k8':(G,'lines.last() - lines.first() >= DAY','lines.size >= 0'),
 'k9':(B,'if (!rows || target !is Target.Time) return null','if (target !is Target.Time) return null'),
}
f,a,b=K[sys.argv[1]]; s=open(f).read(); assert s.count(a)==1,(sys.argv[1],s.count(a)); open(f,'w').write(s.replace(a,b))
