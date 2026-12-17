package ru.forma

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.unit.*
import java.util.Locale

private val mint=Color(0xff75e4c9)
private val lilac=Color(0xffc7acff)
private val coral=Color(0xffff9a88)
private val boxNames=cases.map { it.name }

@Composable
private fun Chips(labels:List<String>,active:Int,choose:(Int)->Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        labels.forEachIndexed { i,label ->
            Text(label,Modifier.clip(CircleShape).background(if(active==i) gold else panel)
                .clickable { choose(i) }.padding(horizontal=14.dp,vertical=10.dp),
                color=if(active==i) bg else foreground,fontWeight=Bold,fontSize=13.sp)
        }
    }
}

@Composable
private fun Panel(tint:Color,content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().clip(round).background(Brush.linearGradient(listOf(tint.copy(.19f),panel)))
        .border(1.dp,tint.copy(.22f),round).padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp),content=content)
}

@Composable
internal fun Level(game:Game,save:(Game)->Unit) {
    Panel(gold) {
        Text("${listOf("✦","◆","✪","✧","♛","★")[game.level/20]}  ${game.rank}  ·  Ур. ${game.level}",color=gold,fontWeight=Bold,fontSize=19.sp)
        LinearProgressIndicator(progress={if(game.level==100) 1f else game.xp%100/100f},modifier=Modifier.fillMaxWidth())
        Text(if(game.level==100) "Максимальный уровень" else "${game.xp%100} / 100 опыта  ·  Кейс +20, контракт +50",color=muted,fontSize=13.sp)
        if(game.levelPrize>0) Button({ save(game.collectLevel()) }) { Text("За уровни  +${credits(game.levelPrize)}") }
    }
}

@Composable
private fun Confirm(title:String,message:String,close:()->Unit,accept:()->Unit) {
    AlertDialog(onDismissRequest=close,title={Text(title)},text={Text(message)},containerColor=panel,
        confirmButton={TextButton({ close();accept() }) { Text("Подтвердить") }},
        dismissButton={TextButton(close) { Text("Отмена") }})
}

@Composable
internal fun ColumnScope.Inventory(game:Game,save:(Game)->Unit,inspect:(Item)->Unit) {
    var sort by remember { mutableIntStateOf(0) }
    var box by remember { mutableIntStateOf(0) }
    var grade by remember { mutableIntStateOf(0) }
    var filters by remember { mutableStateOf(false) }
    var multi by remember { mutableStateOf(false) }
    var ids by remember(game.items) { mutableStateOf(emptySet<Long>()) }
    var confirm by remember { mutableStateOf(false) }
    val p=game.progress
    val pool=remember(game,sort,box,grade) {
        val list=game.items.filter { (box==0 || it.box==box-1) && (grade==0 || it.grade==grade-1) }
        when(sort) {
            1 -> list.sortedByDescending { it.price }
            2 -> list.sortedBy { it.wear }
            3 -> list.filter { it.serial in p.stars }
            4 -> list.filter { it.serial in p.locks }
            else -> list
        }
    }
    Column(Modifier.padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Стоимость  "+credits(game.items.sumOf { it.price }).uppercase(),Modifier.weight(1f),fontSize=13.sp,color=muted)
            TextButton({filters=!filters}) { Text(if(filters) "Скрыть" else "Фильтры") }
            TextButton({multi=!multi;ids=emptySet()}) { Text(if(multi) "Отмена" else "Выбрать") }
        }
        if(filters) {
            Chips(listOf("Новые","Дорогие","Износ","★ Избранные","Защита"),sort) {sort=it;ids=emptySet()}
            Chips(listOf("Все")+boxNames,box) {box=it;ids=emptySet()}
            Chips(listOf("Любая")+grades,grade) {grade=it;ids=emptySet()}
        }
        if(multi) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                TextButton({ids=pool.map { it.serial }.toSet()-p.locks}) { Text("Все без защиты") }
                Button({confirm=true},enabled=ids.isNotEmpty(),colors=actionColors(gold)) { Text("Продать · ${ids.size}") }
            }
        }
        if(pool.isEmpty()) Text("Нет предметов по фильтру",color=muted)
    }
    LazyVerticalGrid(GridCells.Fixed(2),Modifier.weight(1f),contentPadding=PaddingValues(16.dp),
        horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        items(pool,key={it.serial}) { item ->
            val id=item.serial
            val locked=id in p.locks
            Tile(item,when { id in ids -> "✓ Выбран"; locked -> "Защита"; else -> credits(item.price) },
                Modifier.then(if(id in ids) Modifier.border(2.dp,gold,round) else Modifier)
                    .clickable(enabled=!multi || !locked) {
                        if(!multi) inspect(item) else ids=if(id in ids) ids-id else ids+id
                    },starred=id in p.stars)
        }
    }
    if(confirm) Confirm("Продать ${ids.size} шт.?","Вы получите ${credits(pool.filter { it.serial in ids }.sumOf { it.price })}. Продажу нельзя отменить.",
        {confirm=false}) { save(game.sellMany(ids,System.currentTimeMillis()/DAY));multi=false;ids=emptySet() }
}

