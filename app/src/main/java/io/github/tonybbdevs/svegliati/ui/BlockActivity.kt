// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import io.github.tonybbdevs.svegliati.Diagnostica
import io.github.tonybbdevs.svegliati.Motore
import io.github.tonybbdevs.svegliati.R
import io.github.tonybbdevs.svegliati.core.Conteggi
import io.github.tonybbdevs.svegliati.core.ImpostazioniApp
import io.github.tonybbdevs.svegliati.core.Timer
import java.util.Locale

/**
 * Schermo di blocco: nero, a schermo intero, con un countdown senza pulsanti.
 * A zero compaiono "ESCI" (porta alla Home) ed "Entra lo stesso" (chiude il blocco
 * e apre la sessione per quell'app). Il tasto/gesto Indietro equivale sempre a ESCI.
 *
 * Il countdown avanza solo mentre lo schermo di blocco è visibile: spegnere lo schermo
 * o passare ad altro lo mette in pausa, così non si può "aspettare altrove".
 *
 * Il tentativo viene contato dal servizio (vedi TracciatoreSessione) prima di aprire
 * questa schermata; qui si registra solo l'entrata.
 */
class BlockActivity : Activity() {

    /** App che ha causato il blocco; null = prova con le impostazioni predefinite. */
    private var pacchetto: String? = null

    /** Modalità prova: non conta nulla, non apre sessioni, ESCI torna a Svegliati. */
    private var prova = false

    /** Millisecondi di countdown ancora da attendere (aggiornato quando va in pausa). */
    private var rimanenteMs = 0L

    /** Istante (elapsedRealtime) in cui finisce il countdown; 0 = in pausa. */
    private var fineMs = 0L

    /** Durata intera del countdown, per l'anello (che parte pieno). */
    private var totaleMs = 1L

    /** True tra onStart e onStop. */
    private var visibile = false

    private val handler = Handler(Looper.getMainLooper())
    private val tick = Runnable { aggiornaCountdown() }

    /** Callback del back predittivo (Android 13+); tipizzato Any per non rompere le API più vecchie. */
    private var callbackIndietro: Any? = null

    private lateinit var titolo: TextView
    private lateinit var frase: TextView
    private lateinit var countdown: TextView
    private lateinit var contenitoreCountdown: View
    private lateinit var anello: AnelloCountdown
    private lateinit var prossimaVolta: TextView
    private lateinit var pulsanti: View
    private lateinit var etichettaProva: View
    private lateinit var statOggi: TextView
    private lateinit var statResistito: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Motore.avvia(this)
        setContentView(R.layout.activity_block)

        titolo = findViewById(R.id.titolo)
        frase = findViewById(R.id.frase)
        countdown = findViewById(R.id.countdown)
        contenitoreCountdown = findViewById(R.id.contenitore_countdown)
        anello = findViewById(R.id.anello)
        prossimaVolta = findViewById(R.id.prossima_volta)
        pulsanti = findViewById(R.id.pulsanti)
        etichettaProva = findViewById(R.id.etichetta_prova)
        statOggi = findViewById(R.id.stat_oggi)
        statResistito = findViewById(R.id.stat_resistito)
        findViewById<View>(R.id.esci).setOnClickListener { esci() }
        findViewById<View>(R.id.entra).setOnClickListener { entra() }

        Finestra.schermoIntero(this)
        Finestra.marginiSchermoIntero(findViewById(R.id.radice))
        registraIndietro()

