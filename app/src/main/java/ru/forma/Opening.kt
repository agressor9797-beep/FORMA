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
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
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

@Composable
internal fun ColumnScope.Wheel(drops: List<Item>, tick: () -> Unit, finish: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val click by rememberUpdatedState(tick)
    val done by rememberUpdatedState(finish)
    val multi = drops.size > 1
    val center by remember { derivedStateOf { progress.value.roundToInt() } }
    val landed by remember { derivedStateOf { progress.value == travel.toFloat() } }
    MotionEffect(drops.first().serial) {
        var previous = 0
        progress.animateTo(travel.toFloat(), tween(4000, easing=CubicBezierEasing(.18f,.54f,.28f,1f))) {
            // One click per crossing, regardless of the number of simultaneous rows.
            val current = value.roundToInt()
            if (current > previous) {
                previous = current
                click()
            }
        }
        glow.animateTo(1f, tween(290))
        delay(440)
        done()
    }
    Column(Modifier.weight(1f, fill=false).fillMaxWidth().padding(vertical=8.dp).graphicsLayer {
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
                // Keep only nearby cards composed. Their identity stays stable as the strip moves.
                for (i in center..center+2*side) key(i) {
                    val item = strip[i]
                    val winner = i == travel+side
                    val frame = Modifier.width(step-12.dp).offset {
                        IntOffset(((i-side-progress.value)*step.toPx()).roundToInt(),0)
                    }.graphicsLayer {
                        val distance = i-side-progress.value
                        val focus = (1f-abs(distance)).coerceIn(0f,1f)
                        val size = .89f + .065f*focus + if(winner) .045f*glow.value else 0f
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
internal fun ColumnScope.BatchResults(drops: List<Item>, game: Game, inspect: (Item)->Unit,
    open: (Int,Int)->Unit, close: ()->Unit) {
    val arrival=remember(drops) { Animatable(0f) }
    val longest=revealLengths[drops.maxOf { it.grade }]
    MotionEffect(drops) { arrival.animateTo(1f,tween(longest,easing=LinearEasing)) }
    val index = drops.first().box
    val ids = drops.mapTo(mutableSetOf()) { it.serial }
    val kept = game.items.filter { it.serial in ids }
    val owned = kept.map { it.serial }
    if(drops.any { it.grade==SECRET }) EclipseBanner()
    Text("Выигрыши · ${drops.size}",Modifier.padding(horizontal=18.dp),fontSize=24.sp,fontWeight=Bold)
    Text("${cases[index].name}  ·  В инвентаре на ${credits(kept.sumOf { it.price })}",
        Modifier.padding(horizontal=18.dp,vertical=6.dp),color=muted)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        drops.forEach { item ->
            val color = gradeColor(item.grade)
            val available = item.serial in owned
            val t=(arrival.value*longest/revealLengths[item.grade]).coerceAtMost(1f)
            Row(Modifier.fillMaxWidth().arrival(item.grade,t).clip(round).background(panel).radiance(item.grade,t)
                .background(Brush.horizontalGradient(listOf(color.copy(.18f),Color.Transparent)))
                .border(1.dp,color.copy(.32f),round).prism(item.grade).clickable(enabled=available) { inspect(item) }
                .padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                Skin(item,Modifier.fillMaxWidth(.32f).height(62.dp))
                Column(Modifier.weight(1f).padding(start=12.dp)) {
                    GradeLabel(item.grade,12.sp)
                    Text(item.skin,fontWeight=Bold)
                    Text(if(available) credits(item.price) else "Продано",color=muted,fontSize=14.sp)
                }
                if(available) Text("→",color=color)
            }
        }
    }
    RepeatButton(index,drops.size,game.balance) { open(index,drops.size) }
    TextButton(close,Modifier.fillMaxWidth()) { Text("К кейсам") }
}

// Stream only the current frame. The animation clock can skip late frames on slow devices.
@Composable
internal fun ColumnScope.Unseal(box: Int,finish: ()->Unit) {
    val sample=if(LocalGraphics.current.quality==0) 2 else 1
    val res=LocalContext.current.resources
    val tint=Color(cases[box].tint)
    val time=remember { Animatable(0f) }
    val done by rememberUpdatedState(finish)
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        DataInputStream(res.openRawResource(listOf(R.raw.unseal,R.raw.unseal22,R.raw.unsealawp)[box]).buffered()).use { input ->
            var last=-1
            snapshotFlow { (time.value*31).roundToInt() }.collect { index ->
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
                }
            }
        }
    }
    MotionEffect(Unit) {
        time.animateTo(1f,tween(1120,easing=LinearEasing))
        delay(90)
        done()
    }
    val t=time.value
    val light=((t-.35f)*2.5f).coerceIn(0f,1f)
    Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Brush.radialGradient(
            listOf(tint.copy(.12f+.48f*light),Color.Transparent))))
        val layer=Modifier.fillMaxWidth().graphicsLayer {
            scaleX=.96f+.11f*t
            scaleY=scaleX
            alpha=1f-.62f*((t-.87f)/.13f).coerceIn(0f,1f)
        }
        frame?.let { Image(it,"Кейс открывается",layer) }
            ?: Image(androidx.compose.ui.res.painterResource(listOf(R.drawable.unseal_start,R.drawable.start22,R.drawable.startawp)[box]),"Кейс открывается",layer)
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Brush.radialGradient(
            listOf(listOf(Color(0xffffefc1),Color(0xffc7ffff),Color(0xffefe1ff))[box].copy(.53f*light*light),tint.copy(.20f*light),Color.Transparent))))
    }
}
