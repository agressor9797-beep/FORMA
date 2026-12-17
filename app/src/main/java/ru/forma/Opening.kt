package ru.forma

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import android.graphics.BitmapFactory
import java.io.DataInputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

private const val travel = 24
private const val side = 4
internal const val openingFrames=40
private const val introMs=1440
private const val rollMs=4000
private val rollCurve=CubicBezierEasing(.18f,.54f,.28f,1f)

// Keep the same velocity until the final approach. Gradually stretch the
// remaining time, never moving backwards or changing the winning index.
internal class RollTiming(grade:Int): Easing {
    private val extra=when(grade) {
        0 -> 0
        1 -> 240
        2 -> 320
        3 -> 390
        EXCLUSIVE -> 1020
        else -> 1180
    }
    val duration=rollMs+extra
    override fun transform(fraction:Float):Float {
        val elapsed=fraction*duration
        val tail=((elapsed-2100f)/(duration-2100f)).coerceIn(0f,1f)
        return rollCurve.transform(((elapsed-extra*tail*tail)/rollMs).coerceIn(0f,1f))
    }
}


@Composable
internal fun ColumnScope.Wheel(drops: List<Item>, tick: () -> Unit, finish: () -> Unit) {
    val progress = remember { Animatable(0f) }

    val click by rememberUpdatedState(tick)
    val done by rememberUpdatedState(finish)
    val multi = drops.size > 1
    val hero=remember(drops) { drops.maxBy { it.grade } }
    val timing=remember(hero) { RollTiming(hero.grade) }
    val cue=LocalCue.current
    val beat=remember { Animatable(0f) }
    val showFinale by remember { derivedStateOf { hero.grade>=EXCLUSIVE && beat.value>0f } }
    val glow=remember { derivedStateOf { (beat.value*2.7f).coerceIn(0f,1f) } }
    val tint=Color(cases[drops.first().box].tint)
    val center by remember { derivedStateOf { progress.value.roundToInt() } }
    val landed by remember { derivedStateOf { progress.value == travel.toFloat() } }
    MotionEffect(drops.first().serial) {
        var previous = 0
        progress.animateTo(travel.toFloat(), tween(timing.duration, easing=timing)) {
            // One click per crossing, regardless of the number of simultaneous rows.
            val current = value.roundToInt()
            if (current > previous) {
                previous = current
                click()
            }
        }
        if(hero.grade>=EXCLUSIVE) cue(if(hero.grade==SECRET) 15 else 14)
        beat.animateTo(1f,tween(landingMs(hero.grade),easing=LinearEasing))
        done()
    }
    Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
        Column(Modifier.fillMaxWidth().padding(vertical=8.dp).graphicsLayer {
            val enter=(progress.value/3f).coerceIn(0f,1f)
            alpha=enter
            scaleX=.91f+.09f*enter
            scaleY=scaleX
        },
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Marker()
            drops.forEach { won ->
                val strip = remember(won.serial) {
                    List(travel+2*side+1) { i ->
                        if (i == travel+side) won else Item(0,won.box,cases[won.box].drawFinish(Random.Default,preview=true),0)
                    }
                }
                val accent = gradeColor(won.grade)
                val step = if (multi) 122.dp else 178.dp
                val rowSize = if (multi) Modifier.weight(1f,fill=false).heightIn(max=106.dp)
                    else Modifier.weight(1f,fill=false).heightIn(max=264.dp)
                Box(rowSize.fillMaxWidth().clipToBounds(),contentAlignment=Alignment.Center) {
                    Box(Modifier.matchParentSize().graphicsLayer { alpha=glow.value }
                        .background(Brush.radialGradient(listOf(accent.copy(.72f),Color.Transparent))))
                    Box(Modifier.matchParentSize().spotlight(won.grade,beat))
                    // Keep only nearby cards composed. Their identity stays stable as the strip moves.
                    for (i in center..center+2*side) key(i) {
                        val item = strip[i]
                        val winner = i == travel+side
                        val frame = Modifier.width(step-12.dp).offset {
                            IntOffset(((i-side-progress.value)*step.toPx()).roundToInt(),0)
                        }.graphicsLayer {
                            val distance = i-side-progress.value
                            val focus = (1f-abs(distance)).coerceIn(0f,1f)
                            val approach=if(winner && won.grade>0) focus*focus else 0f
                            val size=.89f+.065f*focus+.035f*approach+if(winner) (.045f-.035f*approach)*glow.value else 0f
                            scaleX = size
                            scaleY = size
                            alpha = (.63f+.37f*focus)*(if(winner) 1f else 1f-.62f*glow.value)
                        }.then(if(winner && landed) Modifier.border(3.dp,accent,round) else Modifier)
                        if (multi) {
                            val color = gradeColor(item.grade)
                            Box(frame.fillMaxHeight().clip(round).background(panel)
                                .background(Brush.verticalGradient(listOf(color.copy(.24f),Color.Transparent)))
                                .border(1.dp,color.copy(.48f),round),contentAlignment=Alignment.Center) {
                                Skin(item,Modifier.fillMaxSize().padding(5.dp))
                                Box(Modifier.align(Alignment.BottomCenter).padding(bottom=6.dp)
                                    .size(24.dp,3.dp).background(color,CircleShape))
                            }
                        } else Tile(item,"${cases[item.box].chance[item.grade]} %",frame)
                    }
                }
            }
            Marker()
        }
        if(showFinale) Finale(hero,beat)
        // Carry the last light from the case across the cut into the moving strip.
        Box(Modifier.matchParentSize().drawBehind {
            spill(tint,(1f-progress.value/4f).coerceIn(0f,1f))
        })
    }
}

