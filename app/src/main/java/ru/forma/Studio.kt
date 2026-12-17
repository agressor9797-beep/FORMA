package ru.forma

import android.content.Context
import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.opengl.*
import android.opengl.EGL14.*
import android.opengl.GLES20.*
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.TextureView
import android.view.Choreographer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin
import kotlin.math.PI

internal data class Pose(val yaw: Float=5f, val pitch: Float=-9f, val zoom: Float=1f,
                         val x: Float=0f, val y: Float=0f, val phase: Float=0f,
                         val roll:Float=0f,val upper:Float=0f,val lower:Float=0f,
                         val held:Boolean=false,val frameX:Float=0f,val frameY:Float=0f,
                         val flex:Float=0f,val follow:Float=0f)

private val gloves=intArrayOf(R.raw.glove,R.raw.glove22,R.raw.gloveawp,R.raw.glovem4,R.raw.glovede)
private val knifeGloves=intArrayOf(R.raw.glovek0,R.raw.glovek1,R.raw.glovek2,R.raw.glovek3,R.raw.glovek4)
internal val Item.gloveMesh get()=if(box==KNIVES) knifeGloves[knife] else gloves[box]

private val contacts=intArrayOf(R.drawable.contact,R.drawable.contact22,R.drawable.contactawp,R.drawable.contactm4,R.drawable.contactde)
private val knifeContacts=intArrayOf(R.drawable.contactk0,R.drawable.contactk1,R.drawable.contactk2,R.drawable.contactk3,R.drawable.contactk4)
internal val Item.contactMap get()=if(box==KNIVES) knifeContacts[knife] else contacts[box]

// The studio allows unlimited turns. In hand, the camera follows a short wrist arc.
// Bake the hands in the same model coordinates and transform all parts together.
internal fun Pose.inHand(box:Int,t:Float,blend:Float=1f,kind:Int=-1):Pose {
    val knife=box==KNIVES
    val pistol=box==1 || box==4
    fun ease(a:Float,b:Float):Float {
        val x=((t-a)/(b-a)).coerceIn(0f,1f)
        return x*x*(3-2*x)
    }
    // Lift, hold the broadside briefly, then roll back through the light.
    // Difference of smooth curves keeps the ends exactly at rest.
    val out=ease(.03f,if(knife) .26f else .32f)
    val back=ease(if(knife) .32f else .38f,.76f)
    val settle=ease(.76f,1f)
    val sweep=(out-back-(back-settle)*.79f)*blend
    val arc=(ease(.11f,.51f)-ease(.55f,.96f))*blend
    val adjust=(ease(.01f,.16f)-ease(.16f,.34f)+
        .51f*(ease(.6f,.75f)-ease(.75f,.91f)))*blend
    val lag=if(blend==0f) 0f else (ease(.06f,.23f)-ease(.24f,.45f)-
        (ease(.45f,.68f)-ease(.7f,.985f)))*blend
    val baseYaw=if(knife) -22f else if(pistol) -28f else -41f
    val basePitch=if(knife) -5f else if(pistol) 2f else 4f
    val swing=if(knife) 20f else if(pistol) 17f else 15f
    val tilt=if(knife) 19f else if(pistol) 14f else 16f
    val y=baseYaw+(yaw-5f+swing*sweep).coerceIn(-16f,21f)
    val p=basePitch+(pitch+9f+tilt*arc).coerceIn(-13f,20f)
    // Ease the pull-back as the stock swings into profile. Keep the muzzle
    // and butt in frame as a pair, including at the manual pitch limits.
    val turn=((y-baseYaw)/21f).coerceIn(0f,1f)
    val lift=((p-basePitch)/20f).coerceIn(0f,1f)
    val z=when {
        knife -> .92f
        pistol -> .85f
        else -> 1.205f-turn*turn*(2-turn)*.20f
    }
    val baseRoll=when {
        knife && kind in 2..3 -> -10f
        knife -> -20f
        pistol -> -15f
        else -> -18f
    }
    return copy(yaw=y,pitch=p,roll=baseRoll+arc*(if(knife) 12f else 8f)-lag*3f,
        flex=adjust*(if(knife) .012f else if(pistol) .052f else .016f),follow=lag,
        zoom=zoom*z,held=true,upper=0f,lower=0f,
        frameX=if(knife) -.02f else if(pistol) -.088f else -.103f,
        frameY=when {
            knife -> .16f
            pistol -> .046f*lift
            box==2 -> -.03f+.169f*lift
            box==0 -> -.112f+.091f*lift
            else -> -.112f+.143f*lift
        })
}

