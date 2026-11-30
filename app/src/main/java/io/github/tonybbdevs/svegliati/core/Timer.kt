// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

/** Come cresce il countdown durante la giornata. */
enum class AumentoTimer {
    /** Sempre la durata base. */
    MAI,

    /** Raddoppia a ogni "Entra lo stesso" di oggi in quell'app. */
    OGNI_ENTRATA
}

/** Formula del countdown dello schermo di blocco. */
object Timer {
    const val BASE_MIN_SECONDI = 5
    const val BASE_MAX_SECONDI = 60
    const val BASE_PREDEFINITA_SECONDI = 10

    /** Massimo assoluto, qualunque siano base ed entrate. */
    const val MASSIMO_SECONDI = 60

    /**
     * Durata del countdown: min(base × 2^N, 60), con N = entrate di oggi in quell'app.
     * Il timer cresce SOLO con le entrate ("Entra lo stesso"), mai con i tentativi:
     * chi rinuncia non viene punito.
     * Esempio con base 10: 10 → 20 → 40 → 60 → 60 …
     */
    fun durataSecondi(baseSecondi: Int, aumento: AumentoTimer, entrateOggi: Int): Int {
        val base = baseSecondi.coerceIn(BASE_MIN_SECONDI, BASE_MAX_SECONDI)
        if (aumento == AumentoTimer.MAI || entrateOggi <= 0) return base
        // Con base ≥ 5, già 2^4 supera 60: limitare l'esponente evita overflow.
        val esponente = entrateOggi.coerceAtMost(6)
        return minOf(base shl esponente, MASSIMO_SECONDI)
    }

    /**
     * Le durate che si incontrano entrando più volte nello stesso giorno, fino a quando
     * smettono di crescere. Base 10: [10, 20, 40, 60]; base 5: [5, 10, 20, 40, 60];
     * con [AumentoTimer.MAI] solo [base].
     */
    fun progressione(baseSecondi: Int, aumento: AumentoTimer): List<Int> {
        val durate = ArrayList<Int>()
        var entrate = 0
        while (true) {
            val durata = durataSecondi(baseSecondi, aumento, entrate)
            if (durate.lastOrNull() == durata) break
            durate.add(durata)
            if (durata >= MASSIMO_SECONDI) break
            entrate++
        }
        return durate
    }

    // --- Cursore della durata base, a scatti di SCATTO_SECONDI ----------------------

    const val SCATTO_SECONDI = 5

    /** Posizione più alta del cursore: 5…60 s a scatti di 5 → posizioni 0…11. */
    const val SCATTI_MASSIMI = (BASE_MAX_SECONDI - BASE_MIN_SECONDI) / SCATTO_SECONDI

    /** Durata arrotondata al multiplo di 5 più vicino (12 → 10, 13 → 15), nei limiti. */
    fun arrotondaAScatto(secondi: Int): Int =
        ((secondi.coerceIn(BASE_MIN_SECONDI, BASE_MAX_SECONDI) + SCATTO_SECONDI / 2) / SCATTO_SECONDI *
            SCATTO_SECONDI).coerceIn(BASE_MIN_SECONDI, BASE_MAX_SECONDI)

    /** Posizione del cursore per una durata (arrotondata allo scatto più vicino). */
    fun scattoDaSecondi(secondi: Int): Int = (arrotondaAScatto(secondi) - BASE_MIN_SECONDI) / SCATTO_SECONDI

    /** Durata corrispondente a una posizione del cursore. */
    fun secondiDaScatto(scatto: Int): Int =
        BASE_MIN_SECONDI + scatto.coerceIn(0, SCATTI_MASSIMI) * SCATTO_SECONDI
}
