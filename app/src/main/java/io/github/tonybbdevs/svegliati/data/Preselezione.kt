// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.data

import android.content.pm.PackageManager

/**
 * Al primo avvio aggiunge alla lista i social più comuni, se installati,
 * con le impostazioni predefinite. Poi non interviene più: se l'utente li rimuove
 * non vengono riaggiunti.
 */
object Preselezione {

    val SOCIAL = listOf(
        "com.instagram.android",      // Instagram
        "com.zhiliaoapp.musically",   // TikTok
        "com.facebook.katana",        // Facebook
        "com.google.android.youtube", // YouTube
        "com.twitter.android",        // X
        "com.reddit.frontpage",       // Reddit
        "com.snapchat.android"        // Snapchat
    )

    fun seNecessario(pm: PackageManager, archivio: ArchivioImpostazioni) {
        if (archivio.inizializzato) return
        val predefinite = archivio.predefinite()
        for (pacchetto in SOCIAL) {
            // Visibile grazie a <queries> MAIN/LAUNCHER nel manifest: niente QUERY_ALL_PACKAGES.
            if (pm.getLaunchIntentForPackage(pacchetto) != null && archivio.impostazioni(pacchetto) == null) {
                archivio.salva(pacchetto, predefinite)
            }
        }
        archivio.inizializzato = true
    }
}
