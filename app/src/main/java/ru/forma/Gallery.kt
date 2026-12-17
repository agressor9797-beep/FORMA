package ru.forma

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import kotlin.math.*

private fun Modifier.casePanel(tint: Color) = clip(round)
    .background(Brush.linearGradient(listOf(tint.copy(.24f),panel,Color(0xff171b21))))
    .border(1.dp, tint.copy(.24f), round)

@Composable
private fun OpenButton(index: Int, balance: Long, open: (Int,Int) -> Unit) {
    val c = cases[index]
    val cue=LocalCue.current
    val tint = Color(c.tint)
    var count by remember(index) { mutableIntStateOf(1) }
    val cost = c.cost * count
    val ready = balance >= cost
    Row(Modifier.fillMaxWidth().padding(bottom=8.dp), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        quantities.forEach { number ->
            val active = count == number
            Box(Modifier.weight(1f).height(44.dp).clip(round)
                .background(if(active) tint.copy(.18f) else bg.copy(.55f))
                .border(1.dp, if(active) tint else muted.copy(.2f), round)
                .clickable { if(count!=number) cue(6); count = number }, contentAlignment=Alignment.Center) {
                Text("×$number",color=if(active) tint else muted,fontWeight=Bold)
            }
        }
    }
    Button({open(index,count)},Modifier.fillMaxWidth().heightIn(min=50.dp),enabled=ready,
        colors=actionColors(tint),shape=RoundedCornerShape(14.dp)) {
        Text(if(ready) "Открыть ×$count   ·   ${credits(cost)}" else "Не хватает ${credits(cost-balance)}",
            fontWeight=Bold,fontSize=16.sp)
    }
}

