package ru.forma

import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ru-rRU-w411dp-h891dp-xhdpi")
class InterfaceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun openInspectAndSell() {
        ui.onNodeWithText("5 000 кр.").assertExists()
        ui.onNodeWithText("Открыть", substring=true).performClick()
        ui.mainClock.advanceTimeBy(5100)
        ui.onNodeWithText("Ваш выигрыш").assertExists()
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Инвентарь · 1").assertExists()
        ui.onAllNodesWithText(" кр.",substring=true)[1].performClick()
        ui.onNodeWithText("Продать за",substring=true).performClick()
        ui.onNodeWithText("Здесь появятся ваши скины").assertExists()
    }

    @Test fun profileAndGift() {
        ui.onNodeWithText("Профиль").performClick()
        ui.onNodeWithText("Забрать +750 кр.").performClick()
        ui.onNodeWithText("5 750 кр.").assertExists()
        ui.onNodeWithText("Сегодня получено +750 кр.").assertExists()
        ui.onNodeWithText("Контракт").performClick()
        ui.onNodeWithText("Нет подходящих скинов").assertExists()
    }

    @Test fun contractFromOldSave() {
        val prefs=ui.activity.getSharedPreferences("forma",0)
        prefs.edit().putString("game","5000,5|1,0,1,40|2,0,1,40|3,0,1,40|4,0,1,40|5,0,1,40").commit()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Контракт").performClick()
        repeat(5) { ui.onAllNodesWithText("Охра")[it].performScrollTo().performClick() }
        ui.onNodeWithText("Обмен · Редкий").performClick()
        ui.onNodeWithText("Обменять").performClick()
        ui.onNode(hasText("Мираж") and hasAnyAncestor(isDialog())).assertExists()
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Инвентарь · 1").assertExists()
    }

    @Test fun caseAndInspectionTextIsLight() {
        fun checkLight(label: String) {
            val layouts = mutableListOf<TextLayoutResult>()
            ui.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            check(layouts.single().layoutInput.style.color.luminance() > 0.65f)
        }
        checkLight("Бархан")
        checkLight("Содержимое")
        ui.onNodeWithText("Содержимое").performClick()
        checkLight("Песчаник")
        ui.onNodeWithText("Песчаник").performScrollTo().performClick()
        checkLight("Шанс выпадения 48 %")
    }

    @Test fun galleryAndZoom() {
        ui.onNodeWithText("Глубина").performClick()
        ui.onNodeWithText("Отлив").performClick()
        ui.onNodeWithText("+").performClick()
        ui.onNodeWithText("1,5×").assertExists()
        ui.onNodeWithText("1,5×").performClick()
        ui.onNodeWithText("1,0×").assertExists()
        ui.onNodeWithText("Рисунок").performClick()
        ui.onNodeWithContentDescription("Рисунок скина").assertExists()
        ui.onNodeWithText("Скин").performClick()
        ui.onNodeWithContentDescription("Закрыть осмотр").performClick()
        ui.onNodeWithContentDescription("К витрине").performClick()
        ui.onNodeWithText("Витрина").assertExists()
    }

    @Test fun fiveSkipRepeatAndKeep() {
        ui.onNodeWithText("×5").performClick()
        ui.onNodeWithText("Открыть ×5   ·   1 250 кр.").performClick()
        ui.onNodeWithText("Пропустить").performClick()
        ui.onNodeWithText("Выигрыши · 5").assertExists()
        ui.onNodeWithText("3 750 кр.").assertExists()
        ui.onNodeWithText("Открыть ещё раз ×5",substring=true).performClick()
        ui.mainClock.advanceTimeBy(5400)
        ui.onNodeWithText("Выигрыши · 5").assertExists()
        ui.onNodeWithText("2 500 кр.").assertExists()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Инвентарь · 10").assertExists()
    }

    @Test fun singleRepeatAndSkip() {
        ui.onNodeWithText("Открыть ×1",substring=true).performClick()
        ui.onNodeWithText("Пропустить").performClick()
        ui.onNodeWithText("Открыть ещё раз",substring=true).performClick()
        ui.onNodeWithText("Пропустить").performClick()
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.onNodeWithText("4 500 кр.").assertExists()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Инвентарь · 2").assertExists()
    }

    @Test fun seriesPriceAndInsufficientBalance() {
        ui.onNodeWithText("Глубина").performClick()
        ui.onNodeWithText("×3").performClick()
        ui.onNodeWithText("Открыть ×3   ·   1 500 кр.").performClick()
        ui.onNodeWithText("Пропустить").performClick()
        ui.onNodeWithText("Выигрыши · 3").assertExists()
        ui.onNodeWithText("К кейсам").performClick()
        ui.onNodeWithContentDescription("К витрине").performClick()
        ui.onNodeWithText("Кальдера").performScrollTo().performClick()
        ui.onNodeWithText("×3").performClick()
        ui.onNodeWithText("Не хватает 250 кр.").assertIsNotEnabled()
    }
}
