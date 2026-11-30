// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.data

import android.content.Context
import io.github.tonybbdevs.svegliati.core.TracciatoreSessione.SessioneAperta

/**
 * Salva su disco la sessione aperta (file "sessione"): se il processo viene ucciso,
 * al riavvio del servizio sappiamo da quando l'app era in uso e non perdiamo il tempo.
 * Si scrive solo ai cambi di stato (entrata, pausa, chiusura), non ogni secondo.
 */
class ArchivioSessione(context: Context) {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun carica(): SessioneAperta? {
        val pacchetto = prefs.getString(K_PACCHETTO, null) ?: return null
        return SessioneAperta(
            pacchetto = pacchetto,
            inizioSegmento = prefs.getLong(K_INIZIO, NESSUNO).takeIf { it != NESSUNO },
            spentoDa = prefs.getLong(K_SPENTO, NESSUNO).takeIf { it != NESSUNO },
            ultimoEvento = prefs.getLong(K_ULTIMO, 0L)
        )
    }

    fun salva(sessione: SessioneAperta?) {
        val editor = prefs.edit()
        if (sessione == null) {
            editor.clear()
        } else {
            editor.putString(K_PACCHETTO, sessione.pacchetto)
                .putLong(K_INIZIO, sessione.inizioSegmento ?: NESSUNO)
                .putLong(K_SPENTO, sessione.spentoDa ?: NESSUNO)
                .putLong(K_ULTIMO, sessione.ultimoEvento)
        }
        editor.apply()
    }

    private companion object {
        const val FILE = "sessione"
        const val K_PACCHETTO = "pacchetto"
        const val K_INIZIO = "inizioSegmento"
        const val K_SPENTO = "spentoDa"
        const val K_ULTIMO = "ultimoEvento"
        const val NESSUNO = -1L
    }
}
