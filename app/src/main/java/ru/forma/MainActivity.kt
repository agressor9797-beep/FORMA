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
internal val rarity = listOf(0xff619bff,0xffbb87ff,0xffff78cc,0xffff6868,0xffffc64b,0xffffeca7).map { Color(it) }
internal val crates = listOf(R.drawable.case47,R.drawable.case22,R.drawable.caseawp,R.drawable.casem4,R.drawable.casede,R.drawable.casek,R.drawable.caseagents)
internal val art = listOf(listOf(
    R.drawable.ak0, R.drawable.ak1, R.drawable.ak2, R.drawable.ak3, R.drawable.ak4,
    R.drawable.ak5, R.drawable.ak6, R.drawable.ak7, R.drawable.ak8, R.drawable.ak9,
    R.drawable.ak10, R.drawable.ak11, R.drawable.ak12, R.drawable.ak13, R.drawable.ak14,
    R.drawable.ak15, R.drawable.ak16, R.drawable.ak17, R.drawable.ak18, R.drawable.ak19,
    R.drawable.ak20, R.drawable.ak21, R.drawable.ak22, R.drawable.ak23, R.drawable.ak24, R.drawable.ak25
),listOf(
    R.drawable.gskin0, R.drawable.gskin1, R.drawable.gskin2, R.drawable.gskin3, R.drawable.gskin4,
    R.drawable.gskin5, R.drawable.gskin6, R.drawable.gskin7, R.drawable.gskin8, R.drawable.gskin9,
    R.drawable.gskin10, R.drawable.gskin11, R.drawable.gskin12, R.drawable.gskin13, R.drawable.gskin14
),listOf(
    R.drawable.askin0, R.drawable.askin1, R.drawable.askin2, R.drawable.askin3, R.drawable.askin4,
    R.drawable.askin5, R.drawable.askin6, R.drawable.askin7, R.drawable.askin8, R.drawable.askin9,
    R.drawable.askin10, R.drawable.askin11, R.drawable.askin12, R.drawable.askin13, R.drawable.askin14
),listOf(
    R.drawable.mskin0, R.drawable.mskin1, R.drawable.mskin2, R.drawable.mskin3, R.drawable.mskin4,
    R.drawable.mskin5, R.drawable.mskin6, R.drawable.mskin7, R.drawable.mskin8, R.drawable.mskin9,
    R.drawable.mskin10, R.drawable.mskin11, R.drawable.mskin12, R.drawable.mskin13, R.drawable.mskin14,
    R.drawable.mskin15, R.drawable.mskin16, R.drawable.mskin17, R.drawable.mskin18, R.drawable.mskin19,
    R.drawable.mskin20, R.drawable.mskin21, R.drawable.mskin22, R.drawable.mskin23, R.drawable.mskin24
),listOf(
    R.drawable.dskin0, R.drawable.dskin1, R.drawable.dskin2, R.drawable.dskin3, R.drawable.dskin4,
    R.drawable.dskin5, R.drawable.dskin6, R.drawable.dskin7, R.drawable.dskin8, R.drawable.dskin9,
    R.drawable.dskin10, R.drawable.dskin11, R.drawable.dskin12, R.drawable.dskin13, R.drawable.dskin14,
    R.drawable.dskin15, R.drawable.dskin16, R.drawable.dskin17, R.drawable.dskin18, R.drawable.dskin19
),listOf(
    R.drawable.kskin0, R.drawable.kskin1, R.drawable.kskin2, R.drawable.kskin3, R.drawable.kskin4,
    R.drawable.kskin5, R.drawable.kskin6, R.drawable.kskin7, R.drawable.kskin8, R.drawable.kskin9,
    R.drawable.kskin10, R.drawable.kskin11, R.drawable.kskin12, R.drawable.kskin13, R.drawable.kskin14
),listOf(
    R.drawable.agent0,R.drawable.agent1,R.drawable.agent2,R.drawable.agent3,
    R.drawable.agent4,R.drawable.agent5,R.drawable.agent6,R.drawable.agent7
))

internal fun credits(n: Number) = n.toString().reversed().chunked(3).joinToString(" ").reversed()+" кр."

