package ru.forma

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.unit.*
import kotlin.math.*

@Composable
internal fun eclipsePhase(): State<Float> = phaseLoop(4200)

@Composable
internal fun gradeColor(grade: Int): Color {
    if(grade!=SECRET) return rarity[grade]
    val phase by eclipsePhase()
    return Color.hsv(phase*360f,.48f,1f)
}

@Composable
private fun spectrum(): Brush {
    val phase by eclipsePhase()
    return Brush.linearGradient(List(7) { Color.hsv((phase*360f+it*60f)%360f,.52f,1f) })
}

@Composable
internal fun Modifier.prism(grade: Int): Modifier =
    if(grade==SECRET) border(1.5.dp,spectrum(),round) else this

@Composable
internal fun GradeLabel(grade: Int,size: TextUnit,modifier: Modifier=Modifier) {
    if(grade==SECRET) Text(grades[grade],modifier,style=TextStyle(brush=spectrum(),fontSize=size,fontWeight=Bold))
    else Text(grades[grade],modifier,color=rarity[grade],fontSize=size,fontWeight=Bold)
}

@Composable
internal fun Mystery(modifier: Modifier) {
    Box(modifier,contentAlignment=Alignment.Center) {
        Text("???",style=TextStyle(brush=spectrum(),fontWeight=Bold,fontSize=24.sp,letterSpacing=3.sp))
    }
}

@Composable
internal fun EclipseBanner(box:Int) {
    val arrival=remember { Animatable(0f) }
    MotionEffect(Unit) { arrival.animateTo(1f,tween(1650,easing=LinearEasing)) }
    val t=arrival.value
    Box(Modifier.fillMaxWidth().height(42.dp).graphicsLayer {
        scaleX=.78f+.22f*min(1f,t*3f)
        scaleY=scaleX
    }.background(Brush.horizontalGradient(listOf(Color.Transparent,
        gold.copy(.08f+.32f*sin(PI*t).toFloat().coerceAtLeast(0f)),Color.Transparent))),
        contentAlignment=Alignment.Center) {
        Text(if(box==4) "ПОЖИРАТЕЛЬ МИРОВ" else "СОЛНЕЧНОЕ ЗАТМЕНИЕ",style=TextStyle(brush=spectrum(),fontSize=14.sp,
            fontWeight=Bold,letterSpacing=1.6.sp))
    }
}

// Use the difference between warm and cool channels as a mask for the molten veins.
private val goldMask=ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    0f,0f,0f,0f,255f, 0f,0f,0f,0f,255f, 0f,0f,0f,0f,255f,
    2.4f,0f,-2.4f,0f,-32f
)))

@Composable
internal fun Modifier.molten(item: Item, bitmap: ImageBitmap): Modifier {
    if(item.grade!=SECRET) return this
    val violet=item.box==4
    val veins=remember(violet) {
        if(!violet) goldMask else ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0f,0f,0f,0f,255f, 0f,0f,0f,0f,255f, 0f,0f,0f,0f,255f,
            0f,-2.4f,2.4f,0f,-48f
        )))
    }
    val phase=eclipsePhase()
    val layer=remember { Paint() }
    return drawWithContent {
        drawContent()
        val fit=min(size.width/bitmap.width,size.height/bitmap.height)
        val w=bitmap.width*fit
        val h=bitmap.height*fit
        if(w<1 || h<1) return@drawWithContent
        val x=(size.width-w)/2
        val y=(size.height-h)/2
        val t=phase.value
        val pulse=.5f+.5f*cos(4f*PI.toFloat()*t)
        val canvas=drawContext.canvas
        canvas.saveLayer(Rect(x,y,x+w,y+h),layer)
        drawImage(bitmap,dstOffset=IntOffset(x.roundToInt(),y.roundToInt()),
            dstSize=IntSize(w.roundToInt(),h.roundToInt()),colorFilter=veins)
        val colors=List(41) { i ->
            val wave=(.5+.5*cos(2*PI*(i/10.0-t*2))).pow(3).toFloat()
            lerp(if(violet) Color(0xff7822ff) else Color(0xffff6a00),if(violet) Color(0xffffbfff) else Color(0xfffff5aa),wave).copy(alpha=.13f+.28f*pulse+.58f*wave)
        }
        drawRect(Brush.radialGradient(colors,Offset(x+w*(if(violet) .46f else .6f),y+h*(if(violet) .24f else .28f)),w*.72f),blendMode=BlendMode.SrcIn)
        canvas.restore()
    }
}
