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

    // Stop the Compose clock before pressing Open so the test actually skips mid-animation.
    private fun openAndSkip(button:SemanticsNodeInteraction) {
        ui.waitForIdle()
        ui.mainClock.autoAdvance=false
        try {
            button.performClick()
            ui.mainClock.advanceTimeBy(520)
            ui.onNodeWithText("Пропустить").performClick()
        } finally {
            ui.mainClock.autoAdvance=true
        }
    }

    @Test fun openInspectAndSell() {
        ui.onNodeWithText("5 000 кр.").assertExists()
        ui.onNodeWithText("Открыть", substring=true).performClick()
        ui.mainClock.advanceTimeBy(9500)
        ui.onNodeWithText("Ваш выигрыш").assertExists()
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Инвентарь · 1").assertExists()
        ui.onAllNodesWithText(" кр.",substring=true)[1].performClick()
        ui.onNodeWithText("Продать за",substring=true).performClick()
        ui.onNodeWithText("Здесь появятся скины и оперативницы").assertExists()
    }

    @Test fun profileAndGift() {
        ui.onNodeWithText("Профиль").performClick()
        ui.onNodeWithText("Забрать +750 кр.").performClick()
        ui.onNodeWithText("5 750 кр.").assertExists()
        ui.onNodeWithText("Сегодня получено +750 кр.").assertExists()
        ui.onNodeWithText("Контракт").performClick()
        ui.onNodeWithText("Нет подходящих предметов").assertExists()
    }

    @Test fun contractFromSave() {
        val prefs=ui.activity.getSharedPreferences("forma",0)
        prefs.edit().putString("game","5000,5,0,0,0,0,0,0,1,0,0|1,0,1,40|2,0,1,40|3,0,1,40|4,0,1,40|5,0,1,40").commit()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Контракт").performClick()
        repeat(5) { ui.onAllNodesWithText("Метель")[it].performScrollTo().performClick() }
        ui.onNodeWithText("Обмен · Редкий").performClick()
        ui.onNodeWithText("Обменять").performClick()
        ui.onNode(hasText("Редкий") and hasAnyAncestor(isDialog())).assertExists()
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
        checkLight("АК-47")
        checkLight("Содержимое")
        ui.onNodeWithText("Содержимое").performClick()
        checkLight("Орех")
        ui.onNodeWithText("Орех").performScrollTo().performClick()
        checkLight("Шанс выпадения 7,991 %")
    }

    @Test fun galleryAndZoom() {
        ui.onNodeWithText("АК-47").performClick()
        ui.onNodeWithText("Орех").performClick()
        ui.onNodeWithText("В руках").assertDoesNotExist()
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
        openAndSkip(ui.onNodeWithText("Открыть ×5   ·   1 250 кр."))
        ui.onNodeWithText("Выигрыши · 5").assertExists()
        ui.onNodeWithText("3 750 кр.").assertExists()
        ui.onNodeWithText("Открыть ещё раз ×5",substring=true).performClick()
        ui.mainClock.advanceTimeBy(9500)
        ui.onNodeWithText("Выигрыши · 5").assertExists()
        ui.onNodeWithText("2 500 кр.").assertExists()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Инвентарь · 10").assertExists()
    }

    @Test fun singleRepeatAndSkip() {
        openAndSkip(ui.onNodeWithText("Открыть ×1",substring=true))
        openAndSkip(ui.onNodeWithText("Открыть ещё раз",substring=true))
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.onNodeWithText("4 500 кр.").assertExists()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Инвентарь · 2").assertExists()
    }

    @Test fun seriesPriceAndInsufficientBalance() {
        ui.onNodeWithText("АК-47").performClick()
        ui.onNodeWithText("×3").performClick()
        openAndSkip(ui.onNodeWithText("Открыть ×3   ·   750 кр."))
        ui.onNodeWithText("Выигрыши · 3").assertExists()
        ui.onNodeWithText("К кейсам").performClick()
        ui.onNodeWithContentDescription("К витрине").performClick()
        ui.activity.getSharedPreferences("forma",0).edit().putString("game","500,0").commit()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("×3").performClick()
        ui.onNodeWithText("Не хватает 250 кр.").assertIsNotEnabled()
    }

    @Test fun archiveOnlyOnce() {
        ui.activity.getSharedPreferences("forma",0).edit().putString("game","5000,1|1,0,0,500").commit()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Архив",substring=true).performClick()
        ui.onNodeWithText("5 087 кр.").assertExists()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Архив",substring=true).assertDoesNotExist()
        ui.onNodeWithText("5 087 кр.").assertExists()
    }

    @Test fun caseOpensBeforeWheel() {
        ui.mainClock.autoAdvance=false
        ui.onNodeWithText("Открыть ×1",substring=true).performClick()
        ui.mainClock.advanceTimeBy(450)
        ui.onNodeWithContentDescription("Кейс открывается").assertExists()
        ui.mainClock.advanceTimeBy(1100)
        ui.onNodeWithContentDescription("Кейс открывается").assertDoesNotExist()
        ui.onNodeWithText("Пропустить").performClick()
        ui.mainClock.autoAdvance=true
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Инвентарь · 1").assertExists()
        ui.onNodeWithText("4 750 кр.").assertExists()
    }

    @Test fun inspectPrizeInBothModes() {
        openAndSkip(ui.onNodeWithText("Открыть ×1",substring=true))
        ui.onNodeWithText("Ваш выигрыш").assertExists()
        repeat(2) {
            ui.onNodeWithText("В 2D").performClick()
            ui.onNodeWithText("+").performClick()
            ui.onNodeWithText("1,5×").assertExists()
            ui.onNodeWithText("Рисунок").performClick()
            ui.onNodeWithText("Скин").performClick()
            ui.onNodeWithText("В 3D").performClick()
            ui.onNodeWithText("1,0×").assertExists()
        }
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Инвентарь · 1").assertExists()
        ui.onNodeWithText("4 750 кр.").assertExists()
    }

    @Test fun repeatedSurfaceLossStopsSwitching() {
        ui.runOnIdle {
            val changes=mutableListOf<Boolean>()
            val view=StudioView(ui.activity,Item(1,0,0,0),R.drawable.p0) { changes+=it }
            repeat(3) {
                val texture=android.graphics.SurfaceTexture(0)
                view.setSurfaceTexture(texture)
                // Simulate frame callbacks without requiring a hardware EGL context.
                view.onSurfaceTextureAvailable(texture,0,0)
                repeat(6) { view.onSurfaceTextureUpdated(texture) }
                if(view.onSurfaceTextureDestroyed(texture)) texture.release()
            }
            org.junit.Assert.assertEquals(listOf(true,false,true,false),changes)
        }
    }

    @Test fun secretHiddenThenInspectable() {
        ui.onNodeWithText("Содержимое").performClick()
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(32)
        ui.onNodeWithText("???").assertIsDisplayed()
        ui.onNodeWithText("Чёрное солнце",substring=true).assertDoesNotExist()
        ui.activity.getSharedPreferences("forma",0).edit().putString("game",
            Game(opened=1,best=SECRET,items=listOf(Item(1,0,BLACK_SUN,350))).encode()).commit()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Чёрное солнце").performClick()
        ui.onNodeWithText("АК-47 | Чёрное солнце").assertExists()
        ui.onNodeWithText("В 2D").performClick()
        ui.onNodeWithText("Продать за",substring=true).performClick()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Содержимое").performClick()
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(32)
        ui.onNodeWithText("Чёрное солнце").performClick()
        ui.onNodeWithText("Шанс выпадения 0,01 %").assertExists()
    }

    @Test fun graphicsPersistAndOpeningStillCompletes() {
        ui.onNodeWithText("Профиль").performClick()
        ui.onNodeWithText("Высокое").assertIsSelected()
        ui.onNodeWithText("60").assertIsSelected()
        for(label in listOf("Среднее","90","Низкое","30")) {
            ui.onNodeWithText(label).performScrollTo().performClick().assertIsSelected()
        }
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Профиль").performClick()
        ui.onNodeWithText("Низкое").assertIsSelected()
        ui.onNodeWithText("30").assertIsSelected()
        ui.onNodeWithText("Кейсы").performClick()
        ui.onNodeWithText("Открыть ×1",substring=true).performClick()
        ui.mainClock.advanceTimeBy(9500)
        ui.onNodeWithText("Ваш выигрыш").assertExists()
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.onNodeWithText("4 750 кр.").assertExists()
    }

    @Test fun g22SwitchInspectOpenAndSell() = checkCollection("G22","Дамаск",300)

    @Test fun awpSwitchInspectOpenAndSell() = checkCollection("AWP","Разлом",400)

    @Test fun m4SwitchInspectOpenAndSell() = checkCollection("M4A1-S","Мраморная ночь",500,25,"7,992")

    private fun checkCollection(name: String,first: String,cost: Int,count:Int=15,chance:String="13,32") {
        ui.onNodeWithText(name).performClick()
        ui.onNodeWithText("$count скинов  →").assertExists()
        ui.onNodeWithText("Содержимое").performClick()
        ui.onNodeWithText(first).performClick()
        ui.onNodeWithText("Шанс выпадения $chance %").assertExists()
        ui.onNodeWithText("Рисунок").performClick()
        ui.onNodeWithContentDescription("Рисунок скина").assertExists()
        ui.onNodeWithContentDescription("Закрыть осмотр").performClick()
        ui.onNodeWithText("×3").performClick()
        ui.onNodeWithText("Открыть ×3   ·   ${credits(cost*3)}").performClick()
        ui.mainClock.advanceTimeBy(9500)
        ui.onNodeWithText("Выигрыши · 3").assertExists()
        ui.onNodeWithText(credits(5000-cost*3)).assertExists()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onAllNodesWithText(name).assertCountEquals(3)
        ui.onAllNodesWithText(name)[0].performClick()
        ui.onNodeWithText("Продать за",substring=true).performClick()
        ui.onNodeWithText("Инвентарь · 2").assertExists()
        ui.onNodeWithText("Кейсы").performClick()
        ui.onNodeWithText("АК-47").performClick()
        ui.onNodeWithText("26 скинов  →").assertExists()
    }

    @Test fun freeAndProtect() {
        ui.onNodeWithText("Центр").performClick()
        openAndSkip(ui.onNodeWithText("Бесплатный кейс"))
        ui.onNodeWithText("Защитить").performScrollTo().performClick()
        ui.onNodeWithText("Предмет защищён").assertExists()
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.onNodeWithText("5 000 кр.").assertExists()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Центр").performClick()
        ui.onNodeWithText("Через ",substring=true).assertExists()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Защита").performClick()
        ui.onNodeWithText("Снять защиту").performScrollTo().performClick()
        ui.onNodeWithText("Продать за",substring=true).assertExists()
    }
    @Test fun marketAndAlbum() {
        ui.onNodeWithText("Центр").performClick()
        ui.onNodeWithText("Рынок").performClick()
        ui.onNodeWithText("Орех").performClick()
        ui.onNodeWithText("Купить за",substring=true).performClick()
        ui.onNodeWithText("Продажа").performClick()
        ui.onNodeWithText("Орех").performClick()
        ui.onNodeWithText("Продать за",substring=true).performClick()
        ui.onNodeWithText("История").performClick()
        ui.onAllNodesWithText("Орех").assertCountEquals(2)
        ui.onNodeWithText("← Назад").performClick()
        ui.onNodeWithText("Альбом").performClick()
        ui.onNodeWithText("✓ Получен").assertExists()
    }
    @Test fun battleAndUpgrade() {
        ui.activity.getSharedPreferences("forma",0).edit().putString("game","5000,1,0,0,0,0,0,0,1,0,0|1,0,0,500").commit()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Центр").performClick()
        ui.onNodeWithText("Апгрейд").performClick()
        ui.onNodeWithText("Орех").performClick()
        ui.onNodeWithText("Метель").performClick()
        ui.onNodeWithText("Вы отдаёте",substring=true).assertExists()
        ui.onNodeWithText("Отмена").performClick()
        ui.onNodeWithText("← Назад").performClick()
        ui.onNodeWithText("Битва кейсов").performScrollTo().performClick()
        ui.onNodeWithText("В бой",substring=true).performClick()
        ui.onNodeWithText("Подтвердить").performClick()
        ui.onNodeWithText("Бот").assertExists()
        ui.onNodeWithText("4 750 кр.").assertExists()
    }
    @Test fun swipeAndBulkSale() {
        ui.onNodeWithText("Кейс «АК-47»").performTouchInput { swipeLeft() }
        ui.onNodeWithText("Кейс «G22»").assertExists()
        ui.onNodeWithText("×3").performClick()
        openAndSkip(ui.onNodeWithText("Открыть ×3",substring=true))
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText("Выбрать").performClick()
        ui.onNodeWithText("Все без защиты").performClick()
        ui.onNodeWithText("Продать · 3").performClick()
        ui.onNodeWithText("Подтвердить").performClick()
        ui.onNodeWithText("Здесь появятся скины и оперативницы").assertExists()
    }

    @Test fun allCaseMoviesMatchPlaybackClock() {
        val res=ui.activity.resources
        for(id in listOf(R.raw.unseal,R.raw.unseal22,R.raw.unsealawp,R.raw.unsealm4,R.raw.unsealde,R.raw.unsealk,R.raw.unsealagents)) {
            java.io.DataInputStream(res.openRawResource(id).buffered()).use { input ->
                repeat(openingFrames) {
                    val size=input.readInt()
                    check(size in 12..500000)
                    val bytes=ByteArray(size)
                    input.readFully(bytes)
                    check(String(bytes,0,4,Charsets.US_ASCII)=="RIFF")
                    check(String(bytes,8,4,Charsets.US_ASCII)=="WEBP")
                }
                check(input.read()==-1)
            }
        }
    }
    @Test fun threeDropsInspectAndSell() = checkBatch(3)
    @Test fun fiveDropsInspectAndSell() = checkBatch(5)

    @Test fun originalCaseBatchInspectAndSell() = checkBatch(3,false)

    private fun checkBatch(count:Int,desert:Boolean=true) {
        if(desert) {
            ui.onNodeWithText("DE").performClick()
            ui.onNodeWithText("Кейс «Desert Eagle»").assertExists()
        }
        ui.onNodeWithText("×$count").performClick()
        val button=ui.onNodeWithText("Открыть ×$count",substring=true)
        if(count==3) openAndSkip(button)
        else {
            button.performClick()
            ui.mainClock.advanceTimeBy(9500)
        }
        fun saved()=Game.decode(ui.activity.getSharedPreferences("forma",0).getString("game",null)!!)
        val original=saved()
        ui.onAllNodesWithText("Осмотреть").assertCountEquals(count)
        ui.onAllNodesWithText("Осмотреть")[count-1].performScrollTo().performClick()
        ui.onNodeWithText("Предмет №$count").assertExists()
        ui.onNodeWithText("В 2D").performClick()
        ui.onNodeWithText("В 3D").performClick()
        ui.onNodeWithText("Продать за",substring=true).performClick()
        ui.onNodeWithText("Продано").assertExists()
        ui.onAllNodesWithText("Продать")[0].performScrollTo().performClick()
        ui.onNodeWithText("Продать за",substring=true).performClick()
        ui.onAllNodesWithText("Продано").assertCountEquals(2)
        val final=saved()
        org.junit.Assert.assertEquals(count-2,final.items.size)
        org.junit.Assert.assertEquals(original.balance+original.items.first().price+original.items.last().price,final.balance)
        ui.onAllNodesWithText("Осмотреть")[0].performScrollTo().performClick()
        ui.onNodeWithText("Защитить").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Закрыть осмотр").performClick()
        ui.onNodeWithText("Защищено").assertIsNotEnabled()
    }

    @Test fun knivesPreviewAndBatch() {
        ui.onNodeWithText("Ножи").performClick()
        ui.onNodeWithText("Кейс «Ножи»").performClick()
        ui.onNodeWithText("Холодный прокат").performClick()
        ui.onNodeWithText("Штык-нож  ·  № 1").assertExists()
        ui.onNodeWithText("В 2D").performClick()
        ui.onNodeWithContentDescription("Закрыть осмотр").performClick()
        ui.onNodeWithText("×5").performClick()
        openAndSkip(ui.onNodeWithText("Открыть ×5",substring=true))
        val saved=Game.decode(ui.activity.getSharedPreferences("forma",0).getString("game",null)!!)
        org.junit.Assert.assertEquals(250L,saved.balance)
        ui.onAllNodesWithText(credits(saved.balance))[0].assertExists()
        ui.onAllNodesWithText("Осмотреть")[4].performScrollTo().performClick()
        ui.onNodeWithText("Продать за",substring=true).performClick()
        ui.onNodeWithText("Продано").assertExists()
    }

    @Test fun profileRedeemsPromoOnce() {
        fun submit() {
            ui.onNodeWithText("Профиль").performClick()
            ui.onNodeWithText("Ввести промокод").performClick()
            ui.onNode(hasSetTextAction()).performTextInput("glozzi")
            ui.onNodeWithText("Активировать").performClick()
        }
        submit()
        ui.onNodeWithText("Бонус получен").assertExists()
        ui.onNodeWithText("Готово").performClick()
        ui.onNodeWithText(credits(10000)).assertExists()
        ui.activityRule.scenario.recreate()
        submit()
        ui.onNodeWithText("Промокод уже использован").assertExists()
    }

    @Test fun agentDossierAndPersistentProfile() {
        ui.onNodeWithText("Оперативницы").performClick()
        ui.onNodeWithText("Кейс «Валькирии»").performClick()
        ui.onNodeWithText("Сахара").performClick()
        ui.onNodeWithText("Досье").assertExists()
        ui.onNodeWithContentDescription("В полный рост · Сахара").assertIsDisplayed()
        ui.onNodeWithText("Анимация").performClick()
        ui.onNodeWithText("В 2D").assertDoesNotExist()
        ui.onNodeWithText("+").performScrollTo().performClick()
        ui.onNodeWithText("1,5×").assertExists()
        ui.onNodeWithContentDescription("Закрыть осмотр").performClick()
        openAndSkip(ui.onNodeWithText("Открыть ×1",substring=true))
        ui.onNodeWithText("На аватар профиля").performScrollTo().performClick()
        ui.onNodeWithText("Оставить в инвентаре").performClick()
        ui.activityRule.scenario.recreate()
        val saved=Game.decode(ui.activity.getSharedPreferences("forma",0).getString("game",null)!!)
        val icon=hasContentDescription("Аватар · ",substring=true)
        ui.onNode(icon).assertExists()
        ui.onNodeWithText("Инвентарь").performClick()
        ui.onNodeWithText(saved.items.single().skin).performClick()
        ui.onNodeWithContentDescription("В полный рост · ${saved.items.single().skin}").assertIsDisplayed()
        ui.onNodeWithText("Продать за",substring=true).performClick()
        ui.onNode(icon).assertDoesNotExist()
    }

    @Test fun fiveAgentsThroughMovieAndWheel() {
        ui.onNodeWithText("Оперативницы").performClick()
        ui.onNodeWithText("×5").performClick()
        ui.onNodeWithText("Открыть ×5",substring=true).performClick()
        ui.mainClock.advanceTimeBy(11000)
        ui.onNodeWithText("Выигрыши · 5").assertExists()
        ui.onNodeWithText(credits(1750)).assertExists()
        ui.onAllNodesWithText("Осмотреть")[4].performScrollTo().performClick()
        ui.onNodeWithText("Анимация").assertExists()
        ui.onNodeWithText("На аватар профиля").assertExists()
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun allAgentsHaveStableAnimatedPoses() {
        check(stances.size==agents.size && stances.map { it.art }.distinct().size==agents.size)
        for(stance in stances) {
            val image=android.graphics.BitmapFactory.decodeResource(ui.activity.resources,stance.art)
            check(image.height==1024 && image.hasAlpha()) { "Unexpected WebP format ${image.width}x${image.height}, alpha=${image.hasAlpha()}" }
            val rig=AgentRig(stance,image.width)
            rig.pose(0f,0f)
            val rest=rig.screen.copyOf()
            rig.pose(1f,1f)
            org.junit.Assert.assertArrayEquals(rest,rig.screen,.001f)
            rig.pose(0f,.4f)
            check(rig.screen.indices.any { kotlin.math.abs(rest[it]-rig.screen[it])>10 })
            for(frame in 0..60) {
                rig.pose(frame/60f,(frame%20)/20f)
                val p=rig.screen
                for(i in 0 until p.size step 2) {
                    check(p[i+1] in -36f..1060f)
                    if(rest[i+1]>=890f) check(p[i]==rest[i] && p[i+1]==rest[i+1])
                    if((i/2)%(rig.cols+1)!=rig.cols) check(p[i]<p[i+2])
                    if(i+2*(rig.cols+1)<p.size) check(p[i+1]<p[i+1+2*(rig.cols+1)])
                }
            }
        }
    }
}
