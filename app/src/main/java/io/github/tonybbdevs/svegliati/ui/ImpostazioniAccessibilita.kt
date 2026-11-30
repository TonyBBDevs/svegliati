// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import io.github.tonybbdevs.svegliati.service.BlockerService

/**
 * Apre le impostazioni Accessibilità del telefono.
 *
 * Con due "extra" non ufficiali ma usati dalle Impostazioni di Android (e da molte app),
 * sui telefoni che li supportano la voce di Svegliati viene evidenziata nell'elenco, così
 * l'utente la trova subito. Sugli altri telefoni gli extra vengono ignorati e si apre
 * l'elenco normale: nessun rischio.
 */
object ImpostazioniAccessibilita {

    private const val EXTRA_CHIAVE = ":settings:fragment_args_key"
    private const val EXTRA_ARGOMENTI = ":settings:show_fragment_args"

    /** Restituisce false se il telefono non ha la schermata delle impostazioni Accessibilità. */
    fun apri(context: Context): Boolean {
        // Nelle Impostazioni la voce di un servizio ha come chiave il suo nome completo.
        val chiave = ComponentName(context, BlockerService::class.java).flattenToString()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(EXTRA_CHIAVE, chiave)
            .putExtra(EXTRA_ARGOMENTI, Bundle().apply { putString(EXTRA_CHIAVE, chiave) })
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
