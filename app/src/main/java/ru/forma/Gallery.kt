package ru.forma

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.*
import kotlin.random.Random

private fun Modifier.casePanel(tint: Color) = clip(round)
    .background(Brush.linearGradient(listOf(tint.copy(.24f),panel,Color(0xff171b21))))
    .border(1.dp, tint.copy(.24f), round)

@Composable
private fun OpenButton(index: Int, balance: Long, open: (Int) -> Unit) {
    val c=cases[index]
    val ready=balance>=c.cost
    Button({open(index)},Modifier.fillMaxWidth().heightIn(min=50.dp),enabled=ready,
        colors=actionColors(Color(c.tint)),shape=RoundedCornerShape(14.dp)) {
        Text(if(ready) "Открыть   ·   ${credits(c.cost)}" else "Не хватает ${credits(c.cost-balance)}",
            fontWeight=Bold,fontSize=16.sp)
    }
}

@Composable
internal fun ColumnScope.Storefront(balance: Long, state: LazyGridState, show: (Int)->Unit, open: (Int)->Unit) {
    LazyVerticalGrid(GridCells.Fixed(2),Modifier.weight(1f),state=state,
        horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp),
        contentPadding=PaddingValues(16.dp,6.dp,16.dp,20.dp)) {
        item(span={GridItemSpan(2)}) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Витрина",fontSize=28.sp,fontWeight=Bold)
                Spacer(Modifier.weight(1f))
                Text("${cases.size} кейсов",color=muted,fontSize=14.sp)
            }
        }
        item(span={GridItemSpan(2)}) {
            Column(Modifier.fillMaxWidth().casePanel(gold).padding(14.dp)) {
                Row(Modifier.fillMaxWidth().clickable { show(0) },verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("СЕРИЯ  01",letterSpacing=1.5.sp,fontWeight=Bold,color=gold,fontSize=11.sp)
                        Text(cases[0].name,Modifier.padding(vertical=5.dp),fontSize=26.sp,fontWeight=Bold)
                        Text("Содержимое",fontSize=14.sp,color=foreground)
                        Text("6 скинов  →",color=gold,fontSize=13.sp)
                    }
                    Image(painterResource(crates[0]),null,Modifier.fillMaxWidth(.56f).height(132.dp))
                }
                Spacer(Modifier.height(10.dp))
                OpenButton(0,balance,open)
            }
        }
        items(cases.size-1) { n ->
            val index=n+1
            val c=cases[index]
            val color=Color(c.tint)
            Column(Modifier.fillMaxWidth().casePanel(color).clickable { show(index) }.padding(12.dp)) {
                Text("СЕРИЯ  0${index+1}",fontSize=10.sp,fontWeight=Bold,color=color,letterSpacing=1.3.sp)
                Image(painterResource(crates[index]),null,Modifier.fillMaxWidth().aspectRatio(1.43f))
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(c.name,Modifier.weight(1f),fontSize=17.sp,fontWeight=Bold)
                    Text("→",color=color)
                }
                Text(credits(c.cost),color=color,fontSize=14.sp,fontWeight=Bold)
            }
        }
    }
}

@Composable
internal fun ColumnScope.CaseContents(index: Int, balance: Long, back: ()->Unit,
    open: (Int)->Unit, inspect: (Item)->Unit) {
    val c=cases[index]
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,"К витрине") }
            Text(c.name,fontWeight=Bold,fontSize=24.sp)
        }
        Box(Modifier.fillMaxWidth().height(170.dp)
            .background(Brush.radialGradient(listOf(Color(c.tint).copy(.2f),Color.Transparent)))) {
            Image(painterResource(crates[index]),null,Modifier.fillMaxSize().padding(6.dp))
        }
        OpenButton(index,balance,open)
        Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
            Text("Содержимое",fontWeight=Bold,fontSize=20.sp)
            Spacer(Modifier.weight(1f))
            Text("Шанс выпадения",fontSize=13.sp,color=muted)
        }
        for(row in 0..2) Row(Modifier.padding(bottom=12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            for(g in row*2..row*2+1) {
                val item=Item(0,index,g,0)
                Tile(item,"${odds[g]} %",Modifier.weight(1f).clickable { inspect(item) })
            }
        }
    }
}

