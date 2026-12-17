package ru.forma

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ProgressTest {
    @Test fun updateAndClaimOnce() {
        val old=Game.decode("4370,50,2,7,1900,0,0,5,0,0,0|52,2,14,910|51,1,7,152")
        assertEquals(4370L,old.balance)
        assertEquals(12,old.level)
        assertEquals(3,old.progress.seen.bitCount())
        assertFalse(old.audio)
        val next=old.collectLevel()
        assertEquals(6020L,next.balance)
        assertSame(next,next.collectLevel())
        assertEquals(next,Game.decode(next.encode()))
        assertEquals(100,old.copy(opened=50000).level)
    }
    @Test fun lockedAcrossAllModes() {
        val g=Game().openBatch(1,5,Random(2))
        val locked=g.copy(items=g.items.map { it.copy(finish=0) }).mark(1,true).mark(1,false)
        assertEquals(locked,Game.decode(locked.encode()))
        val ids=(1L..5L).toSet()
        assertSame(locked,locked.trade(ids))
        assertSame(locked,locked.sell(1))
        assertSame(locked,locked.sellMany(ids,1,true))
        assertSame(locked,locked.upgrade(1,marketItems.last()))
        val sold=locked.mark(1,true).sellMany(ids,1)
        assertEquals(5L,sold.sold)
        assertTrue(sold.progress.stars.isEmpty())
        assertEquals(locked.balance+locked.items.sumOf { it.price },sold.balance)
    }
    @Test fun albumKeepsSoldAndMedal() {
        val g=Game(balance=500000)
        assertSame(g,g.collectAlbum(2))
        val complete=marketItems.filter { it.box==2 }.fold(g) { state,item ->
            state.buy(item,400).sell(state.nextId)
        }
        val reward=Game.decode(complete.encode()).collectAlbum(2)
        assertEquals(complete.balance+5000,reward.balance)
        assertSame(reward,reward.collectAlbum(2))
        assertTrue(reward.items.isEmpty())
    }
    @Test fun completeNewAlbumWithoutOverwritingOldBits() {
        val old=Game.decode("900000,5,0,0,0,0,0,4,1,0,0#72057594037927935,7,1,0,0,0,0,0/5/5/214,770,1|5,2,14,120")
        assertEquals(56,old.progress.seen.bitCount())
        assertSame(old,old.collectAlbum(3))
        val full=marketItems.filter { it.box==3 }.fold(old) { state,item ->
            Game.decode(state.buy(item,400).sell(state.nextId).encode())
        }
        assertEquals(81,full.progress.seen.bitCount())
        assertEquals(old.items,full.items)
        assertEquals(old.progress.locks,full.progress.locks)
        assertEquals(old.progress.stars,full.progress.stars)
        val reward=full.collectAlbum(3)
        assertEquals(15,reward.progress.medals)
        assertEquals(full.balance+5000,reward.balance)
        assertEquals(reward,Game.decode(reward.encode()))
        assertSame(reward,reward.collectAlbum(3))
    }
    @Test fun freeCooldown() {
        val g=Game(balance=0).freeCase(1000)
        assertEquals(0L,g.balance)
        assertEquals(1L,g.opened)
        assertSame(g,g.freeCase(999+DAY))
        assertEquals(2L,Game.decode(g.encode()).freeCase(1000+DAY).opened)
    }
    @Test fun marketAndSerialNumbers() {
        var g=Game(balance=500000)
        for(day in 1L..70L) {
            val item=marketItems.single { it.offer(day) }
            val bought=g.buy(item,day)
            assertEquals(g.balance-item.ask(day),bought.balance)
            val sold=bought.sellMany(setOf(g.nextId),day,true)
            assertTrue(sold.balance<=g.balance)
            g=sold.open(0)
        }
        assertEquals(50,g.progress.deals.size)
        assertEquals(g,Game.decode(g.encode()))
        assertEquals(70,g.items.map { it.serial }.distinct().size)
        assertSame(g,g.buy(catalog.first { it.grade==SECRET },1))
    }
    @Test fun upgradeRisk() {
        val g=Game().buy(marketItems[0],3)
        val target=marketItems[1]
        assertEquals(8200,g.items.single().chanceFor(target))
        val results=(1..100).map { g.upgrade(1,target,Random(it)) }
        assertTrue(results.any { it.items.isEmpty() })
        assertTrue(results.any { it.items.singleOrNull()==target.copy(serial=2) })
        assertTrue(results.all { it.balance==g.balance && it.progress.attempts==1L })
    }
    @Test fun battleOutcomes() {
        val trials=(1..500).map { Game().battle(2,Random(it))!! }
        assertTrue(trials.any { it.game.items.size==2 })
        assertTrue(trials.any { it.game.items.isEmpty() })
        trials.forEach {
            assertEquals(4600L,it.game.balance)
            assertEquals(1+it.player.price.compareTo(it.rival.price),it.game.items.size)
            val next=it.game.open(1)
            assertEquals(next.items.size,next.items.map { item -> item.serial }.distinct().size)
            assertEquals(next,Game.decode(next.encode()))
        }
        assertNull(Game(balance=399).battle(2))
    }

    @Test fun promoSurvivesUpdateAndRestart() {
        val old=Game.decode("4370,50,2,7,1900,0,0,5,0,0,0#0,0,1,0,0,0,0,0///|52,2,14,910|51,1,7,152")
        assertTrue(old.progress.claimedPromos.isEmpty())
        assertNull(old.avatar)
        assertSame(old,old.applyPromo("glozz1"))
        val bonus=old.applyPromo(" GloZZi ")
        assertEquals(old.copy(balance=9370,progress=old.progress.copy(claimedPromos=setOf("glozzi"))),bonus)
        val restored=Game.decode(bonus.encode())
        assertEquals(bonus,restored)
        assertSame(restored,restored.applyPromo("glozzi"))
    }

    @Test fun portraitsKeepTheirValueAndFollowInventory() {
        val squad=catalog.filter { it.isAgent }
        assertEquals((116..123).toList(),squad.map { it.albumIndex })
        var game=Game().applyPromo("glozzi")
        repeat(INPUTS) { game=game.buy(squad.first(),42) }
        val id=game.items.first().serial
        val equipped=game.toggleAvatar(id)
        assertEquals(game,equipped.toggleAvatar(id))
        assertEquals(equipped,Game.decode(equipped.encode()))
        assertEquals("Сахара",equipped.avatar?.skin)
        assertNull(equipped.sell(id).avatar)
        val traded=equipped.trade(equipped.items.map { it.serial }.toSet(),Random(3))
        assertNull(traded.progress.avatarId)
        assertTrue(traded.items.single().isAgent)
        assertEquals(1,traded.items.single().grade)
        assertEquals(0,traded.items.single().wear)
        val drops=traded.openBatch(AGENTS,5,Random(9))
        assertTrue(drops.items.all { it.isAgent && it.wear==0 && drops.progress.seen.testBit(it.albumIndex) })
        assertEquals(drops,Game.decode(drops.encode()))
    }
}
