// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class CalendarioTest {

    private val roma = ZoneId.of("Europe/Rome")

    private fun ms(anno: Int, mese: Int, giorno: Int, ora: Int, minuto: Int = 0): Long =
        LocalDateTime.of(anno, mese, giorno, ora, minuto).atZone(roma).toInstant().toEpochMilli()

    private val minuto = 60_000L

    @Test
    fun giornoInOraLocale() {
        // 23:30 a Roma = 22:30 UTC: il giorno è quello locale.
        assertEquals(LocalDate.of(2026, 11, 24), Calendario.giorno(ms(2026, 11, 24, 23, 30), roma))
        assertEquals(LocalDate.of(2026, 11, 25), Calendario.giorno(ms(2026, 11, 25, 0, 0), roma))
    }

    @Test
    fun intervalloNelloStessoGiorno() {
        val pezzi = Calendario.dividiPerGiorno(ms(2026, 11, 24, 10), ms(2026, 11, 24, 10, 15), roma)
        assertEquals(listOf(LocalDate.of(2026, 11, 24) to 15 * minuto), pezzi)
    }

    @Test
    fun sessioneACavalloDellaMezzanotte() {
        val pezzi = Calendario.dividiPerGiorno(ms(2026, 11, 24, 23, 50), ms(2026, 11, 25, 0, 20), roma)
        assertEquals(
            listOf(
                LocalDate.of(2026, 11, 24) to 10 * minuto,
                LocalDate.of(2026, 11, 25) to 20 * minuto
            ),
            pezzi
        )
    }

    @Test
    fun sessioneSuTreGiorni() {
        val pezzi = Calendario.dividiPerGiorno(ms(2026, 11, 24, 23), ms(2026, 11, 26, 1), roma)
        assertEquals(3, pezzi.size)
        assertEquals(60 * minuto, pezzi[0].second)
        assertEquals(24 * 60 * minuto, pezzi[1].second)
        assertEquals(60 * minuto, pezzi[2].second)
    }

    @Test
    fun giornoConCambioOraLegaleDura23Ore() {
        // 29 marzo 2026: in Italia si passa all'ora legale, il giorno dura 23 ore.
        val pezzi = Calendario.dividiPerGiorno(ms(2026, 3, 28, 23), ms(2026, 3, 30, 0), roma)
        assertEquals(LocalDate.of(2026, 3, 29) to 23 * 60 * minuto, pezzi[1])
    }

    @Test
    fun intervalloVuotoONegativo() {
        assertTrue(Calendario.dividiPerGiorno(1000L, 1000L, roma).isEmpty())
        assertTrue(Calendario.dividiPerGiorno(2000L, 1000L, roma).isEmpty())
    }
}
