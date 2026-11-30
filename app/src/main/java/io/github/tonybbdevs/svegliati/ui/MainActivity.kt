// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import io.github.tonybbdevs.svegliati.Diagnostica
import io.github.tonybbdevs.svegliati.Motore
import io.github.tonybbdevs.svegliati.R
import io.github.tonybbdevs.svegliati.core.Conteggi
import io.github.tonybbdevs.svegliati.core.ImpostazioniApp
import io.github.tonybbdevs.svegliati.core.RiepilogoGiorno
import io.github.tonybbdevs.svegliati.service.BlockerService
import java.text.Collator
import java.util.Locale

/**
 * Schermata principale: scheda dello stato (con il primo avvio guidato se il servizio
 * non è attivo), riepilogo di oggi, lista delle app bloccate con i loro contatori e,
 * in fondo, la sezione "Altro".
 * Toccare un'app apre le sue impostazioni. "Attiva" passa SEMPRE prima dalla
 * schermata di consenso: è l'unico percorso verso le impostazioni Accessibilità.
 */
class MainActivity : Activity() {

    /** Una riga della lista. */
    private data class Voce(
        val pacchetto: String,
        val nome: String,
        val impostazioni: ImpostazioniApp,
        val oggi: RiepilogoGiorno,
        val installata: Boolean
    )

    private lateinit var icone: CaricatoreIcone
    private lateinit var schedaAttiva: View
    private lateinit var schedaNonAttiva: View
    private lateinit var schedaNonRisponde: View
    private lateinit var passoScegli: TextView
    private lateinit var schedaOggi: View
    private lateinit var oggiResistito: TextView
    private lateinit var oggiTempo: TextView
    private lateinit var nessunaApp: View

    /** Android 13+ e installata fuori dal Play Store: può comparire il blocco con restrizioni. */
    private var serveAiuto = false
    private val adattatore = Adattatore()