@Composable
private fun ColumnScope.Album(game:Game,save:(Game)->Unit,inspect:(Item)->Unit) {
    var box by remember { mutableIntStateOf(0) }
    Chips(boxNames,box) { box=it }
    val list=catalog.filter { it.box==box }
    val count=list.count { game.progress.seen.testBit(it.albumIndex) }
    val medal=game.progress.medals and (1 shl box)!=0
    Panel(Color(cases[box].tint)) {
        Text("${if(medal) "★ " else ""}${boxNames[box]}   ·   $count / ${list.size}   ·   ${100*count/list.size}%",fontWeight=Bold)
        LinearProgressIndicator(progress={count.toFloat()/list.size},modifier=Modifier.fillMaxWidth(),color=Color(cases[box].tint))
        if(medal) Text("Медаль «Мастер ${boxNames[box]}»",color=gold)
        else if(count==list.size) Button({save(game.collectAlbum(box))}) {Text("Медаль и 5 000 кр.")}
        else Text("Полный набор принесёт медаль и 5 000 кр.",color=muted,fontSize=13.sp)
    }
    key(box) {
        LazyVerticalGrid(GridCells.Fixed(2),Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(10.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            items(list) { item ->
                val found=game.progress.seen.testBit(item.albumIndex)
                if(!found && item.grade==SECRET) Mystery(Modifier.height(175.dp))
                else Tile(item.copy(wear=0),if(found) "✓ Получен" else "Нет",Modifier.alpha(if(found) 1f else .62f)
                    .clickable { inspect(item.copy(wear=0)) })
            }
        }
    }
}

@Composable
private fun Quote(item:Item,day:Long) {
    val prices=(6 downTo 0).map { item.ask(day-it) }
    val low=prices.min()
    val delta=(prices.max()-low).coerceAtLeast(1)
    Text(if(item.isAgent) "Цена покупки за 7 дней" else "Цена покупки за 7 дней  ·  износ 0,500",fontSize=13.sp,color=muted)
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        prices.forEachIndexed { i,price ->
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(price.toString(),fontSize=10.sp,color=if(i==6) gold else muted)
                Box(Modifier.fillMaxWidth(.7f).height((8+38*(price-low)/delta).toInt().dp)
                    .background(if(i==6) gold else mint.copy(.65f),round))
            }
        }
    }
}

