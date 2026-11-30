// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Calcoli sui giorni in ora locale. Kotlin puro (java.time è disponibile da API 26).
 * I contatori ripartono a mezzanotte del fuso orario del telefono.
 */
object Calendario {

    /** Giorno locale a cui appartiene l'istante [istanteMs] (millisecondi dall'epoca). */
    fun giorno(istanteMs: Long, zona: ZoneId): LocalDate =
        Instant.ofEpochMilli(istanteMs).atZone(zona).toLocalDate()

    /** Istante della mezzanotte che chiude il giorno [giorno] (gestisce anche l'ora legale). */
    fun mezzanotteDopo(giorno: LocalDate, zona: ZoneId): Long =
        giorno.plusDays(1).atStartOfDay(zona).toInstant().toEpochMilli()

    /**
     * Divide l'intervallo [inizioMs, fineMs) tra i giorni locali che attraversa.
     * Una sessione dalle 23:50 alle 00:20 dà 10 minuti al primo giorno e 20 al secondo.
     * Restituisce coppie (giorno, millisecondi) in ordine; vuoto se fine <= inizio.
     */
    fun dividiPerGiorno(inizioMs: Long, fineMs: Long, zona: ZoneId): List<Pair<LocalDate, Long>> {
        if (fineMs <= inizioMs) return emptyList()
        val pezzi = ArrayList<Pair<LocalDate, Long>>()
        var cursore = inizioMs
        while (cursore < fineMs) {
            val giorno = giorno(cursore, zona)
            val fineGiorno = minOf(fineMs, mezzanotteDopo(giorno, zona))
            pezzi.add(giorno to (fineGiorno - cursore))
            cursore = fineGiorno
        }
        return pezzi
    }
}