internal val rewardCues=listOf(1,8,2,9,10,4)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("forma", MODE_PRIVATE)
        val raw = prefs.getString("game", null)
        val initial = raw?.let(Game::decode) ?: Game()
        if (raw != null && initial.archiveCount > 0 && !prefs.contains("legacy")) {
            prefs.edit().putString("legacy",raw).apply()
        }
        val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
        val sounds = listOf(R.raw.unlock,R.raw.prize,R.raw.rare,R.raw.tick,R.raw.eclipse,
            R.raw.navigate,R.raw.choose,R.raw.credit,R.raw.violet,R.raw.scarlet,R.raw.gilded,
            R.raw.clasp_left,R.raw.clasp_right,R.raw.lid_rise,R.raw.sunrise,R.raw.totality).map { pool.load(this,it,1) }
        setContent {
            DisposableEffect(Unit) { onDispose { pool.release() } }
            MaterialTheme(colorScheme = darkColorScheme(
                primary=gold, onPrimary=bg, background=bg, onBackground=foreground,
                surface=panel, onSurface=foreground, onSurfaceVariant=muted
            )) {
                var game by remember { mutableStateOf(initial) }
                var graphics by remember { mutableStateOf(Graphics(
                    prefs.getInt("quality",2).coerceIn(0,2),
                    prefs.getInt("fps",60).takeIf { it in frameRates } ?: 60)) }
                val cue: (Int)->Unit = remember {
                    var sting=0
                    { index ->
                        if(game.audio && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                            val volume=when(index) { 3 -> .48f; 5,6 -> .38f; 7 -> .6f; else -> .8f }
                            if(sting!=0 && index in rewardCues) {
                                pool.stop(sting)
                                sting=0
                            }
                            val stream=pool.play(sounds[index],volume,volume,1,0,1f)
                            if(index==14 || index==15) sting=stream
                        }
                    }
                }
                CompositionLocalProvider(LocalGraphics provides graphics,LocalCue provides cue) {
                    Surface(color=bg, contentColor=foreground) {
                        Simulator(game,cue,{ next ->
                            graphics=next
                            prefs.edit().putInt("quality",next.quality).putInt("fps",next.fps).apply()
                        }) {
                            prefs.edit().putString("game", it.encode()).apply()
                            game = it
                        }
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
private fun Simulator(game: Game, play: (Int) -> Unit, graphics: (Graphics)->Unit, save: (Game) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var day by remember { mutableLongStateOf(today()) }
    LaunchedEffect(Unit) {
        while(true) { day=today(); now=System.currentTimeMillis(); kotlinx.coroutines.delay(1000) }
    }
    var spinning by remember { mutableStateOf<List<Item>?>(null) }
    var results by remember { mutableStateOf<List<Item>?>(null) }
    var selected by remember { mutableStateOf<Item?>(null) }
    var detail by remember { mutableStateOf<Int?>(null) }
    var featured by remember { mutableIntStateOf(0) }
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
        play(rewardCues[best])
        if (best >= 1) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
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
    Column(Modifier.fillMaxSize().background(bg).ambience(tab==0 && detail==null && selected==null && results==null && spinning==null).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp),
            verticalAlignment=Alignment.CenterVertically) {
            val avatar=remember(game.items,game.progress.avatarId) { game.avatar }
            Image(painterResource(avatar?.let { art[AGENTS][it.finish] } ?: R.drawable.emblem),
                avatar?.let { "Аватар · ${it.skin}" },Modifier.size(38.dp).clip(CircleShape)
                    .clickable(enabled=spinning==null) { tab=3;results=null })
            Column(Modifier.clickable(enabled=spinning==null) { tab=3;results=null }.padding(start=8.dp)) {
                Text("ФОРМА",fontSize=17.sp,color=foreground,fontWeight=Bold,letterSpacing=2.sp)
                Text("${game.rank}  ·  Ур. ${game.level}",fontSize=11.sp,color=gold)
            }
            Spacer(Modifier.weight(1f))
            Text(credits(game.balance), Modifier.background(gold.copy(.11f),CircleShape)
                .padding(horizontal=16.dp,vertical=9.dp),color=gold,fontWeight=Bold)
        }
        if(game.bankrupt && spinning==null) {
            Button({save(game.restore())}, Modifier.fillMaxWidth().padding(horizontal=16.dp)) {
                Text("Бесплатно восстановить до 5 000 кр.")
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Section(tab to detail) {
                if(tab==4) {
                    Club(game,now,save,{ selected=it;play(if(it.serial==0L) 6 else rewardCues[it.grade]) }) {
                        val next=game.freeCase(System.currentTimeMillis())
                        if(next!==game) {
                            save(next)
                            tab=0
                            featured=0
                            detail=null
                            spinning=next.items.take(1)
                            play(0)
                        }
                    }
                } else if(tab==3) {
                    Profile(game,day,graphics,save)
                } else if(tab==2) {
                    Contracts(game) { next ->
                        save(next)
                        selected=next.items.first()
                        play(rewardCues[next.items.first().grade])
                    }
                } else if(tab==1) {
                    Text("Инвентарь · ${game.items.size}",Modifier.padding(18.dp),fontSize=25.sp,color=foreground,fontWeight=Bold)
                    if (game.archiveCount > 0) {
                        OutlinedButton({save(game.redeem())},Modifier.fillMaxWidth().padding(horizontal=16.dp)) {
                            Text("Архив · ${game.archiveCount} шт.  •  Получить ${credits(game.archiveValue)}")
                        }
                    }
                    if(game.items.isEmpty()) {
                        Column(Modifier.weight(1f).fillMaxWidth(),Arrangement.Center,Alignment.CenterHorizontally) {
                            Image(painterResource(crates[0]),null,Modifier.size(140.dp))
                            Text("Здесь появятся скины и оперативницы",color=muted)
                            TextButton({tab=0}) { Text("К кейсам") }
                        }
                    } else Inventory(game,save) { play(6); selected=it }
                } else if(spinning!=null) {
                    val drops = spinning!!
                    Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
                        Text("«${cases[drops.first().box].name}»  ×${drops.size}", fontSize=22.sp, fontWeight=Bold)
                        key(drops.first().serial) {
                            var intro by remember { mutableStateOf(true) }
                            if(intro) Unseal(drops.first().box) { intro=false }
                            else Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center) {
                                Wheel(drops, { play(3) }, ::reveal)
                            }
                        }
                        OutlinedButton(::reveal, Modifier.fillMaxWidth().padding(horizontal=20.dp, vertical=8.dp)) {
                            Text("Пропустить")
                        }
                    }
                } else if (results!=null) {
                    BatchResults(results!!, game, { play(6); selected=it }, { play(7); save(game.sell(it)) }, ::openCase, { results=null })
                } else if (detail == null) {
                    Storefront(featured,{ featured=it; play(5) },game.discovered(featured),game.balance, storefront, { play(5); detail=it }, ::openCase)
                } else {
                    CaseContents(game.discovered(detail!!),detail!!, game.balance, { play(5); detail=null }, ::openCase) { play(6); selected=it }
                }
            }
        }
        NavigationBar(containerColor=panel,windowInsets=WindowInsets(0)) {
            listOf("Кейсы","Инвентарь","Контракт","Профиль","Центр").forEachIndexed { n,label ->
                NavigationBarItem(tab==n,{ if(tab!=n || detail!=null || results!=null) play(5); results=null; if (n==0) detail=null; tab=n },
                    icon={
                        Box {
                            Icon(listOf(Icons.Default.Home,Icons.AutoMirrored.Filled.List,
                                Icons.Default.Refresh,Icons.Default.Person,Icons.Default.Star)[n],null)
                            if((n==3 && (game.lastDay<day || game.levelPrize>0)) || (n==4 && now>=game.progress.freeAt)) Box(Modifier.align(Alignment.TopEnd)
                                .size(8.dp).background(gold,CircleShape))
                        }
                    },
                    label={Text(label,fontSize=10.sp,maxLines=1)},enabled=spinning==null,
                    colors=NavigationBarItemDefaults.colors(selectedIconColor=gold,selectedTextColor=gold,unselectedIconColor=muted,unselectedTextColor=muted,disabledTextColor=muted,disabledIconColor=muted,indicatorColor=gold.copy(.13f)))
            }
        }
    }
    selected?.let { item ->
        val single = tab==0 && results==null && item.serial!=0L
        Inspect(item,tab!=1 && results==null,{selected=null},
            repeatOpen=if(single) ({ openCase(item.box,1) }) else null, balance=game.balance,
            locked=item.serial in game.progress.locks,starred=item.serial in game.progress.stars,
            avatar=game.progress.avatarId==item.serial,
            chooseAvatar={ save(game.toggleAvatar(item.serial)); play(6) },
            mark={ save(game.mark(item.serial,it)) }) {
            play(7)
            save(game.sell(item.serial))
            selected=null
        }
    }
}

private fun today(): Long = Calendar.getInstance().run {
    get(Calendar.YEAR)*1000L + get(Calendar.DAY_OF_YEAR)
}

@Composable
private fun ColumnScope.Profile(game: Game, day: Long, graphics: (Graphics)->Unit, save: (Game) -> Unit) {
    val cue=LocalCue.current
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Профиль",Modifier.weight(1f),fontSize=25.sp,color=foreground,fontWeight=Bold)
            Text("Звук  ",color=muted)
            Switch(game.audio,{save(game.copy(audio=it))})
        }
        PromoEntry(game,save)
        game.avatar?.let { agent ->
            Row(Modifier.fillMaxWidth().background(panel,round).padding(10.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Image(painterResource(art[AGENTS][agent.finish]),null,Modifier.size(54.dp).clip(CircleShape))
                Column(Modifier.weight(1f).padding(horizontal=10.dp)) {
                    Text(agent.skin,color=foreground,fontWeight=Bold)
                    Text(agent.model,color=muted,fontSize=13.sp)
                }
                TextButton({save(game.toggleAvatar(agent.serial))}) { Text("Снять аватар") }
            }
        }
        Column(Modifier.fillMaxWidth().clip(round).background(
            Brush.linearGradient(listOf(Color(0xff3d3027),panel))).padding(16.dp)) {
            Text("Ежедневная награда",fontSize=19.sp,color=foreground,fontWeight=Bold)
            Text("Новый подарок в полночь",color=muted,fontSize=14.sp)
            if(game.lastDay<day) Button({ cue(7); save(game.claim(today())) },
                Modifier.padding(top=10.dp).fillMaxWidth()) { Text("Забрать +750 кр.") }
            else Text("Сегодня получено +750 кр.",Modifier.padding(top=12.dp),color=gold)
        }
        GraphicsPanel(graphics)
        Level(game,save)
        Text("Статистика",fontSize=21.sp,color=foreground,fontWeight=Bold)
        Column(Modifier.fillMaxWidth().background(panel,round).padding(16.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            listOf("Открыто кейсов" to game.opened.toString(),
                "Продано предметов" to game.sold.toString(),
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
        game.goals.zip(listOf("Открыть кейс","Открыть 50 кейсов","Продать 10 предметов",
            "Заключить контракт","Получить 7 наград","Получить эксклюзивный предмет")).forEach { (goal,hint) ->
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
    val pool = game.items.filter { it.serial !in game.progress.locks && it.grade<EXCLUSIVE && (grade==null || grade==it.grade) }
    Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal=16.dp)) {
        Text("Контракт · ${ids.size}/$INPUTS",Modifier.padding(vertical=10.dp),fontSize=24.sp,color=foreground,fontWeight=Bold)
        Text("Выберите 5 предметов одной редкости. Взамен получите один на уровень выше. Эксклюзивные и секретные предметы не участвуют.",
            color=muted,fontSize=14.sp,lineHeight=19.sp)
        if(pool.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
            Text("Нет подходящих предметов",color=muted)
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
                Text(if(grade==null) "Выберите предметы" else "Обмен · ${grades[grade+1]}")
            }
        }
    }
    if(confirm && grade!=null) AlertDialog(
        containerColor=panel, titleContentColor=foreground, textContentColor=muted,
        onDismissRequest={confirm=false},
        title={Text("Подтвердить обмен?")},
        text={Text("Будут списаны 5 предметов на сумму ${credits(chosen.sumOf { it.price })}. Результат — ${grades[grade+1].lowercase()} предмет. Коллекция выбирается случайно по одному из пяти предметов, затем все предметы следующей редкости этой коллекции равновероятны. Отменить обмен нельзя.")},
        confirmButton={TextButton({
            confirm=false
            val result=game.trade(ids)
            if(result!==game) { ids=emptySet(); complete(result) }
        }) { Text("Обменять") }},
        dismissButton={TextButton({confirm=false}) { Text("Отмена") }}
    )
}