@Composable
private fun Marker() {
    Box(Modifier.size(5.dp,18.dp).background(gold,CircleShape))
}

@Composable
internal fun RepeatButton(index: Int, count: Int, balance: Long, open: () -> Unit) {
    val cost = cases[index].cost * count
    val ready = balance >= cost
    val suffix = if (count==1) "" else " ×$count"
    OutlinedButton(open,Modifier.fillMaxWidth().padding(horizontal=20.dp).heightIn(min=48.dp),
        enabled=ready,shape=round,colors=ButtonDefaults.outlinedButtonColors(disabledContentColor=muted)) {
        Text(if(ready) "Открыть ещё раз$suffix · ${credits(cost)}" else "Не хватает ${credits(cost-balance)}")
    }
}

@Composable
internal fun ColumnScope.BatchResults(drops: List<Item>, game: Game, inspect: (Item)->Unit, sell:(Long)->Unit,
    open: (Int,Int)->Unit, close: ()->Unit) {
    val arrival=remember(drops) { Animatable(0f) }
    val longest=revealLengths[drops.maxOf { it.grade }]
    MotionEffect(drops) { arrival.animateTo(1f,tween(longest,easing=LinearEasing)) }
    val index = drops.first().box
    val ids = drops.mapTo(mutableSetOf()) { it.serial }
    val kept = game.items.filter { it.serial in ids }
    val owned=kept.associateBy { it.serial }
    var pending by remember(drops) { mutableStateOf<Long?>(null) }
    owned[pending]?.let { item ->
        AlertDialog(onDismissRequest={pending=null},containerColor=panel,
            title={Text("Продать «${item.skin}»?")},
            text={Text("Экземпляр №${item.serial}  ·  ${item.condition}")},
            confirmButton={TextButton({pending=null; sell(item.serial)},enabled=item.serial !in game.progress.locks) {
                Text("Продать за ${credits(item.price)}")
            }},
            dismissButton={TextButton({pending=null}) { Text("Отмена") }})
    }
    if(drops.any { it.grade==SECRET }) EclipseBanner(index)
    Text("Выигрыши · ${drops.size}",Modifier.padding(horizontal=18.dp),fontSize=24.sp,fontWeight=Bold)
    Text("${cases[index].name}  ·  В инвентаре на ${credits(kept.sumOf { it.price })}",
        Modifier.padding(horizontal=18.dp,vertical=6.dp),color=muted)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        drops.forEach { item ->
            val color = gradeColor(item.grade)
            val available = item.serial in owned
            val t=(arrival.value*longest/revealLengths[item.grade]).coerceAtMost(1f)
            val locked=item.serial in game.progress.locks
            // Keep the tap target stationary while the content animates.
            Column(Modifier.fillMaxWidth().clip(round).background(panel).border(1.dp,color.copy(.36f),round).prism(item.grade)) {
                Row(Modifier.fillMaxWidth().clickable(enabled=available) { inspect(item) }
                    .arrival(item.grade,t).radiance(item.grade,t)
                    .background(Brush.horizontalGradient(listOf(color.copy(.18f),Color.Transparent)))
                    .padding(horizontal=12.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                    Skin(item,Modifier.fillMaxWidth(.32f).height(62.dp))
                    Column(Modifier.weight(1f).padding(start=12.dp)) {
                        GradeLabel(item.grade,12.sp)
                        Text(if(index==KNIVES) "${item.model} · ${item.skin}" else item.skin,fontWeight=Bold)
                        Text(if(available) credits(item.price) else "Продано",color=muted,fontSize=14.sp)
                    }
                }
                if(available) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                    TextButton({inspect(item)},Modifier.weight(1f)) { Text("Осмотреть") }
                    TextButton({pending=item.serial},Modifier.weight(1f),enabled=!locked,
                        colors=ButtonDefaults.textButtonColors(disabledContentColor=muted)) {
                        Text(if(locked) "Защищено" else "Продать")
                    }
                }
            }
        }
    }
    RepeatButton(index,drops.size,game.balance) { open(index,drops.size) }
    TextButton(close,Modifier.fillMaxWidth()) { Text("К кейсам") }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.spill(tint:Color,amount:Float) {
    if(amount<=0f) return
    val origin=Offset(center.x,center.y+size.width*.015f)
    val radius=size.width*(.17f+.55f*amount)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(.83f*amount),tint.copy(.55f*amount),
        Color.Transparent),origin,radius),radius,origin)
    scale(1f,.09f,origin) {
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(.73f*amount),Color.Transparent),
            origin,radius),radius,origin)
    }
}

