package ru.forma

import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import android.media.SoundPool
import android.media.AudioAttributes
import java.util.Calendar
import androidx.compose.material.icons.automirrored.filled.List
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.unit.*

internal val bg = Color(0xff0e1117)
internal val panel = Color(0xff1a1f28)
internal val foreground = Color(0xfff5f7fc)
internal val muted = Color(0xffc7cfdd)
internal val disabledSurface = Color(0xff293240)
internal val gold = Color(0xffffb56d)
internal val round = RoundedCornerShape(18.dp)
internal val rarity = listOf(0xffc0cedf,0xff7be5c2,0xff8fc3ff,0xffd0adff,0xffffa1ad,0xffffcf73).map { Color(it) }
internal val crates = listOf(R.drawable.box0,R.drawable.box1,R.drawable.box2,R.drawable.box3,R.drawable.box4,R.drawable.box5,R.drawable.box6)
internal val art = listOf(
    listOf(R.drawable.skin00,R.drawable.skin01,R.drawable.skin02,R.drawable.skin03,R.drawable.skin04,R.drawable.skin05),
    listOf(R.drawable.skin10,R.drawable.skin11,R.drawable.skin12,R.drawable.skin13,R.drawable.skin14,R.drawable.skin15),
    listOf(R.drawable.skin20,R.drawable.skin21,R.drawable.skin22,R.drawable.skin23,R.drawable.skin24,R.drawable.skin25),
    listOf(R.drawable.skin30,R.drawable.skin31,R.drawable.skin32,R.drawable.skin33,R.drawable.skin34,R.drawable.skin35),
    listOf(R.drawable.skin40,R.drawable.skin41,R.drawable.skin42,R.drawable.skin43,R.drawable.skin44,R.drawable.skin45),
    listOf(R.drawable.skin50,R.drawable.skin51,R.drawable.skin52,R.drawable.skin53,R.drawable.skin54,R.drawable.skin55),
    listOf(R.drawable.skin60,R.drawable.skin61,R.drawable.skin62,R.drawable.skin63,R.drawable.skin64,R.drawable.skin65),
)
internal fun credits(n: Number) = n.toString().reversed().chunked(3).joinToString(" ").reversed()+" кр."

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("forma", MODE_PRIVATE)
        val initial = prefs.getString("game", null)?.let(Game::decode) ?: Game()
        val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
        val sounds = listOf(R.raw.unlock,R.raw.prize,R.raw.rare,R.raw.tick).map { pool.load(this,it,1) }
        setContent {
            DisposableEffect(Unit) { onDispose { pool.release() } }
            MaterialTheme(colorScheme = darkColorScheme(
                primary=gold, onPrimary=bg, background=bg, onBackground=foreground,
                surface=panel, onSurface=foreground, onSurfaceVariant=muted
            )) {
                var game by remember { mutableStateOf(initial) }
                Surface(color=bg, contentColor=foreground) {
                    Simulator(game, { index ->
                        if (game.audio && hasWindowFocus()) {
                            val volume = if (index == 3) .48f else .8f
                            pool.play(sounds[index], volume, volume, 1, 0, 1f)
                        }
                    }) {
                        prefs.edit().putString("game", it.encode()).apply()
                        game = it
                    }
                }
            }
        }
    }
}

@Composable
internal fun actionColors(tint: Color) = ButtonDefaults.buttonColors(
    containerColor=tint, contentColor=bg,
    disabledContainerColor=disabledSurface, disabledContentColor=muted
)

