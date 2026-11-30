// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

import java.time.LocalDate
import java.util.TreeMap

/**
 * Storico giornaliero di una singola app: un [RiepilogoGiorno] per giorno.
 * Si tengono solo gli ultimi [GIORNI_CONSERVATI] giorni (oggi compreso).
 */
class StoricoApp(giorniIniziali: Map<LocalDate, RiepilogoGiorno> = emptyMap()) {

    private val giorni = TreeMap(giorniIniziali)

    fun giorno(data: LocalDate): RiepilogoGiorno = giorni[data] ?: RiepilogoGiorno()

    fun aggiungi(data: LocalDate, delta: RiepilogoGiorno) {
        giorni[data] = giorno(data) + delta
    }

    fun aggiungiTentativo(data: LocalDate) = aggiungi(data, RiepilogoGiorno(tentativi = 1))

    fun aggiungiEntrata(data: LocalDate) = aggiungi(data, RiepilogoGiorno(entrate = 1))

    fun aggiungiSecondi(data: LocalDate, secondi: Long) {
        if (secondi > 0L) aggiungi(data, RiepilogoGiorno(secondi = secondi))
    }

    /**
     * Elimina i giorni più vecchi di [GIORNI_CONSERVATI] rispetto a [oggi].
     * Restituisce true se ha tolto qualcosa (cioè se lo storico va riscritto su disco).
     */
    fun pota(oggi: LocalDate): Boolean {
        val primoDaTenere = oggi.minusDays((GIORNI_CONSERVATI - 1).toLong())
        val vecchi = giorni.headMap(primoDaTenere, false)
        if (vecchi.isEmpty()) return false
        vecchi.clear()
        return true
    }

    /** Copia ordinata dei giorni presenti. */
    fun voci(): Map<LocalDate, RiepilogoGiorno> = TreeMap(giorni)

    companion object {
        const val GIORNI_CONSERVATI = 30
    }
}
