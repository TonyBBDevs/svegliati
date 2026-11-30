// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import io.github.tonybbdevs.svegliati.Motore
import io.github.tonybbdevs.svegliati.R
import io.github.tonybbdevs.svegliati.core.AumentoTimer
import io.github.tonybbdevs.svegliati.core.ImpostazioniApp
import io.github.tonybbdevs.svegliati.core.Timer
import java.util.Locale

/**
 * Impostazioni di blocco di una singola app (extra con il pacchetto) oppure, senza
 * pacchetto, le impostazioni predefinite usate per ogni app aggiunta.
 *
 * Si salva da sola quando si esce dalla schermata (onPause) e prima di "Prova".
 */
class ImpostazioniAppActivity : Activity() {

    /** null = impostazioni predefinite. */
    private var pacchetto: String? = null

    private lateinit var campoTitolo: EditText
    private lateinit var campoFrase: EditText
    private lateinit var durata: SeekBar
    private lateinit var etichettaDurata: TextView
    private lateinit var aumento: RadioGroup
    private lateinit var attivo: Switch
    private lateinit var prossimoBlocco: TextView
    private lateinit var esempioAumento: TextView
    private lateinit var anteprimaTitolo: TextView
    private lateinit var anteprimaFrase: TextView
    private lateinit var anteprimaCountdown: TextView

    /** False dopo "Rimuovi app": onPause non deve risalvarla. */
    private var salvaInUscita = true

    /**
     * Durata salvata. Il cursore va a scatti di 5 s: una durata salvata prima (es. 12 s)
     * resta tale finché l'utente non sposta il cursore, solo allora diventa uno scatto.
     */
    private var durataOriginale = Timer.BASE_PREDEFINITA_SECONDI
    private var cursoreToccato = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Motore.avvia(this)
        setContentView(R.layout.activity_impostazioni_app)
        Finestra.bordoABordo(this, findViewById(R.id.radice))

        pacchetto = intent.getStringExtra(EXTRA_PACCHETTO)
        val app = pacchetto
        val iniziali = if (app == null) {
            Motore.impostazioni.predefinite()
        } else {
            // L'app potrebbe essere stata rimossa nel frattempo.
            Motore.impostazioni.impostazioni(app) ?: run {
                salvaInUscita = false
                finish()
                return
            }
        }

        campoTitolo = findViewById(R.id.campo_titolo)
        campoFrase = findViewById(R.id.campo_frase)
        durata = findViewById(R.id.durata)
        etichettaDurata = findViewById(R.id.etichetta_durata)
        aumento = findViewById(R.id.aumento)
        attivo = findViewById(R.id.attivo)
        prossimoBlocco = findViewById(R.id.prossimo_blocco)
        esempioAumento = findViewById(R.id.esempio_aumento)
        anteprimaTitolo = findViewById(R.id.anteprima_titolo)
        anteprimaFrase = findViewById(R.id.anteprima_frase)
        anteprimaCountdown = findViewById(R.id.anteprima_countdown)
        // Dopo una rotazione onPause ha già salvato: l'archivio ha il valore giusto.
        durataOriginale = iniziali.durataBaseSecondi

        preparaIntestazione(app)

        // Suggerimento nei campi = testo usato se restano vuoti.
        campoTitolo.hint = getString(R.string.preset_gentile_titolo)
        campoFrase.hint = getString(R.string.preset_gentile_frase)

        // Durante la ricreazione (rotazione) Android ripristina da solo i valori dei campi.
        if (savedInstanceState == null) mostra(iniziali)
        aggiornaTimer()

