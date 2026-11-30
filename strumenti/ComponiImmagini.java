// SPDX-License-Identifier: GPL-3.0-or-later
//
// Immagini per Play Store e F-Droid:
// - screenshot "con scritta": sfondo rosso, frase in alto, schermata del telefono sotto
//   (1080×1920: Play vuole il lato lungo al massimo il doppio di quello corto, e lo
//   screenshot grezzo 1080×2400 non lo rispetta);
// - grafica in evidenza 1024×500 (icona + nome + frase).
//
// Uso (dalla cartella del progetto, basta il JDK):
//   java strumenti/ComponiImmagini.java strumenti/foto-originali fastlane/metadata/android/it-IT/images
//
// Le foto originali si scattano sull'emulatore (vedi docs/screenshot.md).

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

public class ComponiImmagini {

    static final Color ROSSO = new Color(0xFF, 0x1A, 0x1A);
    static final Color NERO = Color.BLACK;
    static final Color BORDO = new Color(0x3A, 0x3A, 0x3A);

    /** Foto originale → frase in alto. L'ordine è quello degli screenshot su Play. */
    static final String[][] SCREENSHOT = {
        {"1_blocco_countdown.png", "Pensa perché lo stai facendo"},
        {"5_blocco_pulsanti.png", "Scegli ancora di entrare?"},
        {"3_principale.png", "Quante volte puoi resistere?"},
        {"4_impostazioni.png", "Frase e timer, come vuoi tu"},
        {"2_consenso.png", "I tuoi dati restano sul telefono"},
    };

    public static void main(String[] argomenti) throws Exception {
        if (argomenti.length != 2) {
            System.err.println("Uso: java strumenti/ComponiImmagini.java <cartella foto> <cartella images di fastlane>");
            System.exit(1);
        }
        File foto = new File(argomenti[0]);
        File images = new File(argomenti[1]);
        File telefono = new File(images, "phoneScreenshots");
        telefono.mkdirs();
        for (int i = 0; i < SCREENSHOT.length; i++) {
            BufferedImage originale = ImageIO.read(new File(foto, SCREENSHOT[i][0]));
            File uscita = new File(telefono, (i + 1) + ".png");
            ImageIO.write(screenshot(originale, SCREENSHOT[i][1]), "png", uscita);
            System.out.println("Scritto " + uscita);
        }
        File grafica = new File(images, "featureGraphic.png");
        ImageIO.write(graficaInEvidenza(), "png", grafica);
        System.out.println("Scritto " + grafica);
    }

