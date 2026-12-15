package ru.forma

import kotlin.random.Random

data class Collection(val name: String, val cost: Int, val tint: Long, val finishes: List<String>)

val cases = listOf(
    Collection("Бархан", 250, 0xFFFFB46C, listOf("Песчаник","Охра","Мираж","Караван","Затмение","Солнечный диск")),
    Collection("Глубина", 500, 0xFF75BFFF, listOf("Отлив","Гроза","Лагуна","Ледоход","Горизонт","Девятый вал")),
    Collection("Чаща", 850, 0xFF7CD9AD, listOf("Мох","Лишайник","Шалфей","Серпантин","Папоротник","Малахит")),
    Collection("Кальдера", 1250, 0xFFFF8272, listOf("Пепел","Уголь","Ржавчина","Магма","Разлом","Сердце вулкана")),
    Collection("Аметист", 2000, 0xFFC59AFF, listOf("Дымка","Сумерки","Сирень","Призма","Спектр","Северная звезда")),
    Collection("Иней", 375, 0xFFDCE9FF, listOf("Изморозь","Полюс","Чистый лёд","Белая ночь","Метель","Ледяная корона")),
    Collection("Сакура", 1500, 0xFFFF98B9, listOf("Бутон","Рассвет","Гравюра","Лепестки","Алый сад","Ханами"))
)
val models = listOf("Вектория 9","Овод 12","Скат 4","Рысь 16","Кречет 8","Атлас 50")
val grades = listOf("Обычный","Необычный","Редкий","Эпический","Легендарный","Реликтовый")
val odds = listOf(48,27,15,7,2,1)
fun gradeAt(ticket: Int): Int {
    require(ticket in 0..99)
    var end = 0
    return odds.indices.first { end += odds[it]; ticket < end }
}
data class Item(val serial: Long, val box: Int, val grade: Int, val wear: Int) {
    val skin get() = cases[box].finishes[grade]
    val price get() = cases[box].cost * listOf(35,65,115,230,550,1200)[grade].toLong() * (1500 - wear) / 100000
    val condition get() = when(wear) {
        in 0..69 -> "Как новый"
        in 70..149 -> "Лёгкие следы"
        in 150..379 -> "Умеренный износ"
        in 380..449 -> "Сильный износ"
        else -> "Потёртый"
    }
}
val quantities = listOf(1, 3, 5)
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
    val audio: Boolean = true
) {
    val bankrupt get() = balance < cases.minOf { it.cost }
    val goals get() = listOf(
        Goal("Первый кейс", opened, 1),
        Goal("Знаток коллекций", opened, 50),
        Goal("Торговец", sold, 10),
        Goal("Мастер обмена", contracts, 1),
        Goal("Постоянный гость", gifts, 7),
        Goal("Реликтовый скин", if(best==grades.lastIndex) 1 else 0, 1)
    )
    fun restore() = if (bankrupt) copy(balance = 5000) else this
    fun claim(day: Long) = if(day > lastDay)
        copy(lastDay=day, gifts=gifts+1, balance=balance+DAILY) else this

    private fun award(box: Int, grade: Int, rng: Random): Game {
        val prize = Item(opened+contracts,box,grade,rng.nextInt(1001))
        return copy(items = listOf(prize)+items, best=maxOf(best,grade))
    }
    fun open(box: Int, random: Random = Random.Default): Game = openBatch(box, 1, random)

    fun openBatch(box: Int, count: Int, random: Random = Random.Default): Game {
        if (count !in quantities || box !in cases.indices) return this
        val cost = cases[box].cost.toLong() * count
        if (balance < cost) return this
        val drops = List(count) { i ->
            Item(opened + contracts + i + 1, box, gradeAt(random.nextInt(100)), random.nextInt(1001))
        }
        return copy(balance = balance - cost, opened = opened + count,
            items = drops.reversed() + items, best = maxOf(best, drops.maxOf { it.grade }))
    }
    fun trade(ids: Set<Long>, random: Random = Random.Default): Game {
        if(ids.size!=INPUTS) return this
        val chosen = items.filter { it.serial in ids }
        if(chosen.size!=INPUTS) return this
        val grade = chosen.first().grade
        if(grade>=grades.lastIndex || chosen.any { it.grade!=grade }) return this
        return copy(contracts=contracts+1,items=items.filterNot { it.serial in ids })
            .award(chosen.random(random).box,grade+1,random)
    }
    fun sell(serial: Long): Game {
        val item = items.find { it.serial == serial } ?: return this
        return copy(balance = balance + item.price, items = items - item,
            sold=sold+1, revenue=revenue+item.price)
    }
    fun encode() = buildString {
        append(listOf(balance,opened,contracts,sold,revenue,lastDay,gifts,best,if(audio) 1 else 0).joinToString(","))
        items.forEach { append("|${it.serial},${it.box},${it.grade},${it.wear}") }
    }
    companion object {
        fun decode(raw: String): Game {
            val rows = raw.split('|')
            val h = rows.first().split(',').map(String::toLong)
            val items = rows.drop(1).map {
                val (id,box,grade,wear) = it.split(',')
                Item(id.toLong(),box.toInt(),grade.toInt(),wear.toInt())
            }
            // In 1.0 the header held only balance and openings.
            if(h.size==2) return Game(h[0],h[1],items,sold=h[1]-items.size,
                best=items.maxOfOrNull { it.grade } ?: -1)
            return Game(h[0],h[1],items,h[2],h[3],h[4],h[5],h[6],h[7].toInt(),h[8]==1L)
        }
    }
}
