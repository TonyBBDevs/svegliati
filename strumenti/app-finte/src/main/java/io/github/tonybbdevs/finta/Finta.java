// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tonybbdevs.finta;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

/** Schermata vuota dell'app finta: si vede solo per un attimo, dietro lo schermo di blocco. */
public class Finta extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView testo = new TextView(this);
        testo.setText(getString(R.string.nome));
        testo.setTextSize(28f);
        testo.setGravity(Gravity.CENTER);
        setContentView(testo);
    }
}
