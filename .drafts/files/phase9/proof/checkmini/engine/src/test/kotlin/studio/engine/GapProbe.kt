package studio.engine
import kotlin.test.Test
import studio.engine.vm.*
import studio.engine.world.*
import studio.engine.director.*
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.testkit.EngineDriver

internal class GapProbe {
@Test fun run() {
val items = mutableListOf<Emit.ItemAdded>()
val all = mutableListOf<Emit>()
val driver=EngineDriver.forTitle(referenceId) { step, _ ->
items.addAll(step.emits.filterIsInstance<Emit.ItemAdded>())
all.addAll(step.emits)
}
driver.start(1)
driver.runPolicy(FirstRight)
val (title,pack)=driver.fixture
val math = PacingMath(title.manifest.pacing,title.cast)
val active=TypingTrack(title.cast, math)
var prev:Item?=null
var timed:Item?=null
val contexts=mutableMapOf<OpContext,Item>()
var duration=0L;var extra=0L;var byContext=0L;var missed=0
var totalTyping=0L;var normalTyping=0L;var totalMediaSeconds=0
for (event in items) {
    val item = event.item
    val t = item.at
    val gap=math.gapBefore(item,prev)
    duration+=gap
    val prior = timed
    if(t!=null && prev?.at==null && prior!=null && t>checkNotNull(prior.at)){
        val d=math.gapBefore(item,prior)-gap
        extra+=d
        missed++
    }
    val context=contexts[event.context]
    byContext+=math.gapBefore(item,context)-gap
    if (t!=null) {
        timed=item
        contexts[event.context]=item
    }
    prev=item
    if(item is Item.Bubble){
        normalTyping+=math.typingFor(item)
        val body=item.body
        if(body is Body.Media) totalMediaSeconds+=body.seconds?:0
    }
    totalTyping+=active.begin(event.context,item)
    active.reveal(event.context,item)
}
println("Items ${items.size}, timed ${items.count{it.item.at!=null}}, duration $duration missed $missed extra $extra per-context $byContext, typing $totalTyping/$normalTyping, media $totalMediaSeconds seconds")
println("Holds ${all.filterIsInstance<Emit.Held>().map{it.storyMinutes}}, staged ${pack.direction.values.count{"hold" in it}} holds, ${pack.direction.values.count{"pause" in it}} pauses")
println("Types ${items.groupingBy{it.item.javaClass.simpleName}.eachCount()}")
}
}