@Composable
internal fun ColumnScope.Storefront(index: Int, select: (Int)->Unit, discovered: Boolean, balance: Long, state: LazyGridState, show: (Int)->Unit, open: (Int,Int)->Unit) {
    val c = cases[index]
    val tint=Color(c.tint)
    LazyVerticalGrid(GridCells.Fixed(1),Modifier.weight(1f),state=state,
        verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(16.dp,6.dp,16.dp,20.dp)) {
        item { Text("Витрина",fontSize=28.sp,fontWeight=Bold) }
        item {
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                cases.indices.chunked(3).forEach { group ->
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        group.forEach { id ->
                            val box=cases[id]
                            val color=Color(box.tint)
                            val active=id==index
                            Row(Modifier.weight(1f).clip(round).background(if(active) color.copy(.14f) else panel)
                                .border(1.dp,if(active) color else muted.copy(.18f),round)
                                .clickable { if(active) show(id) else select(id) }.padding(horizontal=5.dp,vertical=7.dp),
                                verticalAlignment=Alignment.CenterVertically) {
                                Image(painterResource(crates[id]),null,Modifier.weight(1f).height(41.dp))
                                Column(Modifier.padding(start=3.dp)) {
                                    Text(if(id==4) "DE" else box.name,color=foreground,fontSize=12.sp,lineHeight=17.sp,fontWeight=Bold,maxLines=1)
                                    Text(credits(box.cost),color=color,fontSize=12.sp,lineHeight=17.sp,maxLines=1)
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().casePanel(tint).ambience(true,hero=true).padding(14.dp)) {
                Column(Modifier.fillMaxWidth().clickable { show(index) }.pointerInput(index) {
                    var dx=0f
                    detectHorizontalDragGestures(onDragStart={dx=0f},onDragEnd={
                        if(abs(dx)>40.dp.toPx()) {
                            val next=(index+if(dx<0) 1 else -1).coerceIn(cases.indices)
                            if(next!=index) select(next)
                        }
                    }) { _,delta -> dx+=delta }
                }) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text("Кейс «${c.name}»",Modifier.weight(1f),fontSize=20.sp,fontWeight=Bold)
                        Text("${c.finishes.size} скинов  →",color=tint,fontWeight=Bold)
                    }
                    key(index) {
                        val enter=remember { Animatable(0f) }
                        MotionEffect(index) { enter.animateTo(1f,tween(360,easing=LinearOutSlowInEasing)) }
                        Image(painterResource(crates[index]),null,Modifier.fillMaxWidth().height(184.dp).graphicsLayer {
                            scaleX=.88f+.12f*enter.value
                            scaleY=scaleX
                            translationX=(1-enter.value)*48.dp.toPx()
                        })
                    }
                }
                Spacer(Modifier.height(10.dp))
                OpenButton(index,balance,open)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clickable { show(index) }.padding(vertical=4.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Text("Содержимое",Modifier.weight(1f),fontSize=20.sp,fontWeight=Bold)
                Text("Все скины  →",color=tint)
            }
        }
        items(c.ranges.size) { g ->
            Row(Modifier.fillMaxWidth().casePanel(gradeColor(g)).prism(g).clickable { show(index) }
                .padding(horizontal=12.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically) {
                if(g==SECRET && !discovered) Mystery(Modifier.size(92.dp,42.dp))
                else Skin(Item(0,index,c.ranges[g].last,0),Modifier.size(92.dp,42.dp))
                GradeLabel(g,14.sp,Modifier.weight(1f).padding(start=10.dp))
                Text("${c.groupChance[g]} %",fontSize=14.sp)
            }
        }
    }
}

@Composable
internal fun ColumnScope.CaseContents(discovered: Boolean, index: Int, balance: Long, back: ()->Unit,
    open: (Int,Int)->Unit, inspect: (Item)->Unit) {
    val c=cases[index]
    Row(Modifier.padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
        IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,"К витрине") }
        Text(c.name,fontWeight=Bold,fontSize=24.sp)
        Spacer(Modifier.weight(1f))
        Text("${c.finishes.size} скинов",color=muted)
    }
    LazyVerticalGrid(GridCells.Fixed(2),Modifier.weight(1f),contentPadding=PaddingValues(16.dp),
        horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item(span={GridItemSpan(2)}) { Column { OpenButton(index,balance,open) } }
        for(g in c.ranges.indices) {
            item(span={GridItemSpan(2)}) {
                Row(Modifier.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text("${grades[g]} · ${c.ranges[g].count()}",Modifier.weight(1f),color=gradeColor(g),fontWeight=Bold)
                    Text("${c.groupChance[g]} %",color=muted)
                }
            }
            items(c.ranges[g].count()) { offset ->
                val item=Item(0,index,c.ranges[g].first+offset,0)
                if(g==SECRET && !discovered) {
                    Column(Modifier.fillMaxWidth().clip(round).background(panel).prism(g).padding(12.dp),
                        horizontalAlignment=Alignment.CenterHorizontally) {
                        Text("0,01 %",color=gold)
                        Mystery(Modifier.fillMaxWidth().height(80.dp))
                        GradeLabel(g,14.sp)
                        Text("Откроется после выпадения",color=muted,fontSize=12.sp)
                    }
                } else Tile(item,"${c.chance[g]} %",Modifier.fillMaxWidth().clickable { inspect(item) })
            }
        }
    }
}

private val previews=LruCache<Int,ImageBitmap>(30)
internal val knifeMasks=intArrayOf(R.drawable.patinak0,R.drawable.patinak1,R.drawable.patinak2,R.drawable.patinak3,R.drawable.patinak4)
private val wearMasks=intArrayOf(R.drawable.patina0,R.drawable.patina1,R.drawable.patina2,R.drawable.patina3,R.drawable.patina4)
@Composable
private fun skinBitmap(id: Int, full: Boolean): ImageBitmap {
    val resources=LocalContext.current.resources
    return remember(id,full) {
        if(full) ImageBitmap.imageResource(resources,id)
        else previews[id] ?: BitmapFactory.decodeResource(resources,id,
            BitmapFactory.Options().apply { inSampleSize=4 }).asImageBitmap().also { previews.put(id,it) }
    }
}

@Composable
internal fun Skin(item: Item, modifier: Modifier, full: Boolean=false) {
    val bitmap=skinBitmap(art[item.box][item.finish],full)
    val wear=(item.wear/1000f).coerceIn(0f,1f)
    val mask=if(wear>0) skinBitmap(if(item.box==KNIVES) knifeMasks[item.knife] else wearMasks[item.box],full) else null
    val filter=remember(wear) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1f-.22f*wear) })
    }
    val scratches=remember(wear) {
        // Approximate the studio shader's wear threshold in a single color filter.
        val slope=1f/(.32f+.06f*wear)
        ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0f,0f,0f,0f,157f, 0f,0f,0f,0f,163f, 0f,0f,0f,0f,174f,
            slope,0f,0f,0f,-255f*slope*(.47f-.34f*wear)
        )))
    }
    val wearLayer=remember { Paint() }
    Image(bitmap,null,modifier.molten(item,bitmap).drawWithContent {
        if(mask!=null) drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero,size),wearLayer)
        drawContent()
        if(mask!=null) {
            // Align with ContentScale.Fit even in a tall tile or compact roulette.
            val fit=min(size.width/bitmap.width,size.height/bitmap.height)
            val bounds=IntSize((bitmap.width*fit).roundToInt(),(bitmap.height*fit).roundToInt())
            val origin=IntOffset(((size.width-bounds.width)/2).roundToInt(),((size.height-bounds.height)/2).roundToInt())
            drawImage(mask,dstOffset=origin,dstSize=bounds,colorFilter=scratches,alpha=.88f*wear,
                blendMode=BlendMode.SrcAtop)
            drawContext.canvas.restore()
        }
    },colorFilter=filter,contentScale=ContentScale.Fit,filterQuality=FilterQuality.Medium)
}

