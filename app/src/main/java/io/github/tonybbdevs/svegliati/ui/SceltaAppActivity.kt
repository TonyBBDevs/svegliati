// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import io.github.tonybbdevs.svegliati.Motore
import io.github.tonybbdevs.svegliati.R
import io.github.tonybbdevs.svegliati.data.Preselezione
import java.util.concurrent.Executors

/**
 * Scelta delle app da bloccare. Toccare una riga aggiunge l'app (con le impostazioni
 * predefinite) o la toglie. Le modifiche valgono subito: il servizio le riceve tramite
 * OnSharedPreferenceChangeListener.
 *
 * Togliere un'app NON cancella i suoi contatori di oggi: altrimenti togliere e
 * rimettere un'app azzererebbe il timer.
 */
class SceltaAppActivity : Activity() {

    private val esecutore = Executors.newSingleThreadExecutor()
    private lateinit var icone: CaricatoreIcone
    private lateinit var messaggio: TextView
    private lateinit var contatore: TextView
    private val adattatore = Adattatore()
    private val consigliate = Preselezione.SOCIAL.toHashSet()

    private var tutte: List<InfoApp> = emptyList()
    private var filtro = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Motore.avvia(this)
        setContentView(R.layout.activity_scelta_app)
        // Titolo della finestra: TalkBack lo annuncia all'apertura (altrimenti direbbe "Svegliati").
        setTitle(R.string.scelta_titolo)
        Finestra.bordoABordo(this, findViewById(R.id.radice))
        icone = CaricatoreIcone(this)
        messaggio = findViewById(R.id.messaggio)
        contatore = findViewById(R.id.contatore)
        contatore.visibility = View.INVISIBLE // finché le app non sono caricate

        val lista = findViewById<ListView>(R.id.lista)
        lista.adapter = adattatore
        lista.setOnItemClickListener { _, _, posizione, _ -> cambia(adattatore.getItem(posizione)) }

        findViewById<EditText>(R.id.filtro).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                filtro = s?.toString()?.trim().orEmpty()
                adattatore.aggiorna()
            }
        })

        // Lettura delle app installate fuori dal thread principale.
        val pm = packageManager
        val mio = packageName
        esecutore.execute {
            val app = ElencoApp.installate(pm, mio)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                tutte = ordina(app)
                adattatore.aggiorna()
                aggiornaContatore()
            }
        }
    }

    /**
     * In cima le app già scelte, poi i social consigliati, poi tutte le altre; dentro ogni
     * gruppo resta l'ordine alfabetico (sortedBy è stabile). L'ordine si decide UNA volta
     * all'apertura: toccando un'app la riga non salta in un'altra posizione.
     */
    private fun ordina(app: List<InfoApp>): List<InfoApp> {
        val scelte = Motore.impostazioni.tutte().keys
        return app.sortedBy {
            when (it.pacchetto) {
                in scelte -> 0
                in consigliate -> 1
                else -> 2
            }
        }
    }

    /** "3 app selezionate", contando le app installate con la spunta. */
    private fun aggiornaContatore() {
        val n = tutte.count { Motore.impostazioni.impostazioni(it.pacchetto) != null }
        contatore.text = resources.getQuantityString(R.plurals.scelta_contatore, n, n)
        contatore.visibility = View.VISIBLE
    }

    private fun cambia(app: InfoApp) {
        val archivio = Motore.impostazioni
        if (archivio.impostazioni(app.pacchetto) != null) {
            archivio.rimuovi(app.pacchetto)
        } else {
            archivio.salva(app.pacchetto, archivio.predefinite())
        }
        adattatore.notifyDataSetChanged()
        aggiornaContatore()
    }

    override fun onDestroy() {
        esecutore.shutdownNow()
        icone.chiudi()
        super.onDestroy()
    }

    private inner class Adattatore : BaseAdapter() {
        private var visibili: List<InfoApp> = emptyList()

        fun aggiorna() {
            visibili = if (filtro.isEmpty()) tutte
            else tutte.filter { it.nome.contains(filtro, ignoreCase = true) }
            messaggio.visibility = if (visibili.isEmpty()) View.VISIBLE else View.GONE
            if (tutte.isNotEmpty()) messaggio.setText(R.string.scelta_nessun_risultato)
            notifyDataSetChanged()
        }

        override fun getCount() = visibili.size
        override fun getItem(position: Int) = visibili[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val vista = convertView ?: layoutInflater.inflate(R.layout.riga_scelta_app, parent, false)
            val app = visibili[position]
            val scelta = Motore.impostazioni.impostazioni(app.pacchetto) != null
            vista.findViewById<TextView>(R.id.nome).text = app.nome
            vista.findViewById<CheckBox>(R.id.spunta).isChecked = scelta
            // "Consigliata" solo finché non è scelta: dopo la spunta basta.
            vista.findViewById<View>(R.id.consigliata).visibility =
                if (!scelta && app.pacchetto in consigliate) View.VISIBLE else View.GONE
            icone.mostra(app.pacchetto, vista.findViewById<ImageView>(R.id.icona))
            // Per TalkBack: la riga intera si comporta come una casella di spunta.
            vista.accessibilityDelegate = DelegatoSpunta(scelta)
            return vista
        }
    }

    /** Fa leggere a TalkBack la riga come "casella di spunta, selezionata/non selezionata". */
    private class DelegatoSpunta(private val selezionata: Boolean) : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(
            host: View,
            info: AccessibilityNodeInfo
        ) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = CheckBox::class.java.name
            info.isCheckable = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                info.setChecked(
                    if (selezionata) AccessibilityNodeInfo.CHECKED_STATE_TRUE
                    else AccessibilityNodeInfo.CHECKED_STATE_FALSE
                )
            } else {
                @Suppress("DEPRECATION")
                info.isChecked = selezionata
            }
        }
    }
}