    static Graphics2D prepara(BufferedImage immagine) {
        Graphics2D g = immagine.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    /** Carattere in grassetto: Segoe UI su Windows, altrimenti il sans-serif di sistema. */
    static Font grassetto(float dimensione) {
        Font f = new Font("Segoe UI", Font.BOLD, 10);
        if (!f.getFamily().equals("Segoe UI")) f = new Font(Font.SANS_SERIF, Font.BOLD, 10);
        return f.deriveFont(dimensione);
    }

    static Font normale(float dimensione) {
        Font f = new Font("Segoe UI", Font.PLAIN, 10);
        if (!f.getFamily().equals("Segoe UI")) f = new Font(Font.SANS_SERIF, Font.PLAIN, 10);
        return f.deriveFont(dimensione);
    }

    /**
     * Come [righe], ma se servono due righe le rende di lunghezza simile
     * ("Una pausa prima / dei social" invece di "Una pausa prima dei / social").
     */
    static List<String> righeBilanciate(String testo, FontMetrics fm, int larghezza) {
        List<String> semplici = righe(testo, fm, larghezza);
        if (semplici.size() != 2) return semplici;
        String[] parole = testo.split(" ");
        List<String> migliori = semplici;
        int migliore = Integer.MAX_VALUE;
        for (int i = 1; i < parole.length; i++) {
            String prima = String.join(" ", java.util.Arrays.copyOfRange(parole, 0, i));
            String seconda = String.join(" ", java.util.Arrays.copyOfRange(parole, i, parole.length));
            int massimo = Math.max(fm.stringWidth(prima), fm.stringWidth(seconda));
            if (massimo <= larghezza && massimo < migliore) {
                migliore = massimo;
                migliori = List.of(prima, seconda);
            }
        }
        return migliori;
    }

    /** Divide [testo] in righe larghe al massimo [larghezza] pixel. */
    static List<String> righe(String testo, FontMetrics fm, int larghezza) {
        List<String> righe = new ArrayList<>();
        StringBuilder riga = new StringBuilder();
        for (String parola : testo.split(" ")) {
            String prova = riga.length() == 0 ? parola : riga + " " + parola;
            if (fm.stringWidth(prova) > larghezza && riga.length() > 0) {
                righe.add(riga.toString());
                riga = new StringBuilder(parola);
            } else {
                riga = new StringBuilder(prova);
            }
        }
        if (riga.length() > 0) righe.add(riga.toString());
        return righe;
    }

    static BufferedImage screenshot(BufferedImage originale, String frase) {
        int larghezza = 1080, altezza = 1920;
        BufferedImage immagine = new BufferedImage(larghezza, altezza, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = prepara(immagine);
        g.setColor(ROSSO);
        g.fillRect(0, 0, larghezza, altezza);

        // Frase in alto, centrata, al massimo su due righe.
        g.setFont(grassetto(76f));
        FontMetrics fm = g.getFontMetrics();
        List<String> righe = righeBilanciate(frase, fm, 940);
        int altezzaRiga = fm.getHeight();
        int zonaTesto = 400;
        int y = (zonaTesto - righe.size() * altezzaRiga) / 2 + fm.getAscent() + 20;
        g.setColor(NERO);
        for (String riga : righe) {
            g.drawString(riga, (larghezza - fm.stringWidth(riga)) / 2, y);
            y += altezzaRiga;
        }

        // Schermata del telefono, rimpicciolita, con angoli arrotondati e bordo scuro.
        int altezzaFoto = altezza - zonaTesto - 60;
        int larghezzaFoto = originale.getWidth() * altezzaFoto / originale.getHeight();
        int x = (larghezza - larghezzaFoto) / 2;
        int top = zonaTesto;
        Shape forma = new RoundRectangle2D.Double(x, top, larghezzaFoto, altezzaFoto, 56, 56);
        g.setClip(forma);
        g.drawImage(originale, x, top, larghezzaFoto, altezzaFoto, null);
        g.setClip(null);
        g.setStroke(new BasicStroke(6f));
        g.setColor(NERO);
        g.draw(forma);
        g.dispose();
        return immagine;
    }

    /** Stesso disegno dell'icona (ic_launcher_foreground.xml) nel riquadro 108×108, a partire da (x, y). */
    static void icona(Graphics2D g, double x, double y, double lato) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x, y);
        g2.scale(lato / 108.0, lato / 108.0);
        Path2D occhio = new Path2D.Double();
        occhio.moveTo(16, 54);
        occhio.quadTo(54, 16, 92, 54);
        occhio.quadTo(54, 92, 16, 54);
        occhio.closePath();
        g2.setColor(NERO);
        g2.fill(occhio);
        g2.setColor(ROSSO);
        g2.fill(new Ellipse2D.Double(35, 35, 38, 38));
        g2.setColor(NERO);
        g2.fill(new RoundRectangle2D.Double(50, 41, 8, 17, 8, 8));
        g2.fill(new Ellipse2D.Double(54 - 4.3, 65 - 4.3, 8.6, 8.6));
        g2.dispose();
    }

    static BufferedImage graficaInEvidenza() {
        int larghezza = 1024, altezza = 500;
        BufferedImage immagine = new BufferedImage(larghezza, altezza, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = prepara(immagine);
        g.setColor(ROSSO);
        g.fillRect(0, 0, larghezza, altezza);

        // Occhio a sinistra (centro verticale 250), testo a destra, margini simili ai lati.
        icona(g, 60, 70, 360);

        g.setColor(NERO);
        g.setFont(grassetto(112f));
        g.drawString("Svegliati!", 410, 240);
        g.setFont(normale(44f));
        FontMetrics fm = g.getFontMetrics();
        int y = 310;
        // Righe scelte a mano: il punto in cui andare a capo deve avere senso.
        for (String riga : List.of("Pochi secondi di pausa", "prima dei social")) {
            g.drawString(riga, 416, y);
            y += fm.getHeight();
        }
        g.dispose();
        return immagine;
    }
}