internal val knifeMeshes=intArrayOf(R.raw.studiok0,R.raw.studiok1,R.raw.studiok2,R.raw.studiok3,R.raw.studiok4)

// Each display move starts and ends at the viewer's resting pose.
internal fun Pose.flourish(kind:Int,t:Float):Pose {
    if(t<=0f || t>=1f || kind !in 0..4) return this
    fun smooth(start:Float,end:Float):Float {
        val x=((t-start)/(end-start)).coerceIn(0f,1f)
        return x*x*(3-2*x)
    }
    val u=smooth(0f,1f)
    val wave=sin(PI*u).toFloat()
    val swing=sin(2*PI*u).toFloat()
    val fit=zoom*(1f-.42f*(smooth(0f,.26f)-smooth(.74f,1f)))
    return when(kind) {
        0 -> copy(pitch=pitch+360*u,yaw=yaw+22*swing,roll=9f*wave)
        1 -> copy(yaw=yaw+360*u,pitch=pitch+27*swing,roll=-16*wave)
        2 -> copy(pitch=pitch-32*wave,yaw=yaw+65*swing,roll=-27*wave,zoom=zoom*(1-.18f*wave))
        3 -> copy(roll=360*smooth(.16f,.84f),pitch=pitch+24*swing,zoom=fit)
        else -> copy(roll=12*swing,pitch=pitch-19*wave,zoom=fit,
            upper=151*(smooth(.12f,.46f)-smooth(.52f,.83f)),
            lower=-151*(smooth(.21f,.54f)-smooth(.60f,.92f)))
    }
}

// A TextureView clips with the scrollable dialog. Draw only when the camera moves.
internal class StudioView(context: Context, private val item: Item, private val paint: Int,
                          private val graphics: Graphics=Graphics(),
                          private val ready: (Boolean)->Unit) :
    TextureView(context), TextureView.SurfaceTextureListener {
    init { isOpaque=false; surfaceTextureListener=this }
    private var worker: Handler?=null
    private var renderer: StudioRenderer?=null
    private var shown=false
    private var lastLoss: Long?=null
    private var unavailable=false
    private fun fallback() {
        if(unavailable) return
        unavailable=true
        alpha=0f
        shown=false
        ready(false)
    }
    @Volatile private var pose=Pose()
    private var w=0
    private var h=0

    fun move(next: Pose) {
        if(pose==next) return
        pose=next
        requestFrame()
    }
    private val gate=FrameGate(graphics.fps)
    private var scheduled=false
    private val frame=Choreographer.FrameCallback { now ->
        scheduled=false
        if(gate.accept(now)) renderLatest() else requestFrame()
    }
    private fun requestFrame() {
        if(scheduled || renderer==null) return
        scheduled=true
        Choreographer.getInstance().postFrameCallback(frame)
    }
    private fun renderLatest() {
        val gl=renderer ?: return
        val handler=worker ?: return
        val width=w
        val height=h
        handler.removeCallbacksAndMessages(null)
        handler.post {
            try {
                gl.draw(width,height,pose)
            } catch (e: RuntimeException) {
                android.util.Log.w("FORMA","3D preview unavailable",e)
                gl.close()
                post { if(renderer===gl) { renderer=null; fallback() } }
            }
        }
    }
    override fun onSurfaceTextureAvailable(surface: SurfaceTexture,width: Int,height: Int) {
        if(unavailable) return
        worker=Handler(HandlerThread("FORMA Studio").apply { start() }.looper)
        renderer=StudioRenderer(surface,resources,item,paint,graphics.sample)
        onSurfaceTextureSizeChanged(surface,width,height)
    }
    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture,width: Int,height: Int) {
        w=width; h=height
        requestFrame()
    }
    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        if(surface===surfaceTexture && !shown && renderer!=null) { shown=true; ready(true) }
    }
    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        // Stop cycling between the bitmap and failing surfaces on affected devices.
        val now=SystemClock.elapsedRealtime()
        if(lastLoss?.let { now-it<2000L } == true) fallback()
        else if(shown) {
            shown=false
            ready(false)
        }
        Choreographer.getInstance().removeFrameCallback(frame)
        scheduled=false
        lastLoss=now
        val gl=renderer
        renderer=null
        val handler=worker ?: return true
        worker=null
        handler.removeCallbacksAndMessages(null)
        handler.post {
            gl?.close()
            surface.release()
            handler.looper.quitSafely()
        }
        return false
    }
}