@Composable
internal fun Tile(item: Item, tag: String, modifier: Modifier = Modifier, starred:Boolean=false) {
    val g=item.grade
    val accent=gradeColor(g)
    Column(modifier.shadow(5.dp,round).clip(round).background(panel)
        .background(Brush.linearGradient(listOf(accent.copy(.19f),Color.Transparent)))
        .border(1.dp,accent.copy(.38f),round).prism(g).padding(11.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                if(starred) Text("★",color=gold,fontSize=12.sp)
                repeat(g+1) { Box(Modifier.size(4.dp,10.dp).rotate(18f).background(accent,CircleShape)) }
            }
            Text(tag,color=accent,fontSize=12.sp,fontWeight=Bold,maxLines=1)
        }
        Skin(item,Modifier.fillMaxWidth().height(78.dp))
        Text(item.model,color=muted,fontSize=12.sp)
        Text(item.skin,color=foreground,fontWeight=Bold,fontSize=15.sp,minLines=2,maxLines=2,overflow=TextOverflow.Ellipsis)
        GradeLabel(g,12.sp)
    }
}

private val finishes = listOf(listOf(
    R.drawable.p0, R.drawable.p1, R.drawable.p2, R.drawable.p3, R.drawable.p4,
    R.drawable.p5, R.drawable.p6, R.drawable.p7, R.drawable.p8, R.drawable.p9,
    R.drawable.p10, R.drawable.p11, R.drawable.p12, R.drawable.p13, R.drawable.p14,
    R.drawable.p15, R.drawable.p16, R.drawable.p17, R.drawable.p18, R.drawable.p19,
    R.drawable.p20, R.drawable.p21, R.drawable.p22, R.drawable.p23, R.drawable.p24, R.drawable.p25
),listOf(
    R.drawable.gpaint0, R.drawable.gpaint1, R.drawable.gpaint2, R.drawable.gpaint3, R.drawable.gpaint4,
    R.drawable.gpaint5, R.drawable.gpaint6, R.drawable.gpaint7, R.drawable.gpaint8, R.drawable.gpaint9,
    R.drawable.gpaint10, R.drawable.gpaint11, R.drawable.gpaint12, R.drawable.gpaint13, R.drawable.gpaint14
),listOf(
    R.drawable.apaint0, R.drawable.apaint1, R.drawable.apaint2, R.drawable.apaint3, R.drawable.apaint4,
    R.drawable.apaint5, R.drawable.apaint6, R.drawable.apaint7, R.drawable.apaint8, R.drawable.apaint9,
    R.drawable.apaint10, R.drawable.apaint11, R.drawable.apaint12, R.drawable.apaint13, R.drawable.apaint14
),listOf(
    R.drawable.mpaint0, R.drawable.mpaint1, R.drawable.mpaint2, R.drawable.mpaint3, R.drawable.mpaint4,
    R.drawable.mpaint5, R.drawable.mpaint6, R.drawable.mpaint7, R.drawable.mpaint8, R.drawable.mpaint9,
    R.drawable.mpaint10, R.drawable.mpaint11, R.drawable.mpaint12, R.drawable.mpaint13, R.drawable.mpaint14,
    R.drawable.mpaint15, R.drawable.mpaint16, R.drawable.mpaint17, R.drawable.mpaint18, R.drawable.mpaint19,
    R.drawable.mpaint20, R.drawable.mpaint21, R.drawable.mpaint22, R.drawable.mpaint23, R.drawable.mpaint24
),listOf(
    R.drawable.dpaint0, R.drawable.dpaint1, R.drawable.dpaint2, R.drawable.dpaint3, R.drawable.dpaint4,
    R.drawable.dpaint5, R.drawable.dpaint6, R.drawable.dpaint7, R.drawable.dpaint8, R.drawable.dpaint9,
    R.drawable.dpaint10, R.drawable.dpaint11, R.drawable.dpaint12, R.drawable.dpaint13, R.drawable.dpaint14,
    R.drawable.dpaint15, R.drawable.dpaint16, R.drawable.dpaint17, R.drawable.dpaint18, R.drawable.dpaint19
),listOf(
    R.drawable.kpaint0, R.drawable.kpaint1, R.drawable.kpaint2, R.drawable.kpaint3, R.drawable.kpaint4,
    R.drawable.kpaint5, R.drawable.kpaint6, R.drawable.kpaint7, R.drawable.kpaint8, R.drawable.kpaint9,
    R.drawable.kpaint10, R.drawable.kpaint11, R.drawable.kpaint12, R.drawable.kpaint13, R.drawable.kpaint14
))