// Reuse the six decoded previews across all copies in the wheel.
private val previews=LruCache<Int,ImageBitmap>(12)
@Composable
private fun skinBitmap(item: Item, full: Boolean): ImageBitmap {
    val resources=LocalContext.current.resources
    val id=art[item.box][item.grade]
    return remember(id,full) {
        if(full) ImageBitmap.imageResource(resources,id)
        else previews[id] ?: BitmapFactory.decodeResource(resources,id,
            BitmapFactory.Options().apply { inSampleSize=2 }).asImageBitmap().also { previews.put(id,it) }
    }
}

@Composable
private fun Skin(item: Item, modifier: Modifier, full: Boolean=false) {
    val bitmap=skinBitmap(item,full)
    val wear=(item.wear/1000f).coerceIn(0f,1f)
    val mask=if(wear>0) ImageBitmap.imageResource(R.drawable.scuffs) else null
    val filter=remember(wear) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1f-.62f*wear) })
    }
    val scratches=remember(wear) {
        // The red channel of the monochrome mask controls exposed metal.
        ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0f,0f,0f,0f,218f, 0f,0f,0f,0f,220f, 0f,0f,0f,0f,225f,
            .7f+1.6f*wear,0f,0f,0f,-30f*(1f-wear)
        )))
    }
    Image(bitmap,null,modifier.graphicsLayer {
        compositingStrategy=if(mask!=null) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }.drawWithContent {
        drawContent()
        if(mask!=null) {
            val bounds=IntSize(size.width.roundToInt(),size.height.roundToInt())
            drawImage(mask,dstSize=bounds,colorFilter=scratches,alpha=sqrt(wear),
                blendMode=BlendMode.SrcAtop)
        }
    },colorFilter=filter,contentScale=ContentScale.Fit,filterQuality=FilterQuality.Medium)
}

@Composable
internal fun Tile(item: Item, tag: String, modifier: Modifier = Modifier) {
    val g=item.grade
    val accent=rarity[g]
    Column(modifier.clip(round).background(panel)
        .background(Brush.linearGradient(listOf(accent.copy(.19f),Color.Transparent)))
        .border(1.dp,accent.copy(.38f),round).padding(11.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                repeat(g+1) { Box(Modifier.size(4.dp,10.dp).rotate(18f).background(accent,CircleShape)) }
            }
            Text(tag,color=accent,fontSize=12.sp,fontWeight=Bold,maxLines=1)
        }
        Skin(item,Modifier.fillMaxWidth().height(78.dp))
        Text(models[g],color=muted,fontSize=12.sp)
        Text(item.skin,color=foreground,fontWeight=Bold,fontSize=15.sp,minLines=2,maxLines=2,overflow=TextOverflow.Ellipsis)
        Text(grades[g],color=accent,fontSize=12.sp,fontWeight=Bold)
    }
}

private val finishes = listOf(
    listOf(R.drawable.finish00,R.drawable.finish01,R.drawable.finish02,R.drawable.finish03,R.drawable.finish04,R.drawable.finish05),
    listOf(R.drawable.finish10,R.drawable.finish11,R.drawable.finish12,R.drawable.finish13,R.drawable.finish14,R.drawable.finish15),
    listOf(R.drawable.finish20,R.drawable.finish21,R.drawable.finish22,R.drawable.finish23,R.drawable.finish24,R.drawable.finish25),
    listOf(R.drawable.finish30,R.drawable.finish31,R.drawable.finish32,R.drawable.finish33,R.drawable.finish34,R.drawable.finish35),
    listOf(R.drawable.finish40,R.drawable.finish41,R.drawable.finish42,R.drawable.finish43,R.drawable.finish44,R.drawable.finish45),
    listOf(R.drawable.finish50,R.drawable.finish51,R.drawable.finish52,R.drawable.finish53,R.drawable.finish54,R.drawable.finish55),
    listOf(R.drawable.finish60,R.drawable.finish61,R.drawable.finish62,R.drawable.finish63,R.drawable.finish64,R.drawable.finish65),
)