@Composable
private fun Simulator(game: Game, play: (Int) -> Unit, save: (Game) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var day by remember { mutableLongStateOf(today()) }
    LaunchedEffect(Unit) {
        while(true) { day=today(); kotlinx.coroutines.delay(1000) }
    }
    var spinning by remember { mutableStateOf<List<Item>?>(null) }
    var results by remember { mutableStateOf<List<Item>?>(null) }
    var selected by remember { mutableStateOf<Item?>(null) }
    var detail by remember { mutableStateOf<Int?>(null) }
    val storefront = rememberLazyGridState()
    val view = LocalView.current

    fun openCase(index: Int, count: Int) {
        if (spinning != null) return
        val next = game.openBatch(index, count)
        if (next === game) return
        // Commit all prizes before the first frame, even when the animation is skipped.
        save(next)
        selected = null
        results = null
        spinning = next.items.take(count).reversed()
        play(0)
    }
    fun reveal() {
        val drops = spinning ?: return
        spinning = null
        val best = drops.maxOf { it.grade }
        play(if (best >= 3) 2 else 1)
        if (best >= 2) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        if (drops.size == 1) selected = drops.first() else results = drops
    }
    BackHandler(tab!=0 || spinning!=null || results!=null || detail!=null) {
        when {
            spinning!=null -> reveal()
            results!=null -> results=null
            tab!=0 -> tab=0
            else -> detail=null
        }
    }
    Column(Modifier.fillMaxSize().background(bg).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Image(painterResource(R.drawable.emblem),null, Modifier.size(36.dp).clip(CircleShape))
            Text(" ФОРМА",fontSize=19.sp,color=foreground,fontWeight=Bold,letterSpacing=2.sp)
            Spacer(Modifier.weight(1f))
            Text(credits(game.balance), Modifier.background(gold.copy(.11f),CircleShape)
                .padding(horizontal=16.dp,vertical=9.dp),color=gold,fontWeight=Bold)
        }
        if(game.bankrupt && spinning==null) {
            Button({save(game.restore())}, Modifier.fillMaxWidth().padding(horizontal=16.dp)) {
                Text("Бесплатно восстановить до 5 000 кр.")
            }
        }
        if(tab==3) {
            Profile(game,day,save)
        } else if(tab==2) {
            Contracts(game) { next ->
                save(next)
                selected=next.items.first()
                play(if(next.items.first().grade>=3) 2 else 1)
            }
        } else if(tab==1) {
            Text("Инвентарь · ${game.items.size}",Modifier.padding(18.dp),fontSize=25.sp,color=foreground,fontWeight=Bold)
            if(game.items.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth(),Arrangement.Center,Alignment.CenterHorizontally) {
                    Image(painterResource(crates[0]),null,Modifier.size(140.dp))
                    Text("Здесь появятся ваши скины",color=muted)
                    TextButton({tab=0}) { Text("К кейсам") }
                }
            } else LazyVerticalGrid(GridCells.Fixed(2),Modifier.weight(1f),contentPadding=PaddingValues(16.dp),
                horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(game.items,key={it.serial}) { item ->
                    Tile(item,credits(item.price),Modifier.clickable {selected=item})
                }
            }
        } else if(spinning!=null) {
            val drops = spinning!!
            Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("«${cases[drops.first().box].name}»  ×${drops.size}", fontSize=22.sp, fontWeight=Bold)
                Wheel(drops, { play(3) }, ::reveal)
                OutlinedButton(::reveal, Modifier.fillMaxWidth().padding(horizontal=20.dp, vertical=8.dp)) {
                    Text("Пропустить")
                }
            }
        } else if (results!=null) {
            BatchResults(results!!, game, { selected=it }, ::openCase, { results=null })
        } else if (detail == null) {
            Storefront(game.balance, storefront, { detail=it }, ::openCase)
        } else {
            CaseContents(detail!!, game.balance, { detail=null }, ::openCase) { selected=it }
        }
        NavigationBar(containerColor=panel,windowInsets=WindowInsets(0)) {
            listOf("Кейсы","Инвентарь","Контракт","Профиль").forEachIndexed { n,label ->
                NavigationBarItem(tab==n,{ results=null; if (n==0) detail=null; tab=n },
                    icon={
                        Box {
                            Icon(listOf(Icons.Default.Home,Icons.AutoMirrored.Filled.List,
                                Icons.Default.Refresh,Icons.Default.Person)[n],null)
                            if(n==3 && game.lastDay<day) Box(Modifier.align(Alignment.TopEnd)
                                .size(8.dp).background(gold,CircleShape))
                        }
                    },
                    label={Text(label,fontSize=11.sp,maxLines=1)},enabled=spinning==null,
                    colors=NavigationBarItemDefaults.colors(selectedIconColor=gold,selectedTextColor=gold,unselectedIconColor=muted,unselectedTextColor=muted,disabledTextColor=muted,disabledIconColor=muted,indicatorColor=gold.copy(.13f)))
            }
        }
    }
    selected?.let { item ->
        val single = tab==0 && results==null && item.serial!=0L
        Inspect(item,tab!=1 && results==null,{selected=null},
            repeatOpen=if(single) ({ openCase(item.box,1) }) else null, balance=game.balance) {
            save(game.sell(item.serial))
            selected=null
        }
    }
}

private fun today(): Long = Calendar.getInstance().run {
    get(Calendar.YEAR)*1000L + get(Calendar.DAY_OF_YEAR)
}