// Stream only the current frame. The animation clock can skip late frames on slow devices.
@Composable
internal fun ColumnScope.Unseal(box: Int,finish: ()->Unit) {
    val sample=if(LocalGraphics.current.quality==0) 2 else 1
    val res=LocalContext.current.resources
    val tint=Color(cases[box].tint)
    val time=remember { Animatable(0f) }
    val cue=LocalCue.current
    val done by rememberUpdatedState(finish)
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var decoded by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        DataInputStream(res.openRawResource(listOf(R.raw.unseal,R.raw.unseal22,R.raw.unsealawp,R.raw.unsealm4,R.raw.unsealde,R.raw.unsealk,R.raw.unsealagents)[box]).buffered()).use { input ->
            var last=-1
            snapshotFlow { (time.value*(openingFrames-1)).roundToInt() }.collect { index ->
                if(index>last) {
                    frame=withContext(Dispatchers.IO) {
                        var bytes=ByteArray(0)
                        while(last<index) {
                            bytes=ByteArray(input.readInt())
                            input.readFully(bytes)
                            last++
                        }
                        BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply { inSampleSize=sample }).asImageBitmap()
                    }
                    decoded=index
                }
            }
        }
    }
    MotionEffect(Unit) {
        var last=0
        time.animateTo(1f,tween(introMs,easing=LinearEasing)) {
            val current=(value*(openingFrames-1)).roundToInt()
            if(last<10 && current>=10) cue(11)
            if(last<14 && current>=14) cue(12)
            if(last<19 && current>=19) cue(13)
            last=current
        }
        done()
    }
    val poster=listOf(R.drawable.unseal_start,R.drawable.start22,R.drawable.startawp,R.drawable.startm4,R.drawable.startde,R.drawable.startk,R.drawable.startagents)[box]
    Box(Modifier.weight(1f).fillMaxWidth().caseShot(box,decoded,tint).drawBehind {
        val light=((time.value-.47f)*2.5f).coerceIn(0f,1f)
        drawRect(Brush.radialGradient(listOf(tint.copy(.12f+.45f*light),Color.Transparent)))
    },contentAlignment=Alignment.Center) {
        val layer=Modifier.fillMaxWidth().graphicsLayer {
            alpha=1f-((time.value-.90f)*10f).coerceIn(0f,1f)
        }
        frame?.let { Image(it,"Кейс открывается",layer) }
            ?: Image(androidx.compose.ui.res.painterResource(poster),"Кейс открывается",layer)
        Box(Modifier.matchParentSize().drawBehind {
            val x=((time.value-.63f)/.37f).coerceIn(0f,1f)
            spill(tint,x*x*(3-2*x))
        })
    }
}