@Composable
private fun InspectionModes(hands:Boolean,select:(Boolean)->Unit) {
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf("Студия","В руках").forEachIndexed { index,label ->
            FilterChip(selected=hands==(index==1),onClick={select(index==1)},
                label={ Text(label,fontWeight=Bold) },
                colors=FilterChipDefaults.filterChipColors(labelColor=muted,
                    selectedContainerColor=gold,selectedLabelColor=bg))
        }
    }
}

@Composable
private fun ZoomView(item: Item, reveal: Float, artOnly: Boolean, use3D: Boolean, setArt: (Boolean)->Unit) {
    val context=LocalContext.current
    val prefs=remember(context) { context.getSharedPreferences("forma",0) }
    var preferHands by remember { mutableStateOf(prefs.getBoolean("inHands",false)) }
    val ready=remember(item,artOnly,use3D) { mutableStateOf(false) }
    val hands=preferHands && use3D && !artOnly
    var scale by remember(item,artOnly,use3D,hands) { mutableFloatStateOf(1f) }
    var offset by remember(item,artOnly,use3D,hands) { mutableStateOf(Offset.Zero) }
    var yaw by remember(item,artOnly,use3D,hands) { mutableFloatStateOf(5f) }
    var pitch by remember(item,artOnly,use3D,hands) { mutableFloatStateOf(-9f) }
    var replay by remember(item,use3D,artOnly,hands) { mutableIntStateOf(0) }
    val flourish=remember(item,use3D,artOnly,hands) { Animatable(1f) }
    val active=(hands || item.box==KNIVES) && use3D && !artOnly && ready.value
    if(active && replay>=0) key(replay,hands) {
        MotionEffect(item) {
            flourish.snapTo(0f)
            val duration=when {
                hands && item.box==KNIVES -> 2560
                hands && (item.box==1 || item.box==4) -> 2840
                hands -> 3120
                item.knife==4 -> 1950
                else -> 1680
            }
            flourish.animateTo(1f,tween(duration,easing=LinearEasing))
        }
    }
    val gestureBlend by animateFloatAsState(if(replay<0) 0f else 1f,tween(220),label="hand blend")
    val motion = spring<Float>(dampingRatio=.92f,stiffness=260f)
    val turn by animateFloatAsState(yaw,motion,label="turn")
    val tilt by animateFloatAsState(pitch,motion,label="tilt")
    val zoomed by animateFloatAsState(scale,motion,label="zoom")
    val shift by animateOffsetAsState(offset,spring(dampingRatio=.92f,stiffness=260f),label="pan")
    fun reset() { replay=-1; scale=1f; offset=Offset.Zero; yaw=5f; pitch=-9f }
    fun level(value: Float) {
        replay=-1
        scale=value.coerceIn(1f,4f)
        offset=Offset.Zero
    }
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
        if(use3D && !artOnly) {
            InspectionModes(hands) { selected ->
                if(preferHands!=selected) {
                    reset()
                    preferHands=selected
                    prefs.edit().putBoolean("inHands",selected).apply()
                }
            }
        }
        Box(Modifier.fillMaxWidth().heightIn(min=150.dp,max=380.dp).aspectRatio(1.3f)
            .clipToBounds().pointerInput(item,artOnly,use3D,hands) {
                detectTapGestures(onDoubleTap={ if(scale==1f) level(2.5f) else reset() })
            }.pointerInput(item,artOnly,use3D,hands) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed=false)
                    replay=-1
                    do {
                        val event=awaitPointerEvent()
                        val pan=event.calculatePan()
                        val multi=event.changes.count { it.pressed }>=2
                        if(multi || !ready.value) {
                            val next=(scale*event.calculateZoom()).coerceIn(1f,4f)
                            val center=event.calculateCentroid(useCurrent=false)
                            if(center!=Offset.Unspecified) {
                                val pivot=center-Offset(size.width/2f,size.height/2f)
                                val target=pivot+(offset-pivot)*(next/scale)+pan
                                val dx=size.width*(next-1)/2f
                                val dy=size.height*(next-1)/2f
                                offset=Offset(target.x.coerceIn(-dx,dx),target.y.coerceIn(-dy,dy))
                                scale=next
                            }
                        } else {
                            if(hands) {
                                yaw=(yaw+pan.x*65f/size.width).coerceIn(-11f,26f)
                                pitch=(pitch+pan.y*55f/size.height).coerceIn(-22f,11f)
                            } else {
                                yaw+=pan.x*240f/size.width
                                pitch=(pitch+pan.y*150f/size.height).coerceIn(-88f,88f)
                            }
                        }
                        if(pan!=Offset.Zero || multi) event.changes.forEach { if(it.pressed) it.consume() }
                    } while(event.changes.any { it.pressed })
                }
            },contentAlignment=Alignment.Center) {
            val view=Modifier.fillMaxWidth().graphicsLayer {
                translationX=shift.x
                translationY=shift.y
                scaleX=zoomed*reveal
                scaleY=zoomed*reveal
            }
            if(artOnly) Image(painterResource(finishes[item.box][item.finish]),"Рисунок скина",
                view.fillMaxHeight(),contentScale=ContentScale.Fit)
            else key(item) {
                // Keep both layers in fixed slots. Frame availability affects drawing only.
                Skin(item,view.aspectRatio(when { item.knife in 2..3 -> 1480f/784; item.box==1 || item.box==4 -> 1.47f; else -> 2.85f }).drawWithContent {
                    if(!ready.value) drawContent()
                },full=true)
                if(use3D) {
                    val graphics=LocalGraphics.current
                    val phase=if(item.grade==SECRET) eclipsePhase() else null
                    AndroidView(
                        factory={ ctx -> StudioView(ctx,item,finishes[item.box][item.finish],graphics) { ready.value=it } },
                        modifier=Modifier.matchParentSize(),
                        update={
                            val pose=Pose(turn,tilt,zoomed*reveal,shift.x,shift.y,phase?.value ?: 0f)
                            val t=if(active && replay>=0) flourish.value else 1f
                            it.move(when {
                                hands -> pose.inHand(item.box,flourish.value,gestureBlend,item.knife)
                                active -> pose.flourish(item.knife,t)
                                else -> pose
                            })
                        }
                    )
                }
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
            TextButton({level(scale-.5f)},enabled=scale>1f) { Text("−",fontSize=22.sp) }
            TextButton({ reset() }) { Text(String.format(Locale("ru"),"%.1f×",scale)) }
            TextButton({level(scale+.5f)},enabled=scale<4f) { Text("+",fontSize=22.sp) }
            OutlinedButton({setArt(!artOnly)}) { Text(if(artOnly) "Скин" else "Рисунок") }
        }
        if(active) {
            TextButton({
                val next=replay+1
                reset()
                replay=next
            },enabled=!flourish.isRunning) { Text("Повторить анимацию") }
        }
        Text(when {
            ready.value -> "Вращайте пальцем · Увеличивайте двумя"
            hands -> "Если 3D недоступен, останется вид в 2D"
            else -> "Двойное касание или два пальца"
        },
            fontSize=12.sp,color=muted)
    }
}

