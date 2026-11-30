// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

/**
 * Impostazioni di blocco di una singola app (o le "predefinite" per le nuove app).
 *
 * [titolo] e [frase] vuoti significano "usa il testo predefinito" (preset Gentile):
 * così una futura traduzione vale anche per chi non ha mai cambiato i testi.
 */
data class ImpostazioniApp(
    val titolo: String = "",
    val frase: String = "",
    val durataBaseSecondi: Int = Timer.BASE_PREDEFINITA_SECONDI,
    val aumento: AumentoTimer = AumentoTimer.OGNI_ENTRATA,
    val attivo: Boolean = true
) {
    /** Copia con valori sempre validi: testi accorciati, durata nei limiti. */
    fun normalizzata() = copy(
        titolo = titolo.trim().take(MAX_TITOLO),
        frase = frase.trim().take(MAX_FRASE),
        durataBaseSecondi = durataBaseSecondi.coerceIn(Timer.BASE_MIN_SECONDI, Timer.BASE_MAX_SECONDI)
    )

    companion object {
        const val MAX_TITOLO = 40
        const val MAX_FRASE = 120
    }
}
