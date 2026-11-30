// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.content.Context
import io.github.tonybbdevs.svegliati.R
import io.github.tonybbdevs.svegliati.core.Conteggi
import io.github.tonybbdevs.svegliati.core.RiepilogoGiorno

/** Frasi dei contatori, con singolare/plurale corretti (risorse <plurals>). */
object TestiStatistiche {

    /** "3 tentativi · entrato 1 volta · 12 min" (o "… · non hai ancora ceduto · 0 min"). */
    fun riepilogo(context: Context, r: RiepilogoGiorno): String {
        val res = context.resources
        // Il tempo di utilizzo si mostra sempre, anche quando è zero.
        return (contatoriElenco(context, r) + minuti(context, r.secondi))
            .joinToString(res.getString(R.string.stat_separatore))
    }

    /** Solo "3 tentativi · entrato 1 volta", senza i minuti (righe della schermata principale). */
    fun contatori(context: Context, r: RiepilogoGiorno): String =
        contatoriElenco(context, r).joinToString(context.getString(R.string.stat_separatore))

    private fun contatoriElenco(context: Context, r: RiepilogoGiorno): List<String> {
        val res = context.resources
        val entrate = if (r.entrate == 0) {
            res.getString(R.string.stat_nessuna_entrata)
        } else {
            res.getQuantityString(R.plurals.stat_entrate, r.entrate, r.entrate)
        }
        return listOf(res.getQuantityString(R.plurals.stat_tentativi, r.tentativi, r.tentativi), entrate)
    }

    /** "12 min", oppure "meno di 1 min" se c'è un utilizzo inferiore al mezzo minuto. */
    fun minuti(context: Context, secondi: Long): String {
        val minuti = Conteggi.minutiArrotondati(secondi)
        return if (minuti == 0L && secondi > 0L) context.getString(R.string.stat_meno_di_un_minuto)
        else context.getString(R.string.stat_minuti, minuti)
    }

    /** "12 minuti" per TalkBack, che leggerebbe "min" come una sigla. */
    fun minutiPerEsteso(context: Context, secondi: Long): String {
        val minuti = Conteggi.minutiArrotondati(secondi).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return context.resources.getQuantityString(R.plurals.durata_minuti, minuti, minuti)
    }

    /** "Oggi: 3 tentativi · …" per lo schermo di blocco. */
    fun rigaOggi(context: Context, r: RiepilogoGiorno): String =
        context.getString(R.string.stat_oggi, riepilogo(context, r))

    /** "Hai resistito N volte", oppure null se non ci sono rinunce da mostrare. */
    fun rigaResistito(context: Context, rinunce: Int): String? =
        if (rinunce <= 0) null
        else context.resources.getQuantityString(R.plurals.stat_resistito, rinunce, rinunce)
}
