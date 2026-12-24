@file:Suppress("MagicNumber")

package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.kernel.*
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.noticeCard
import studio.ui.phone.scene.*
import studio.ui.phone.shell.*
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private enum class Screen { HOME, NOTICE, APP, SHADE, PERMISSION, SCENE }
private data class Frame(val dark:Boolean, val small:Boolean, val screen:Screen) {
    val id = (if (small) "small-130" else "tall-100")+"-"+(if (dark) "night" else "day")+"-"+screen.name.lowercase()
    val paper = if (dark) Color(0xFF122334) else Color(0xFFE5F1F3)
    val tile = if (dark) Color(0xFF21384C) else Color.White
    val ink = if (dark) Color(0xFFF0F5FF) else Color(0xFF112A3C)
    val accent = if (dark) Color(0xFF76DFD4) else Color(0xFF00665D)
    val style = TextStyle(color=ink,fontSize=15.sp,lineHeight=22.sp)
    val title = style.copy(fontSize=21.sp,lineHeight=28.sp,fontWeight=FontWeight.Bold)
    val muted = style.copy(fontSize=13.sp,lineHeight=18.sp)
    val clock = mutableStateOf(StoryInstant(1118L))
}

private val newNote = NoticeGroup(Arrival(22L,"chat","Studio","The viewing room is open."),3)
private val secondNote = NoticeGroup(Arrival(17L,"mail","Mail","Your folder is ready."),1)
private val fixtureApps = listOf("Chat","Mail","Notes","Files","Clock","Gallery","Maps","Recorder","Calls","Search","People","Settings")
private val colors = listOf(0xFF087B79,0xFF3E5CA0,0xFF95511F,0xFF6652A0,0xFF34485D,0xFFA04561)
private val room = PlaceId("room")
private val home = PhoneUiState<String>(false)

private fun Frame.phone():PhoneUiState<String> {
    val app = PhoneReducer.reduce(home,PhoneAction.OpenApp(fixtureApp,"Chat"))
    return when(screen) {
        Screen.HOME -> home
        Screen.NOTICE -> home.copy(overlay=Overlay("Notice",false,false))
        Screen.APP -> app
        Screen.SHADE -> home.copy(overlay=Overlay("Shade",false,true))
        Screen.PERMISSION -> app.copy(overlay=Overlay("Permission",true,false))
        Screen.SCENE -> home.copy(scene=room)
    }
}

@Composable
private fun Frame.grid() {
    val model = remember(this) {
        val apps = fixtureApps.mapIndexed { index,name -> HomeApp(AppId("sample"+index),name,null,index>=8) }
        HomeLayout(apps,apps.mapIndexed { index,app ->
            app.id to IconContent(mutableStateOf(when (index) {0->3;1->12;else->0}),Color(colors[index%colors.size])) {
                BasicText(app.label.take(1),style=title.copy(color=Color.White))
            }
        }.toMap())
    }
    homeScreen(model,muted,{},{
        val end = if (dark) Color(0xFF173F46) else Color(0xFFBFE6DF)
        wallpaper(null,WallpaperPalette(paper,end,Color.Black,0.dp),WallpaperLayer.Home)
    }) { n ->
        BasicText(n.toString(), Modifier.background(Color(0xFFB42943),CircleShape).padding(horizontal=5.dp,vertical=1.dp),
            style=muted.copy(color=Color.White,fontWeight=FontWeight.Bold))
    }
}

@Composable
private fun Frame.chat() {
    Column(Modifier.fillMaxSize().background(paper).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        BasicText("Conversations",style=title)
        listOf("Studio" to "The viewing room is open.", "Mail" to "Your folder is ready.", "Notes" to "Draft saved").forEach { (name,line) ->
            Column(Modifier.fillMaxWidth().background(tile,RoundedCornerShape(16.dp)).padding(16.dp)) {
                BasicText(name,style=style.copy(fontWeight=FontWeight.Bold))
                BasicText(line,style=style)
            }
        }
    }
}

@Composable
private fun Frame.overlayPanel() {
    when(screen) {
        Screen.NOTICE -> noticeCard(newNote,noticeStyle(dark), Modifier.padding(10.dp),onTap={})
        Screen.SHADE -> {
            val rows = ShadeContent("Today","Empty",listOf(listOf(newNote),listOf(secondNote)),paper,title)
            Box(Modifier.fillMaxSize().background(paper).padding(16.dp)) {
                shadePanel(rows,{1f},{it.newest.seq},{}) { noticeCard(it,noticeStyle(dark), Modifier.padding(top=12.dp),onTap=null) }
            }
        }
        Screen.PERMISSION -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.42f)).padding(24.dp),contentAlignment=Alignment.Center) {
            systemPrompt(SystemPrompt("Chat","Show notifications on the lock screen?",listOf("Allow","Cancel")),
                PromptStyle(tile,title,style,style.copy(color=accent,fontWeight=FontWeight.Bold)),{},{})
        }
        else -> error("Unexpected overlay")
    }
}

