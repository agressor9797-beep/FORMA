package ru.forma

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun Float.ramp(start:Float,end:Float):Float {
    val x=((this-start)/(end-start)).coerceIn(0f,1f)
    return x*x*(3-2*x)
}

private fun DrawScope.flare(p:Offset,r:Float,color:Color,intensity:Float) {
    if(intensity<=0f || r<=0f) return
    val light=Brush.radialGradient(listOf(Color.White,color.copy(.65f),Color.Transparent),p,r)
    scale(1f,.075f,p) { drawCircle(light,r,p,alpha=intensity) }
    drawCircle(Brush.radialGradient(listOf(Color.White,Color.Transparent),p,r*.14f),r*.14f,p,alpha=intensity)
}

// Camera movement and lighting follow the actual decoded Blender frame.
@Composable
internal fun Modifier.caseShot(box:Int,frame:Int,tint:Color):Modifier {
    val graphics=LocalGraphics.current
    val res=LocalContext.current.resources
    val atlas=produceState<ImageBitmap?>(null,res,graphics.quality) {
        value=withContext(Dispatchers.IO) {
            android.graphics.BitmapFactory.decodeResource(res,R.drawable.vapour,
                android.graphics.BitmapFactory.Options().apply { inSampleSize=if(graphics.quality==0) 2 else 1 }).asImageBitmap()
        }
    }
    val f=frame.toFloat()
    val push=f.ramp(2f,10f)*(1f-f.ramp(14f,22f))
    val aim=1f-2*f.ramp(9f,15f)
    val span=listOf(.28f,.28f,.30f,.29f,.24f,.26f,.26f)[box]
    return clipToBounds().graphicsLayer {
        scaleX=1f+.34f*push
        scaleY=scaleX
        translationX=size.width*.089f*push*aim
    }.drawWithContent {
        drawContent()
        val w=min(size.width,size.height/.85f)
        if(w<=0) return@drawWithContent
        for(i in 0..1) {
            val strike=f-10f-i*4f
            val strength=(1f-abs(strike)/2.8f).coerceIn(0f,1f)
            flare(center+Offset(w*span*(2*i-1),w*.017f),w*.14f,tint,strength)
        }
        if(frame<19) return@drawWithContent
        val t=(frame-19)/20f
        val origin=center+Offset(0f,w*(.024f+.064f*t))
        flare(origin,w*(.27f+.31f*t),tint,t.ramp(0f,.26f)*(1f-.55f*t))
        val index=(frame-19).coerceAtMost(19)
        val smoke=atlas.value ?: return@drawWithContent
        val sw=smoke.width/5
        val sh=smoke.height/4
        val width=(w*(.76f+.24f*t)).roundToInt()
        val height=width*sh/sw
        drawImage(smoke,IntOffset(index%5*sw,index/5*sh),IntSize(sw,sh),
            IntOffset((origin.x-width*.5f).roundToInt(),origin.y.roundToInt()-height),
            IntSize(width,height),alpha=.93f*t.ramp(0f,.2f)*(1f-t.ramp(.76f,1f)),
            colorFilter=ColorFilter.tint(lerp(tint,Color.White,.6f),BlendMode.Modulate))
        repeat(graphics.motes) { i ->
            val age=((t-(i%6)*.07f)*1.6f).coerceIn(0f,1f)
            val p=origin+Offset(w*(.62f+.25f*age)*(i*.618f%1f-.5f),-w*age*(.13f+.048f*(i%7)))
            drawLine(lerp(tint,Color.White,.48f),p,p+Offset(0f,w*.01f),1.dp.toPx(),
                alpha=sin(PI*age).toFloat().coerceAtLeast(0f))
        }
    }
}

internal fun landingMs(grade:Int)=listOf(500,550,630,740,1520,2400)[grade]