        if (savedInstanceState != null) {
            // Ricreata (es. rotazione): riprendiamo da dove eravamo.
            pacchetto = savedInstanceState.getString(STATO_PACCHETTO)
            prova = savedInstanceState.getBoolean(STATO_PROVA)
            rimanenteMs = savedInstanceState.getLong(STATO_RIMANENTE)
            totaleMs = savedInstanceState.getLong(STATO_TOTALE, rimanenteMs).coerceAtLeast(1L)
        } else {
            nuovoTentativo(intent)
        }
        aggiornaTesti()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Ogni nuova richiesta riparte da capo. NON saltiamo le richieste "doppie" per la
        // stessa app: con il gesto di cambio rapido l'evento dell'app arriva prima di
        // onStop e un controllo del genere lascerebbe aperta l'app senza blocco.
        // (Il tentativo, invece, il servizio non lo conta due volte.)
        nuovoTentativo(intent)
        aggiornaTesti()
        if (visibile) avviaCountdown()
    }

    private fun nuovoTentativo(intent: Intent) {
        pacchetto = intent.getStringExtra(EXTRA_PACCHETTO)
        prova = intent.getBooleanExtra(EXTRA_PROVA, false) || pacchetto == null
        val imp = impostazioniCorrenti()
        val entrateOggi = pacchetto?.let { Motore.oggi(it).entrate } ?: 0
        rimanenteMs = Timer.durataSecondi(imp.durataBaseSecondi, imp.aumento, entrateOggi) * 1000L
        totaleMs = rimanenteMs.coerceAtLeast(1L)
        fineMs = 0L
        Diagnostica.annota(
            "blocco: ${pacchetto ?: "prova"}${if (prova) " (prova)" else ""}, " +
                "countdown ${rimanenteMs / 1000} s, entrate oggi $entrateOggi"
        )
    }

    private fun impostazioniCorrenti(): ImpostazioniApp =
        pacchetto?.let { Motore.impostazioni.impostazioni(it) } ?: Motore.impostazioni.predefinite()

    private fun aggiornaTesti() {
        val imp = impostazioniCorrenti()
        // Campo vuoto → testo predefinito (preset Gentile).
        titolo.text = imp.titolo.ifBlank { getString(R.string.preset_gentile_titolo) }
        frase.text = imp.frase.ifBlank { getString(R.string.preset_gentile_frase) }
        etichettaProva.visibility = if (prova) View.VISIBLE else View.GONE

        // Titolo della finestra: TalkBack lo annuncia appena compare lo schermo di blocco
        // (anche dopo una rotazione, perché totaleMs viene ripristinato).
        val durataIntera = (totaleMs / 1000L).toInt()
        title = getString(
            R.string.blocco_titolo_finestra,
            resources.getQuantityString(R.plurals.durata_secondi, durataIntera, durataIntera)
        )

        // "Se entri, la prossima volta aspetterai N secondi": solo se il timer cresce davvero.
        val entrateOggi = pacchetto?.let { Motore.oggi(it).entrate } ?: 0
        val adesso = Timer.durataSecondi(imp.durataBaseSecondi, imp.aumento, entrateOggi)
        val dopo = Timer.durataSecondi(imp.durataBaseSecondi, imp.aumento, entrateOggi + 1)
        prossimaVolta.visibility = if (dopo > adesso) View.VISIBLE else View.GONE
        prossimaVolta.text = getString(
            R.string.blocco_prossima_volta,
            resources.getQuantityString(R.plurals.durata_secondi, dopo, dopo)
        )

        val app = pacchetto
        if (app == null) {
            statOggi.visibility = View.GONE
            statResistito.visibility = View.GONE
            return
        }
        val oggi = Motore.oggi(app)
        statOggi.visibility = View.VISIBLE
        statOggi.text = TestiStatistiche.rigaOggi(this, oggi)
        val resistito = TestiStatistiche.rigaResistito(
            this,
            Conteggi.rinunceMostrate(oggi, tentativoInCorso = !prova)
        )
        statResistito.visibility = if (resistito == null) View.GONE else View.VISIBLE
        statResistito.text = resistito
    }

    override fun onStart() {
        super.onStart()
        visibile = true
        avviaCountdown()
    }

    override fun onStop() {
        Diagnostica.annota("blocco: nascosto (countdown rimasto ${msRimanentiOra() / 1000} s)")
        visibile = false
        mettiInPausa()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Sotto Android 11 i flag immersivi si perdono quando compare un dialogo: li riapplichiamo.
        if (hasFocus) Finestra.schermoIntero(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATO_PACCHETTO, pacchetto)
        outState.putBoolean(STATO_PROVA, prova)
        outState.putLong(STATO_RIMANENTE, msRimanentiOra())
        outState.putLong(STATO_TOTALE, totaleMs)
    }

    // --- Countdown -------------------------------------------------------------------

    private fun avviaCountdown() {
        handler.removeCallbacks(tick)
        if (rimanenteMs <= 0L) {
            // Già finito (es. dopo una rotazione): niente vibrazione, i pulsanti c'erano già.
            mostraPulsanti(vibra = false)
            return
        }
        fineMs = SystemClock.elapsedRealtime() + rimanenteMs
        anello.avvia(fineMs, totaleMs)
        contenitoreCountdown.visibility = View.VISIBLE
        pulsanti.visibility = View.GONE
        aggiornaCountdown()
    }

    private fun mettiInPausa() {
        rimanenteMs = msRimanentiOra()
        fineMs = 0L
        handler.removeCallbacks(tick)
        anello.ferma(rimanenteMs, totaleMs)
    }

    private fun msRimanentiOra(): Long =
        if (fineMs == 0L) rimanenteMs
        else (fineMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)

    private fun aggiornaCountdown() {
        val rimanente = msRimanentiOra()
        if (rimanente <= 0L) {
            rimanenteMs = 0L
            fineMs = 0L
            mostraPulsanti(vibra = true)
            return
        }
        // Arrotondato per eccesso: mostra 10, 9, ... 1, poi i pulsanti.
        val secondi = (rimanente + 999L) / 1000L
        countdown.text = String.format(Locale.getDefault(), "%d", secondi)
        // TalkBack: "8 secondi rimasti" invece del solo numero (letto quando lo si tocca,
        // non a ogni secondo: sarebbe troppo insistente).
        val n = secondi.toInt()
        countdown.contentDescription = resources.getQuantityString(R.plurals.blocco_secondi_rimasti, n, n)
        anello.aggiornaSecondo()
        // Prossimo aggiornamento esattamente al cambio di secondo.
        val attesa = rimanente - (secondi - 1L) * 1000L
        handler.postDelayed(tick, attesa.coerceAtLeast(16L))
    }

    /**
     * Fine del countdown: compaiono ESCI ed "Entra lo stesso".
     * [vibra]: piccola vibrazione per chi nel frattempo ha distolto lo sguardo. Usiamo
     * performHapticFeedback, che NON richiede il permesso VIBRATE e rispetta
     * l'impostazione di sistema "vibrazione al tocco".
     */
    private fun mostraPulsanti(vibra: Boolean) {
        val giaVisibili = pulsanti.visibility == View.VISIBLE
        if (!giaVisibili) Diagnostica.annota("blocco: pulsanti visibili")
        contenitoreCountdown.visibility = View.GONE
        pulsanti.visibility = View.VISIBLE
        if (vibra && !giaVisibili) {
            val effetto = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            pulsanti.performHapticFeedback(effetto)
        }
    }

    // --- Azioni ----------------------------------------------------------------------

    /** ESCI: porta alla Home. La sessione resta chiusa: è una rinuncia. */
    private fun esci() {
        Diagnostica.annota("blocco: ESCI")
        if (!prova) {
            val home = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(home)
        }
        // In prova si torna semplicemente a Svegliati.
        finish()
    }

    /** Entra lo stesso: conta l'entrata, apre la sessione e chiude il blocco, rivelando l'app sotto. */
    private fun entra() {
        val app = pacchetto
        Diagnostica.annota("blocco: Entra lo stesso (${app ?: "nessuna app"}${if (prova) ", prova" else ""})")
        if (!prova && app != null) Motore.entrata(app)
        finish()
    }

    /**
     * Indietro = ESCI.
     * Android 13+: con il back predittivo (sempre attivo con targetSdk 36) onBackPressed
     * non viene più chiamato, quindi registriamo un OnBackInvokedCallback.
     * Android 8-12: resta onBackPressed() qui sotto.
     */
    private fun registraIndietro() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback {
                Diagnostica.annota("blocco: Indietro")
                esci()
            }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback
            )
            callbackIndietro = callback
        }
    }

    // Lint suggerisce AndroidX, che non usiamo: qui serve solo per Android 8-12.
    @SuppressLint("GestureBackNavigation")
    @Deprecated("Usato solo sotto Android 13; sopra c'è OnBackInvokedCallback.")
    override fun onBackPressed() {
        Diagnostica.annota("blocco: Indietro")
        esci()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (callbackIndietro as? OnBackInvokedCallback)?.let {
                onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it)
            }
        }
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_PACCHETTO = "io.github.tonybbdevs.svegliati.extra.PACCHETTO"
        private const val EXTRA_PROVA = "io.github.tonybbdevs.svegliati.extra.PROVA"
        private const val STATO_PACCHETTO = "pacchetto"
        private const val STATO_PROVA = "prova"
        private const val STATO_RIMANENTE = "rimanente"
        private const val STATO_TOTALE = "totale"

        /**
         * Mostra lo schermo di blocco vero (chiamato dal servizio).
         * FLAG_ACTIVITY_NEW_TASK è obbligatorio perché la chiamata non arriva da un'Activity.
         * Un AccessibilityService attivo può aprire Activity anche dallo sfondo.
         */
        fun mostra(context: Context, pacchetto: String) {
            context.startActivity(intento(context, pacchetto, prova = false))
        }

        /**
         * Prova: con [pacchetto] usa le impostazioni di quell'app (e ne mostra i contatori),
         * con null le impostazioni predefinite. Non conta nulla.
         */
        fun prova(context: Context, pacchetto: String?) {
            context.startActivity(intento(context, pacchetto, prova = true))
        }

        private fun intento(context: Context, pacchetto: String?, prova: Boolean) =
            Intent(context, BlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_PACCHETTO, pacchetto)
                .putExtra(EXTRA_PROVA, prova)
    }
}
