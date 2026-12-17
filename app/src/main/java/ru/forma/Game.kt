package ru.forma

import kotlin.random.Random

data class Finish(val name: String, val price: Int)
data class Collection(val name: String, val cost: Int, val tint: Long,
                      val ranges: List<IntRange>, val odds: List<Int>, val finishes: List<Finish>) {
    init {
        require(ranges.size==odds.size && odds.sum()==10000)
        require(ranges.flatten()==finishes.indices.toList())
    }
    private fun percent(points: Int, count: Int=1): String {
        val text=String.format(java.util.Locale.ROOT,"%.3f",points/(100.0*count))
            .trimEnd('0').trimEnd('.').replace('.',',')
        return if(points*10%count==0) text else "≈ $text"
    }
    val groupChance=odds.map { percent(it) }
    val chance=odds.mapIndexed { i,n -> percent(n,ranges[i].count()) }
    fun gradeAt(ticket: Int): Int {
        require(ticket in 0 until 10000)
        var end=0
        return odds.indices.first { end+=odds[it]; ticket<end }
    }
    fun drawFinish(random: Random,preview: Boolean=false): Int {
        val limit=if(preview) odds.take(SECRET).sum() else 10000
        return ranges[gradeAt(random.nextInt(limit))].random(random)
    }
}

const val EXCLUSIVE = 4
const val SECRET = 5
const val BLACK_SUN = 25
const val AGENTS = 6

internal data class Agent(val callSign:String, val role:String, val bio:String, val value:Int)
internal val agents=listOf(
    Agent("Сахара","Разведка","Амина выросла у края пустыни. Даже в песчаную бурю она находит дорогу к группе.",220),
    Agent("Рысь","Спасатель","Мэйв знает горные тропы наизусть. Из каждой экспедиции она привозит камень для своей коллекции.",260),
    Agent("Кира","Аналитик","Рин работала ночным диспетчером. По паре кадров с городских камер она узнаёт нужный квартал.",300),
    Agent("Вега","Переговорщик","У Елены в кармане всегда лежит старый диктофон. Перед встречей она слушает, как собеседник делает паузы.",510),
    Agent("Искра","Инженер","Прия собирала радиоприёмники с детства. Её голос в наушниках означает, что связь восстановлена.",640),
    Agent("Аврора","Полярный гид","Фрейя провела три зимы за полярным кругом. В редкие выходные она снимает северное сияние на плёнку.",1300),
    Agent("Комета","Пилот","Лусия начинала с почтовых рейсов между островами. Теперь она забирает отряд с самых трудных площадок.",4100),
    Agent("Астра","Командир","Валерия собрала отряд «Валькирии». Перед каждым вылетом она лично проверяет, что на борту хватит мест для всех.",19000)
)

