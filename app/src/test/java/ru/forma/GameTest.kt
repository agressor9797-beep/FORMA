package ru.forma

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GameTest {
    @Test fun catalogAndOdds() {
        assertEquals(7,cases.size)
        assertEquals(42,cases.flatMap { it.finishes }.distinct().size)
        val tickets = (0..99).map(::gradeAt)
        assertEquals(odds,odds.indices.map { grade -> tickets.count { it==grade } })
    }
    @Test fun pricesDecreaseWithWear() {
        for(b in cases.indices) for(g in grades.indices) {
            val item = Item(1,b,g,0)
            val prices = (0..1000).map { item.copy(wear=it).price }
            assertTrue(prices.last() > 0)
            assertTrue(prices.first() > prices.last())
            assertTrue(prices.zipWithNext().all { it.first >= it.second })
        }
    }
    @Test fun bankruptcy() {
        assertEquals(5000L,Game().balance)
        val empty = Game(249)
        assertSame(empty,empty.open(0))
        assertEquals(Game(),empty.restore())
        val exact = Game(250)
        assertSame(exact,exact.restore())
        val won = exact.open(0)
        assertEquals(0L,won.balance)
        assertEquals(won.items,won.restore().items)
    }
    @Test fun saleOnce() {
        val first = Game().open(0,Random(8))
        val next = first.open(0,Random(8))
        val serial = next.items.first().serial
        val sold = next.sell(serial)
        assertEquals(first.items,sold.items)
        assertEquals(4500+next.items.first().price,sold.balance)
        assertSame(sold,sold.sell(serial))
    }
    @Test fun roundTrip() {
        val rng = Random(7)
        var state = Game()
        repeat(500) {
            assertEquals(state,Game.decode(state.encode()))
            val b = cases.indices.filter { state.balance >= cases[it].cost }.random(rng)
            val result = state.open(b,rng)
            assertEquals(state.balance-cases[b].cost,result.balance)
            assertEquals(b,result.items.first().box)
            assertEquals(it+1L,result.items.first().serial)
            state = if(rng.nextBoolean()) result.sell(result.items.random(rng).serial) else result
            state = state.restore()
        }
    }
    @Test fun upgradeAndDailyGift() {
        val old = Game.decode("1024,6|6,4,5,700|2,1,1,9")
        assertEquals(4L,old.sold)
        assertEquals(5,old.best)
        assertEquals(1024L,old.balance)
        val state = old.claim(1000).copy(audio=false)
        assertEquals(1774L,state.balance)
        assertEquals(state,Game.decode(state.encode()))
        assertSame(state,state.claim(1000))
        assertSame(state,state.claim(999))
        assertEquals(2L,state.claim(1001).gifts)
    }

    @Test fun tradeGuardsAndSerials() {
        val ids = (1L..5L).toSet()
        val base = Game(opened=5,items=ids.map { Item(it,it.toInt(),3,500) })
        assertSame(base,base.trade(ids-1))
        assertSame(base,base.trade(ids-1+7))
        for(g in listOf(1,5)) {
            val invalid=base.copy(items=base.items.map { if(it.serial==1L || g==5) it.copy(grade=g) else it })
            assertSame(invalid,invalid.trade(ids))
        }
        val state=base.trade(ids)
        assertEquals(1L,state.contracts)
        assertEquals(4,state.items.single().grade)
        assertTrue(state.items.single().box in 1..5)
        assertSame(state,state.trade(ids))
        val next=state.open(6)
        assertEquals(listOf(7L,6L),next.items.map { it.serial })
        assertEquals(next,Game.decode(next.encode()))
    }

    @Test fun batchesAreAtomicAndMatchIndependentDraws() {
        for (box in cases.indices) for (count in quantities) {
            val cost = cases[box].cost.toLong() * count
            val start = Game(balance=cost,opened=8,contracts=2)
            val rng = Random(23)
            val singles = (1..count).fold(start) { game,_ -> game.open(box,rng) }
            val result = start.openBatch(box,count,Random(23))
            assertEquals(singles,result)
            assertEquals(0L,result.balance)
            assertEquals(count,result.items.size)
            assertEquals(10L+count,result.items.first().serial)
            assertEquals(result,Game.decode(result.encode()))
            val short = start.copy(balance=cost-1)
            assertSame(short,short.openBatch(box,count))
        }
        val game=Game()
        for (n in listOf(-1,0,2,4,6)) assertSame(game,game.openBatch(0,n))
    }
}
