// SPDX-License-Identifier: GPL-3.0-or-later
//
// Crea il PNG quadrato dell'icona di Svegliati! (Play Store e F-Droid) con lo stesso disegno
// di app/src/main/res/drawable/ic_launcher_foreground.xml, nel riquadro 108×108.
// Il quadrato è pieno, senza angoli arrotondati: li applica Google Play.
//
// Uso (dalla cartella del progetto, basta il JDK):
//   java strumenti/GeneraIcona.java fastlane/metadata/android/it-IT/images/icon.png 512

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class GeneraIcona {

    static final Color ROSSO = new Color(0xFF, 0x1A, 0x1A);
    static final Color NERO = Color.BLACK;

    public static void main(String[] argomenti) throws Exception {
        if (argomenti.length != 2) {
            System.err.println("Uso: java strumenti/GeneraIcona.java <file.png> <lato in pixel>");
            System.exit(1);
        }
        File destinazione = new File(argomenti[0]);
        int lato = Integer.parseInt(argomenti[1]);

        BufferedImage immagine = new BufferedImage(lato, lato, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = immagine.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(lato / 108.0, lato / 108.0);

        // Sfondo rosso
        g.setColor(ROSSO);
        g.fillRect(0, 0, 108, 108);

        // Occhio nero: M16,54 Q54,16 92,54 Q54,92 16,54 Z
        Path2D occhio = new Path2D.Double();
        occhio.moveTo(16, 54);
        occhio.quadTo(54, 16, 92, 54);
        occhio.quadTo(54, 92, 16, 54);
        occhio.closePath();
        g.setColor(NERO);
        g.fill(occhio);

        // Pupilla rossa (centro 54,54, raggio 19)
        g.setColor(ROSSO);
        g.fill(new Ellipse2D.Double(35, 35, 38, 38));

        // "!": asta (x 50, y 41, 8×17, angoli 4) e punto (centro 54,65, raggio 4.3)
        g.setColor(NERO);
        g.fill(new RoundRectangle2D.Double(50, 41, 8, 17, 8, 8));
        g.fill(new Ellipse2D.Double(54 - 4.3, 65 - 4.3, 8.6, 8.6));

        g.dispose();
        if (destinazione.getParentFile() != null) destinazione.getParentFile().mkdirs();
        ImageIO.write(immagine, "png", destinazione);
        System.out.println("Scritto " + destinazione + " (" + lato + "×" + lato + ")");
    }
}