val cases = listOf(Collection("АК-47",250,0xFFFFB46C,
    listOf(0..9,10..15,16..19,20..22,23..24,BLACK_SUN..BLACK_SUN),
    listOf(7991,1600,320,80,8,1),listOf(
    Finish("Орех",82), Finish("Метель",90), Finish("Лесник",94), Finish("Карбон",99),
    Finish("Песчаная буря",102), Finish("Опасная зона",106), Finish("Цифровой прилив",110),
    Finish("Патина",114), Finish("Высота",120), Finish("Тигровый след",128),
    Finish("Девятый вал",280), Finish("Серебряная вязь",300), Finish("Поул-позиция",320),
    Finish("Питон",345), Finish("Андромеда",365), Finish("Цветение",400),
    Finish("Белая акула",960), Finish("Медуза",1100), Finish("Анубис",1260), Finish("Шипы",1400),
    Finish("Маска они",3100), Finish("Амурский страж",3500), Finish("Восстание феникса",4050),
    Finish("Нефритовый дракон",12000), Finish("Корона аметиста",14000),
    Finish("Чёрное солнце",47000)
)),Collection("G22",300,0xFF67DFD5,
    listOf(0..5,6..9,10..11,12..13,14..14),
    listOf(7992,1600,320,80,8),listOf(
    Finish("Дамаск",98), Finish("Саванна",108), Finish("Кракелюр",119),
    Finish("Кобальт",129), Finish("Оранжевая смена",141), Finish("Зимняя тропа",155),
    Finish("Малахит",340), Finish("Чёрное крыло",380), Finish("Фарфор",420), Finish("Апекс",480),
    Finish("Пантера",1320), Finish("Карп кои",1600),
    Finish("Полярный волк",3900), Finish("Красный сёгун",4800), Finish("Сапфировый скарабей",16500)
)),Collection("AWP",400,0xFFC29BFF,
    listOf(0..5,6..9,10..11,12..13,14..14),
    listOf(7992,1600,320,80,8),listOf(
    Finish("Разлом",130), Finish("Барханы",144), Finish("Папоротник",159),
    Finish("Морская ржавчина",172), Finish("Ультрафиолет",188), Finish("Тартан",207),
    Finish("Цунами",450), Finish("Ядовитый взгляд",510), Finish("Хронометр",560), Finish("Звёздный филин",640),
    Finish("Танец журавлей",1760), Finish("Огненный рык",2130),
    Finish("Ледяной змей",5200), Finish("Лунная песнь",6400), Finish("Небесный монарх",22000)
)),Collection("M4A1-S",500,0xFFFF887B,
    listOf(0..9,10..15,16..19,20..22,23..24),
    listOf(7992,1600,320,80,8),listOf(
    Finish("Мраморная ночь",165), Finish("Мшистый склон",180), Finish("Гжель",190),
    Finish("Терракота",198), Finish("Титан",205), Finish("Листопад",212),
    Finish("Белая тундра",220), Finish("Карьер",228), Finish("Изолинии",240), Finish("Киноварь",260),
    Finish("Бирюзовая вязь",560), Finish("Абиссаль",610), Finish("Умка",650),
    Finish("Роза ветров",690), Finish("Финишная прямая",730), Finish("Золотой кои",800),
    Finish("Взгляд ягуара",1920), Finish("Алый демон",2200), Finish("Морфо",2520), Finish("Громовой ворон",2800),
    Finish("Кракен",6200), Finish("Огненный лев",7000), Finish("Песец",8100),
    Finish("Траурная корона",24000), Finish("Пегас",28000)
)),Collection("Desert Eagle",450,0xFFFFCF70,
    listOf(0..7,8..12,13..15,16..17,18..18,19..19),
    listOf(7991,1600,320,80,8,1),listOf(
    Finish("Графит",148), Finish("Песчаник",157), Finish("Холодная сталь",169), Finish("Олива",180),
    Finish("Ржавчина",189), Finish("Городской камуфляж",201), Finish("Воронёный металл",216), Finish("Белый шум",230),
    Finish("Малахитовая жила",510), Finish("Неоновый шторм",552), Finish("Красный карбон",585),
    Finish("Самурай",660), Finish("Арктический лёд",720),
    Finish("Ядовитая кобра",1750), Finish("Золотой инквизитор",2110), Finish("Кровавая роза",2460),
    Finish("Императорский дракон",5700), Finish("Гнев Анубиса",7000),
    Finish("Золотой император",22500), Finish("Пожиратель миров",85000)
)),Collection("Ножи",950,0xFF67EAB9,
    listOf(0..5,6..9,10..11,12..13,14..14),
    listOf(7992,1600,320,80,8),listOf(
    Finish("Холодный прокат",310), Finish("Морёный орех",340), Finish("Древняя бронза",370),
    Finish("Седой дамаск",410), Finish("Дюна",440), Finish("Белая керамика",470),
    Finish("Изумрудный грот",1100), Finish("Побежалость",1200),
    Finish("Штормовой фронт",1380), Finish("Кровавый шёлк",1520),
    Finish("Полярная дуга",4100), Finish("Магма",4900),
    Finish("Огненный опал",13000), Finish("Аметистовая ночь",15000),
    Finish("Солнечный венец",50000)
)),Collection("Валькирии",650,0xFFFF93AF,
    listOf(0..2,3..4,5..5,6..6,7..7),
    listOf(6600,2400,750,220,30),agents.map { Finish(it.callSign,it.value) }
))

const val KNIVES=5
internal val knifeNames=listOf("Штык-нож","Стилет","Коготь","Керамбит","Бабочка")
internal val Item.knife get()=if(box==KNIVES) finish%5 else -1
internal val Item.isAgent get()=box==AGENTS
internal val Item.model get()=when(box) {
    AGENTS -> agents[finish].role
    KNIVES -> knifeNames[knife]
    else -> cases[box].name
}
internal fun drawWear(box:Int,random:Random)=if(box==AGENTS) 0 else random.nextInt(1001)
val grades = listOf("Обычный","Редкий","Эпический","Легендарный","Эксклюзивный","Секретный")
data class Item(val serial: Long, val box: Int, val finish: Int, val wear: Int) {
    val grade get() = cases[box].ranges.indexOfFirst { finish in it }
    val skin get() = cases[box].finishes[finish].name
    val price get() = cases[box].finishes[finish].price.toLong() * (if(isAgent) 1000 else 1500-wear) / 1000
    val condition get() = if(isAgent) model else when(wear) {
        in 0..69 -> "Как новый"
        in 70..149 -> "Лёгкие следы"
        in 150..379 -> "Умеренный износ"
        in 380..449 -> "Сильный износ"
        else -> "Потёртый"
    }
}
val quantities = listOf(1, 3, 5)
internal val promoRewards=mapOf("glozzi" to 5000L)
const val DAILY = 750
const val INPUTS = 5

data class Goal(val title: String, val progress: Long, val target: Long)

