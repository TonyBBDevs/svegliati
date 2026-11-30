// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

/**
 * Contatori di un'app in un giorno.
 *
 * - [tentativi]: volte in cui l'app è arrivata in primo piano ed è comparso il blocco,
 *   cioè ogni apertura "impulsiva". Non possiamo distinguere se l'app è stata aperta
 *   dall'icona, da una notifica o da un link: l'API Accessibilità ci dice solo quale
 *   app è in primo piano (ed è giusto così, non vogliamo sapere di più).
 * - [entrate]: volte in cui è stato premuto "Entra lo stesso". Unico contatore che fa
 *   crescere il timer.
 * - [secondi]: tempo di utilizzo dopo "Entra lo stesso" (lo schermo di blocco non conta).
 * - [rinunce]: tentativi − entrate, calcolate al volo e mai salvate: le volte in cui
 *   l'utente ha premuto ESCI o ha lasciato perdere.
 */
data class RiepilogoGiorno(
    val tentativi: Int = 0,
    val entrate: Int = 0,
    val secondi: Long = 0L
) {
    val rinunce: Int get() = (tentativi - entrate).coerceAtLeast(0)

    operator fun plus(altro: RiepilogoGiorno) = RiepilogoGiorno(
        tentativi + altro.tentativi,
        entrate + altro.entrate,
        secondi + altro.secondi
    )
}

/** Piccoli calcoli per la visualizzazione dei contatori. */
object Conteggi {

    /**
     * Rinunce da mostrare. Sullo schermo di blocco il tentativo in corso è già stato
     * contato ma non è ancora concluso: non va mostrato come "resistito".
     */
    fun rinunceMostrate(riepilogo: RiepilogoGiorno, tentativoInCorso: Boolean): Int =
        (riepilogo.rinunce - if (tentativoInCorso) 1 else 0).coerceAtLeast(0)

    /**
     * Totale di oggi su più app (riepilogo in cima alla schermata principale).
     * Le rinunce si sommano app per app: così un'app con dati strani (più entrate che
     * tentativi) non toglie rinunce alle altre.
     */
    fun totale(riepiloghi: Iterable<RiepilogoGiorno>): Totale = Totale(
        rinunce = riepiloghi.sumOf { it.rinunce },
        secondi = riepiloghi.sumOf { it.secondi }
    )

    data class Totale(val rinunce: Int, val secondi: Long)

    /** Minuti arrotondati al più vicino (90 s → 2 min, 29 s → 0 min). */
    fun minutiArrotondati(secondi: Long): Long = (secondi.coerceAtLeast(0L) + 30L) / 60L

    /** Millisecondi → secondi, arrotondati al più vicino. */
    fun secondiDaMs(ms: Long): Long = (ms.coerceAtLeast(0L) + 500L) / 1000L
}
