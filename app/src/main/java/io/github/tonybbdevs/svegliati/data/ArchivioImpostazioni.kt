// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.data

import android.content.Context
import android.content.SharedPreferences
import io.github.tonybbdevs.svegliati.core.AumentoTimer
import io.github.tonybbdevs.svegliati.core.ImpostazioniApp
import org.json.JSONException
import org.json.JSONObject

/**
 * Impostazioni delle app bloccate, salvate in SharedPreferences:
 * - file "app_bloccate": una voce per app, chiave = nome del pacchetto, valore = JSON;
 * - file "generali": impostazioni predefinite per le nuove app e altri flag.
 *
 * Tutto viene tenuto in memoria già interpretato: il servizio chiede "questa app è
 * bloccata?" a ogni evento e non deve rileggere né ri-analizzare il JSON ogni volta.
 * Le modifiche arrivano tramite OnSharedPreferenceChangeListener.
 * Da usare solo dal thread principale.
 */
class ArchivioImpostazioni(context: Context) {

    private val prefsApp: SharedPreferences =
        context.getSharedPreferences(FILE_APP, Context.MODE_PRIVATE)
    private val prefsGenerali: SharedPreferences =
        context.getSharedPreferences(FILE_GENERALI, Context.MODE_PRIVATE)

    private val cache = HashMap<String, ImpostazioniApp>()
    private var predefiniteInCache = ImpostazioniApp()

    // Riferimenti forti: SharedPreferences tiene i listener solo con riferimenti deboli.
    private val ascoltatoreApp = SharedPreferences.OnSharedPreferenceChangeListener { _, chiave ->
        if (chiave == null) caricaApp() else aggiornaVoce(chiave)
    }
    private val ascoltatoreGenerali = SharedPreferences.OnSharedPreferenceChangeListener { _, chiave ->
        if (chiave == null || chiave == CHIAVE_PREDEFINITE) caricaPredefinite()
    }

    init {
        caricaApp()
        caricaPredefinite()
        prefsApp.registerOnSharedPreferenceChangeListener(ascoltatoreApp)
        prefsGenerali.registerOnSharedPreferenceChangeListener(ascoltatoreGenerali)
    }

    /** True se l'app è in lista e il blocco è attivo. */
    fun eBloccata(pacchetto: String): Boolean = cache[pacchetto]?.attivo == true

    fun impostazioni(pacchetto: String): ImpostazioniApp? = cache[pacchetto]

    /** Copia di tutte le app in lista (attive e no). */
    fun tutte(): Map<String, ImpostazioniApp> = HashMap(cache)

    fun salva(pacchetto: String, impostazioni: ImpostazioniApp) {
        val valide = impostazioni.normalizzata()
        cache[pacchetto] = valide
        prefsApp.edit().putString(pacchetto, inJson(valide).toString()).apply()
    }

    fun rimuovi(pacchetto: String) {
        cache.remove(pacchetto)
        prefsApp.edit().remove(pacchetto).apply()
    }

    fun predefinite(): ImpostazioniApp = predefiniteInCache

    fun salvaPredefinite(impostazioni: ImpostazioniApp) {
        val valide = impostazioni.normalizzata()
        predefiniteInCache = valide
        prefsGenerali.edit().putString(CHIAVE_PREDEFINITE, inJson(valide).toString()).apply()
    }

    /** True dopo la preselezione dei social al primo avvio. */
    var inizializzato: Boolean
        get() = prefsGenerali.getBoolean(CHIAVE_INIZIALIZZATO, false)
        set(valore) {
            prefsGenerali.edit().putBoolean(CHIAVE_INIZIALIZZATO, valore).apply()
        }

    /**
     * Consenso all'uso dell'API Accessibilità (schermata di consenso). Salviamo quando è
     * stato dato e per quale versione del testo: se il testo cambia in modo sostanziale
     * basta aumentare VERSIONE_CONSENSO.
     */
    fun registraConsenso(istanteMs: Long) {
        prefsGenerali.edit()
            .putLong(CHIAVE_CONSENSO_IL, istanteMs)
            .putInt(CHIAVE_CONSENSO_VERSIONE, VERSIONE_CONSENSO)
            .apply()
    }

    private fun caricaApp() {
        cache.clear()
        for ((chiave, valore) in prefsApp.all) {
            (valore as? String)?.let { daJson(it) }?.let { cache[chiave] = it }
        }
    }

    private fun aggiornaVoce(pacchetto: String) {
        val testo = prefsApp.getString(pacchetto, null)
        val impostazioni = testo?.let { daJson(it) }
        if (impostazioni == null) cache.remove(pacchetto) else cache[pacchetto] = impostazioni
    }

    private fun caricaPredefinite() {
        predefiniteInCache = prefsGenerali.getString(CHIAVE_PREDEFINITE, null)
            ?.let { daJson(it) } ?: ImpostazioniApp()
    }

    companion object {
        private const val FILE_APP = "app_bloccate"
        private const val FILE_GENERALI = "generali"
        private const val CHIAVE_PREDEFINITE = "predefinite"
        private const val CHIAVE_INIZIALIZZATO = "inizializzato"
        private const val CHIAVE_CONSENSO_IL = "consensoAccettatoIl"
        private const val CHIAVE_CONSENSO_VERSIONE = "consensoVersione"
        const val VERSIONE_CONSENSO = 1

        private const val J_TITOLO = "titolo"
        private const val J_FRASE = "frase"
        private const val J_BASE = "durataBase"
        private const val J_AUMENTO = "aumento"
        private const val J_ATTIVO = "attivo"
        private const val AUMENTO_MAI = "mai"
        private const val AUMENTO_OGNI_ENTRATA = "ogniEntrata"

        fun inJson(i: ImpostazioniApp): JSONObject = JSONObject()
            .put(J_TITOLO, i.titolo)
            .put(J_FRASE, i.frase)
            .put(J_BASE, i.durataBaseSecondi)
            .put(J_AUMENTO, if (i.aumento == AumentoTimer.MAI) AUMENTO_MAI else AUMENTO_OGNI_ENTRATA)
            .put(J_ATTIVO, i.attivo)

        /** Lettura tollerante: valori mancanti o strani diventano quelli predefiniti. */
        fun daJson(testo: String): ImpostazioniApp? = try {
            val o = JSONObject(testo)
            val base = ImpostazioniApp()
            ImpostazioniApp(
                titolo = o.optString(J_TITOLO, base.titolo),
                frase = o.optString(J_FRASE, base.frase),
                durataBaseSecondi = o.optInt(J_BASE, base.durataBaseSecondi),
                aumento = if (o.optString(J_AUMENTO) == AUMENTO_MAI) AumentoTimer.MAI else AumentoTimer.OGNI_ENTRATA,
                attivo = o.optBoolean(J_ATTIVO, base.attivo)
            ).normalizzata()
        } catch (e: JSONException) {
            null
        }
    }
}