@Composable
private fun Frame.page() {
    CompositionLocalProvider(LocalDensity provides Density(1f,if (small) 1.3f else 1f)) {
        Column(Modifier.fillMaxSize().background(paper)) {
            statusBar(clock, StatusProfile("Local",61,clock.value),muted,{}) {}
            Box(Modifier.weight(1f).fillMaxWidth()) {
                shellLayers(phone(), ShellSlots(
                    lock={error("Unexpected lock")},
                    home={ grid() },
                    app={ chat() },
                    scene={
                        val scene = SceneUi(room,"Viewing room",StoryClock(1118),persistentListOf("The lights go down.","A door opens."),persistentListOf(PinId("card")))
                        sceneLayer(scene,SceneText(title,style,"Continue"), SceneBackdrop { Box(Modifier.fillMaxSize().background(paper)) },{}) {
                            BasicText("Entry card",Modifier.background(tile,RoundedCornerShape(10.dp)).padding(12.dp),style=style)
                        }
                    },
                    overlay={ overlayPanel() }
                )) { error("No back") }
            }
            homePill("Home",ink){}
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[Config.NEWEST_SDK],qualifiers="w412dp-h915dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ShellFrameReviewTest {
    private val output = File("build/reports/shell-verified").apply { mkdirs() }
    private val selected = mutableStateOf(Frame(false,false,Screen.HOME))
    private val run = mutableIntStateOf(0)
    private fun ComposeView.snapshot(frame:Frame, pass:Int):Bitmap {
        run.intValue=pass
        selected.value=frame
        resizeShell(if (frame.small) 360 else 412, if(frame.small) 640 else 915)
        settleShell(6)
        assertEquals(if(frame.small) 360 else 412, width)
        assertEquals(if(frame.small) 640 else 915, height)
        val texts = shellText()
        assertTrue("18:38" in texts && "61%" in texts,frame.id)
        when(frame.screen) {
            Screen.HOME -> assertTrue("12" in texts && "3" in texts)
            Screen.NOTICE -> assertTrue(shellNodes().any { it.noticeDescription()?.contains("Studio")==true })
            Screen.APP -> assertTrue("Conversations" in texts)
            Screen.SHADE -> assertTrue("Today" in texts && "Chat" !in texts)
            Screen.PERMISSION -> assertTrue("Allow" in texts && "Cancel" in texts)
            Screen.SCENE -> assertTrue("Viewing room" in texts && "Chat" !in texts)
        }
        return Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
    }

    @Test
    fun compareTwoIndependentMountsOfEachState() {
        var total=0
        withShell({ key(run.intValue,selected.value) { selected.value.page() } }) { view ->
            for(small in listOf(false,true)) for(dark in listOf(false,true)) for(screen in Screen.entries) {
                val frame=Frame(dark,small,screen)
                val first=view.snapshot(frame,1)
                val next=view.snapshot(frame,2)
                assertTrue(first.sameAs(next),frame.id)
                File(output,frame.id+".png").outputStream().use { assertTrue(first.compress(Bitmap.CompressFormat.PNG,100,it)) }
                first.recycle()
                next.recycle()
                total++
            }
        }
        assertEquals(24,total)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[Config.NEWEST_SDK],qualifiers="w412dp-h915dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ShadeFrameReviewTest {
    private val output = File("build/reports/shade-verified").apply { mkdirs() }
    private val state = mutableStateOf("grouped")
    private val mount = mutableIntStateOf(0)
    private val frame = Frame(false,false,Screen.HOME)
    private val messages = listOf(
        newNote.newest,secondNote.newest,Arrival(12L,"chat","Studio","New appointment")
    )
    private val groups = shadeGroups(messages,null,{it.seq},{it.context})

    @Composable
    private fun page() {
        Box(Modifier.fillMaxSize()) {
            frame.page()
            val rows = if (state.value=="empty") emptyList() else groups
            val panel = ShadeContent("Today","No notifications",rows,frame.paper,frame.title)
            shadePanel(panel,{ if (state.value=="half") 0.5f else 1f },{it.seq},{}) {
                noticeCard(NoticeGroup(it,1),noticeStyle(false),Modifier.padding(12.dp),onTap=null)
            }
        }
    }

    private fun ComposeView.capture(name: String): Bitmap {
        state.value=name
        mount.intValue++
        settleShell(8)
        val text=shellText()
        assertEquals(name=="empty","No notifications" in text)
        assertTrue("Today" in text)
        assertEquals(412,width)
        assertEquals(915,height)
        return Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
    }

    @Test
    fun groupedEmptyAndHalfPulledAreStableAcrossRemounts() {
        assertEquals(listOf(listOf(22L,12L),listOf(17L)),groups.map { it.map { n->n.seq } })
        withShell({ key(mount.intValue) { page() } }) { view ->
            val shots=listOf("empty","grouped","half").map { name ->
                val first=view.capture(name)
                val second=view.capture(name)
                assertTrue(first.sameAs(second),name)
                second.recycle()
                File(output,"shade-$name.png").outputStream().use { assertTrue(first.compress(Bitmap.CompressFormat.PNG,100,it)) }
                first
            }
            assertTrue(!shots[0].sameAs(shots[1]) && !shots[1].sameAs(shots[2]))
            val groupTop = Bitmap.createBitmap(shots[1],0,0,412,420)
            val halfTop = Bitmap.createBitmap(shots[2],0,0,412,420)
            assertTrue(groupTop.sameAs(halfTop),"The first notices must remain in place during a partial pull")
            groupTop.recycle()
            halfTop.recycle()
            assertTrue(shots[1].getPixel(200,700) != shots[2].getPixel(200,700))
            shots.forEach { it.recycle() }
        }
    }
}
