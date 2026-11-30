// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.provider.Settings
import java.text.Collator
import java.util.Locale

/** Un'app installata: pacchetto e nome visibile. */
data class InfoApp(val pacchetto: String, val nome: String)

/**
 * Elenco delle app installate che si possono bloccare.
 *
 * Usa solo queryIntentActivities con ACTION_MAIN + CATEGORY_LAUNCHER, cioè le app con
 * un'icona nel launcher, rese visibili dalle <queries> del manifest. NON usiamo
 * QUERY_ALL_PACKAGES: non ci serve vedere altro.
 */
object ElencoApp {

    /** App installate in ordine alfabetico. Lenta: chiamarla fuori dal thread principale. */
    fun installate(pm: PackageManager, mioPacchetto: String): List<InfoApp> {
        val esclusi = esclusi(pm, mioPacchetto)
        val principale = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val perPacchetto = LinkedHashMap<String, InfoApp>()
        for (info in cerca(pm, principale)) {
            val pacchetto = info.activityInfo.packageName
            if (pacchetto in esclusi || pacchetto in perPacchetto) continue
            // Un'app può avere più icone: usiamo il nome dell'app, non della singola icona.
            val nome = pm.getApplicationLabel(info.activityInfo.applicationInfo).toString()
            perPacchetto[pacchetto] = InfoApp(pacchetto, nome)
        }
        val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
        return perPacchetto.values.sortedWith { a, b -> collator.compare(a.nome, b.nome) }
    }

    /**
     * App che non si possono bloccare: Svegliati stessa, i launcher (bloccare la Home
     * renderebbe il telefono inutilizzabile) e le Impostazioni di sistema (servono per
     * disattivare Svegliati).
     */
    fun esclusi(pm: PackageManager, mioPacchetto: String): Set<String> {
        val esclusi = HashSet<String>()
        esclusi.add(mioPacchetto)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        cerca(pm, home).forEach { esclusi.add(it.activityInfo.packageName) }
        cerca(pm, Intent(Settings.ACTION_SETTINGS)).forEach { esclusi.add(it.activityInfo.packageName) }
        esclusi.add("com.android.settings")
        return esclusi
    }

    private fun cerca(pm: PackageManager, intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

    /**
     * True se il pacchetto è installato e visibile. False anche per le app archiviate
     * (Android 15+) o disattivate: per l'utente sono comunque "non installate".
     */
    fun installata(pm: PackageManager, pacchetto: String): Boolean = try {
        pm.getApplicationInfo(pacchetto, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** Nome visibile di un pacchetto (o il pacchetto stesso se non è più installato). */
    fun nome(pm: PackageManager, pacchetto: String): String = try {
        pm.getApplicationLabel(pm.getApplicationInfo(pacchetto, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        pacchetto
    }
}
