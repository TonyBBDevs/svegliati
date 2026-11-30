// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import android.widget.Toast
import io.github.tonybbdevs.svegliati.R

/**
 * Schermata Informazioni: versione, privacy in breve, come cancellare i dati, licenza.
 * Tutto offline: l'app non ha il permesso Internet.
 * Commento via email (apre l'app di posta), codice sorgente (apre il browser) e copyright.
 */
class InfoActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_info)
        // Titolo della finestra: TalkBack lo annuncia quando si apre la schermata.
        setTitle(R.string.info_titolo)
        Finestra.bordoABordo(this, findViewById(R.id.radice))

        findViewById<TextView>(R.id.versione).text = getString(R.string.info_versione, versione())
        findViewById<View>(R.id.info_app).setOnClickListener {
            apri(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
                R.string.errore_impostazioni_non_trovate
            )
        }
        preparaCommento()
        // Le pagine le apre il browser: Svegliati non ha (e non chiede) il permesso Internet.
        findViewById<View>(R.id.apri_privacy).setOnClickListener {
            apri(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.info_url_privacy))), R.string.errore_nessun_browser)
        }
        findViewById<View>(R.id.apri_codice).setOnClickListener {
            apri(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.info_url_codice))), R.string.errore_nessun_browser)
        }
    }

    /**
     * "Manda un commento": prepara un messaggio e lo apre nell'app di posta dell'utente.
     * Svegliati non invia nulla: l'utente legge il testo, lo cambia e decide se inviarlo.
     * Finché info_email è vuota la sezione resta nascosta.
     */
    private fun preparaCommento() {
        val email = getString(R.string.info_email)
        if (email.isBlank()) {
            findViewById<View>(R.id.sezione_commento).visibility = View.GONE
            return
        }
        findViewById<TextView>(R.id.commento_spiega).text = getString(R.string.info_commento, email)
        findViewById<View>(R.id.manda_commento).setOnClickListener { mandaCommento(email) }
    }

    private fun mandaCommento(email: String) {
        val testo = getString(
            R.string.commento_testo, versione(), Build.VERSION.RELEASE, "${Build.MANUFACTURER} ${Build.MODEL}"
        )
        // Nei link mailto gli a capo si scrivono CR+LF; oggetto e testo vanno codificati.
        val uri = "mailto:" + Uri.encode(email, "@") +
            "?subject=" + Uri.encode(getString(R.string.commento_oggetto)) +
            "&body=" + Uri.encode(testo.replace("\n", "\r\n"))
        try {
            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(uri)))
        } catch (e: ActivityNotFoundException) {
            mostraIndirizzo(email)
        }
    }

    /** Nessuna app di posta: mostriamo l'indirizzo, così si può copiare e scrivere da altrove. */
    private fun mostraIndirizzo(email: String) {
        AlertDialog.Builder(this)
            .setTitle(R.string.commento_senza_posta_titolo)
            .setMessage(getString(R.string.commento_senza_posta, email))
            .setPositiveButton(R.string.commento_copia) { _, _ ->
                getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("Svegliati", email))
                // Da Android 13 la conferma della copia la mostra già il sistema.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    Toast.makeText(this, R.string.diagnostica_copiata, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.chiudi, null)
            .show()
    }

    private fun apri(intent: Intent, errore: Int) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, errore, Toast.LENGTH_LONG).show()
        }
    }

    /** versionName dal PackageManager (BuildConfig è disattivato di default da AGP 8). */
    private fun versione(): String = try {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
        info.versionName.orEmpty()
    } catch (e: PackageManager.NameNotFoundException) {
        ""
    }
}