@Composable
internal fun Inspect(item: Item, fresh: Boolean, close: ()->Unit, repeatOpen: (() -> Unit)?, balance: Long, locked:Boolean, starred:Boolean, mark:(Boolean)->Unit, sell: ()->Unit) {
    val g=item.grade
    val accent=gradeColor(g)
    val preview=item.serial==0L
    val special=!preview && fresh
    val arrival=remember(item) { Animatable(if(special) 0f else 1f) }
    var use3D by remember { mutableStateOf(true) }
    var artOnly by remember(item) { mutableStateOf(false) }
    MotionEffect(item) {
        if(special) arrival.animateTo(1f,tween(revealLengths[g],easing=LinearEasing))
    }
    val t=arrival.value
    val flash=sin(PI*t).toFloat().coerceIn(0f,1f)
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        Surface(Modifier.fillMaxSize(),color=bg,contentColor=foreground) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                listOf(accent.copy(.16f),bg,panel)))) {
                if(special && g>=2) {
                    Image(painterResource(finishes[item.box][item.finish]),null,Modifier.fillMaxSize()
                        .graphicsLayer { alpha=.05f+flash*.33f; scaleX=1.2f-.2f*t; scaleY=scaleX },
                        contentScale=ContentScale.Crop)
                }
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(when { preview -> "Осмотр"; fresh -> "Ваш выигрыш"; else -> "Предмет №${item.serial}" },
                            color=foreground,fontWeight=Bold,fontSize=20.sp,modifier=Modifier.weight(1f))
                        if(!artOnly) OutlinedButton({ use3D=!use3D },contentPadding=PaddingValues(horizontal=12.dp)) {
                            Text(if(use3D) "В 2D" else "В 3D")
                        }
                        IconButton(close) { Icon(Icons.Default.Close,"Закрыть осмотр") }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        GradeLabel(g,16.sp,Modifier.background(accent.copy(.12f),CircleShape)
                            .padding(horizontal=14.dp,vertical=5.dp))
                        if(g==SECRET && special) EclipseBanner(item.box)
                        val glow=if(g>=2) phaseLoop(4800) else null
                        Box(Modifier.fillMaxWidth().arrival(g,t).radiance(g,t).drawBehind {
                            val pulse=sin((glow?.value ?: 0f)*6.283f)
                            drawRect(Brush.radialGradient(listOf(accent.copy(.22f+flash*.42f+.08f*pulse),Color.Transparent)))
                        }) {
                            ZoomView(item,1f,artOnly,use3D,{artOnly=it})
                        }
                        Text(if(g==SECRET) "${item.model} | ${item.skin}" else item.skin,fontSize=26.sp,color=foreground,fontWeight=Bold)
                        Text("${item.model}  ·  № ${if(preview) item.finish+1 else item.serial}",color=muted)
                        if(!preview) Row {
                            TextButton({mark(false)}) { Text(if(starred) "★ В избранном" else "☆ В избранное") }
                            TextButton({mark(true)}) { Text(if(locked) "Снять защиту" else "Защитить") }
                        }
                        if(preview) {
                            Text("Шанс выпадения ${cases[item.box].chance[g]} %",color=foreground)
                            Text("${credits(item.copy(wear=1000).price)} — ${credits(item.price)}",color=gold)
                        } else {
                            Text(item.condition+" · "+String.format(Locale("ru"),"%.3f",item.wear/1000f),color=foreground)
                            LinearProgressIndicator(progress={item.wear/1000f},
                                Modifier.fillMaxWidth(.8f),color=accent)
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    if(locked) Text("Предмет защищён",color=gold)
                    else if(!preview) Button(sell,Modifier.fillMaxWidth().padding(horizontal=20.dp).heightIn(min=50.dp),
                        shape=round,colors=actionColors(accent)) {
                        Text("Продать за ${credits(item.price)}",fontWeight=Bold)
                    }
                    if (repeatOpen!=null) RepeatButton(item.box,1,balance,repeatOpen)
                    TextButton(close,Modifier.fillMaxWidth()) {
                        Text(if(fresh && !preview) "Оставить в инвентаре" else "Закрыть")
                    }
                }
            }
        }
    }
}
