package ru.forma

import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class StudioTest {
    private val res get()=ApplicationProvider.getApplicationContext<Context>().resources

    @Test fun allMeshChunksHaveValidLightingAndIndices() {
        for(id in listOf(R.raw.studio,R.raw.studio22,R.raw.studioawp,R.raw.studiom4,R.raw.studiode)+knifeMeshes.toList()) {
            val data=ByteBuffer.wrap(res.openRawResource(id).use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
            var lo=255
            var hi=0
            while(data.hasRemaining()) {
                val n=data.int
                val count=data.int
                assertTrue(n in 1..65536 && count>0 && count%3==0)
                repeat(n) {
                    data.position(data.position()+16)
                    assertTrue(data.short.toInt() in 0..4)
                    val ao=data.get().toInt() and 255
                    lo=minOf(lo,ao)
                    hi=maxOf(hi,ao)
                    data.get()
                }
                repeat(count) { assertTrue((data.short.toInt() and 65535)<n) }
            }
            assertTrue(hi-lo>100)
        }
    }

    @Test fun artworkMatchesWearProjection() {
        fun size(id:Int):Pair<Int,Int> {
            val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            BitmapFactory.decodeResource(res,id,opts)
            assertTrue(opts.outWidth>0 && opts.outHeight>0)
            return opts.outWidth to opts.outHeight
        }
        listOf(R.drawable.patina0,R.drawable.patina1,R.drawable.patina2,R.drawable.patina3,R.drawable.patina4).forEachIndexed { i,id ->
            val mask=size(id)
            assertEquals(cases[i].finishes.size,art[i].size)
            art[i].forEach { assertEquals(mask,size(it)) }
        }
    }
    @Test fun eglConfigAlwaysTerminated() {
        for(samples in listOf(0,2,4)) {
            val attributes=studioConfig(samples)
            assertEquals(1,attributes.size%2)
            assertEquals(android.opengl.EGL14.EGL_NONE,attributes.last())
        }
    }

    @Test fun knifeArtworkAndHingesMatch() {
        val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        fun size(id:Int):Pair<Int,Int> {
            BitmapFactory.decodeResource(res,id,options)
            assertTrue(options.outWidth>0)
            return options.outWidth to options.outHeight
        }
        val knives=catalog.filter { it.box==KNIVES }
        assertEquals(15,knives.size)
        knives.forEach { assertEquals(size(knifeMasks[it.knife]),size(art[it.box][it.finish])) }
        val data=ByteBuffer.wrap(res.openRawResource(knifeMeshes[4]).use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
        repeat(3) {
            val bytes=data.int*20+data.int*2
            data.position(data.position()+bytes)
        }
        assertFalse(data.hasRemaining())
    }

    @Test fun everyModelHasItsOwnGlovesAndValidGeometry() {
        val models=catalog.distinctBy { it.model }
        assertEquals(10,models.map { it.gloveMesh }.distinct().size)
        for(item in models) {
            val data=ByteBuffer.wrap(res.openRawResource(item.gloveMesh).use { it.readBytes() })
                .order(ByteOrder.LITTLE_ENDIAN)
            var count=0
            while(data.hasRemaining()) {
                count++
                val vertices=data.int
                val indices=data.int
                assertTrue(vertices in 1..65535 && indices>0 && indices%3==0)
                repeat(vertices) {
                    data.position(data.position()+16)
                    assertTrue(data.short.toInt() in 5..10)
                    data.short
                }
                repeat(indices) { assertTrue((data.short.toInt() and 65535)<vertices) }
            }
            assertEquals(if(item.box in listOf(0,2,3)) 2 else 1,count)
        }
    }

    @Test fun heldInspectionReturnsToRestWithoutMovingTheButterflyHandles() {
        val start=Pose(zoom=1.5f,x=20f,y=10f,phase=.42f,upper=110f,lower=-45f)
        for(box in cases.indices) {
            val rest=start.inHand(box,0f)
            assertEquals(rest,start.inHand(box,1f))
            assertEquals(rest,start.inHand(box,.4f,0f))
            assertNotEquals(rest,start.inHand(box,.4f))
            assertTrue(rest.held)
            assertEquals(.42f,rest.phase,0f)
            assertEquals(0f,rest.upper,0f)
            assertEquals(0f,rest.lower,0f)
        }
    }
}
