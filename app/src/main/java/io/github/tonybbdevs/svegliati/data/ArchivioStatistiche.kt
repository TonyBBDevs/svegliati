// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.data

import android.content.Context
import android.content.SharedPreferences
import io.github.tonybbdevs.svegliati.core.Calendario
import io.github.tonybbdevs.svegliati.core.Conteggi
import io.github.tonybbdevs.svegliati.core.RiepilogoGiorno
import io.github.tonybbdevs.svegliati.core.StoricoApp
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

/**
 * Storico giornaliero per app, in SharedPreferences (file "statistiche").
 * Chiave = pacchetto, valore = JSON del tipo
 *   {"2026-11-24": {"t": 3, "e": 1, "s": 720}, ...}
 * con t = tentativi, e = entrate, s = secondi di utilizzo. Le rinunce non si salvano:
 * si calcolano. Si tengono gli ultimi 30 giorni.
 * Gli storici già letti restano in memoria. Da usare solo dal thread principale.
 */
class ArchivioStatistiche(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val cache = HashMap<String, StoricoApp>()

    fun giorno(pacchetto: String, data: LocalDate): RiepilogoGiorno = storico(pacchetto).giorno(data)

    fun storico(pacchetto: String): StoricoApp =
        cache.getOrPut(pacchetto) { leggi(prefs.getString(pacchetto, null)) }

    fun aggiungiTentativo(pacchetto: String, istanteMs: Long, zona: ZoneId) =
        modifica(pacchetto, zona) { it.aggiungiTentativo(Calendario.giorno(istanteMs, zona)) }

    fun aggiungiEntrata(pacchetto: String, istanteMs: Long, zona: ZoneId) =
        modifica(pacchetto, zona) { it.aggiungiEntrata(Calendario.giorno(istanteMs, zona)) }

    /** Somma un intervallo di utilizzo, dividendolo tra i giorni se passa la mezzanotte. */
    fun aggiungiTempo(pacchetto: String, inizioMs: Long, fineMs: Long, zona: ZoneId) =
        modifica(pacchetto, zona) { storico ->
            for ((giorno, ms) in Calendario.dividiPerGiorno(inizioMs, fineMs, zona)) {
                storico.aggiungiSecondi(giorno, Conteggi.secondiDaMs(ms))
            }
        }

    /**
     * Pota a 30 giorni lo storico di TUTTE le app ed elimina quelli rimasti vuoti.
     * Serve per le app tolte dalla lista (i dati restano: togliere e rimettere un'app non
     * deve azzerare il timer) e per quelle in lista che non usi da tempo, il cui storico
     * altrimenti verrebbe potato solo alla prossima scrittura.
     * Va chiamata almeno una volta al giorno (vedi Motore).
     */
    fun pulisci(zona: ZoneId) {
        val oggi = Calendario.giorno(System.currentTimeMillis(), zona)
        val editor = prefs.edit()
        var modificato = false
        for (pacchetto in prefs.all.keys) {
            val storico = storico(pacchetto)
            val potato = storico.pota(oggi)
            if (storico.voci().isEmpty()) {
                cache.remove(pacchetto)
                editor.remove(pacchetto)
                modificato = true
            } else if (potato) {
                editor.putString(pacchetto, scrivi(storico))
                modificato = true
            }
        }
        if (modificato) editor.apply()
    }

    private inline fun modifica(pacchetto: String, zona: ZoneId, azione: (StoricoApp) -> Unit) {
        val storico = storico(pacchetto)
        azione(storico)
        storico.pota(Calendario.giorno(System.currentTimeMillis(), zona))
        prefs.edit().putString(pacchetto, scrivi(storico)).apply()
    }

    private fun leggi(testo: String?): StoricoApp {
        if (testo == null) return StoricoApp()
        return try {
            val o = JSONObject(testo)
            val giorni = HashMap<LocalDate, RiepilogoGiorno>()
            for (chiave in o.keys()) {
                val data = try { LocalDate.parse(chiave) } catch (e: DateTimeParseException) { continue }
                val g = o.optJSONObject(chiave) ?: continue
                giorni[data] = RiepilogoGiorno(
                    tentativi = g.optInt(J_TENTATIVI, 0).coerceAtLeast(0),
                    entrate = g.optInt(J_ENTRATE, 0).coerceAtLeast(0),
                    secondi = g.optLong(J_SECONDI, 0L).coerceAtLeast(0L)
                )
            }
            StoricoApp(giorni)
        } catch (e: JSONException) {
            StoricoApp()
        }
    }

    private fun scrivi(storico: StoricoApp): String {
        val o = JSONObject()
        for ((data, r) in storico.voci()) {
            o.put(
                data.toString(),
                JSONObject().put(J_TENTATIVI, r.tentativi).put(J_ENTRATE, r.entrate).put(J_SECONDI, r.secondi)
            )
        }
        return o.toString()
    }

    companion object {
        private const val FILE = "statistiche"
        private const val J_TENTATIVI = "t"
        private const val J_ENTRATE = "e"
        private const val J_SECONDI = "s"
    }
}