data class Game(
    val balance: Long = 5000,
    val opened: Long = 0,
    val items: List<Item> = emptyList(),
    val contracts: Long = 0,
    val sold: Long = 0,
    val revenue: Long = 0,
    val lastDay: Long = 0,
    val gifts: Long = 0,
    val best: Int = -1,
    val audio: Boolean = true,
    val archiveCount: Int = 0,
    val archiveValue: Long = 0,
    val progress: Progress = Progress()
) {
    val avatar get()=progress.avatarId?.let { id -> items.find { it.serial==id && it.isAgent } }
    fun toggleAvatar(id:Long):Game {
        if(items.none { it.serial==id && it.isAgent }) return this
        return copy(progress=progress.copy(avatarId=if(progress.avatarId==id) null else id))
    }
    fun applyPromo(input:String):Game {
        val key=input.trim().lowercase()
        val bonus=promoRewards[key] ?: return this
        if(key in progress.claimedPromos) return this
        return copy(balance=balance+bonus,progress=progress.copy(claimedPromos=progress.claimedPromos+key))
    }
    fun discovered(box:Int):Boolean {
        val secret=cases[box].ranges.getOrNull(SECRET) ?: return false
        return progress.seen.testBit(Item(0,box,secret.first,0).albumIndex)
    }
    val bankrupt get() = balance < cases.minOf { it.cost }
    val goals get() = listOf(
        Goal("Первый кейс", opened, 1),
        Goal("Знаток коллекций", opened, 50),
        Goal("Торговец", sold, 10),
        Goal("Мастер обмена", contracts, 1),
        Goal("Постоянный гость", gifts, 7),
        Goal("Эксклюзивный предмет", if(best>=EXCLUSIVE) 1 else 0, 1)
    )
    fun restore() = if (bankrupt) copy(balance = 5000) else this
    fun claim(day: Long) = if(day > lastDay)
        copy(lastDay=day, gifts=gifts+1, balance=balance+DAILY) else this

    private fun award(box: Int, grade: Int, rng: Random): Game {
        val prize = Item(opened+contracts+progress.extra,box,cases[box].ranges[grade].random(rng),drawWear(box,rng))
        return receive(listOf(prize))
    }
    fun open(box: Int, random: Random = Random.Default): Game = openBatch(box, 1, random)

    fun openBatch(box: Int, count: Int, random: Random = Random.Default): Game {
        if (count !in quantities || box !in cases.indices) return this
        val cost = cases[box].cost.toLong() * count
        if (balance < cost) return this
        val drops = List(count) { i ->
            Item(nextId + i, box, cases[box].drawFinish(random), drawWear(box,random))
        }
        return copy(balance = balance - cost, opened = opened + count).receive(drops.reversed())
    }
    fun trade(ids: Set<Long>, random: Random = Random.Default): Game {
        if(ids.size!=INPUTS || ids.any { it in progress.locks }) return this
        val chosen = items.filter { it.serial in ids }
        if(chosen.size!=INPUTS) return this
        val grade = chosen.first().grade
        if(grade>=EXCLUSIVE || chosen.any { it.grade!=grade }) return this
        return removeItems(ids).copy(contracts=contracts+1)
            .award(chosen.random(random).box,grade+1,random)
    }
    fun sell(serial: Long) = sellMany(setOf(serial),System.currentTimeMillis()/DAY)
    fun encode() = buildString {
        append(listOf(balance,opened,contracts,sold,revenue,lastDay,gifts,best,if(audio) 1 else 0,
            archiveCount,archiveValue).joinToString(","))
        append("#"+progress.encode())
        items.forEach { append("|${it.serial},${it.box},${it.finish},${it.wear}") }
    }
    fun redeem() = copy(balance=balance+archiveValue,archiveCount=0,archiveValue=0)

    companion object {
        fun decode(raw: String): Game {
            val rows = raw.split('|')
            val h = rows.first().substringBefore('#').split(',').map(String::toLong)
            val items = rows.drop(1).map {
                val (id,box,finish,wear) = it.split(',')
                Item(id.toLong(),box.toInt(),finish.toInt(),wear.toInt())
            }
            if(h.size==11) {
                val progress = if('#' in rows.first()) Progress.decode(rows.first().substringAfter('#'))
                    else Progress(seen=java.math.BigInteger.valueOf(if(h[7]>=SECRET) 1L shl BLACK_SUN else 0L))
                // Restore missing album entries from owned items before they can be sold.
                val seen = items.fold(progress.seen) { bits,item -> bits.setBit(item.albumIndex) }
                return Game(h[0],h[1],items,h[2],h[3],h[4],h[5],h[6],
                    h[7].toInt(),h[8]==1L,h[9].toInt(),h[10],progress.copy(seen=seen))
            }
            // Versions 1.0–1.3 stored a grade instead of a finish ID.
            val costs = listOf(250,500,850,1250,2000,375,1500)
            val factors = listOf(35L,65L,115L,230L,550L,1200L)
            val value = items.sumOf { costs[it.box]*factors[it.finish]*(1500-it.wear)/100000 }
            val oldBest = h.getOrNull(7)?.toInt() ?: items.maxOfOrNull { it.finish } ?: -1
            return Game(h[0],h[1],contracts=h.getOrElse(2){0},sold=h.getOrElse(3){h[1]-items.size},
                revenue=h.getOrElse(4){0},lastDay=h.getOrElse(5){0},gifts=h.getOrElse(6){0},
                best=if(oldBest>0) oldBest-1 else oldBest,audio=h.getOrElse(8){1}==1L,
                archiveCount=items.size,archiveValue=value)
        }
    }
}
