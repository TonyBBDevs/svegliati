// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.svegliati.ui

import android.annotation.SuppressLint
import android.content.Context
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.TextView
import io.github.tonybbdevs.svegliati.R

/**
 * TextView che sceglie da sola la dimensione del testo più grande possibile tale che:
 * - ogni PAROLA stia intera su una riga (mai "SVEGLIA" / "TI");
 * - tutto il testo stia nell'altezza disponibile.
 * Le righe vengono bilanciate (stessa lunghezza circa) e la sillabazione è disattivata.
 *
 * Il ridimensionamento automatico di Android (autoSizeTextType) controlla solo
 * l'altezza: con un titolo corto in uno spazio alto sceglie un testo enorme e spezza
 * le parole lunghe a metà. Per questo usiamo questa versione.
 *
 * Attributi: app:testoMin e app:testoMax (dimensioni, es. 28sp e 96sp).
 *
 * WrongConstant: Layout.BREAK_STRATEGY_BALANCED ha lo stesso valore di
 * LineBreaker.BREAK_STRATEGY_BALANCED, che però esiste solo da Android 10.
 */
@SuppressLint("WrongConstant")
class TestoAdattivo @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : TextView(context, attrs) {

    private val minPx: Float
    private val maxPx: Float
    private val pennello = TextPaint()
    private var pronto = false

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.TestoAdattivo)
        minPx = a.getDimension(R.styleable.TestoAdattivo_testoMin, sp(24f))
        maxPx = a.getDimension(R.styleable.TestoAdattivo_testoMax, sp(96f)).coerceAtLeast(minPx)
        a.recycle()
        breakStrategy = Layout.BREAK_STRATEGY_BALANCED
        hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
        pronto = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        adatta()
    }

    override fun onTextChanged(text: CharSequence?, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        if (pronto) adatta()
    }

    private fun adatta() {
        val larghezza = width - compoundPaddingLeft - compoundPaddingRight
        val altezza = height - compoundPaddingTop - compoundPaddingBottom
        val testo = text?.toString().orEmpty()
        if (larghezza <= 0 || altezza <= 0 || testo.isBlank()) return

        // Ricerca binaria della dimensione più grande che entra (precisione 1 px).
        var basso = minPx
        var alto = maxPx
        if (entra(testo, maxPx, larghezza, altezza)) {
            basso = maxPx
        } else {
            while (alto - basso > 1f) {
                val medio = (basso + alto) / 2f
                if (entra(testo, medio, larghezza, altezza)) basso = medio else alto = medio
            }
        }
        // Se nemmeno la dimensione minima entra (titolo lunghissimo) usiamo comunque la minima.
        if (textSize != basso) setTextSize(TypedValue.COMPLEX_UNIT_PX, basso)
    }

    private fun entra(testo: String, dimensione: Float, larghezza: Int, altezza: Int): Boolean {
        pennello.set(paint)
        pennello.textSize = dimensione
        // 1) Nessuna parola più larga della riga.
        for (parola in testo.split(Regex("\\s+"))) {
            if (parola.isNotEmpty() && pennello.measureText(parola) > larghezza) return false
        }
        // 2) Tutto il testo nell'altezza disponibile.
        val layout = StaticLayout.Builder.obtain(testo, 0, testo.length, pennello, larghezza)
            .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .setIncludePad(includeFontPadding)
            .setLineSpacing(lineSpacingExtra, lineSpacingMultiplier)
            .build()
        return layout.height <= altezza
    }

    private fun sp(valore: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, valore, resources.displayMetrics)
}
