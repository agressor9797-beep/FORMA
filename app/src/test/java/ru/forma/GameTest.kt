package ru.forma

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GameTest {
    @Test fun catalogAndOdds() {
        assertEquals(listOf("АК-47","G22","AWP","M4A1-S","Desert Eagle","Ножи","Валькирии"),cases.map { it.name })
        assertEquals(124,cases.flatMap { it.finishes }.map { it.name }.distinct().size)
        assertEquals(listOf(10,6,4,3,2,1),cases[0].ranges.map { it.count() })
        assertEquals(listOf(6,4,2,2,1),cases[1].ranges.map { it.count() })
        assertEquals(listOf(7991,1600,320,80,8,1),cases[0].odds)
        assertEquals(listOf(7992,1600,320,80,8),cases[1].odds)
        assertEquals(400,cases[2].cost)
        assertEquals(cases[1].ranges,cases[2].ranges)
        assertEquals(cases[1].odds,cases[2].odds)
        assertEquals(500,cases[3].cost)
        assertEquals(listOf(10,6,4,3,2),cases[3].ranges.map { it.count() })
        assertEquals(cases[1].odds,cases[3].odds)
        assertEquals(124,catalog.map { it.albumIndex }.distinct().size)
        for(c in cases) {
            val tickets=(0..9999).map(c::gradeAt)
            assertEquals(c.odds,c.odds.indices.map { grade -> tickets.count { it==grade } })
        }
    }
    @Test fun pricesDecreaseWithWear() {
        for(b in cases.indices) for(g in cases[b].finishes.indices) {
            val item = Item(1,b,g,0)
            val prices = (0..1000).map { item.copy(wear=it).price }
            assertTrue(prices.last() > 0)
            if(item.isAgent) assertEquals(1,prices.distinct().size) else assertTrue(prices.first() > prices.last())
            assertTrue(prices.zipWithNext().all { it.first >= it.second })
        }
    }
    @Test fun expectedReturn() {
        cases.forEachIndexed { box,c ->
            val expected = c.ranges.indices.sumOf { g ->
                c.ranges[g].map { id ->
                    (0..1000).map { wear -> Item(0,box,id,wear).price }.average()
                }.average() * c.odds[g] / 10000
            }
            assertTrue(expected / c.cost in .84.. .88)
        }
    }

    @Test fun g22MixedContractsAndOldProgress() {
        val old=Game.decode("5000,2,0,0,0,0,0,5,1,0,0|2,0,25,90|1,0,14,230")
        val next=old.openBatch(1,5,Random(12))
        assertEquals(old.items,next.items.drop(5))
        assertTrue(next.items.take(5).all { it.box==1 && it.grade<=EXCLUSIVE })
        assertEquals(next,Game.decode(next.encode()))
        assertEquals("Чёрное солнце",next.items[5].skin)
        val mixed=Game(opened=5,items=(1..5).map { Item(it.toLong(),if(it<=3) 1 else 0,0,500) })
        val rng=Random(87)
        val results=List(500) { mixed.trade((1L..5L).toSet(),rng).items.single() }
        assertEquals(setOf(0,1),results.map { it.box }.toSet())
        assertTrue(results.all { it.grade==1 && it.skin.isNotBlank() })
        val legendary=mixed.copy(items=mixed.items.map { it.copy(box=1,finish=12) })
        val won=legendary.trade((1L..5L).toSet()).items.single()
        assertEquals("Сапфировый скарабей",won.skin)
        assertEquals(EXCLUSIVE,won.grade)
    }

    @Test fun awpContractPreservesExistingCollections() {
        val old=Game.decode("5000,2,0,0,0,0,0,5,1,0,0|2,1,14,90|1,0,25,230")
        val next=old.openBatch(2,5,Random(19))
        assertEquals(3000L,next.balance)
        assertEquals(old.items,next.items.drop(5))
        assertTrue(next.items.take(5).all { it.box==2 })
        val legendary=next.copy(items=next.items.map { if(it.box==2) it.copy(finish=12) else it })
        val result=legendary.trade((3L..7L).toSet())
        assertEquals("Небесный монарх",result.items.first().skin)
        assertEquals(old.items,result.items.drop(1))
        assertEquals(result,Game.decode(result.encode()))
    }

    @Test fun migrate13() {
        val game=Game.decode("3050,30,4,9,4500,123,3,4,0|10,6,2,200")
        assertEquals(2242L,game.archiveValue)
        assertEquals(3050L,game.balance)
        assertEquals(4L,game.contracts)
        assertFalse(game.audio)
        assertTrue(game.items.isEmpty())
        assertEquals(game,Game.decode(game.encode()))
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
        assertEquals(4,old.best)
        assertEquals(2,old.archiveCount)
        assertEquals(19684L,old.archiveValue)
        assertEquals(20708L,old.redeem().balance)
        assertEquals(old.redeem(),Game.decode(old.redeem().encode()).redeem())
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
        val base = Game(opened=5,items=ids.map { Item(it,0,20,500) })
        assertSame(base,base.trade(ids-1))
        assertSame(base,base.trade(ids-1+7))
        for(g in listOf(1,23)) {
            val invalid=base.copy(items=base.items.map { if(it.serial==1L || g==23) it.copy(finish=g) else it })
            assertSame(invalid,invalid.trade(ids))
        }
        val state=base.trade(ids)
        assertEquals(1L,state.contracts)
        assertEquals(4,state.items.single().grade)
        assertTrue(state.items.single().finish in 23..24)
        assertSame(state,state.trade(ids))
        val next=state.open(0)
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

    @Test fun secretTicketAndPermanentDiscovery() {
        val finalTicket=object : Random() {
            override fun nextBits(bitCount: Int)=0
            override fun nextInt(until: Int)=if(until==10000) 9999 else 0
        }
        assertEquals(EXCLUSIVE,cases[0].gradeAt(9998))
        assertEquals(SECRET,cases[0].gradeAt(9999))
        val old=Game.decode("5000,50,0,0,0,0,0,4,1,0,0")
        assertFalse(old.discovered(0))
        val reward=old.open(0,finalTicket)
        assertEquals("Чёрное солнце",reward.items.single().skin)
        assertEquals(SECRET,reward.items.single().grade)
        val sold=Game.decode(reward.sell(51).encode())
        assertTrue(sold.discovered(0))
        assertTrue(sold.items.isEmpty())
        val batch=Game().openBatch(0,5,finalTicket)
        assertTrue(batch.items.all { it.finish==BLACK_SUN })
        assertSame(batch,batch.trade(batch.items.map { it.serial }.toSet()))
    }

    @Test fun frameGateFollowsPanelAndLimit() {
        for(refresh in listOf(60,90,120,144)) for(limit in frameRates) {
            val gate=FrameGate(limit)
            val frames=(0 until refresh).count { gate.accept(it*1_000_000_000L/refresh) }
            assertEquals(minOf(refresh,limit),frames)
            assertTrue(gate.accept(5_000_000_000L))
            assertFalse(gate.accept(5_000_001_000L))
        }
        assertEquals(6,rewardCues.distinct().size)
        assertEquals(6,revealLengths.distinct().size)
    }
    @Test fun desertEagleDiscoveryIsIndependent() {
        assertEquals(450,cases[4].cost)
        assertEquals(listOf(8,5,3,2,1,1),cases[4].ranges.map { it.count() })
        assertEquals(cases[0].odds,cases[4].odds)
        val rng=object:Random() {
            override fun nextBits(bitCount:Int)=0
            override fun nextInt(until:Int)=if(until==10000) 9999 else 0
        }
        val game=Game().open(4,rng)
        assertEquals("Пожиратель миров",game.items.single().skin)
        val restored=Game.decode(game.sell(1).encode())
        assertTrue(restored.discovered(4))
        assertFalse(restored.discovered(0))
        assertFalse(Game().open(0,rng).discovered(4))
        assertTrue(restored.open(0,rng).discovered(0))
    }

    @Test fun knivesSaveTradeAndCompleteAlbum() {
        val c=cases[KNIVES]
        assertEquals(950,c.cost)
        assertEquals(cases[1].odds,c.odds)
        val store=marketItems.filter { it.box==KNIVES }
        assertEquals(listOf(3,3,3,3,3),knifeNames.map { model -> store.count { it.model==model } })
        assertEquals((101..115).toList(),store.map { it.albumIndex })
        val batch=Game().openBatch(KNIVES,5,Random(1))
        assertEquals(250L,batch.balance)
        assertEquals(batch,Game.decode(batch.encode()))
        val bought=store.fold(Game(balance=500000)) { g,item -> g.buy(item,399) }
        val traded=bought.trade(bought.items.filter { it.grade==0 }.take(5).map { it.serial }.toSet())
        assertEquals(1,traded.items.first().grade)
        assertEquals(KNIVES,traded.items.first().box)
        val restored=Game.decode(traded.sell(traded.items.first().serial).encode())
        assertEquals(15,restored.progress.seen.bitCount())
        assertEquals(restored.balance+5000,restored.collectAlbum(KNIVES).balance)
    }

    @Test fun allFiveFlourishesAreDistinctAndReturnToRest() {
        val start=Pose()
        assertEquals(5,knifeNames.indices.map { start.flourish(it,.36f) }.distinct().size)
        for(i in knifeNames.indices) {
            assertEquals(start,start.flourish(i,0f))
            assertEquals(start,start.flourish(i,1f))
        }
        val pose=start.flourish(4,.48f)
        assertTrue(pose.upper>140f && pose.lower< -120f)
        assertEquals(start,start.flourish(-1,.5f))
    }
}
