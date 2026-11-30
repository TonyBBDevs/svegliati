// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.core

import io.github.tonybbdevs.svegliati.core.TracciatoreSessione.Effetto
import io.github.tonybbdevs.svegliati.core.TracciatoreSessione.SessioneAperta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TracciatoreSessioneTest {

    private val insta = "com.instagram.android"
    private val tiktok = "com.zhiliaoapp.musically"
    private val home = "com.nothing.launcher"
    private val bloccate = setOf(insta, tiktok)
    private val minuto = 60_000L

    private val t = TracciatoreSessione()

    private fun primoPiano(pacchetto: String, ora: Long) =
        t.appInPrimoPiano(pacchetto, pacchetto in bloccate, ora)

    private val grazia = TracciatoreSessione.GRAZIA_MS

    /** Va alla Home e lascia scadere la grazia: l'uscita viene confermata. */
    private fun esci(ora: Long) = primoPiano(home, ora) + t.controllaScadenze(ora + grazia)

    private fun List<Effetto>.tentativi() = filterIsInstance<Effetto.Tentativo>()
    private fun List<Effetto>.blocchi() = filterIsInstance<Effetto.MostraBlocco>()
    private fun List<Effetto>.tempi() = filterIsInstance<Effetto.Tempo>()

    @Test
    fun aperturaDiAppBloccataMostraBloccoEContaUnTentativo() {
        val e = primoPiano(insta, 0)
        assertEquals(listOf(Effetto.Tentativo(insta, 0)), e.tentativi())
        assertEquals(listOf(Effetto.MostraBlocco(insta)), e.blocchi())
    }

    @Test
    fun appNonBloccataNonFaNulla() {
        assertTrue(primoPiano(home, 0).isEmpty())
    }

    @Test
    fun eventiRipetutiRimostranoIlBloccoMaNonContanoDiNuovo() {
        primoPiano(insta, 0)
        val e = primoPiano(insta, 100)
        assertTrue(e.tentativi().isEmpty())
        assertEquals(1, e.blocchi().size)
    }

    @Test
    fun dopoLaHomeUnaNuovaAperturaContaDiNuovo() {
        primoPiano(insta, 0)
        primoPiano(home, 1000)
        assertEquals(1, primoPiano(insta, 1000 + grazia).tentativi().size)
    }

    @Test
    fun bloccoRipresoEntroLaGraziaEloStessoTentativo() {
        primoPiano(insta, 0)
        primoPiano(home, 1000) // evento di passaggio del launcher, o Home e subito indietro
        val e = primoPiano(insta, 1500)
        assertTrue(e.tentativi().isEmpty())
        assertEquals(1, e.blocchi().size)
    }

    @Test
    fun entrataApreLaSessioneENavigareNonRiblocca() {
        primoPiano(insta, 0)
        val e = t.entrata(insta, 10_000)
        assertTrue(e.contains(Effetto.Entrata(insta, 10_000)))
        assertNotNull(t.sessione)
        // Eventi dentro Instagram: niente blocco, niente tentativi.
        val dentro = primoPiano(insta, 20_000) + primoPiano(insta, 30_000)
        assertTrue(dentro.blocchi().isEmpty())
        assertTrue(dentro.tentativi().isEmpty())
    }

    @Test
    fun uscendoSiRegistraIlTempoDallEntrata() {
        primoPiano(insta, 0)
        t.entrata(insta, 10_000)
        val e = esci(10_000 + 5 * minuto)
        assertEquals(listOf(Effetto.Tempo(insta, 10_000, 10_000 + 5 * minuto)), e.tempi())
        assertNull(t.sessione)
        // Rientrando: nuovo blocco e nuovo tentativo.
        val rientro = primoPiano(insta, 20 * minuto)
        assertEquals(1, rientro.tentativi().size)
        assertEquals(1, rientro.blocchi().size)
    }

    @Test
    fun passaggioDirettoAdAltraAppBloccata() {
        t.entrata(insta, 0)
        val e = primoPiano(tiktok, 2 * minuto)
        assertEquals(listOf(Effetto.Tempo(insta, 0, 2 * minuto)), e.tempi())
        assertEquals(listOf(Effetto.Tentativo(tiktok, 2 * minuto)), e.tentativi())
        assertEquals(listOf(Effetto.MostraBlocco(tiktok)), e.blocchi())
    }

    @Test
    fun schermoSpentoMetteInPausaIlTempo() {
        t.entrata(insta, 0)
        val spento = t.schermoSpento(3 * minuto)
        assertEquals(listOf(Effetto.Tempo(insta, 0, 3 * minuto)), spento.tempi())
        // Riacceso dopo 2 minuti: la sessione continua, nessun blocco.
        val acceso = t.utentePresente(5 * minuto) { it in bloccate }
        assertTrue(acceso.blocchi().isEmpty())
        // Esco dopo altri 4 minuti: conta solo il tratto con lo schermo acceso.
        val uscita = esci(9 * minuto)
        assertEquals(listOf(Effetto.Tempo(insta, 5 * minuto, 9 * minuto)), uscita.tempi())
    }

    @Test
    fun schermoSpentoALungoChiudeLaSessioneERiblocca() {
        primoPiano(insta, 0)
        t.entrata(insta, 0)
        t.schermoSpento(minuto)
        val e = t.utentePresente(minuto + TracciatoreSessione.SOGLIA_SCHERMO_SPENTO_MS) { it in bloccate }
        assertNull(t.sessione)
        assertEquals(1, e.tentativi().size)
        assertEquals(listOf(Effetto.MostraBlocco(insta)), e.blocchi())
        assertTrue(e.tempi().isEmpty()) // il tempo fino allo spegnimento era già stato registrato
    }

    @Test
    fun doppiaNotificaDiSbloccoNonDuplicaNulla() {
        t.entrata(insta, 0)
        t.schermoSpento(minuto)
        t.utentePresente(2 * minuto) { true }
        assertTrue(t.utentePresente(2 * minuto + 10) { true }.isEmpty())
    }

    @Test
    fun schermoSpentoSenzaSessioneNonFaNulla() {
        primoPiano(insta, 0)
        assertTrue(t.schermoSpento(minuto).isEmpty())
        assertTrue(t.utentePresente(10 * minuto) { true }.isEmpty())
    }

    @Test
    fun sessioneRipristinataContinuaSeLAppEAncoraInPrimoPiano() {
        t.ripristina(SessioneAperta(insta, inizioSegmento = 0, spentoDa = null, ultimoEvento = minuto))
        val e = primoPiano(insta, 2 * minuto)
        assertTrue(e.blocchi().isEmpty())
        assertTrue(e.tentativi().isEmpty())
        assertEquals(listOf(Effetto.Tempo(insta, 0, 10 * minuto)), esci(10 * minuto).tempi())
    }

    @Test
    fun sessioneRipristinataSiChiudeAllUltimoIstanteNoto() {
        t.ripristina(SessioneAperta(insta, inizioSegmento = 0, spentoDa = null, ultimoEvento = 3 * minuto))
        // Il primo evento dopo il riavvio è un'altra app: non sappiamo quando l'utente
        // ha lasciato Instagram, quindi contiamo solo fino all'ultimo istante noto.
        val e = primoPiano(home, 60 * minuto)
        assertEquals(listOf(Effetto.Tempo(insta, 0, 3 * minuto)), e.tempi())
        assertNull(t.sessione)
    }

    @Test
    fun sessioneRipristinataESchermoSpentoSiChiudeAllUltimoIstanteNoto() {
        t.ripristina(SessioneAperta(insta, inizioSegmento = 0, spentoDa = null, ultimoEvento = 3 * minuto))
        // Dopo il riavvio lo schermo si spegne prima di qualsiasi evento: l'ora in più
        // non la conosciamo e non va contata.
        val e = t.schermoSpento(60 * minuto)
        assertEquals(listOf(Effetto.Tempo(insta, 0, 3 * minuto)), e.tempi())
        assertNull(t.sessione)
        // Riaccendendo non succede nulla: la sessione è già chiusa.
        assertTrue(t.utentePresente(61 * minuto) { it in bloccate }.isEmpty())
    }

    @Test
    fun battitoAggiornaUltimoEventoAlMassimoUnaVoltaAlMinuto() {
        t.entrata(insta, 0)
        assertTrue(primoPiano(insta, 30_000).isEmpty())
        val e = primoPiano(insta, 61_000)
        assertEquals(1, e.filterIsInstance<Effetto.SalvaSessione>().size)
        assertEquals(61_000L, t.sessione?.ultimoEvento)
    }

    @Test
    fun entrataConSchermoSpentoParteInPausa() {
        t.entrata(insta, 0, schermoAcceso = false)
        assertNull(t.sessione?.inizioSegmento)
        t.utentePresente(minuto) { true }
        assertEquals(listOf(Effetto.Tempo(insta, minuto, 3 * minuto)), esci(3 * minuto).tempi())
    }

    @Test
    fun orologioSpostatoIndietroNonDaTempoNegativo() {
        t.entrata(insta, 10 * minuto)
        assertTrue(esci(5 * minuto).tempi().isEmpty())
    }

    @Test
    fun chiudiTuttoRegistraIlTempo() {
        t.entrata(insta, 0)
        assertEquals(listOf(Effetto.Tempo(insta, 0, minuto)), t.chiudiTutto(minuto).tempi())
        assertNull(t.sessione)
    }

    @Test
    fun eventoDiPassaggioDelLauncherNonChiudeLaSessione() {
        primoPiano(insta, 0)
        t.entrata(insta, 1000)
        // Chiusura dello schermo di blocco: il launcher manda un evento, poi torna Instagram.
        assertTrue(primoPiano(home, 1300).isEmpty())
        val ritorno = primoPiano(insta, 1600)
        assertTrue(ritorno.blocchi().isEmpty())
        assertTrue(ritorno.tentativi().isEmpty())
        assertNull(t.uscitaInSospeso)
        assertTrue(t.controllaScadenze(1600 + grazia).isEmpty())
        // Uscita vera dopo 10 minuti: conta tutto il tempo.
        assertEquals(listOf(Effetto.Tempo(insta, 1000, 1000 + 10 * minuto)), esci(1000 + 10 * minuto).tempi())
    }

    @Test
    fun uscitaConfermataSoloDopoLaGraziaEAllIstanteDellUscita() {
        t.entrata(insta, 0)
        assertTrue(primoPiano(home, minuto).isEmpty())
        assertTrue(t.controllaScadenze(minuto + grazia - 1).tempi().isEmpty())
        assertEquals(listOf(Effetto.Tempo(insta, 0, minuto)), t.controllaScadenze(minuto + grazia).tempi())
        assertNull(t.sessione)
        // Rientro dopo: nuovo blocco e nuovo tentativo.
        val rientro = primoPiano(insta, 2 * minuto)
        assertEquals(1, rientro.tentativi().size)
        assertEquals(1, rientro.blocchi().size)
    }

    @Test
    fun rientroDopoLaGraziaSenzaControlloChiudeComunqueAllUscita() {
        t.entrata(insta, 0)
        primoPiano(home, minuto)
        // Il controllo programmato non è ancora arrivato, ma l'evento successivo lo fa.
        val e = primoPiano(insta, minuto + 3 * grazia)
        assertEquals(listOf(Effetto.Tempo(insta, 0, minuto)), e.tempi())
        assertEquals(1, e.blocchi().size)
    }

    @Test
    fun schermoSpentoConUscitaInSospesoChiudeAllUscita() {
        t.entrata(insta, 0)
        primoPiano(home, minuto)
        val e = t.schermoSpento(minuto + 500)
        assertEquals(listOf(Effetto.Tempo(insta, 0, minuto)), e.tempi())
        assertNull(t.sessione)
    }

    @Test
    fun tanteAppNonBloccateDuranteLaGraziaContanoDallaPrima() {
        t.entrata(insta, 0)
        primoPiano(home, minuto)
        primoPiano("com.android.chrome", minuto + 500)
        assertEquals(listOf(Effetto.Tempo(insta, 0, minuto)), t.controllaScadenze(minuto + grazia).tempi())
    }
}
