package khanzaantrianloket;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Warna dan font tunggal agar seluruh tampilan konsisten. */
final class Tema {

    static final Color NAVY = new Color(0x0F2A47);
    static final Color NAVY_TERANG = new Color(0x1B4F7F);
    static final Color LATAR = new Color(0xEDF2F7);
    static final Color KARTU = Color.WHITE;
    static final Color TEKS = new Color(0x1F2A37);
    static final Color TEKS_REDUP = new Color(0x6B7787);
    static final Color GARIS = new Color(0xD9E1EA);

    static final Color BPJS = new Color(0x1F6FD1);
    static final Color UMUM = new Color(0x1B9A5F);
    static final Color ASURANSI = new Color(0xE0861B);

    private static final String FAMILI = pilihFamili();

    private Tema() { }

    private static String pilihFamili() {
        Set<String> ada = new HashSet<String>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : new String[]{"Segoe UI", "Inter", "Roboto", "Open Sans", "Helvetica Neue", "Arial"}) {
            if (ada.contains(f)) return f;
        }
        return Font.SANS_SERIF;
    }

    static Font font(int gaya, double ukuran) {
        return new Font(FAMILI, gaya, (int) Math.round(ukuran));
    }

    static void halus(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }
}
