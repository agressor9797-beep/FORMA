package ru.forma

import org.junit.Assert.*
import org.junit.Test

class CinemaTest {
    @Test fun slowMotionPreservesStartAndLanding() {
        val standard=RollTiming(0)
        for(grade in 1..SECRET) {
            val slow=RollTiming(grade)
            fun distance(t:Int)=slow.transform(t.toFloat()/slow.duration)
            assertTrue(slow.duration>standard.duration)
            assertEquals(standard.transform(2000f/standard.duration),distance(2000),.00001f)
            assertTrue(distance(3750)<standard.transform(3750f/standard.duration))
            assertEquals(0f,distance(0),.00001f)
            assertEquals(1f,distance(slow.duration),.00001f)
            var previous=0f
            for(ms in 1..slow.duration step 8) {
                val current=distance(ms)
                assertTrue(current>=previous && current<=1f)
                previous=current
            }
        }
    }
}