        findViewById<View>(R.id.preset_gentile).setOnClickListener {
            campoTitolo.setText(R.string.preset_gentile_titolo)
            campoFrase.setText(R.string.preset_gentile_frase)
        }
        findViewById<View>(R.id.preset_brutale).setOnClickListener {
            campoTitolo.setText(R.string.preset_brutale_titolo)
            campoFrase.setText(R.string.preset_brutale_frase)
        }
        durata.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) cursoreToccato = true
                aggiornaTimer()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })
        aumento.setOnCheckedChangeListener { _, _ -> aggiornaTimer() }
        // L'anteprima segue i testi mentre si scrive (anche quando li cambiano i preset).
        val aggiornaTesti = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = aggiornaAnteprima()
        }
        campoTitolo.addTextChangedListener(aggiornaTesti)
        campoFrase.addTextChangedListener(aggiornaTesti)
        aggiornaAnteprima()

        findViewById<View>(R.id.anteprima).setOnClickListener { prova() }
        findViewById<View>(R.id.prova).setOnClickListener { prova() }
        findViewById<View>(R.id.rimuovi).setOnClickListener { chiediRimozione() }
    }

    private fun preparaIntestazione(app: String?) {
        val titolo = findViewById<TextView>(R.id.titolo_schermata)
        val sottotitolo = findViewById<TextView>(R.id.sottotitolo)
        val icona = findViewById<ImageView>(R.id.icona)
        // Titolo della finestra (annunciato da TalkBack) uguale al titolo della schermata.
        if (app == null) {
            titolo.setText(R.string.imp_titolo_predefinite)
            setTitle(R.string.imp_titolo_predefinite)
            sottotitolo.setText(R.string.imp_spiega_predefinite)
            icona.visibility = View.GONE
            attivo.visibility = View.GONE
            findViewById<View>(R.id.rimuovi).visibility = View.GONE
            prossimoBlocco.visibility = View.GONE
        } else {
            titolo.text = ElencoApp.nome(packageManager, app)
            title = titolo.text
            sottotitolo.text = TestiStatistiche.rigaOggi(this, Motore.oggi(app))
            try {
                icona.setImageDrawable(packageManager.getApplicationIcon(app))
            } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
                icona.visibility = View.GONE
            }
        }
    }

    private fun mostra(i: ImpostazioniApp) {
        campoTitolo.setText(i.titolo)
        campoFrase.setText(i.frase)
        durata.progress = Timer.scattoDaSecondi(i.durataBaseSecondi)
        aumento.check(
            if (i.aumento == AumentoTimer.MAI) R.id.aumento_mai else R.id.aumento_ogni_entrata
        )
        attivo.isChecked = i.attivo
    }

    private fun leggi(): ImpostazioniApp = ImpostazioniApp(
        titolo = campoTitolo.text.toString(),
        frase = campoFrase.text.toString(),
        durataBaseSecondi = durataCorrente(),
        aumento = aumentoScelto(),
        attivo = attivo.isChecked
    ).normalizzata()

    private fun aumentoScelto() =
        if (aumento.checkedRadioButtonId == R.id.aumento_mai) AumentoTimer.MAI else AumentoTimer.OGNI_ENTRATA

    /** Durata base scelta: quella salvata finché il cursore non viene spostato. */
    private fun durataCorrente(): Int =
        if (cursoreToccato) Timer.secondiDaScatto(durata.progress) else durataOriginale

    /** Durata del prossimo blocco: per un'app tiene conto delle entrate di oggi. */
    private fun prossimaDurata(): Int {
        val entrate = pacchetto?.let { Motore.oggi(it).entrate } ?: 0
        return Timer.durataSecondi(durataCorrente(), aumentoScelto(), entrate)
    }

    /**
     * Aggiorna "Durata base: N secondi", l'esempio "10 → 20 → 40 → 60 s",
     * "Oggi il prossimo blocco durerà …" e il countdown dell'anteprima.
     */
    private fun aggiornaTimer() {
        val base = durataCorrente()
        etichettaDurata.text = getString(R.string.imp_durata_base, secondi(base))
        // TalkBack: il cursore va da 0 a 11 (scatti); facciamo leggere i secondi veri.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            durata.stateDescription = secondi(base)
        } else {
            durata.contentDescription = etichettaDurata.text
        }
        val scelta = aumentoScelto()
        val cresce = if (scelta == AumentoTimer.OGNI_ENTRATA) View.VISIBLE else View.GONE
        findViewById<View>(R.id.spiega_aumento).visibility = cresce
        esempioAumento.visibility = cresce
        esempioAumento.text = getString(
            R.string.imp_esempio_aumento,
            Timer.progressione(base, scelta).joinToString(getString(R.string.imp_esempio_separatore))
        )
        val prossimo = prossimaDurata()
        anteprimaCountdown.text = String.format(Locale.getDefault(), "%d", prossimo)
        if (pacchetto != null) prossimoBlocco.text = getString(R.string.imp_prossimo_blocco, secondi(prossimo))
    }

    /** Titolo e frase dell'anteprima: come sullo schermo di blocco, campo vuoto = Gentile. */
    private fun aggiornaAnteprima() {
        anteprimaTitolo.text = campoTitolo.text.toString().trim()
            .ifBlank { getString(R.string.preset_gentile_titolo) }
        anteprimaFrase.text = campoFrase.text.toString().trim()
            .ifBlank { getString(R.string.preset_gentile_frase) }
    }

    /** Salva e apre la prova a schermo intero con queste impostazioni. */
    private fun prova() {
        salva()
        BlockActivity.prova(this, pacchetto)
    }

    private fun secondi(n: Int) = resources.getQuantityString(R.plurals.durata_secondi, n, n)

    private fun salva() {
        val app = pacchetto
        val impostazioni = leggi()
        if (app == null) {
            Motore.impostazioni.salvaPredefinite(impostazioni)
        } else if (Motore.impostazioni.impostazioni(app) != null) {
            Motore.impostazioni.salva(app, impostazioni)
        }
    }

    override fun onPause() {
        super.onPause()
        if (salvaInUscita) salva()
    }

    private fun chiediRimozione() {
        val app = pacchetto ?: return
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.imp_rimuovi_conferma_titolo, ElencoApp.nome(packageManager, app)))
            .setMessage(R.string.imp_rimuovi_conferma_testo)
            .setPositiveButton(R.string.imp_rimuovi_si) { _, _ ->
                salvaInUscita = false
                Motore.impostazioni.rimuovi(app)
                finish()
            }
            .setNegativeButton(R.string.annulla, null)
            .show()
    }

    companion object {
        private const val EXTRA_PACCHETTO = "io.github.tonybbdevs.svegliati.extra.PACCHETTO"

        /** Apre le impostazioni di [pacchetto], o quelle predefinite se null. */
        fun apri(context: Context, pacchetto: String?) {
            context.startActivity(
                Intent(context, ImpostazioniAppActivity::class.java).putExtra(EXTRA_PACCHETTO, pacchetto)
            )
        }
    }
}