@Composable
internal fun Wheel(won: Item, finish: ()->Unit) {
    val progress=remember { Animatable(0f) }
    val spotlight=remember { Animatable(0f) }
    val landed by remember { derivedStateOf { progress.value==1f } }
    val strip=remember(won) {
        List(31) { if(it==27) won else Item(0,won.box,gradeAt(Random.nextInt(100)),0) }
    }
    val callback by rememberUpdatedState(finish)
    LaunchedEffect(won.serial) {
        progress.animateTo(1f,tween(4000,easing=CubicBezierEasing(.15f,.5f,.2f,1f)))
        spotlight.animateTo(1f,tween(290))
        delay(440)
        callback()
    }
    val accent=rarity[won.grade]
    Box(Modifier.fillMaxWidth().padding(vertical=20.dp).clipToBounds(),
        contentAlignment=Alignment.Center) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha=spotlight.value }
            .background(Brush.radialGradient(listOf(accent.copy(.78f),Color.Transparent))))
        Box(Modifier.padding(vertical=34.dp)) {
            strip.forEachIndexed { i,item ->
                val winner=i==27
                Tile(item,"${odds[item.grade]} %",Modifier.width(162.dp)
                    .graphicsLayer {
                        val distance=i-3-progress.value*24
                        val focus=(1f-abs(distance)).coerceIn(0f,1f)
                        translationX=distance*176.dp.toPx()
                        val size=.93f+.07f*focus+if(winner) .095f*spotlight.value else 0f
                        scaleX=size
                        scaleY=size
                        alpha=(.68f+.32f*focus)*(if(winner) 1f else 1f-.62f*spotlight.value)
                    }.then(if(winner && landed)
                        Modifier.border(3.dp,accent,round) else Modifier))
            }
        }
        for(edge in listOf(Alignment.TopCenter, Alignment.BottomCenter)) {
            Box(Modifier.align(edge).size(5.dp,28.dp)
                .background(if(spotlight.value>0f) accent else gold,CircleShape))
        }
    }
}

@Composable
private fun ZoomView(item: Item, reveal: Float, artOnly: Boolean, setArt: (Boolean)->Unit) {
    var scale by remember(artOnly) { mutableFloatStateOf(1f) }
    var offset by remember(artOnly) { mutableStateOf(Offset.Zero) }
    fun reset() { scale=1f; offset=Offset.Zero }
    fun level(value: Float) {
        scale=value.coerceIn(1f,4f)
        offset=Offset.Zero
    }
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().heightIn(min=150.dp,max=380.dp).aspectRatio(1.3f)
            .clipToBounds().pointerInput(artOnly) {
                detectTapGestures(onDoubleTap={ level(if(scale==1f) 2.5f else 1f) })
            }.pointerInput(artOnly) {
                detectTransformGestures { center,pan,zoom,_ ->
                    val next=(scale*zoom).coerceIn(1f,4f)
                    val pivot=center-Offset(size.width/2f,size.height/2f)
                    val target=pivot+(offset-pivot)*(next/scale)+pan
                    val dx=size.width*(next-1)/2f
                    val dy=size.height*(next-1)/2f
                    offset=Offset(target.x.coerceIn(-dx,dx),target.y.coerceIn(-dy,dy))
                    scale=next
                }
            },contentAlignment=Alignment.Center) {
            val view=Modifier.fillMaxWidth().graphicsLayer {
                translationX=offset.x
                translationY=offset.y
                scaleX=scale*reveal
                scaleY=scale*reveal
            }
            if(artOnly) Image(painterResource(finishes[item.box][item.grade]),"Рисунок скина",
                view.fillMaxHeight(),contentScale=ContentScale.Fit)
            else Skin(item,view.aspectRatio(2.25f),full=true)
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
            TextButton({level(scale-.5f)},enabled=scale>1f) { Text("−",fontSize=22.sp) }
            TextButton({ reset() }) { Text(String.format(Locale("ru"),"%.1f×",scale)) }
            TextButton({level(scale+.5f)},enabled=scale<4f) { Text("+",fontSize=22.sp) }
            OutlinedButton({setArt(!artOnly)}) { Text(if(artOnly) "Скин" else "Рисунок") }
        }
        Text("Двойное касание или два пальца",fontSize=12.sp,color=muted)
    }
}