    /** Ricontrollo dello stato poco dopo onResume (vedi mostraStato). */
    private val gestore = Handler(Looper.getMainLooper())
    private val ricontrollaStato = Runnable { mostraStato(primoControllo = false) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Motore.avvia(this)
        setContentView(R.layout.activity_main)
        icone = CaricatoreIcone(this)

        val lista = findViewById<ListView>(R.id.lista)
        Finestra.bordoABordo(this, lista)
        val intestazione = layoutInflater.inflate(R.layout.main_intestazione, lista, false)
        val piede = layoutInflater.inflate(R.layout.main_piede, lista, false)
        lista.addHeaderView(intestazione, null, false)
        lista.addFooterView(piede, null, false)
        lista.adapter = adattatore
        lista.setOnItemClickListener { parent, _, posizione, _ ->
            // getItemAtPosition tiene conto dell'intestazione.
            (parent.getItemAtPosition(posizione) as? Voce)?.let {
                ImpostazioniAppActivity.apri(this, it.pacchetto)
            }
        }

        schedaAttiva = intestazione.findViewById(R.id.scheda_attiva)
        schedaNonAttiva = intestazione.findViewById(R.id.scheda_non_attiva)
        schedaNonRisponde = intestazione.findViewById(R.id.scheda_non_risponde)
        // Il servizio è già stato attivato (quindi il consenso c'è già): si va diretti
        // in Accessibilità per spegnerlo e riaccenderlo.
        intestazione.findViewById<View>(R.id.apri_accessibilita).setOnClickListener {
            if (!ImpostazioniAccessibilita.apri(this)) {
                Toast.makeText(this, R.string.errore_impostazioni_non_trovate, Toast.LENGTH_LONG).show()
            }
        }
        passoScegli = intestazione.findViewById(R.id.passo_scegli)
        schedaOggi = intestazione.findViewById(R.id.scheda_oggi)
        oggiResistito = intestazione.findViewById(R.id.oggi_resistito)
        oggiTempo = intestazione.findViewById(R.id.oggi_tempo)
        nessunaApp = piede.findViewById(R.id.nessuna_app)
        passoScegli.setOnClickListener { apriSceltaApp() }

        // Nascosto: tenere premuto il titolo apre la diagnostica.
        intestazione.findViewById<View>(R.id.titolo_app).setOnLongClickListener {
            mostraDiagnostica()
            true
        }
        intestazione.findViewById<View>(R.id.attiva).setOnClickListener {
            ConsensoActivity.apri(this)
        }
        piede.findViewById<View>(R.id.aggiungi_app).setOnClickListener { apriSceltaApp() }
        piede.findViewById<View>(R.id.informazioni).setOnClickListener {
            startActivity(Intent(this, InfoActivity::class.java))
        }
        piede.findViewById<View>(R.id.predefinite).setOnClickListener {
            ImpostazioniAppActivity.apri(this, null)
        }
        piede.findViewById<View>(R.id.prova_blocco).setOnClickListener {
            BlockActivity.prova(this, null)
        }
        // "Impostazioni con restrizioni" esistono solo da Android 13: in "Altro" l'aiuto resta
        // sempre disponibile; nella scheda rossa solo per chi non ha installato da Play.
        val aiuto = piede.findViewById<View>(R.id.aiuto_restrizioni)
        aiuto.visibility = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) View.VISIBLE else View.GONE
        aiuto.setOnClickListener { mostraAiutoRestrizioni() }
        serveAiuto = Installazione.serveAiutoRestrizioni(this)
        val link = intestazione.findViewById<View>(R.id.link_restrizioni)
        link.visibility = if (serveAiuto) View.VISIBLE else View.GONE
        link.setOnClickListener { mostraAiutoRestrizioni() }
    }

    override fun onResume() {
        super.onResume()
        // Contatori e lista possono essere cambiati mentre eravamo altrove.
        val attivo = mostraStato(primoControllo = true)
        // Di ritorno da Accessibilità dopo "Accetto" ma ancora non attivo: per chi ha
        // installato fuori da Play è quasi sempre il blocco con restrizioni, quindi
        // mostriamo subito l'aiuto invece di lasciarlo nascosto in "Altro".
        if (ConsensoActivity.consumaAppenaAccettato() && !attivo && serveAiuto) mostraAiutoRestrizioni()
        val voci = aggiornaLista()

        // Primo avvio guidato: il passo 1 dice quante app sono già scelte.
        val scelte = voci.size
        passoScegli.text = if (scelte == 0) getString(R.string.main_passo_scegli)
        else resources.getQuantityString(R.plurals.main_passo_scelte, scelte, scelte)

        // Riepilogo di oggi: solo se c'è almeno un'app in lista.
        schedaOggi.visibility = if (voci.isEmpty()) View.GONE else View.VISIBLE
        val totale = Conteggi.totale(voci.map { it.oggi })
        val volte = resources.getQuantityString(R.plurals.main_oggi_volte, totale.rinunce, totale.rinunce)
        oggiResistito.text = volte
        oggiTempo.text = TestiStatistiche.minuti(this, totale.secondi)
        schedaOggi.contentDescription = getString(
            R.string.main_oggi_descrizione, volte, TestiStatistiche.minutiPerEsteso(this, totale.secondi)
        )
    }

    override fun onPause() {
        gestore.removeCallbacks(ricontrollaStato)
        super.onPause()
    }

    /**
     * Mostra una delle tre schede di stato e restituisce true se il servizio è acceso nelle
     * impostazioni:
     * - spento → rossa (primo avvio guidato);
     * - acceso e collegato → verde;
     * - acceso ma NON collegato → arancione "non risponde" (es. dopo un crash).
     * Appena acceso, Android impiega un attimo a collegare il servizio: per non far
     * lampeggiare l'arancione, al primo controllo mostriamo il verde e ricontrolliamo
     * dopo [ATTESA_COLLEGAMENTO_MS].
     */
    private fun mostraStato(primoControllo: Boolean): Boolean {
        gestore.removeCallbacks(ricontrollaStato)
        val attivo = BlockerService.eAttivo(this)
        val risponde = BlockerService.connesso
        val nonRisponde = attivo && !risponde && !primoControllo
        if (attivo && !risponde && primoControllo) {
            gestore.postDelayed(ricontrollaStato, ATTESA_COLLEGAMENTO_MS)
        }
        schedaNonAttiva.visibility = if (attivo) View.GONE else View.VISIBLE
        schedaNonRisponde.visibility = if (nonRisponde) View.VISIBLE else View.GONE
        schedaAttiva.visibility = if (attivo && !nonRisponde) View.VISIBLE else View.GONE
        return attivo
    }

    private fun apriSceltaApp() {
        startActivity(Intent(this, SceltaAppActivity::class.java))
    }

    /** Ricarica la lista delle app e restituisce le voci mostrate. */
    private fun aggiornaLista(): List<Voce> {
        val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
        val voci = Motore.impostazioni.tutte().map { (pacchetto, imp) ->
            Voce(
                pacchetto,
                ElencoApp.nome(packageManager, pacchetto),
                imp,
                Motore.oggi(pacchetto),
                ElencoApp.installata(packageManager, pacchetto)
            )
        }.sortedWith { a, b -> collator.compare(a.nome, b.nome) }
        adattatore.voci = voci
        adattatore.notifyDataSetChanged()
        nessunaApp.visibility = if (voci.isEmpty()) View.VISIBLE else View.GONE
        return voci
    }

    /**
     * Aiuto secondario: serve solo a chi ha installato l'APK a mano o da F-Droid, perché
     * Android 13+ blocca l'attivazione dei servizi di accessibilità di quelle app.
     */
    private fun mostraAiutoRestrizioni() {
        AlertDialog.Builder(this)
            .setTitle(R.string.main_aiuto_titolo)
            .setMessage(R.string.main_aiuto_testo)
            .setPositiveButton(R.string.main_info_app) { _, _ ->
                apri(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            }
            .setNegativeButton(R.string.chiudi, null)
            .show()
    }

    /** Mostra il registro diagnostico in memoria, con un pulsante per copiarlo. */
    private fun mostraDiagnostica() {
        val registro = Diagnostica.testo().ifEmpty { getString(R.string.diagnostica_vuota) }
        val testo = TextView(this).apply {
            text = getString(R.string.diagnostica_testo, getString(R.string.diagnostica_spiegazione), registro)
            typeface = android.graphics.Typeface.MONOSPACE
            textSize = 11f
            setTextIsSelectable(true)
            val margine = (16 * resources.displayMetrics.density).toInt()
            setPadding(margine, margine, margine, margine)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.diagnostica_titolo)
            .setView(ScrollView(this).apply { addView(testo) })
            .setPositiveButton(R.string.diagnostica_copia) { _, _ ->
                getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("Svegliati", registro))
                Toast.makeText(this, R.string.diagnostica_copiata, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.chiudi, null)
            .show()
    }

    override fun onDestroy() {
        icone.chiudi()
        super.onDestroy()
    }

    /** Apre una schermata di sistema; alcuni produttori non hanno tutte le schermate standard. */
    private fun apri(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (e2: ActivityNotFoundException) {
                Toast.makeText(this, R.string.errore_impostazioni_non_trovate, Toast.LENGTH_LONG).show()
            }
        }
    }

    private inner class Adattatore : BaseAdapter() {
        var voci: List<Voce> = emptyList()

        override fun getCount() = voci.size
        override fun getItem(position: Int): Voce = voci[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val vista = convertView ?: layoutInflater.inflate(R.layout.riga_app_bloccata, parent, false)
            val voce = voci[position]
            vista.findViewById<TextView>(R.id.nome).text = voce.nome
            icone.mostra(voce.pacchetto, vista.findViewById<ImageView>(R.id.icona))

            val riepilogo = vista.findViewById<TextView>(R.id.riepilogo)
            val resistito = vista.findViewById<TextView>(R.id.resistito)
            val minuti = vista.findViewById<TextView>(R.id.minuti)
            // I minuti si vedono anche per un'app disattivata: il tempo di oggi resta vero.
            minuti.visibility = if (voce.installata) View.VISIBLE else View.GONE
            minuti.text = TestiStatistiche.minuti(this@MainActivity, voce.oggi.secondi)
            minuti.contentDescription = TestiStatistiche.minutiPerEsteso(this@MainActivity, voce.oggi.secondi)
            if (!voce.installata) {
                // Disinstallata mentre il servizio era spento, oppure archiviata: resta in
                // lista (se torna deve essere ancora bloccata), toccandola si può rimuovere.
                riepilogo.setText(R.string.main_app_non_installata)
                resistito.visibility = View.GONE
            } else if (voce.impostazioni.attivo) {
                riepilogo.text = TestiStatistiche.contatori(this@MainActivity, voce.oggi)
                val riga = TestiStatistiche.rigaResistito(
                    this@MainActivity,
                    Conteggi.rinunceMostrate(voce.oggi, tentativoInCorso = false)
                )
                resistito.text = riga
                resistito.visibility = if (riga == null) View.GONE else View.VISIBLE
            } else {
                riepilogo.setText(R.string.main_app_disattivata)
                resistito.visibility = View.GONE
            }
            return vista
        }
    }

    companion object {
        /** Tempo che lasciamo ad Android per collegare il servizio appena acceso. */
        private const val ATTESA_COLLEGAMENTO_MS = 1500L
    }
}