@Composable
private fun ColumnScope.Profile(game: Game, day: Long, save: (Game) -> Unit) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Профиль",Modifier.weight(1f),fontSize=25.sp,color=foreground,fontWeight=Bold)
            Text("Звук  ",color=muted)
            Switch(game.audio,{save(game.copy(audio=it))})
        }
        Column(Modifier.fillMaxWidth().clip(round).background(
            Brush.linearGradient(listOf(Color(0xff3d3027),panel))).padding(16.dp)) {
            Text("Ежедневная награда",fontSize=19.sp,color=foreground,fontWeight=Bold)
            Text("Новый подарок в полночь",color=muted,fontSize=14.sp)
            if(game.lastDay<day) Button({ save(game.claim(today())) },
                Modifier.padding(top=10.dp).fillMaxWidth()) { Text("Забрать +750 кр.") }
            else Text("Сегодня получено +750 кр.",Modifier.padding(top=12.dp),color=gold)
        }
        Text("Статистика",fontSize=21.sp,color=foreground,fontWeight=Bold)
        Column(Modifier.fillMaxWidth().background(panel,round).padding(16.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            listOf("Открыто кейсов" to game.opened.toString(),
                "Продано скинов" to game.sold.toString(),
                "Выручка с версии 1.1" to credits(game.revenue),
                "Контракты" to game.contracts.toString(),
                "Стоимость инвентаря" to credits(game.items.sumOf { it.price }),
                "Получено наград" to game.gifts.toString()).forEach { (name,value) ->
                Row {
                    Text(name,Modifier.weight(1f),color=muted,fontSize=14.sp)
                    Text(value,color=foreground,fontWeight=Bold)
                }
            }
        }
        Text("Достижения · ${game.goals.count { it.progress>=it.target }}/${game.goals.size}",
            color=foreground,fontSize=21.sp,fontWeight=Bold)
        game.goals.zip(listOf("Открыть кейс","Открыть 50 кейсов","Продать 10 скинов",
            "Заключить контракт","Получить 7 наград","Получить реликтовый скин")).forEach { (goal,hint) ->
            val done=goal.progress>=goal.target
            Row(Modifier.fillMaxWidth().background(panel,round).padding(14.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Default.Star,null,tint=if(done) gold else muted)
                Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                    Text(goal.title,color=foreground,fontWeight=Bold)
                    Text(hint,fontSize=13.sp,color=muted)
                }
                Text(if(done) "✓" else "${goal.progress}/${goal.target}",color=if(done) gold else muted)
            }
        }
    }
}

@Composable
private fun ColumnScope.Contracts(game: Game, complete: (Game) -> Unit) {
    var ids by remember(game.items) { mutableStateOf(emptySet<Long>()) }
    var confirm by remember { mutableStateOf(false) }
    val chosen = game.items.filter { it.serial in ids }
    val grade = chosen.firstOrNull()?.grade
    val pool = game.items.filter { it.grade<grades.lastIndex && (grade==null || grade==it.grade) }
    Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal=16.dp)) {
        Text("Контракт · ${ids.size}/$INPUTS",Modifier.padding(vertical=10.dp),fontSize=24.sp,color=foreground,fontWeight=Bold)
        Text("Выберите 5 скинов одной редкости. Взамен получите один на уровень выше. Реликтовые скины не участвуют.",
            color=muted,fontSize=14.sp,lineHeight=19.sp)
        if(pool.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
            Text("Нет подходящих скинов",color=muted)
        } else LazyVerticalGrid(GridCells.Fixed(2),Modifier.weight(1f),
            contentPadding=PaddingValues(vertical=14.dp),
            horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            items(pool,key={it.serial}) { item ->
                val marked=item.serial in ids
                Tile(item, if(marked) "✓  Выбран" else credits(item.price),
                    Modifier.then(if(marked) Modifier.border(3.dp,gold,round) else Modifier)
                        .clickable(enabled=marked || ids.size<INPUTS) {
                            ids=if(marked) ids-item.serial else ids+item.serial
                        })
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
            TextButton({ids=emptySet()},enabled=ids.isNotEmpty(),
                colors=ButtonDefaults.textButtonColors(disabledContentColor=muted)) { Text("Сбросить") }
            Button({confirm=true},Modifier.weight(1f),enabled=ids.size==INPUTS,colors=actionColors(gold)) {
                Text(if(grade==null) "Выберите скины" else "Обмен · ${grades[grade+1]}")
            }
        }
    }
    if(confirm && grade!=null) AlertDialog(
        containerColor=panel, titleContentColor=foreground, textContentColor=muted,
        onDismissRequest={confirm=false},
        title={Text("Подтвердить обмен?")},
        text={Text("Будут списаны 5 скинов на сумму ${credits(chosen.sumOf { it.price })}. Результат — ${grades[grade+1].lowercase()} скин со случайным износом. Каждый предмет даёт 20 % шанса на свою коллекцию. Отменить обмен нельзя.")},
        confirmButton={TextButton({
            confirm=false
            val result=game.trade(ids)
            if(result!==game) { ids=emptySet(); complete(result) }
        }) { Text("Обменять") }},
        dismissButton={TextButton({confirm=false}) { Text("Отмена") }}
    )
}