// A single sweep, twin diagonals, converging pink lights, then a red radial burst.
internal fun Modifier.spotlight(grade:Int,clock:Animatable<Float,AnimationVector1D>):Modifier=drawBehind {
    val phase=clock.value
    if(phase<=0 || phase>=1 || grade>=EXCLUSIVE) return@drawBehind
    val color=rarity[grade]
    val w=size.width
    val power=sin(PI*phase).toFloat().coerceIn(0f,1f)
    when(grade) {
        0 -> flare(center+Offset(0f,size.height*(phase-.5f)),w*.24f,color,power*.46f)
        1,2 -> for(side in listOf(-1,1)) rotate(side*(if(grade==1) 28f else 68f)) {
            flare(center+Offset(0f,side*(.5f-phase)*size.height),w*.4f,color,power*.8f)
        }
        3 -> repeat(26) { i ->
            val a=i*2.4f
            val ray=Offset(cos(a),sin(a))*size.minDimension
            drawLine(color,center+ray*(phase*.57f),center+ray*(phase*(.69f+.07f*(i%4))),
                2.dp.toPx(),alpha=power)
        }
    }
}

@Composable
internal fun Finale(item:Item,clock:Animatable<Float,AnimationVector1D>) {
    val secret=item.grade==SECRET
    val tint=if(secret && item.box==4) Color(0xFFBD73FF) else gold
    val halo=if(secret) ImageBitmap.imageResource(R.drawable.corona) else null
    val count=LocalGraphics.current.motes*2
    Box(Modifier.fillMaxSize().clipToBounds().graphicsLayer { alpha=clock.value.ramp(0f,.16f) }
        .background(Color(0xff08090e)).drawBehind {
            val t=clock.value
            val d=size.minDimension
            if(d<=0f) return@drawBehind
            val reveal=t.ramp(.24f,.68f)
            drawRect(Brush.radialGradient(listOf(tint.copy(.25f+.18f*reveal),Color.Transparent),center,d*.72f))
            if(halo!=null) {
                val side=(d*(.36f+.68f*t.ramp(.03f,.64f))).roundToInt()
                rotate(38f*t) {
                    drawImage(halo,dstOffset=IntOffset(center.x.roundToInt()-side/2,center.y.roundToInt()-side/2),
                        dstSize=IntSize(side,side),colorFilter=ColorFilter.tint(tint,BlendMode.Modulate))
                }
            } else {
                repeat(9) { i ->
                    rotate((i-4)*9f) {
                        val peak=center+Offset(0f,-d*.71f)
                        scale(.075f,1f,peak) {
                            drawCircle(Brush.radialGradient(listOf(tint.copy(.36f),Color.Transparent),peak,d*1.25f),
                                d*1.25f,peak)
                        }
                    }
                }
            }
            repeat(count) { i ->
                val angle=i*2.4f+t*(if(secret) 1.1f else .08f)
                val dir=Offset(cos(angle),sin(angle))
                val r=d*(.1f+.66f*((i*.618f+t*.42f)%1f))
                val point=center+dir*r
                val color=if(secret) Color.hsv(i*41f%360,.45f,1f) else tint
                drawLine(color,point,point+dir*(d*(.004f+.024f*(1-reveal))),1.4.dp.toPx(),
                    alpha=(.45f+.4f*sin(12*t+i)))
            }
            flare(center,d*.77f,tint,1f-abs(reveal*2-1))
        },contentAlignment=Alignment.Center) {
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            GradeLabel(item.grade,16.sp,Modifier.graphicsLayer { alpha=clock.value.ramp(.12f,.29f) })
            Skin(item,Modifier.fillMaxWidth(.92f).fillMaxHeight(.43f).graphicsLayer {
                val v=clock.value.ramp(.26f,.66f)
                alpha=v
                scaleX=.56f+.5f*v-.06f*clock.value.ramp(.66f,.96f)
                scaleY=scaleX
                rotationZ=-12f*(1f-v)
            },full=true)
            Text(item.skin,Modifier.graphicsLayer { alpha=clock.value.ramp(.47f,.68f) },
                color=Color.White,fontWeight=Bold,fontSize=23.sp)
        }
    }
}