// Android requires an EGL_NONE terminator, including for the fallback config.
internal fun studioConfig(samples:Int) = intArrayOf(
    EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,EGL_SURFACE_TYPE,EGL_WINDOW_BIT,
    EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_DEPTH_SIZE,16
) + if(samples>0) intArrayOf(EGL_SAMPLE_BUFFERS,1,EGL_SAMPLES,samples,EGL_NONE)
    else intArrayOf(EGL_NONE)

private class StudioRenderer(val surface: SurfaceTexture,val res: Resources,val item: Item,val paint: Int,val sample: Int) {
    private var display=EGL_NO_DISPLAY
    private var window=EGL_NO_SURFACE
    private var context=EGL_NO_CONTEXT
    private var program=0
    private var failed=false
    private data class Part(val vertices: Int,val indices: Int,val count: Int)
    private val parts=mutableListOf<Part>()
    private val matrix=FloatArray(16)
    private fun uniform(name: String)=glGetUniformLocation(program,name)

    private fun prepare() {
        display=eglGetDisplay(EGL_DEFAULT_DISPLAY)
        check(eglInitialize(display,null,0,null,0))
        val configs=arrayOfNulls<EGLConfig>(1)
        fun choose(samples:Int):Boolean {
            val count=IntArray(1)
            return eglChooseConfig(display,studioConfig(samples),0,configs,0,1,count,0) &&
                count[0]>0 && configs[0]!=null
        }
        check((sample==1 && choose(4)) || (sample==2 && choose(2)) || choose(0))
        context=eglCreateContext(display,configs[0],EGL_NO_CONTEXT,intArrayOf(EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE),0)
        window=eglCreateWindowSurface(display,configs[0],surface,intArrayOf(EGL_NONE),0)
        check(context!=EGL_NO_CONTEXT && window!=EGL_NO_SURFACE && eglMakeCurrent(display,window,window,context))
        program=glCreateProgram()
        fun shader(type: Int,id: Int) {
            val handle=glCreateShader(type)
            glShaderSource(handle,res.openRawResource(id).bufferedReader().use { it.readText() })
            glCompileShader(handle)
            val ok=IntArray(1)
            glGetShaderiv(handle,GL_COMPILE_STATUS,ok,0)
            check(ok[0]!=0) { glGetShaderInfoLog(handle) }
            glAttachShader(program,handle)
            glDeleteShader(handle)
        }
        shader(GL_VERTEX_SHADER,R.raw.studio_vert)
        shader(GL_FRAGMENT_SHADER,R.raw.studio_frag)
        listOf("position","normal","surface","baked").forEachIndexed { index,name -> glBindAttribLocation(program,index,name) }
        glLinkProgram(program)
        val ok=IntArray(1)
        glGetProgramiv(program,GL_LINK_STATUS,ok,0)
        check(ok[0]!=0) { glGetProgramInfoLog(program) }
        glUseProgram(program)
        glEnable(GL_DEPTH_TEST)
        glClearColor(0f,0f,0f,0f)
        // Each chunk uses 16-bit indices and nine signed shorts plus two lighting bytes per vertex.
        val model=if(item.box==KNIVES) knifeMeshes[item.knife] else listOf(R.raw.studio,R.raw.studio22,R.raw.studioawp,R.raw.studiom4,R.raw.studiode)[item.box]
        uploadMesh(model,parts)
        // ES 2 only guarantees mipmaps for power-of-two images.
        val mipmaps=sample<4 && glGetString(GL_EXTENSIONS).split(' ').contains("GL_OES_texture_npot")
        texture(0,paint,sample,mipmaps)
        texture(1,R.drawable.scuffs,sample,mipmaps)
        glUniform1i(uniform("paint"),0)
        glUniform1i(uniform("wearMap"),1)
        glUniform1f(uniform("voidEye"),if(item.box==4 && item.grade==SECRET) 1f else 0f)
        glUniform1f(uniform("wear"),item.wear/1000f)
        val i=item.finish
        if(item.box==KNIVES) {
            glUniform3f(uniform("material"),1f,if(i>=12) 3f else 2f,2f)
            glUniform1f(uniform("polish"),if(i>=10) .98f else if(i>=6) .79f else .49f)
            glUniform1f(uniform("film"),if(i>=10) .82f else if(i>=6) .36f else .08f)
        } else if(item.box==4) {
            val trim=if(i in listOf(14,16,17,18)) 3f else 2f
            glUniform3f(uniform("material"),if(i in listOf(0,2,4,6,7,10,12)) 0f else 1f,trim,trim)
            glUniform1f(uniform("polish"),if(i in listOf(2,6,8,12,14,17,18,19)) .91f else if(i<8) .31f else .62f)
        } else if(item.box==3) {
            val trim=if(i>=23) 3f else 2f
            glUniform3f(uniform("material"),if(i in listOf(0,3,5,7,9,13,15)) 0f else 1f,trim,trim)
            glUniform1f(uniform("polish"),if(i in listOf(0,4,8,10,14,23,24)) .9f else if(i<10) .24f else .62f)
        } else if(item.box==1 || item.box==2) {
            val trim=if(i==14 || (item.box==1 && i==13)) 3f else 2f
            glUniform3f(uniform("material"),if(i in listOf(0,2,4,7,9)) 0f else 1f,trim,trim)
            glUniform1f(uniform("polish"),if(i in listOf(0,3,6,14)) .9f else if(i<6) .24f else .62f)
        } else {
            glUniform3f(uniform("material"),if(i in listOf(0,3,5,8)) 0f else 1f,
                if(i in listOf(0,2,4,8,11,15)) 0f else 1f,if(i in listOf(18,23,24,BLACK_SUN)) 3f else 2f)
            glUniform1f(uniform("polish"),if(i in listOf(3,7,11,13,23,24,BLACK_SUN)) .95f else if(i<10) .24f else .62f)
        }
        check(glGetError()==GL_NO_ERROR)
    }

