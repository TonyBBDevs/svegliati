// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import io.github.tonybbdevs.svegliati.Motore
import io.github.tonybbdevs.svegliati.R

/**
 * Schermata di consenso ("prominent disclosure" richiesta da Google Play per chi usa
 * l'API Accessibilità). Compare ogni volta che il servizio non è attivo e l'utente
 * preme "Attiva", PRIMA delle impostazioni Accessibilità.
 *
 * - "Accetto" è l'unica azione che porta alle impostazioni; il consenso viene salvato.
 * - "No, grazie", Indietro o uscire in altro modo NON valgono come consenso.
 */
class ConsensoActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Motore.avvia(this)
        setContentView(R.layout.activity_consenso)
        // Titolo della finestra: TalkBack lo annuncia all'apertura.
        setTitle(R.string.consenso_titolo)
        Finestra.bordoABordo(this, findViewById(R.id.radice))

        findViewById<View>(R.id.accetto).setOnClickListener { accetta() }
        findViewById<View>(R.id.no_grazie).setOnClickListener { finish() }
        // Indietro: comportamento predefinito (chiude senza consenso).
    }

    private fun accetta() {
        Motore.impostazioni.registraConsenso(System.currentTimeMillis())
        appenaAccettato = true
        // Apre Accessibilità con la voce di Svegliati evidenziata (dove il telefono lo supporta).
        if (!ImpostazioniAccessibilita.apri(this)) {
            Toast.makeText(this, R.string.errore_impostazioni_non_trovate, Toast.LENGTH_LONG).show()
        }
        finish()
    }

    companion object {
        /**
         * True dopo "Accetto", finché la schermata principale non lo legge con
         * [consumaAppenaAccettato]. Solo in memoria: serve a capire se l'utente torna
         * dalle impostazioni Accessibilità senza essere riuscito ad attivare il servizio.
         */
        private var appenaAccettato = false

        fun consumaAppenaAccettato(): Boolean = appenaAccettato.also { appenaAccettato = false }

        fun apri(context: Context) {
            context.startActivity(Intent(context, ConsensoActivity::class.java))
        }
    }
}