@Composable
private fun ColumnScope.Market(game:Game,day:Long,save:(Game)->Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var box by remember { mutableIntStateOf(0) }
    var selected by remember(mode,box,day) { mutableStateOf<Item?>(null) }
    val p=game.progress
    Chips(listOf("Покупка","Продажа","История"),mode) {mode=it}
    if(mode==2) {
        Text("Последние 50 операций · даты UTC",fontSize=13.sp,color=muted)
        if(p.deals.isEmpty()) Text("Сделок пока нет")
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(p.deals) { deal ->
                val skin=catalog.first { it.code==deal.code }
                Row(Modifier.fillMaxWidth().background(panel,round).padding(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(skin.skin,fontWeight=Bold)
                        Text("${skin.model}  ·  ${if(deal.amount>0) "Продажа" else "Покупка"}  ·  "+
                            java.text.SimpleDateFormat("dd.MM",Locale.ROOT).apply { timeZone=java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date(deal.day*DAY)),fontSize=12.sp,color=muted)
                    }
                    Text((if(deal.amount>0) "+" else "")+credits(deal.amount),color=if(deal.amount>0) mint else coral)
                }
            }
        }
        return
    }
    val buy=mode==0
    Chips(listOf("Все")+boxNames,box) {box=it}
    Text(if(buy) "Цены и скидка дня обновляются в 00:00 UTC." else "Для оружия учитывается износ. Защищённые и секретные предметы скрыты.",color=muted,fontSize=13.sp)
    val list=remember(game,day,box,buy) { (if(buy) marketItems.sortedByDescending { it.offer(day) }
        else game.items.filter { it.serial !in p.locks && it.grade!=SECRET }).filter { box==0 || it.box==box-1 } }
    if(list.isEmpty()) Text("Нет доступных предметов")
    key(mode,box) {
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(list) { item ->
                val special=buy && item.offer(day)
                Row(Modifier.fillMaxWidth().clip(round).background(if(special) gold.copy(.13f) else panel)
                    .clickable {selected=item}.padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
                    Skin(item,Modifier.size(86.dp,62.dp))
                    Column(Modifier.weight(1f).padding(horizontal=8.dp)) {
                        Text(if(special) "★ Цена дня" else item.model+if(buy) "" else " · №${item.serial}",fontSize=12.sp,color=if(special) gold else muted)
                        Text(item.skin,fontWeight=Bold,color=gradeColor(item.grade))
                    }
                    Text(credits(if(buy) item.ask(day) else item.bid(day)),fontSize=14.sp,color=mint)
                }
            }
        }
    }
    selected?.let { item ->
        val price=if(buy) item.ask(day) else item.bid(day)
        val enabled=!buy || price<=game.balance
        AlertDialog(onDismissRequest={selected=null},containerColor=panel,
            title={Text("${item.model}  ·  ${item.skin}")},text={
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Skin(item,Modifier.fillMaxWidth().height(116.dp))
                    Quote(item,day)
                    Text(if(buy) "Базовая цена ${credits(item.price)}" else "Экземпляр №${item.serial}  ·  ${item.condition}",Modifier.padding(top=14.dp))
                }
            },confirmButton={TextButton({
                if(day==System.currentTimeMillis()/DAY) save(if(buy) game.buy(item,day) else game.sellMany(setOf(item.serial),day,true))
                selected=null
            },enabled=enabled,colors=ButtonDefaults.textButtonColors(disabledContentColor=muted)) {
                Text(if(!enabled) "Не хватает ${credits(price-game.balance)}" else (if(buy) "Купить за " else "Продать за ")+credits(price))
            }},dismissButton={TextButton({selected=null}) { Text("Отмена") }})
    }
}

@Composable
private fun ColumnScope.Upgrade(game:Game,save:(Game)->Unit,inspect:(Item)->Unit) {
    var source by remember { mutableStateOf<Item?>(null) }
    var target by remember { mutableStateOf<Item?>(null) }
    var result by remember { mutableStateOf("") }
    val start=source
    val limit=marketItems.maxOf { it.price }
    val pool=if(start==null) game.items.filter { it.serial !in game.progress.locks && it.price<limit }
        else marketItems.filter { it.price>start.price }.sortedBy { it.price }
    if(result.isNotEmpty()) Text(result,color=gold)
    if(start==null) Text(if(pool.isEmpty()) "Нет подходящих предметов без защиты." else "Выберите предмет, которым готовы рискнуть.",color=muted)
    else {
        TextButton({source=null}) { Text("←  ${start.skin}  ·  ${credits(start.price)}") }
        Text("Выберите цель. При неудаче исходный предмет исчезнет.",color=muted,fontSize=14.sp)
    }
    fun chance(a:Item,b:Item)=String.format(Locale("ru"),"%.2f %%",a.chanceFor(b)/100.0)
    key(start) {
        LazyVerticalGrid(GridCells.Fixed(2),Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(10.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            items(pool) { item ->
                Column(Modifier.clickable {
                    result=""
                    if(start==null) source=item else target=item
                }) {
                    Tile(item,credits(item.price))
                    Text(if(start==null) "№${item.serial}" else "Шанс "+chance(start,item),color=mint,fontSize=13.sp)
                }
            }
        }
    }
    val end=target
    if(start!=null && end!=null) Confirm("Шанс ${chance(start,end)}",
        "Вы отдаёте «${start.skin}» №${start.serial}. При успехе получите «${end.skin}» за ${credits(end.price)}${if(end.isAgent) "" else " с износом 0,500"}. При неудаче ничего не получите.",
        {target=null}) {
        val next=game.upgrade(start.serial,end)
        source=null
        save(next)
        if(next.items.size==game.items.size && next!==game) {
            result="Получен предмет «${end.skin}»"
            inspect(next.items.first())
        } else result="Неудача. Предмет «${start.skin}» потерян."
    }
}

@Composable
private fun ColumnScope.Duel(game:Game,save:(Game)->Unit) {
    var box by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<Battle?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val cue=LocalCue.current
    val cost=cases[box].cost
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Chips(boxNames,box) {box=it;result=null}
        Panel(lilac) {
            Text("Вы против бота   ·   ${game.progress.wins} побед из ${game.progress.battles}",fontWeight=Bold)
            Text("Каждый открывает один кейс. Побеждает более дорогой предмет. Победитель получает оба, при ничьей каждый оставляет свой.",color=muted,fontSize=14.sp)
        }
        val battle=result
        if(battle==null) Image(painterResource(crates[box]),null,Modifier.fillMaxWidth().height(170.dp))
        else key(battle) {
            val a=battle.player
            val b=battle.rival
            SectionResult(a,b)
        }
        Button({confirm=true},Modifier.fillMaxWidth(),enabled=game.balance>=cost,colors=actionColors(lilac)) {
            Text(if(game.balance>=cost) "В бой  ·  ${credits(cost)}" else "Не хватает ${credits(cost-game.balance)}")
        }
    }
    if(confirm) Confirm("Битва за ${credits(cost)}","При поражении вы потеряете стоимость открытия и не получите предметов.",{confirm=false}) {
        game.battle(box)?.let { round ->
            result=round
            save(round.game)
            cue(if(round.player.price>=round.rival.price) 2 else 6)
        }
    }
}

