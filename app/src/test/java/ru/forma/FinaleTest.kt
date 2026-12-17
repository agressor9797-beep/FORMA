package ru.forma

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], qualifiers="ru-rRU-w360dp-h720dp-xhdpi")
class FinaleTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun secretWinsOverGoldInBatch() = finale(SECRET,15)
    @Test fun goldGetsItsOwnLanding() = finale(EXCLUSIVE,14)

    private fun finale(grade:Int,sound:Int) {
        val prize=Item(2,4,cases[4].ranges[grade].first,314)
        val drops=listOf(Item(1,4,0,234),prize,Item(3,4,if(grade==SECRET) 18 else 8,72))
        var complete=0
        val sounds=mutableListOf<Int>()
        ui.mainClock.autoAdvance=false
        ui.runOnUiThread {
            ui.activity.setContent {
                CompositionLocalProvider(LocalCue provides { id:Int -> sounds.add(id); Unit }) {
                    Column { Wheel(drops,{}) { complete++ } }
                }
            }
        }
        ui.mainClock.advanceTimeBy(RollTiming(grade).duration+landingMs(grade)*3L/4)
        ui.onAllNodesWithText(prize.skin).assertCountEquals(1)
        assertEquals(listOf(sound),sounds)
        assertEquals(0,complete)
        ui.mainClock.advanceTimeBy(1500)
        ui.waitForIdle()
        assertEquals(1,complete)
    }
}
