package nl.spoonpaco.ninegrid

import nl.spoonpaco.ninegrid.domain.ChartAxis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartAxisTest {
    @Test
    fun niceSteps() {
        assertEquals(5.0, ChartAxis.niceStep(4.1), 1e-9)
        assertEquals(10.0, ChartAxis.niceStep(7.0), 1e-9)
        assertEquals(50.0, ChartAxis.niceStep(31.0), 1e-9)
        assertEquals(0.25, ChartAxis.niceStep(0.21), 1e-9)
        assertEquals(1.0, ChartAxis.niceStep(0.3, wholeOnly = true), 1e-9)
        assertEquals(5.0, ChartAxis.niceStep(3.0, wholeOnly = true), 1e-9)
    }

    @Test
    fun roundAxis() {
        // Waarde tussen € 2.317 en € 2.364: hulplijnen op ronde bedragen.
        val a = ChartAxis.fit(listOf(2317.0, 2340.0, 2364.0))
        assertTrue(a.ticks.all { kotlin.math.abs(it / a.step - kotlin.math.round(it / a.step)) < 1e-9 })
        assertTrue(a.min <= 2317.0 && a.max >= 2364.0)
        assertTrue(a.intervals in 2..6)
        // Snelle stijging: grotere stap, vanzelf.
        val b = ChartAxis.fit(listOf(2300.0, 3100.0))
        assertTrue(b.step >= 100.0)
        // Aantal kaarten: hele getallen.
        val c = ChartAxis.fit(listOf(10.0, 13.0), wholeOnly = true)
        assertTrue(c.ticks.all { it == kotlin.math.floor(it) })
        // Niet onder nul als alles nul of meer is.
        assertTrue(ChartAxis.fit(listOf(0.2, 3.0)).min >= 0.0)
        // Tweede as valt samen met de eerste.
        val d = ChartAxis.aligned(listOf(1200.0, 1260.0), a.intervals, wholeOnly = true)
        assertEquals(a.intervals, d.intervals)
        assertTrue(d.min <= 1200.0 && d.max >= 1260.0)
    }

    @Test
    fun gainLineRunsOn() {
        // Dag 1 €1000, dag 2 +€10 (1%), dag 3 +€20,20 (2% van 1010): in procenten geketend.
        val days = listOf(Triple(1L, 1000.0, null), Triple(2L, 1010.0, 10.0), Triple(3L, 1030.2, 20.2))
        val pct = ChartAxis.gainLine(days, percent = true)
        assertEquals(listOf(1L, 2L, 3L), pct.map { it.first })
        assertEquals(0.0, pct[0].second, 1e-9)
        assertEquals(1.0, pct[1].second, 1e-6)
        assertEquals(3.02, pct[2].second, 1e-6)
        val eur = ChartAxis.gainLine(days, percent = false)
        assertEquals(30.2, eur.last().second, 1e-9)
        // Periode vanaf dag 3: de lijn loopt door (begint niet op 0), het punt van dag 2 komt op het begin te staan.
        val w = ChartAxis.window(pct, 3L)
        assertEquals(3.02, w.last().second, 1e-6)
        assertEquals(1, w.size)
        val w2 = ChartAxis.window(pct, 2L)
        assertEquals(1.0, w2.first().second, 1e-6)
        val w3 = ChartAxis.window(pct, 0L.coerceAtLeast(1L) + 0L)
        assertEquals(0.0, w3.first().second, 1e-9)
        // Wat de periode deed.
        val ch = ChartAxis.change(listOf(1L to 1000.0, 2L to 1084.0))!!
        assertEquals(84.0, ch.first, 1e-9); assertEquals(8.4, ch.second!!, 1e-9)
    }
}
