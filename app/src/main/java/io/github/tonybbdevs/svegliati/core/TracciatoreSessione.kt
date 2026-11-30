// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

/**
 * Logica a "sessione" di Svegliati, in Kotlin puro: riceve gli avvenimenti (app in
 * primo piano, "Entra lo stesso", schermo spento/acceso) e restituisce la lista degli
 * [Effetto] da eseguire (mostrare il blocco, contare, salvare). Non tocca né Android
 * né il disco, quindi si può testare con JUnit.
 *
 * Regole:
 * - App bloccata in primo piano senza sessione aperta → blocco + un tentativo.
 *   Se il blocco per quell'app è già in corso (eventi ripetuti, ritorno all'app dal
 *   blocco senza passare da altre app) il blocco si rimostra ma NON si conta di nuovo.
 * - "Entra lo stesso" → entrata + sessione aperta: navigare dentro l'app non riblocca
 *   e non conta tentativi.
 * - Passaggio a un'altra app (Home compresa) → la sessione si chiude e il suo tempo
 *   viene registrato. Se l'app di destinazione NON è bloccata, la chiusura viene
 *   confermata solo se l'app della sessione non torna entro [GRAZIA_MS]: durante le
 *   animazioni (es. chiusura dello schermo di blocco) il launcher può mandare eventi
 *   "di passaggio" che altrimenti chiuderebbero la sessione appena aperta.
 * - Allo stesso modo, se il blocco viene lasciato e ripreso entro [GRAZIA_MS] è lo
 *   stesso tentativo e non si conta di nuovo.
 * - Schermo spento → il tempo va in pausa. Alla riaccensione riprende; ma se lo schermo
 *   è rimasto spento almeno [sogliaSchermoSpentoMs], la sessione si chiude e, se l'app
 *   è ancora in primo piano, ricompare il blocco.
 */
