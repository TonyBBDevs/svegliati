// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TimerTest {

    @Test
    fun conBase10RaddoppiaFinoA60() {
        val sequenza = (0..5).map { Timer.durataSecondi(10, AumentoTimer.OGNI_ENTRATA, it) }
        assertEquals(listOf(10, 20, 40, 60, 60, 60), sequenza)
    }

    @Test
    fun conAumentoMaiResta10() {
        assertEquals(10, Timer.durataSecondi(10, AumentoTimer.MAI, 0))
        assertEquals(10, Timer.durataSecondi(10, AumentoTimer.MAI, 7))
    }

    @Test
    fun conBase5() {
        val sequenza = (0..5).map { Timer.durataSecondi(5, AumentoTimer.OGNI_ENTRATA, it) }
        assertEquals(listOf(5, 10, 20, 40, 60, 60), sequenza)
    }

    @Test
    fun baseFuoriLimitiVieneCorretta() {
        assertEquals(5, Timer.durataSecondi(1, AumentoTimer.MAI, 0))
        assertEquals(60, Timer.durataSecondi(500, AumentoTimer.MAI, 0))
        assertEquals(60, Timer.durataSecondi(60, AumentoTimer.OGNI_ENTRATA, 3))
    }

    @Test
    fun tanteEntrateNonVannoInOverflow() {
        assertEquals(60, Timer.durataSecondi(10, AumentoTimer.OGNI_ENTRATA, 1_000_000))
    }

    @Test
    fun entrateNegativeTrattateComeZero() {
        assertEquals(10, Timer.durataSecondi(10, AumentoTimer.OGNI_ENTRATA, -3))
    }

    @Test
    fun progressioneFinoAlMassimo() {
        assertEquals(listOf(10, 20, 40, 60), Timer.progressione(10, AumentoTimer.OGNI_ENTRATA))
        assertEquals(listOf(5, 10, 20, 40, 60), Timer.progressione(5, AumentoTimer.OGNI_ENTRATA))
        assertEquals(listOf(25, 50, 60), Timer.progressione(25, AumentoTimer.OGNI_ENTRATA))
        assertEquals(listOf(60), Timer.progressione(60, AumentoTimer.OGNI_ENTRATA))
        assertEquals(listOf(10), Timer.progressione(10, AumentoTimer.MAI))
    }

    @Test
    fun cursoreAScattiDiCinqueSecondi() {
        assertEquals(11, Timer.SCATTI_MASSIMI)
        assertEquals(0, Timer.scattoDaSecondi(5))
        assertEquals(1, Timer.scattoDaSecondi(10))
        assertEquals(11, Timer.scattoDaSecondi(60))
        assertEquals(5, Timer.secondiDaScatto(0))
        assertEquals(60, Timer.secondiDaScatto(11))
        // Fuori dai limiti: si resta tra 5 e 60.
        assertEquals(5, Timer.secondiDaScatto(-1))
        assertEquals(60, Timer.secondiDaScatto(99))
        for (scatto in 0..Timer.SCATTI_MASSIMI) {
            assertEquals(scatto, Timer.scattoDaSecondi(Timer.secondiDaScatto(scatto)))
        }
    }

    @Test
    fun arrotondamentoAlloScattoPiuVicino() {
        assertEquals(10, Timer.arrotondaAScatto(12))
        assertEquals(15, Timer.arrotondaAScatto(13))
        assertEquals(5, Timer.arrotondaAScatto(7))
        assertEquals(10, Timer.arrotondaAScatto(8))
        assertEquals(5, Timer.arrotondaAScatto(1))
        assertEquals(60, Timer.arrotondaAScatto(59))
        assertEquals(60, Timer.arrotondaAScatto(200))
    }
}