    private fun texture(unit:Int,id:Int,downsample:Int,mipmaps:Boolean) {
        val texture=IntArray(1)
        glGenTextures(1,texture,0)
        val bitmap=BitmapFactory.decodeResource(res,id,BitmapFactory.Options().apply { inSampleSize=downsample })
        glActiveTexture(GL_TEXTURE0+unit)
        glBindTexture(GL_TEXTURE_2D,texture[0])
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL_TEXTURE_2D,0,bitmap,0)
        if(mipmaps) {
            glGenerateMipmap(GL_TEXTURE_2D)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR)
        }
        bitmap.recycle()
    }

    private val hands=mutableListOf<Part>()
    private fun uploadMesh(model:Int,target:MutableList<Part>) {
        val bytes=res.openRawResource(model).use { it.readBytes() }
        val data=ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.LITTLE_ENDIAN)
        data.put(bytes).rewind()
        fun upload(target: Int,size: Int): Int {
            val ids=IntArray(1)
            glGenBuffers(1,ids,0)
            glBindBuffer(target,ids[0])
            glBufferData(target,size,data,GL_STATIC_DRAW)
            data.position(data.position()+size)
            return ids[0]
        }
        while(data.hasRemaining()) {
            val vertices=data.int
            val count=data.int
            target+=Part(upload(GL_ARRAY_BUFFER,vertices*20),upload(GL_ELEMENT_ARRAY_BUFFER,count*2),count)
        }
    }

    private val articulated=FloatArray(16)

    fun draw(w: Int,h: Int,p: Pose) {
        if(failed || w<=0 || h<=0) return
        if(program==0) prepare()
        if(p.held && hands.isEmpty()) {
            uploadMesh(item.gloveMesh,hands)
            // Power-of-two atlases support trilinear filtering even on ES 2.
            texture(2,R.drawable.gauntlet,sample,true)
            texture(3,R.drawable.gauntlet_norm,sample,true)
            texture(4,item.contactMap,1,false)
            glUniform1i(uniform("gloveColor"),2)
            glUniform1i(uniform("gloveNormal"),3)
            glUniform1i(uniform("contactMap"),4)
        }
        glUniform1f(uniform("held"),if(p.held) 1f else 0f)
        glUniform2f(uniform("gripMotion"),p.flex,p.follow)
        glViewport(0,0,w,h)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        Matrix.setRotateM(matrix,0,p.roll,0f,0f,1f)
        Matrix.rotateM(matrix,0,p.pitch,1f,0f,0f)
        Matrix.rotateM(matrix,0,p.yaw,0f,1f,0f)
        glUniform1f(uniform("eclipse"),if(item.grade==SECRET) p.phase else -1f)
        glUniformMatrix4fv(uniform("rotation"),1,false,matrix,0)
        val framing=if(p.held) minOf(1f,1.3f*h/w) else 1f
        glUniform4f(uniform("framing"),p.zoom*framing,p.zoom*framing*w/h,
            p.x*2/w+p.frameX*framing,-p.y*2/h+p.frameY)
        parts.forEachIndexed { index,part ->
            if(!p.held && item.knife==4 && index>0) {
                val pivot=if(index==1) .06435f else -.06435f
                Matrix.translateM(articulated,0,matrix,0,.024f,pivot,0f)
                Matrix.rotateM(articulated,0,if(index==1) p.upper else p.lower,0f,0f,1f)
                Matrix.translateM(articulated,0,-.024f,-pivot,0f)
                glUniformMatrix4fv(uniform("rotation"),1,false,articulated,0)
            }
            drawPart(part)
        }
        if(p.held) hands.forEach { drawPart(it) }
        check(glGetError()==GL_NO_ERROR && eglSwapBuffers(display,window))
    }

    private fun drawPart(part:Part) {
        glBindBuffer(GL_ARRAY_BUFFER,part.vertices)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,part.indices)
        for(i in 0..2) {
            glEnableVertexAttribArray(i)
            glVertexAttribPointer(i,3,GL_SHORT,false,20,i*6)
        }
        glEnableVertexAttribArray(3)
        glVertexAttribPointer(3,2,GL_UNSIGNED_BYTE,true,20,18)
        glDrawElements(GL_TRIANGLES,part.count,GL_UNSIGNED_SHORT,0)
    }

    fun close() {
        failed=true
        if(display==EGL_NO_DISPLAY) return
        eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
        if(window!=EGL_NO_SURFACE) eglDestroySurface(display,window)
        if(context!=EGL_NO_CONTEXT) eglDestroyContext(display,context)
        eglReleaseThread()
        eglTerminate(display)
        display=EGL_NO_DISPLAY
    }
}