class TracciatoreSessione(
    private val sogliaSchermoSpentoMs: Long = SOGLIA_SCHERMO_SPENTO_MS
) {

    /**
     * Sessione aperta dopo "Entra lo stesso". È ciò che viene salvato su disco, così se
     * il processo viene ucciso non si perde tutto.
     * @property inizioSegmento inizio del tratto di utilizzo in corso; null = in pausa (schermo spento)
     * @property spentoDa istante in cui lo schermo si è spento, se in pausa
     * @property ultimoEvento ultimo istante in cui sappiamo che l'app era in uso
     */
    data class SessioneAperta(
        val pacchetto: String,
        val inizioSegmento: Long?,
        val spentoDa: Long?,
        val ultimoEvento: Long
    )

    sealed interface Effetto {
        data class MostraBlocco(val pacchetto: String) : Effetto
        data class Tentativo(val pacchetto: String, val ora: Long) : Effetto
        data class Entrata(val pacchetto: String, val ora: Long) : Effetto
        data class Tempo(val pacchetto: String, val inizio: Long, val fine: Long) : Effetto
        /** Salva su disco lo stato della sessione (null = nessuna sessione aperta). */
        data class SalvaSessione(val sessione: SessioneAperta?) : Effetto
    }

    var sessione: SessioneAperta? = null
        private set

    /** App per cui il blocco è già stato contato e non ancora superato o abbandonato. */
    private var bloccoInCorsoPer: String? = null

    /** Ultima app (non ignorata) vista in primo piano. */
    private var ultimoInPrimoPiano: String? = null

    /** True se la sessione arriva dal disco e non sappiamo ancora se l'app è in primo piano. */
    private var daVerificare = false

    /** Istante in cui la sessione è stata lasciata per un'app non bloccata (uscita da confermare). */
    var uscitaInSospeso: Long? = null
        private set

    /** Istante in cui si è passati ad altro mentre il blocco era in corso. */
    private var bloccoLasciatoAlle: Long? = null

    /**
     * Ripristina una sessione salvata (es. dopo che il processo è stato ucciso).
     * Se il primo evento è la stessa app la sessione continua; altrimenti si chiude
     * all'ultimo istante noto, così non contiamo tempo che non conosciamo.
     */
    fun ripristina(salvata: SessioneAperta?) {
        sessione = salvata
        daVerificare = salvata != null
    }

    /** Un'app non ignorata è arrivata in primo piano. */
    fun appInPrimoPiano(pacchetto: String, bloccata: Boolean, ora: Long): List<Effetto> {
        val effetti = ArrayList<Effetto>()
        confermaUscitaSeScaduta(ora, effetti)
        ultimoInPrimoPiano = pacchetto
        val aperta = sessione
        if (aperta != null) {
            if (aperta.pacchetto == pacchetto) {
                // Navigazione dentro l'app già sbloccata (o ritorno entro la grazia):
                // niente blocco, niente tentativo, l'uscita apparente viene annullata.
                uscitaInSospeso = null
                daVerificare = false
                if (aperta.inizioSegmento != null && ora - aperta.ultimoEvento >= BATTITO_MS) {
                    salva(aperta.copy(ultimoEvento = ora), effetti)
                }
                return effetti
            }
            when {
                daVerificare -> chiudiSessione(aperta.ultimoEvento, effetti)
                !bloccata -> {
                    // Uscita verso un'app non bloccata: la confermeremo se l'app non torna.
                    if (uscitaInSospeso == null) uscitaInSospeso = ora
                    return effetti
                }
                // Passaggio diretto a un'altra app bloccata: chiusura immediata.
                else -> chiudiSessione(uscitaInSospeso ?: ora, effetti)
            }
        }
        daVerificare = false

        if (!bloccata) {
            if (bloccoInCorsoPer != null && bloccoLasciatoAlle == null) bloccoLasciatoAlle = ora
            return effetti
        }
        val lasciato = bloccoLasciatoAlle
        val stessoTentativo = bloccoInCorsoPer == pacchetto &&
            (lasciato == null || ora - lasciato < GRAZIA_MS)
        if (!stessoTentativo) effetti.add(Effetto.Tentativo(pacchetto, ora))
        bloccoInCorsoPer = pacchetto
        bloccoLasciatoAlle = null
        effetti.add(Effetto.MostraBlocco(pacchetto))
        return effetti
    }

    /**
     * Da chiamare quando scade la grazia di un'uscita in sospeso ([uscitaInSospeso] +
     * [GRAZIA_MS]): se l'app della sessione non è tornata, la sessione si chiude
     * all'istante in cui era stata lasciata.
     */
    fun controllaScadenze(ora: Long): List<Effetto> {
        val effetti = ArrayList<Effetto>()
        confermaUscitaSeScaduta(ora, effetti)
        return effetti
    }

    private fun confermaUscitaSeScaduta(ora: Long, effetti: MutableList<Effetto>) {
        val uscita = uscitaInSospeso ?: return
        if (ora - uscita >= GRAZIA_MS) chiudiSessione(uscita, effetti)
    }

    /** L'utente ha premuto "Entra lo stesso". */
    fun entrata(pacchetto: String, ora: Long, schermoAcceso: Boolean = true): List<Effetto> {
        val effetti = ArrayList<Effetto>()
        sessione?.let { if (it.pacchetto != pacchetto) chiudiSessione(uscitaInSospeso ?: ora, effetti) }
        uscitaInSospeso = null
        bloccoInCorsoPer = null
        bloccoLasciatoAlle = null
        ultimoInPrimoPiano = pacchetto
        daVerificare = false
        effetti.add(Effetto.Entrata(pacchetto, ora))
        salva(
            SessioneAperta(
                pacchetto = pacchetto,
                inizioSegmento = if (schermoAcceso) ora else null,
                spentoDa = if (schermoAcceso) null else ora,
                ultimoEvento = ora
            ),
            effetti
        )
        return effetti
    }

    /** Lo schermo si è spento: il tempo di utilizzo va in pausa. */
    fun schermoSpento(ora: Long): List<Effetto> {
        val effetti = ArrayList<Effetto>()
        // Se l'utente aveva già lasciato l'app, la sessione finisce lì.
        uscitaInSospeso?.let { chiudiSessione(it, effetti) }
        val aperta = sessione ?: return effetti
        if (daVerificare) {
            // Sessione arrivata dal disco e mai confermata da un evento: non sappiamo se
            // l'app è ancora in uso, quindi si chiude all'ultimo istante noto.
            daVerificare = false
            chiudiSessione(aperta.ultimoEvento, effetti)
            return effetti
        }
        if (aperta.inizioSegmento == null) return effetti
        aggiungiTempo(aperta.pacchetto, aperta.inizioSegmento, ora, effetti)
        salva(aperta.copy(inizioSegmento = null, spentoDa = ora, ultimoEvento = ora), effetti)
        return effetti
    }

    /**
     * L'utente è di nuovo davanti al telefono (sbloccato, o schermo acceso senza blocco
     * schermo). [bloccata] dice se un'app è attualmente da bloccare.
     */
    fun utentePresente(ora: Long, bloccata: (String) -> Boolean): List<Effetto> {
        val effetti = ArrayList<Effetto>()
        val aperta = sessione ?: return effetti
        if (aperta.inizioSegmento != null) return effetti // già in corso (doppia notifica)
        val spento = aperta.spentoDa ?: ora
        if (ora - spento < sogliaSchermoSpentoMs) {
            salva(aperta.copy(inizioSegmento = ora, spentoDa = null, ultimoEvento = ora), effetti)
            return effetti
        }
        // Schermo spento a lungo: la sessione è finita.
        salva(null, effetti)
        daVerificare = false
        val pacchetto = aperta.pacchetto
        if (ultimoInPrimoPiano == pacchetto && bloccata(pacchetto)) {
            effetti.add(Effetto.Tentativo(pacchetto, ora))
            effetti.add(Effetto.MostraBlocco(pacchetto))
            bloccoInCorsoPer = pacchetto
        }
        return effetti
    }

    /** Il servizio si sta fermando (disattivato dall'utente): chiudiamo tutto. */
    fun chiudiTutto(ora: Long): List<Effetto> {
        val effetti = ArrayList<Effetto>()
        val aperta = sessione
        if (aperta != null) {
            chiudiSessione(if (daVerificare) aperta.ultimoEvento else uscitaInSospeso ?: ora, effetti)
        }
        bloccoInCorsoPer = null
        bloccoLasciatoAlle = null
        ultimoInPrimoPiano = null
        daVerificare = false
        return effetti
    }

    private fun chiudiSessione(fine: Long, effetti: MutableList<Effetto>) {
        uscitaInSospeso = null
        val aperta = sessione ?: return
        aperta.inizioSegmento?.let { aggiungiTempo(aperta.pacchetto, it, fine, effetti) }
        salva(null, effetti)
    }

    private fun aggiungiTempo(pacchetto: String, inizio: Long, fine: Long, effetti: MutableList<Effetto>) {
        // Se l'orologio è stato spostato indietro l'intervallo può essere negativo: lo ignoriamo.
        if (fine > inizio) effetti.add(Effetto.Tempo(pacchetto, inizio, fine))
    }

    private fun salva(nuova: SessioneAperta?, effetti: MutableList<Effetto>) {
        sessione = nuova
        effetti.add(Effetto.SalvaSessione(nuova))
    }

    companion object {
        /** Schermo spento più a lungo di così → la sessione si chiude. */
        const val SOGLIA_SCHERMO_SPENTO_MS = 5L * 60L * 1000L

        /**
         * Ogni quanto aggiornare su disco "ultimoEvento" mentre si naviga nell'app.
         * È solo una stima di sicurezza per quando il processo viene ucciso: il tempo vero
         * si somma alla chiusura della sessione, non a ogni evento.
         */
        const val BATTITO_MS = 60L * 1000L

        /**
         * Margine per gli eventi "di passaggio" durante le animazioni. Conseguenza voluta:
         * chi esce e rientra nella stessa app entro 2 secondi resta nella stessa sessione.
         */
        const val GRAZIA_MS = 2_000L
    }
}
