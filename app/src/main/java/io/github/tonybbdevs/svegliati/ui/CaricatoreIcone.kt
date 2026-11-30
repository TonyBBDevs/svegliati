// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.widget.ImageView
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Carica le icone delle app fuori dal thread principale (Executor) e le applica con
 * runOnUiThread. Le icone già caricate restano in memoria finché l'Activity è viva.
 *
 * Le righe delle ListView vengono riciclate: ogni ImageView ricorda (tag) quale
 * pacchetto deve mostrare, così un'icona arrivata in ritardo non finisce nella riga sbagliata.
 */
class CaricatoreIcone(private val activity: Activity) {

    private val esecutore: ExecutorService = Executors.newFixedThreadPool(2)
    private val cache = HashMap<String, Drawable>()          // solo thread principale
    private val inCorso = HashMap<String, MutableList<ImageView>>() // solo thread principale

    fun mostra(pacchetto: String, vista: ImageView) {
        vista.tag = pacchetto
        cache[pacchetto]?.let {
            vista.setImageDrawable(it)
            return
        }
        vista.setImageDrawable(null)
        val inAttesa = inCorso[pacchetto]
        if (inAttesa != null) {
            inAttesa.add(vista)
            return
        }
        inCorso[pacchetto] = mutableListOf(vista)
        val pm = activity.packageManager
        esecutore.execute {
            val icona: Drawable = try {
                pm.getApplicationIcon(pacchetto)
            } catch (e: PackageManager.NameNotFoundException) {
                pm.defaultActivityIcon
            }
            activity.runOnUiThread {
                if (activity.isDestroyed) return@runOnUiThread
                cache[pacchetto] = icona
                inCorso.remove(pacchetto)?.forEach { v ->
                    if (v.tag == pacchetto) v.setImageDrawable(icona)
                }
            }
        }
    }

    /** Da chiamare in onDestroy dell'Activity. */
    fun chiudi() {
        esecutore.shutdownNow()
    }
}
