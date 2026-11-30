// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.annotation.TargetApi
import android.app.Activity
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController

/**
 * Funzioni di supporto per edge-to-edge e schermo intero, senza AndroidX.
 *
 * Con targetSdk 35+ Android disegna sempre le app "da bordo a bordo" (sotto le barre
 * di sistema): ogni schermata deve quindi aggiungere da sola i margini necessari.
 * Su Android 11-14 attiviamo lo stesso comportamento, così l'app è uguale ovunque.
 * Sotto Android 11 lasciamo che sia il sistema a posizionare il contenuto.
 */
object Finestra {

    /**
     * Schermate normali: il contenuto va sotto le barre trasparenti e [vista] riceve
     * un padding pari alle barre di sistema, al notch e alla tastiera.
     * Il padding già presente nel layout viene mantenuto e sommato.
     * Se [vista] scorre (ScrollView, ListView) deve avere clipToPadding="true": altrimenti
     * scorrendo il contenuto passa sotto l'orologio della barra di stato.
     */
    fun bordoABordo(activity: Activity, vista: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        disegnaSottoLeBarre(activity)
        applicaMargini(vista) { insets ->
            insets.getInsets(
                WindowInsets.Type.systemBars() or
                    WindowInsets.Type.displayCutout() or
                    WindowInsets.Type.ime()
            )
        }
    }

    /**
     * Schermo di blocco: schermo intero immersivo. Le barre sono nascoste e ricompaiono
     * solo per qualche istante con uno swipe dal bordo.
     * Da chiamare dopo setContentView e di nuovo quando la finestra riprende il focus.
     */
    fun schermoIntero(activity: Activity) {
        val window = activity.window
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            disegnaSottoLeBarre(activity)
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            // Android 8-10: solo i flag storici, deprecati dalle versioni successive.
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                )
        }
    }

    /**
     * Margini per lo schermo di blocco: usiamo le misure delle barre "come se fossero
     * visibili", così il contenuto non salta quando l'utente fa comparire le barre
     * con uno swipe, e non finisce mai sotto il notch.
     */
    fun marginiSchermoIntero(vista: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        applicaMargini(vista) { insets ->
            insets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
        }
    }

    /**
     * Android 11-14: chiediamo di disegnare sotto le barre. Da Android 15 (targetSdk 35+)
     * è già il comportamento obbligatorio e la chiamata è deprecata, quindi la saltiamo.
     */
    private fun disegnaSottoLeBarre(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM
        ) {
            @Suppress("DEPRECATION")
            activity.window.setDecorFitsSystemWindows(false)
        }
    }

    @TargetApi(Build.VERSION_CODES.R)
    private fun applicaMargini(vista: View, calcola: (WindowInsets) -> android.graphics.Insets) {
        val sinistra = vista.paddingLeft
        val sopra = vista.paddingTop
        val destra = vista.paddingRight
        val sotto = vista.paddingBottom
        vista.setOnApplyWindowInsetsListener { v, insets ->
            val margini = calcola(insets)
            v.setPadding(
                sinistra + margini.left,
                sopra + margini.top,
                destra + margini.right,
                sotto + margini.bottom
            )
            insets
        }
        vista.requestApplyInsets()
    }
}
