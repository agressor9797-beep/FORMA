package ru.forma

import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.*

// Joint positions in the 1024-high texture, measured separately for each stance.
internal data class Stance(val art:Int,val neckX:Int,val beltX:Int,val direction:Int,val period:Long)
internal val stances=listOf(
    Stance(R.drawable.unit0,204,205, 1,8400),
    Stance(R.drawable.unit1,194,212,-1,7600),
    Stance(R.drawable.unit2,202,223, 1,9100),
    Stance(R.drawable.unit3,178,211,-1,8800),
    Stance(R.drawable.unit4,198,219, 1,8000),
    Stance(R.drawable.unit5,184,218, 1,9650),
    Stance(R.drawable.unit6,200,229,-1,7200),
    Stance(R.drawable.unit7,210,257,-1,9300)
)

private fun smooth(a:Float,b:Float,x:Float):Float {
    val t=((x-a)/(b-a)).coerceIn(0f,1f)
    return t*t*(3-2*t)
}

// Front relief with a fixed UV grid. Rotate the neck and spine in 3D before
// projection. Limit the turn to the visible surface of the uniform and face.
internal class AgentRig(val stance:Stance,val width:Int,val cols:Int=32,val rows:Int=88) {
    private val n=(cols+1)*(rows+1)
    private val depth=FloatArray(n)
    private val head=FloatArray(n)
    private val spine=FloatArray(n)
    private val support=FloatArray(n)
    val screen=FloatArray(n*2)
    private val neck=stance.neckX.toFloat()
    private val belt=stance.beltX.toFloat()
    init {
        for(i in 0 until n) {
            val x=(i%(cols+1))*width.toFloat()/cols
            val y=(i/(cols+1))*1024f/rows
            val dx=x-neck
            val skull=1-smooth(133f,189f,y)
            head[i]=skull*(1-smooth(60f,102f,abs(dx)))
            spine[i]=1-smooth(300f,510f,y)
            support[i]=1-smooth(447f,886f,y)
            // Elliptical sections of the head, jacket and equipment. Soften
            // the falloff at the silhouette to keep the outer triangles ordered.
            val face=exp(-.53f*((dx/60).pow(2)+((y-94)/91).pow(2)))
            val axis=neck+(belt-neck)*smooth(150f,420f,y)
            val vest=exp(-.52f*((x-axis)/116).pow(2))
            depth[i]=84f*face*skull + (108f*vest+12f)*(1-skull)
        }
    }

    fun pose(phase:Float,action:Float) {
        val a=phase*(2*PI).toFloat()
        val breath=sin(2*a-.5f)
        val weight=sin(a)*stance.direction
        val look=smooth(0f,.33f,action)-smooth(.5f,.91f,action)
        val survey=smooth(.03f,.42f,action)-smooth(.54f,1f,action)
        val nod=smooth(.47f,.63f,action)-smooth(.63f,.85f,action)
        val yaw=stance.direction*(.044f*sin(a+.7f)+.167f*look)
        val pitch=.025f*breath-.092f*nod+.04f*look
        val roll=.021f*sin(a-1.1f)+stance.direction*.045f*survey
        val twist=stance.direction*(.028f*sin(a-.55f)+.107f*survey)
        val lean=weight*.012f-stance.direction*.024f*survey
        val cy=cos(yaw); val sy=sin(yaw)
        val cp=cos(pitch); val sp=sin(pitch)
        val cr=cos(roll); val sr=sin(roll)
        val ct=cos(twist); val st=sin(twist)
        val cl=cos(lean); val sl=sin(lean)
        val shift=8f*weight+stance.direction*12f*survey
        for(i in 0 until n) {
            val x=(i%(cols+1))*width.toFloat()/cols
            val y=(i/(cols+1))*1024f/rows
            val z=depth[i]
            val h=head[i]
            val b=spine[i]
            val dx=x-neck
            val dy=y-152f
            val hx=dx*cy+z*sy
            val hz=z*cy-dx*sy
            val hy=dy*cp-hz*sp
            val px=x+(hx*cr-hy*sr-dx)*h
            val py=y+(hx*sr+hy*cr-dy)*h
            val pz=z+(hz*cp+dy*sp-z)*h
            val u=px-belt
            val v=py-431f
            val tx=u*ct+pz*st
            val dz=(pz*ct-u*st-z+4f*breath)*b
            val X=px+(tx*cl-v*sl-u)*b+shift*support[i]
            val Y=py+(tx*sl+v*cl-v-3.4f*breath)*b+support[i]*(2f*weight*weight+3f*survey)
            val k=2600f/(2600f-dz)
            screen[i*2]=(X-width*.5f)*k+width*.5f
            screen[i*2+1]=(Y-512)*k+512f
        }
    }
}

@Composable
internal fun Operative(item:Item,modifier:Modifier,take:Int) {
    val stance=stances[item.finish]
    val res=LocalContext.current.resources
    val unit=remember(stance,res) { BitmapFactory.decodeResource(res,stance.art) }
    val rig=remember(stance) { AgentRig(stance,unit.width) }
    val paint=remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val phase=phaseLoop(stance.period)
    val action=remember(stance) { Animatable(0f) }
    MotionEffect(take) {
        if(action.value in 0.01f..0.99f) action.animateTo(1f,tween(300))
        action.snapTo(0f)
        action.animateTo(1f,tween(3050,easing=LinearEasing))
    }
    val color=gradeColor(item.grade)
    Box(modifier.semantics { contentDescription="В полный рост · ${item.skin}" }.drawBehind {
        val k=min(size.height/1096f,size.width/(unit.width+90))
        val floor=center.y+491*k
        val halo=Offset(center.x,floor)
        scale(1f,.115f,halo) {
            drawCircle(Brush.radialGradient(listOf(color.copy(.42f),Color.Transparent),halo,399*k),399*k,halo)
            drawCircle(Brush.radialGradient(listOf(Color.Black.copy(.94f),Color.Transparent),halo,235*k),235*k,halo)
        }
        rig.pose(phase.value,action.value)
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.apply {
                save()
                translate(center.x-k*unit.width*.5f,center.y-512*k)
                scale(k,k)
                drawBitmapMesh(unit,rig.cols,rig.rows,rig.screen,0,null,0,paint)
                restore()
            }
        }
    })
}
