// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import io.github.tonybbdevs.svegliati.R

/**
 * Anello attorno al countdown dello schermo di blocco: parte pieno e si svuota in senso
 * orario fino a zero. Disegnato a mano con Canvas (niente librerie).
 *
 * Il tempo lo decide BlockActivity: qui si riceve solo quando finisce il countdown
 * ([avvia], con SystemClock.elapsedRealtime) o quanto ne resta quando è in pausa ([ferma]).
 * Se l'utente ha disattivato le animazioni di sistema l'anello avanza a scatti, insieme
 * ai secondi, invece di muoversi in modo continuo.
 */
class AnelloCountdown @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val spessore = resources.displayMetrics.density * 8f
    private val raggioMassimo = resources.displayMetrics.density * 110f

    private val pennelloFondo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = spessore
        color = context.getColor(R.color.superficie)
    }
    private val pennelloArco = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = spessore
        strokeCap = Paint.Cap.ROUND
        color = context.getColor(R.color.rosso)
    }
    private val area = RectF()

    private var totaleMs = 1L
    /** Fine del countdown (elapsedRealtime); 0 = fermo. */
    private var fineMs = 0L
    /** Millisecondi rimasti quando è fermo. */
    private var rimanenteFermoMs = 0L

    /** Il countdown corre e finisce a [fineMs] (elapsedRealtime); dura in tutto [totaleMs]. */
    fun avvia(fineMs: Long, totaleMs: Long) {
        this.totaleMs = totaleMs.coerceAtLeast(1L)
        this.fineMs = fineMs
        invalidate()
    }

    /** Countdown fermo con [rimanenteMs] ancora da attendere. */
    fun ferma(rimanenteMs: Long, totaleMs: Long) {
        this.totaleMs = totaleMs.coerceAtLeast(1L)
        fineMs = 0L
        rimanenteFermoMs = rimanenteMs
        invalidate()
    }

    /** Con le animazioni disattivate l'anello si aggiorna solo quando cambia il secondo. */
    fun aggiornaSecondo() {
        if (!ValueAnimator.areAnimatorsEnabled()) invalidate()
    }

    private fun rimanenteMs(): Long {
        if (fineMs == 0L) return rimanenteFermoMs
        val rimanente = (fineMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        // Senza animazioni: arrotondato al secondo, come il numero al centro.
        return if (ValueAnimator.areAnimatorsEnabled()) rimanente else (rimanente + 999L) / 1000L * 1000L
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val raggio = (minOf(width - paddingLeft - paddingRight, height - paddingTop - paddingBottom) / 2f - spessore)
            .coerceAtMost(raggioMassimo)
        if (raggio <= 0f) return
        val cx = paddingLeft + (width - paddingLeft - paddingRight) / 2f
        val cy = paddingTop + (height - paddingTop - paddingBottom) / 2f
        area.set(cx - raggio, cy - raggio, cx + raggio, cy + raggio)

        canvas.drawOval(area, pennelloFondo)
        val rimanente = rimanenteMs()
        val frazione = (rimanente.toFloat() / totaleMs).coerceIn(0f, 1f)
        // Dall'alto (−90°), la parte che resta in senso orario.
        if (frazione > 0f) canvas.drawArc(area, -90f, 360f * frazione, false, pennelloArco)

        if (fineMs != 0L && rimanente > 0L && ValueAnimator.areAnimatorsEnabled()) postInvalidateOnAnimation()
    }
}
