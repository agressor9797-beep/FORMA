package ru.forma

import kotlin.random.Random
import java.math.BigInteger

const val DAY = 86_400_000L
val catalog = cases.flatMapIndexed { b,c -> c.finishes.indices.map { Item(0,b,it,if(b==AGENTS) 0 else 500) } }
val Item.code get() = box*100+finish
// Permanent bit offsets in the save format for AK, G22, AWP, M4, Desert Eagle, knives and agents. Keep these stable across releases.
private val offsets=intArrayOf(0,26,41,56,81,101,116)
val Item.albumIndex get() = offsets[box]+finish
data class Deal(val code:Int,val amount:Long,val day:Long)
data class Progress(
    val seen:BigInteger=BigInteger.ZERO, val medals:Int=0, val paidLevel:Int=1, val extra:Long=0,
    val freeAt:Long=0, val battles:Long=0, val wins:Long=0, val attempts:Long=0,
    val stars:Set<Long> = emptySet(), val locks:Set<Long> = emptySet(),
    val deals:List<Deal> = emptyList(),
    val claimedPromos:Set<String> = emptySet(), val avatarId:Long?=null
) {
    fun encode()=listOf(listOf(seen,medals,paidLevel,extra,freeAt,battles,wins,attempts).joinToString(","),
        stars.joinToString(","),locks.joinToString(","),
        deals.joinToString(";") { "${it.code},${it.amount},${it.day}" },
        claimedPromos.joinToString(","),avatarId?.toString().orEmpty()).joinToString("/")
    companion object {
        fun decode(raw:String):Progress {
            val a=raw.split("/")
            // 2.0–2.1 wrote the same decimal field as a Long.
            val seen=a[0].substringBefore(',').toBigInteger()
            val h=a[0].substringAfter(',').split(",").map(String::toLong)
            fun ids(i:Int)=a[i].split(",").mapNotNull { it.toLongOrNull() }.toSet()
            return Progress(seen,h[0].toInt(),h[1].toInt(),h[2],h[3],h[4],h[5],h[6],ids(1),ids(2),
                a[3].split(";").filter { it.isNotEmpty() }.map {
                    val (code,amount,day)=it.split(",")
                    Deal(code.toInt(),amount.toLong(),day.toLong())
                },a.getOrNull(4).orEmpty().split(",").filter { it.isNotBlank() }.toSet(),
                a.getOrNull(5)?.toLongOrNull())
        }
    }
}
val Game.xp get()=opened*20+contracts*50
val Game.level get()=minOf(100L,1+xp/100).toInt()
val Game.rank get()=listOf("Новичок","Искатель","Знаток","Эксперт","Мастер","Легенда")[level/20]
val Game.levelPrize get()=(level-progress.paidLevel)*150L
fun Game.collectLevel()=if(levelPrize<=0) this else copy(balance=balance+levelPrize,progress=progress.copy(paidLevel=level))
fun Game.collectAlbum(box:Int):Game {
    val mask=1 shl box
    if(box !in cases.indices || progress.medals and mask!=0 ||
        catalog.any { it.box==box && !progress.seen.testBit(it.albumIndex) }) return this
    return copy(balance=balance+5000,progress=progress.copy(medals=progress.medals or mask))
}
fun Game.mark(id:Long,lock:Boolean):Game {
    if(items.none { it.serial==id }) return this
    fun Set<Long>.toggle()=if(id in this) this-id else this+id
    return copy(progress=if(lock) progress.copy(locks=progress.locks.toggle()) else progress.copy(stars=progress.stars.toggle()))
}
fun Game.removeItems(ids:Set<Long>)=copy(items=items.filterNot { it.serial in ids },
    progress=progress.copy(stars=progress.stars-ids,locks=progress.locks-ids,
        avatarId=progress.avatarId?.takeUnless { it in ids }))
fun Game.receive(drops:List<Item>)=copy(items=drops+items,best=maxOf(best,drops.maxOf { it.grade }),
    progress=progress.copy(seen=drops.fold(progress.seen) { bits,item -> bits.setBit(item.albumIndex) }))
val Game.nextId get()=opened+contracts+progress.extra+1
fun Game.freeCase(now:Long,rng:Random=Random.Default):Game {
    if(now<progress.freeAt) return this
    return copy(balance=balance+cases[0].cost,progress=progress.copy(freeAt=now+DAY)).open(0,rng)
}

val marketItems=catalog.filter { it.grade!=SECRET }
fun Item.offer(day:Long)=marketItems[Math.floorMod(day,marketItems.size.toLong()).toInt()].code==code
fun Item.ask(day:Long):Long {
    val premium=Random(day*7919+code).nextInt(10,41)
    return price*(if(offer(day)) 102 else 100+premium)/100
}
fun Item.bid(day:Long)=maxOf(price,ask(day)*92/100)
private fun Game.log(entries:List<Deal>)=copy(progress=progress.copy(deals=(entries+progress.deals).take(50)))
fun Game.buy(item:Item,day:Long):Game {
    if(item !in marketItems || balance<item.ask(day)) return this
    val cost=item.ask(day)
    return copy(balance=balance-cost,progress=progress.copy(extra=progress.extra+1))
        .receive(listOf(item.copy(serial=nextId))).log(listOf(Deal(item.code,-cost,day)))
}
fun Game.sellMany(ids:Set<Long>,day:Long,market:Boolean=false):Game {
    if(ids.isEmpty() || ids.any { it in progress.locks }) return this
    val chosen=items.filter { it.serial in ids }
    if(chosen.size!=ids.size) return this
    val deals=chosen.map { Deal(it.code,if(market && it.grade!=SECRET) it.bid(day) else it.price,day) }
    val total=deals.sumOf { it.amount }
    return removeItems(ids).copy(balance=balance+total,sold=sold+ids.size,revenue=revenue+total).log(deals)
}

fun Item.chanceFor(target:Item)=(9000L*price/target.price).coerceIn(0,8999).toInt()
fun Game.upgrade(id:Long,target:Item,rng:Random=Random.Default):Game {
    val source=items.find { it.serial==id } ?: return this
    if(id in progress.locks || target !in marketItems || target.price<=source.price) return this
    val base=copy(progress=progress.copy(attempts=progress.attempts+1)).removeItems(setOf(id))
    if(rng.nextInt(10000)>=source.chanceFor(target)) return base
    return base.copy(progress=base.progress.copy(extra=progress.extra+1)).receive(listOf(target.copy(serial=nextId)))
}
data class Battle(val game:Game,val player:Item,val rival:Item)
fun Game.battle(box:Int,rng:Random=Random.Default):Battle? {
    if(box !in cases.indices || balance<cases[box].cost) return null
    fun draw(id:Long)=Item(id,box,cases[box].drawFinish(rng),drawWear(box,rng))
    val player=draw(nextId)
    val rival=draw(nextId+1)
    val win=player.price>rival.price
    val tie=player.price==rival.price
    val base=copy(opened=opened+1,balance=balance-cases[box].cost,progress=progress.copy(
        battles=progress.battles+1,wins=progress.wins+if(win) 1 else 0,extra=progress.extra+if(win) 1 else 0))
    val result=when {
        win -> base.receive(listOf(player,rival))
        tie -> base.receive(listOf(player))
        else -> base
    }
    return Battle(result,player,rival)
}
