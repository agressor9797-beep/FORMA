package ru.forma

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

internal val frameRates=listOf(30,60,90)
internal data class Graphics(val quality: Int=2,val fps: Int=60) {
    val sample get()=1 shl (2-quality)
    val motes get()=listOf(0,12,30)[quality]
}
internal val LocalGraphics=compositionLocalOf { Graphics() }
internal val LocalCue=staticCompositionLocalOf<(Int)->Unit> { {} }

// Sample vsync by elapsed time, preserving animation duration on different refresh rates.
internal class FrameGate(fps: Int) {
    private val interval=1_000_000_000L/fps
    private var next=Long.MIN_VALUE
    fun accept(now: Long): Boolean {
        if(now+500_000L<next) return false
        next=if(next==Long.MIN_VALUE || now-next>=interval) now+interval else next+interval
        return true
    }
}

@Composable
internal fun MotionEffect(key: Any, action: suspend ()->Unit) {
    val fps=LocalGraphics.current.fps
    LaunchedEffect(key,fps) {
        val parent=coroutineContext[MonotonicFrameClock]!!
        val gate=FrameGate(fps)
        val clock=object: MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long)->R): R {
                while(true) {
                    val time=parent.withFrameNanos { it }
                    if(gate.accept(time)) return onFrame(time)
                }
            }
        }
        withContext(clock) { action() }
    }
}

@Composable
internal fun phaseLoop(durationMs: Long): State<Float> {
    val value=remember { mutableFloatStateOf(0f) }
    val fps=LocalGraphics.current.fps
    LaunchedEffect(fps,durationMs) {
        val period=durationMs*1_000_000L
        val gate=FrameGate(fps)
        while(true) withInfiniteAnimationFrameNanos { time ->
            if(gate.accept(time)) value.floatValue=(time%period).toFloat()/period
        }
    }
    return value
}

@Composable
internal fun Modifier.ambience(active: Boolean,hero: Boolean=false): Modifier {
    if(!active) return this
    val phase=phaseLoop(18000)
    val count=LocalGraphics.current.motes
    return drawBehind {
        val t=phase.value
        val a=t*2*PI.toFloat()
        val w=size.width
        val h=size.height
        if(w<=0f || h<=0f) return@drawBehind
        val spot=Offset(w*(.48f+.35f*sin(a)),h*(.27f+.15f*cos(a)))
        drawRect(Brush.radialGradient(listOf(gold.copy(if(hero) .26f else .14f),Color.Transparent),spot,w*.85f))
        if(!hero) drawRect(Brush.radialGradient(listOf(Color(0x30225480),Color.Transparent),
            Offset(w-spot.x,h*.72f),w*1.1f))
        repeat(count) { i ->
            val y=1f-(i*.618f+t*(1+i%3))%1f
            val x=(i*.382f)%1f+.04f*cos(a+i)
            val alpha=sin(PI*y).toFloat().coerceIn(0f,1f)*(.18f+.13f*cos(a*3+i))
            drawCircle(gold.copy(alpha),(.65f+i%4*.32f).dp.toPx(),Offset(x*w,y*h))
        }
    }
}

@Composable
internal fun Section(key: Any,content: @Composable ColumnScope.()->Unit) {
    val enter=remember(key) { Animatable(0f) }
    MotionEffect(key) { enter.animateTo(1f,tween(230,easing=LinearOutSlowInEasing)) }
    Column(Modifier.fillMaxSize().graphicsLayer {
        alpha=.35f+.65f*enter.value
        translationY=(1f-enter.value)*14.dp.toPx()
    },content=content)
}

@Composable
internal fun GraphicsPanel(change: (Graphics)->Unit) {
    val g=LocalGraphics.current
    val cue=LocalCue.current
    Column(Modifier.fillMaxWidth().background(panel,round).padding(14.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Качество графики",fontSize=18.sp,fontWeight=Bold)
        Options(listOf("Низкое","Среднее","Высокое"),g.quality) { cue(6); change(g.copy(quality=it)) }
        Text("Лимит FPS",fontWeight=Bold)
        Options(frameRates.map { it.toString() },frameRates.indexOf(g.fps)) { cue(6); change(g.copy(fps=frameRates[it])) }
        Text("Лимит действует на игровые эффекты и 3D. Частота зависит от экрана и мощности устройства.",
            fontSize=13.sp,lineHeight=17.sp,color=muted)
    }
}

@Composable
private fun Options(values: List<String>,selected: Int,choose: (Int)->Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { index,name ->
            val active=index==selected
            Box(Modifier.weight(1f).heightIn(min=46.dp).background(if(active) gold else bg,round)
                .selectable(active,role=Role.RadioButton) { choose(index) },contentAlignment=Alignment.Center) {
                Text(name,fontSize=13.sp,fontWeight=Bold,color=if(active) bg else foreground)
            }
        }
    }
}

internal val revealLengths=listOf(360,550,750,900,1100,1450)

// Animate the entire presentation layer so a 3D surface and its fallback share one pose.
internal fun Modifier.arrival(grade: Int,t: Float): Modifier = graphicsLayer {
    val remain=(1f-t).pow(3)
    val wave=sin(PI*t).toFloat().coerceAtLeast(0f)
    val pulse=sin(PI*2*t).toFloat()
    alpha=(t*4f).coerceIn(0f,1f)
    when(grade) {
        0 -> translationY=remain*22.dp.toPx()
        1 -> { translationX=-remain*74.dp.toPx(); rotationZ=-remain*5 }
        2 -> { rotationZ=remain*14; scaleX=1f-.42f*remain+.06f*wave; scaleY=scaleX }
        3 -> { scaleX=1f+.44f*remain; scaleY=scaleX; translationY=-remain*32.dp.toPx() }
        EXCLUSIVE -> { translationY=remain*90.dp.toPx()-wave*10.dp.toPx(); rotationZ=-pulse*4; scaleX=1f+.09f*wave; scaleY=scaleX }
        SECRET -> { scaleX=1f-.84f*remain+.13f*wave; scaleY=scaleX; rotationZ=remain*18 }
    }
}

@Composable
internal fun Modifier.radiance(grade: Int,t: Float): Modifier {
    val count=LocalGraphics.current.motes
    val color=rarity[grade]
    return drawBehind {
        if(t<=0f || t>=1f) return@drawBehind
        val light=sin(PI*t).toFloat().coerceIn(0f,1f)
        if(grade==SECRET) {
            val r=size.minDimension*(.09f+.39f*t)
            drawCircle(Brush.radialGradient(listOf(Color.Black,Color.Black,gold,Color.Transparent),
                center,r),r,center,alpha=light)
        }
        if(grade>=2) {
            val radius=size.minDimension*(.10f+.53f*t)
            drawCircle(color.copy(light*.52f),radius,style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            if(grade>=3) drawCircle(color.copy(light*.23f),radius*.83f,style=androidx.compose.ui.graphics.drawscope.Stroke(5.dp.toPx()))
        }
        if(grade>=2) repeat(count*(grade-1)) { i ->
            val angle=2.4f*i
            val distance=size.minDimension*(.1f+t*(.4f+.12f*(i%4)))
            val p=center+Offset(cos(angle),sin(angle))*distance
            val tint=if(grade==SECRET) Color.hsv(i*29f%360,.55f,1f) else color
            drawCircle(tint.copy(.85f*light),(1+i%3).dp.toPx(),p)
        }
    }
}