@Composable
internal fun Inspect(item: Item, fresh: Boolean, close: ()->Unit, sell: ()->Unit) {
    val g=item.grade
    val accent=rarity[g]
    val preview=item.serial==0L
    val special=!preview && fresh && g>=2
    val arrival=remember(item) { Animatable(if(special) 0f else 1f) }
    var artOnly by remember(item) { mutableStateOf(false) }
    LaunchedEffect(item) {
        if(special) arrival.animateTo(1f,tween(1000,easing=LinearEasing))
    }
    val t=arrival.value
    val flash=sin(PI*t).toFloat().coerceIn(0f,1f)
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        Surface(Modifier.fillMaxSize(),color=bg,contentColor=foreground) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                listOf(accent.copy(.16f),bg,panel)))) {
                if(special) {
                    Image(painterResource(finishes[item.box][g]),null,Modifier.fillMaxSize()
                        .graphicsLayer { alpha=.05f+flash*.33f; scaleX=1.2f-.2f*t; scaleY=scaleX },
                        contentScale=ContentScale.Crop)
                }
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(when { preview -> "Осмотр"; fresh -> "Ваш выигрыш"; else -> "Предмет №${item.serial}" },
                            color=foreground,fontWeight=Bold,fontSize=20.sp,modifier=Modifier.weight(1f))
                        IconButton(close) { Icon(Icons.Default.Close,"Закрыть осмотр") }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(grades[g],Modifier.background(accent.copy(.12f),CircleShape)
                            .padding(horizontal=14.dp,vertical=5.dp),color=accent,fontWeight=Bold)
                        Box(Modifier.fillMaxWidth().background(Brush.radialGradient(
                            listOf(accent.copy(.22f+flash*.42f),Color.Transparent)))) {
                            ZoomView(item,1f-.5f*(1-t).pow(4)+.09f*flash,artOnly,{artOnly=it})
                        }
                        Text(item.skin,fontSize=26.sp,color=foreground,fontWeight=Bold)
                        Text("${models[g]}  ·  ${cases[item.box].name}",color=muted)
                        if(preview) {
                            Text("Шанс выпадения ${odds[g]} %",color=foreground)
                            Text("${credits(item.copy(wear=1000).price)} — ${credits(item.price)}",color=gold)
                        } else {
                            Text(item.condition+" · "+String.format(Locale("ru"),"%.3f",item.wear/1000f),color=foreground)
                            LinearProgressIndicator(progress={item.wear/1000f},
                                Modifier.fillMaxWidth(.8f),color=accent)
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    if(!preview) Button(sell,Modifier.fillMaxWidth().padding(horizontal=20.dp).heightIn(min=50.dp),
                        shape=round,colors=actionColors(accent)) {
                        Text("Продать за ${credits(item.price)}",fontWeight=Bold)
                    }
                    TextButton(close,Modifier.fillMaxWidth()) {
                        Text(if(fresh && !preview) "Оставить в инвентаре" else "Закрыть")
                    }
                }
            }
        }
    }
}
