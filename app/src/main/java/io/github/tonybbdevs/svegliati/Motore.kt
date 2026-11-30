// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import io.github.tonybbdevs.svegliati.core.Calendario
import io.github.tonybbdevs.svegliati.core.RiepilogoGiorno
import io.github.tonybbdevs.svegliati.core.TracciatoreSessione
import io.github.tonybbdevs.svegliati.core.TracciatoreSessione.Effetto
import io.github.tonybbdevs.svegliati.data.ArchivioImpostazioni
import io.github.tonybbdevs.svegliati.data.ArchivioSessione
import io.github.tonybbdevs.svegliati.data.ArchivioStatistiche
import io.github.tonybbdevs.svegliati.data.Preselezione
import io.github.tonybbdevs.svegliati.ui.BlockActivity
import java.time.LocalDate
import java.time.ZoneId

/**
 * Punto unico che collega la logica pura ([TracciatoreSessione]) al mondo Android:
 * archivi su disco e schermo di blocco. Servizio e Activity girano nello stesso
 * processo e sul thread principale, quindi basta un singleton.
 * Va chiamato [avvia] prima dell'uso (servizio e Activity lo fanno in onCreate).
 */
// Teniamo solo l'application context, che vive quanto il processo: nessuna perdita di memoria.
@SuppressLint("StaticFieldLeak")
object Motore {

    private lateinit var contesto: Context
    lateinit var impostazioni: ArchivioImpostazioni
        private set
    lateinit var statistiche: ArchivioStatistiche
        private set
    private lateinit var archivioSessione: ArchivioSessione

    private val tracciatore = TracciatoreSessione()
    private var avviato = false

    /** Conferma le uscite in sospeso quando scade la grazia (vedi TracciatoreSessione.GRAZIA_MS). */
    private val gestore = Handler(Looper.getMainLooper())
    private val controlloScadenze = Runnable { esegui(tracciatore.controllaScadenze(ora())) }

    /** Schermo acceso e telefono sbloccato (l'utente è davanti al telefono). */
    var schermoAcceso = true
        private set

    fun avvia(context: Context): Motore {
        if (avviato) return this
        contesto = context.applicationContext
        impostazioni = ArchivioImpostazioni(contesto)
        statistiche = ArchivioStatistiche(contesto)
        archivioSessione = ArchivioSessione(contesto)
        Preselezione.seNecessario(contesto.packageManager, impostazioni)
        pulisciSeNuovoGiorno()
        val salvata = archivioSessione.carica()
        tracciatore.ripristina(salvata)
        Diagnostica.annota("avvio: sessione salvata = ${salvata?.pacchetto ?: "nessuna"}")
        avviato = true
        return this
    }

    fun zona(): ZoneId = ZoneId.systemDefault()

    private fun ora(): Long = System.currentTimeMillis()

    /** Riepilogo di oggi per un'app. */
    fun oggi(pacchetto: String): RiepilogoGiorno =
        statistiche.giorno(pacchetto, Calendario.giorno(ora(), zona()))

    // --- Avvenimenti -----------------------------------------------------------------

    fun appInPrimoPiano(pacchetto: String) {
        pulisciSeNuovoGiorno()
        esegui(tracciatore.appInPrimoPiano(pacchetto, impostazioni.eBloccata(pacchetto), ora()))
        tracciatore.uscitaInSospeso?.let { Diagnostica.annota("→ uscita in sospeso (grazia 2 s)") }
    }

    fun entrata(pacchetto: String) = esegui(tracciatore.entrata(pacchetto, ora(), schermoAcceso))

    fun schermoSpento() {
        Diagnostica.annota("schermo spento")
        schermoAcceso = false
        esegui(tracciatore.schermoSpento(ora()))
    }

    fun utentePresente() {
        Diagnostica.annota("utente presente (sbloccato)")
        schermoAcceso = true
        esegui(tracciatore.utentePresente(ora()) { impostazioni.eBloccata(it) })
    }

    /**
     * Un'app è stata disinstallata del tutto (ACTION_PACKAGE_FULLY_REMOVED: non arriva per
     * gli aggiornamenti né per l'archiviazione automatica di Android 15+, in cui l'app
     * torna con un tocco e deve restare bloccata). La togliamo dalla lista; i contatori
     * restano e vengono potati a 30 giorni come per ogni app tolta.
     */
    fun appDisinstallata(pacchetto: String) {
        if (impostazioni.impostazioni(pacchetto) == null) return
        impostazioni.rimuovi(pacchetto)
        Diagnostica.annota("app disinstallata, tolta dalla lista: $pacchetto")
    }

    fun servizioFermato() {
        if (avviato) esegui(tracciatore.chiudiTutto(ora()))
    }

    /** Giorno dell'ultima pulizia delle statistiche (solo in memoria). */
    private var giornoUltimaPulizia: LocalDate? = null

    /**
     * Pota le statistiche a 30 giorni una volta al giorno: il processo del servizio può
     * restare vivo per settimane, quindi non basta farlo all'avvio.
     */
    private fun pulisciSeNuovoGiorno() {
        val oggi = Calendario.giorno(ora(), zona())
        if (oggi == giornoUltimaPulizia) return
        giornoUltimaPulizia = oggi
        statistiche.pulisci(zona())
    }

    private fun esegui(effetti: List<Effetto>) {
        val zona = zona()
        for (effetto in effetti) {
            annota(effetto)
            when (effetto) {
                is Effetto.MostraBlocco -> BlockActivity.mostra(contesto, effetto.pacchetto)
                is Effetto.Tentativo -> statistiche.aggiungiTentativo(effetto.pacchetto, effetto.ora, zona)
                is Effetto.Entrata -> statistiche.aggiungiEntrata(effetto.pacchetto, effetto.ora, zona)
                is Effetto.Tempo -> statistiche.aggiungiTempo(effetto.pacchetto, effetto.inizio, effetto.fine, zona)
                is Effetto.SalvaSessione -> archivioSessione.salva(effetto.sessione)
            }
        }
        // Se c'è un'uscita da confermare, ricontrolliamo appena scade la grazia.
        gestore.removeCallbacks(controlloScadenze)
        tracciatore.uscitaInSospeso?.let { uscita ->
            val attesa = uscita + TracciatoreSessione.GRAZIA_MS - ora()
            gestore.postDelayed(controlloScadenze, attesa.coerceAtLeast(0L) + 50L)
        }
    }

    private fun annota(effetto: Effetto) {
        val testo = when (effetto) {
            is Effetto.MostraBlocco -> "→ blocco ${effetto.pacchetto}"
            is Effetto.Tentativo -> "→ +1 tentativo ${effetto.pacchetto}"
            is Effetto.Entrata -> "→ +1 entrata ${effetto.pacchetto}"
            is Effetto.Tempo -> "→ tempo ${effetto.pacchetto}: ${(effetto.fine - effetto.inizio) / 1000} s"
            is Effetto.SalvaSessione ->
                "→ sessione: " + (effetto.sessione?.let {
                    it.pacchetto + if (it.inizioSegmento == null) " (in pausa)" else ""
                } ?: "chiusa")
        }
        Diagnostica.annota(testo)
    }
}
