// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import io.github.tonybbdevs.svegliati.Diagnostica
import io.github.tonybbdevs.svegliati.Motore

/**
 * Servizio di accessibilità di Svegliati.
 *
 * Riceve SOLO gli eventi TYPE_WINDOW_STATE_CHANGED (configurato in
 * res/xml/accessibility_service_config.xml) e da questi usa soltanto il nome del
 * pacchetto e il nome della classe della finestra, per capire quale app è in primo
 * piano. Non legge mai il contenuto dello schermo (non ne ha nemmeno il permesso).
 *
 * Qui si filtrano gli eventi (quali contano come "cambio di app"); la logica a
 * sessione, i contatori e il tempo di utilizzo sono in Motore / TracciatoreSessione.
 * Il servizio ascolta anche schermo spento/acceso/sbloccato (registrati qui, in modo
 * dinamico) per mettere in pausa il tempo di utilizzo.
 */
class BlockerService : AccessibilityService() {

    /** Pacchetti i cui eventi non contano: la barra di sistema e le tastiere. */
    private val ignorati = HashSet<String>()

    /** Launcher installati: la Home conta sempre come "passaggio a un'altra app". */
    private val launcher = HashSet<String>()

    /** Cache "pacchetto/classe" -> la finestra è una vera Activity? */
    private val cacheActivity = HashMap<String, Boolean>()

    private var ricevitoreRegistrato = false

    /** Schermo spento/acceso/sbloccato; tastiere o app installate cambiate. */
    private val ricevitore = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> Motore.schermoSpento()
                // Schermo acceso senza blocco schermo: l'utente è già davanti al telefono.
                Intent.ACTION_SCREEN_ON -> if (!telefonoBloccato()) Motore.utentePresente()
                // Telefono sbloccato: il tempo sulla schermata di blocco non conta.
                Intent.ACTION_USER_PRESENT -> Motore.utentePresente()
                Intent.ACTION_PACKAGE_FULLY_REMOVED -> {
                    intent.data?.schemeSpecificPart?.let { Motore.appDisinstallata(it) }
                    aggiornaPacchettiDiSistema()
                }
                else -> aggiornaPacchettiDiSistema()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connesso = true
        Motore.avvia(this)
        aggiornaPacchettiDiSistema()
        registraRicevitore()
        val pm = getSystemService(PowerManager::class.java)
        if (pm != null && !pm.isInteractive) Motore.schermoSpento()
    }

    private fun telefonoBloccato(): Boolean =
        getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pacchetto = event.packageName?.toString() ?: return
        val classe = event.className?.toString()
        if (pacchetto in ignorati) {
            Diagnostica.annota("ignorato  $pacchetto  $classe")
            return
        }
        // Lo schermo di blocco non è un "cambio di app". Le altre schermate di Svegliati sì:
        // passare da Instagram a Svegliati chiude la sessione come per qualsiasi altra app.
        if (pacchetto == packageName && (classe == null || classe == NOME_BLOCCO)) {
            Diagnostica.annota("schermo di blocco")
            return
        }
        if (!eCambioDiApp(pacchetto, classe)) {
            Diagnostica.annota("non è un cambio app  $pacchetto  $classe")
            return
        }
        Diagnostica.annota("primo piano  $pacchetto  $classe")
        Motore.appInPrimoPiano(pacchetto)
    }

    /**
     * TYPE_WINDOW_STATE_CHANGED arriva anche per finestre che non sono un cambio di app:
     * popup, menu, finestre sovrapposte di altre app. Se le considerassimo, chiuderebbero
     * la sessione per sbaglio e farebbero ricomparire il blocco.
     * Consideriamo quindi solo le finestre che corrispondono a una vera Activity, più
     * qualsiasi evento del launcher. I pacchetti che non vediamo (senza icona nel
     * launcher) vengono ignorati: sono schermate di sistema come la scelta per la
     * condivisione, che non devono chiudere la sessione.
     */
    private fun eCambioDiApp(pacchetto: String, classe: CharSequence?): Boolean {
        if (pacchetto in launcher) return true
        if (classe.isNullOrEmpty()) return true
        val chiave = "$pacchetto/$classe"
        cacheActivity[chiave]?.let { return it }
        val risultato = try {
            packageManager.getActivityInfo(ComponentName(pacchetto, classe.toString()), 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
        if (cacheActivity.size > 500) cacheActivity.clear()
        cacheActivity[chiave] = risultato
        return risultato
    }

    private fun aggiornaPacchettiDiSistema() {
        ignorati.clear()
        ignorati.add("com.android.systemui")
        val imm = getSystemService(InputMethodManager::class.java)
        imm?.enabledInputMethodList?.forEach { ignorati.add(it.packageName) }

        launcher.clear()
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.queryIntentActivities(home, 0).forEach {
            launcher.add(it.activityInfo.packageName)
        }
        cacheActivity.clear()
    }

    private fun registraRicevitore() {
        if (ricevitoreRegistrato) return
        val sistema = IntentFilter().apply {
            addAction(Intent.ACTION_INPUT_METHOD_CHANGED)
            // Questi tre si possono ricevere solo con una registrazione dinamica come questa.
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        val pacchetti = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            // Disinstallazione vera (dati compresi): non arriva per aggiornamenti e archiviazione.
            addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        // Sono broadcast di sistema: con RECEIVER_NOT_EXPORTED le altre app non possono inviarceli.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(ricevitore, sistema, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(ricevitore, pacchetti, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(ricevitore, sistema)
            registerReceiver(ricevitore, pacchetti)
        }
        ricevitoreRegistrato = true
    }

    override fun onInterrupt() {
        // Nessun feedback da interrompere.
    }

    override fun onDestroy() {
        // Servizio disattivato: chiudiamo l'eventuale sessione e salviamo il suo tempo.
        connesso = false
        Motore.servizioFermato()
        if (ricevitoreRegistrato) {
            unregisterReceiver(ricevitore)
            ricevitoreRegistrato = false
        }
        super.onDestroy()
    }

    companion object {
        private val NOME_BLOCCO = io.github.tonybbdevs.svegliati.ui.BlockActivity::class.java.name

        /**
         * True mentre il servizio è davvero collegato al sistema (tra onServiceConnected e
         * onDestroy). Servizio e schermate girano nello stesso processo, quindi la schermata
         * principale può distinguere "acceso nelle impostazioni" da "in funzione davvero":
         * dopo un crash Android può lasciare l'interruttore acceso con il servizio fermo.
         */
        @Volatile
        var connesso = false
            private set

        /** True se l'utente ha attivato il servizio nelle impostazioni Accessibilità. */
        fun eAttivo(context: Context): Boolean {
            val attivi = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val nostro = ComponentName(context, BlockerService::class.java)
            val separatore = TextUtils.SimpleStringSplitter(':')
            separatore.setString(attivi)
            for (voce in separatore) {
                if (ComponentName.unflattenFromString(voce) == nostro) return true
            }
            return false
        }
    }
}
