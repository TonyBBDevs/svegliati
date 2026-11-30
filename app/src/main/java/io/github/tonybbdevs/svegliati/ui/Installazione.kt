// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Da dove è stata installata Svegliati, per sapere se serve l'aiuto sulle
 * "impostazioni con restrizioni".
 *
 * Da Android 13 il sistema blocca l'attivazione dei servizi di accessibilità per le app
 * installate da un file APK (e, a seconda della versione, da altri store): compare
 * «All'app è stato negato l'accesso». Chi installa dal Play Store non lo vede mai, quindi
 * a lui non mostriamo l'aiuto. Basta un'API pubblica, nessun permesso aggiuntivo.
 */
object Installazione {

    private const val PLAY_STORE = "com.android.vending"

    /** True se l'utente potrebbe incontrare il blocco delle impostazioni con restrizioni. */
    fun serveAiutoRestrizioni(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !daPlayStore(context)

    private fun daPlayStore(context: Context): Boolean {
        val pm = context.packageManager
        return try {
            val installatore = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
            installatore == PLAY_STORE
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }
}
