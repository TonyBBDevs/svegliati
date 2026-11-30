// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ContatoriTest {

    @Test
    fun rinunceSonoTentativiMenoEntrate() {
        assertEquals(3, RiepilogoGiorno(tentativi = 5, entrate = 2).rinunce)
        assertEquals(0, RiepilogoGiorno(tentativi = 2, entrate = 2).rinunce)
        // Non può andare sotto zero anche con dati incoerenti.
        assertEquals(0, RiepilogoGiorno(tentativi = 1, entrate = 3).rinunce)
    }

    @Test
    fun ilTentativoInCorsoNonContaComeResistito() {
        // Primo blocco della giornata: 1 tentativo (questo), 0 entrate → nessuna rinuncia da mostrare.
        assertEquals(0, Conteggi.rinunceMostrate(RiepilogoGiorno(tentativi = 1), tentativoInCorso = true))
        assertEquals(2, Conteggi.rinunceMostrate(RiepilogoGiorno(tentativi = 4, entrate = 1), tentativoInCorso = true))
        assertEquals(3, Conteggi.rinunceMostrate(RiepilogoGiorno(tentativi = 4, entrate = 1), tentativoInCorso = false))
    }

    @Test
    fun minutiArrotondati() {
        assertEquals(0, Conteggi.minutiArrotondati(0))
        assertEquals(0, Conteggi.minutiArrotondati(29))
        assertEquals(1, Conteggi.minutiArrotondati(30))
        assertEquals(2, Conteggi.minutiArrotondati(90))
        assertEquals(12, Conteggi.minutiArrotondati(720))
    }

    @Test
    fun secondiDaMs() {
        assertEquals(0, Conteggi.secondiDaMs(499))
        assertEquals(1, Conteggi.secondiDaMs(500))
        assertEquals(600, Conteggi.secondiDaMs(600_000))
        assertEquals(0, Conteggi.secondiDaMs(-5))
    }

    @Test
    fun storicoSommaIContatori() {
        val oggi = LocalDate.of(2026, 11, 24)
        val storico = StoricoApp()
        storico.aggiungiTentativo(oggi)
        storico.aggiungiTentativo(oggi)
        storico.aggiungiEntrata(oggi)
        storico.aggiungiSecondi(oggi, 300)
        storico.aggiungiSecondi(oggi, 0)
        assertEquals(RiepilogoGiorno(tentativi = 2, entrate = 1, secondi = 300), storico.giorno(oggi))
        assertEquals(RiepilogoGiorno(), storico.giorno(oggi.minusDays(1)))
    }

    @Test
    fun storicoTieneSoloGliUltimi30Giorni() {
        val oggi = LocalDate.of(2026, 11, 24)
        val storico = StoricoApp()
        for (i in 0L..40L) storico.aggiungiTentativo(oggi.minusDays(i))
        assertTrue(storico.pota(oggi))
        val giorni = storico.voci().keys
        assertEquals(30, giorni.size)
        assertTrue(oggi in giorni)
        assertTrue(oggi.minusDays(29) in giorni)
        assertFalse(oggi.minusDays(30) in giorni)
        // Una seconda potatura nello stesso giorno non ha più nulla da togliere.
        assertFalse(storico.pota(oggi))
    }

    @Test
    fun totaleSommaRinunceESecondiAppPerApp() {
        val totale = Conteggi.totale(
            listOf(
                RiepilogoGiorno(tentativi = 5, entrate = 2, secondi = 600),
                RiepilogoGiorno(tentativi = 1, entrate = 3, secondi = 60), // dati strani: 0 rinunce, non −2
                RiepilogoGiorno()
            )
        )
        assertEquals(Conteggi.Totale(rinunce = 3, secondi = 660), totale)
        assertEquals(Conteggi.Totale(0, 0), Conteggi.totale(emptyList()))
    }

    @Test
    fun impostazioniNormalizzate() {
        val lunghe = ImpostazioniApp(
            titolo = "  " + "A".repeat(100) + "  ",
            frase = "B".repeat(500),
            durataBaseSecondi = 2
        ).normalizzata()
        assertEquals(ImpostazioniApp.MAX_TITOLO, lunghe.titolo.length)
        assertEquals(ImpostazioniApp.MAX_FRASE, lunghe.frase.length)
        assertEquals(Timer.BASE_MIN_SECONDI, lunghe.durataBaseSecondi)
        assertEquals(60, ImpostazioniApp(durataBaseSecondi = 99).normalizzata().durataBaseSecondi)
    }
}