@Composable
private fun SectionResult(a:Item,b:Item) {
    val reveal=remember { androidx.compose.animation.core.Animatable(0f) }
    MotionEffect(Unit) { reveal.animateTo(1f,androidx.compose.animation.core.tween(750)) }
    val t=reveal.value
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf(a,b).forEachIndexed { index,item ->
            Column(Modifier.weight(1f).arrival(item.grade,t)) {
                Text(if(index==0) "Вы" else "Бот",color=muted)
                if(item.grade==SECRET && a.price<b.price) {
                    Mystery(Modifier.height(142.dp))
                    Text(credits(item.price))
                } else Tile(item,credits(item.price))
            }
        }
    }
    if(t==1f) Text(when {
        a.price>b.price -> "Победа! Оба предмета в инвентаре."
        a.price==b.price -> "Ничья. Ваш предмет в инвентаре."
        else -> "Победа бота. Оба предмета у соперника."
    },color=if(a.price>=b.price) mint else coral,fontWeight=Bold)
}

@Composable
internal fun ColumnScope.Club(game:Game,now:Long,save:(Game)->Unit,inspect:(Item)->Unit,free:()->Unit) {
    var page by remember { mutableIntStateOf(0) }
    val titles=listOf("Центр","Рынок","Альбом","Апгрейд","Битва кейсов")
    BackHandler(page!=0) {page=0}
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            if(page!=0) TextButton({page=0}) {Text("← Назад")}
            Text(titles[page],fontSize=25.sp,fontWeight=Bold)
        }
        key(page) {
            when(page) {
                1 -> Market(game,now/DAY,save)
                2 -> Album(game,save,inspect)
                3 -> Upgrade(game,save,inspect)
                4 -> Duel(game,save)
                else -> Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    val wait=((game.progress.freeAt-now+999)/1000).coerceAtLeast(0)
                    Panel(gold) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Image(painterResource(crates[0]),null,Modifier.size(102.dp,78.dp))
                            Column(Modifier.weight(1f).padding(start=12.dp)) {
                                Text("АК-47  ·  каждые 24 ч",color=gold,fontWeight=Bold)
                                if(wait==0L) Button(free) { Text("Бесплатный кейс") }
                                else Text(String.format(Locale.ROOT,"Через %02d:%02d:%02d",wait/3600,wait/60%60,wait%60),color=foreground)
                            }
                        }
                    }
                    val hints=listOf("","Цены дня и история сделок","${game.progress.seen.bitCount()} из ${catalog.size} предметов","Шанс получить дорогой предмет","Поединок с виртуальным соперником")
                    val colors=listOf(gold,mint,gold,lilac,coral)
                    listOf(1,2,3,4).forEach { n ->
                        Box(Modifier.clip(round).clickable { page=n }) {
                            Panel(colors[n]) {
                                Row(verticalAlignment=Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(titles[n],fontWeight=Bold,fontSize=20.sp,color=colors[n])
                                        Text(hints[n],fontSize=14.sp,color=muted)
                                    }
                                    Skin(catalog[listOf(0,32,55,37,48)[n]],Modifier.size(90.dp,54.dp))
                                }
                            }
                        }
                    }
                    Level(game,save)
                }
            }
        }
    }
}
