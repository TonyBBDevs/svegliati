// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati

import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Registro diagnostico SOLO IN MEMORIA: gli ultimi eventi ricevuti dal servizio e cosa
 * ne ha fatto Svegliati (blocco, tentativo, tempo registrato…). Serve a capire perché un
 * contatore non torna. Non viene mai salvato su disco né inviato: sparisce quando il
 * processo termina. Si apre tenendo premuto il titolo nella schermata principale.
 */
object Diagnostica {

    private const val MAX_RIGHE = 120
    private val righe = ArrayDeque<String>()
    private val formato = SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT)

    @Synchronized
    fun annota(testo: String) {
        righe.addLast(formato.format(Date()) + "  " + testo)
        while (righe.size > MAX_RIGHE) righe.removeFirst()
    }

    /** Righe dalla più recente alla più vecchia. */
    @Synchronized
    // asReversed è della libreria Kotlin: Deque.reversed() esiste solo da Android 15.
    fun testo(): String = righe.toList().asReversed().joinToString("\n")
}
