package khanzaantrianloket;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import javax.swing.Timer;

/** Kartu monitor untuk satu jenis antrean: judul, nomor besar, loket. */
final class KartuAntrian extends JComponent {

    private final String judul;
    private final String kode;
    private final Color aksen;
    private double s = 1.0;          // skala mengikuti ukuran kartu
    private String nomor;
    private String loket = "-";
    private boolean aktif;          // sudah pernah dipanggil
    private boolean berkedip;       // sedang dipanggil (animasi)
    private boolean fase;
    private int sisaKedip;
    private final Timer timerKedip;

    KartuAntrian(String judul, String kode, Color aksen) {
        this.judul = judul;
        this.kode = kode;
        this.aksen = aksen;
        this.nomor = kode + "-000";
        setOpaque(false);
        timerKedip = new Timer(450, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                fase = !fase;
                if (--sisaKedip <= 0) {
                    berkedip = false;
                    fase = false;
                    timerKedip.stop();
                }
                repaint();
            }
        });
    }

    /** Perbarui isi kartu. {@code dipanggil} true memicu animasi "sedang dipanggil". */
    void tampilkan(String nomorBaru, String loketBaru, boolean dipanggil) {
        this.nomor = nomorBaru;
        this.loket = loketBaru == null || loketBaru.trim().isEmpty() ? "-" : loketBaru.trim();
        this.aktif = true;
        if (dipanggil) {
            berkedip = true;
            fase = true;
            sisaKedip = 16;
            timerKedip.restart();
        }
        repaint();
    }

    void kosongkan() {
        timerKedip.stop();
        berkedip = false;
        fase = false;
        aktif = false;
        nomor = kode + "-000";
        loket = "-";
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Tema.halus(g);
        int w = getWidth(), h = getHeight();
        s = Math.min(w / 560.0, h / 500.0);
        int m = (int) (14 * s);                       // ruang bayangan
        double r = 30 * s;
        double x = m, y = m * 0.6, cw = w - 2 * m, ch = h - 2 * m;

        // bayangan lembut
        for (int i = 8; i >= 1; i--) {
            g.setColor(new Color(15, 42, 71, 5));
            g.fill(new RoundRectangle2D.Double(x - i * s, y - i * s * 0.2 + i * s * 0.9,
                    cw + 2 * i * s, ch + 2 * i * s * 0.3, r + i * s, r + i * s));
        }
        Shape badan = new RoundRectangle2D.Double(x, y, cw, ch, r, r);
        g.setColor(Tema.KARTU);
        g.fill(badan);

        // pita judul
        double hh = ch * 0.19;
        Area pita = new Area(badan);
        pita.intersect(new Area(new Rectangle2D.Double(x, y, cw, hh)));
        g.setPaint(new GradientPaint((float) x, (float) y, aksen,
                (float) (x + cw), (float) y, aksen.darker()));
        g.fill(pita);

        // judul
        g.setColor(Color.WHITE);
        double ut = 44 * s;
        double lebarJudul = cw - 34 * s - (hh * 0.62) - 34 * s - 24 * s;   // sisa ruang di kiri lencana
        g.setFont(Tema.font(Font.BOLD, ut));
        while (g.getFontMetrics().stringWidth(judul) > lebarJudul && ut > 14) {
            ut -= 2;
            g.setFont(Tema.font(Font.BOLD, ut));
        }
        FontMetrics fm = g.getFontMetrics();
        g.drawString(judul, (float) (x + 34 * s), (float) (y + hh / 2 + fm.getAscent() / 2 - fm.getDescent() / 2));

        // lencana huruf
        double d = hh * 0.62;
        double bx = x + cw - 34 * s - d, by = y + (hh - d) / 2;
        g.setColor(new Color(255, 255, 255, 60));
        g.fill(new Ellipse2D.Double(bx, by, d, d));
        g.setColor(Color.WHITE);
        g.setFont(Tema.font(Font.BOLD, d * 0.58));
        fm = g.getFontMetrics();
        g.drawString(kode, (float) (bx + (d - fm.stringWidth(kode)) / 2),
                (float) (by + d / 2 + fm.getAscent() / 2 - fm.getDescent() / 2));

        // keterangan atas nomor
        String ket = berkedip ? "SEDANG DIPANGGIL" : "NOMOR ANTRIAN";
        Color warnaKet = berkedip ? aksen : Tema.TEKS_REDUP;
        g.setFont(Tema.font(Font.BOLD, 28 * s));
        fm = g.getFontMetrics();
        String spasi = renggang(ket);
        g.setColor(warnaKet);
        g.drawString(spasi, (float) (x + (cw - fm.stringWidth(spasi)) / 2), (float) (y + hh + ch * 0.12));

        // nomor besar (mengecil otomatis bila terlalu lebar)
        double ukuran = 190 * s;
        Font fn = Tema.font(Font.BOLD, ukuran);
        g.setFont(fn);
        while (g.getFontMetrics().stringWidth(nomor) > cw * 0.88 && ukuran > 40) {
            ukuran -= 4;
            fn = Tema.font(Font.BOLD, ukuran);
            g.setFont(fn);
        }
        fm = g.getFontMetrics();
        g.setColor(aktif ? aksen.darker() : Tema.alpha(Tema.TEKS_REDUP, 110));
        double cy = y + hh + (ch - hh) * 0.46;
        g.drawString(nomor, (float) (x + (cw - fm.stringWidth(nomor)) / 2),
                (float) (cy + fm.getAscent() / 2 - fm.getDescent() / 2));

        // garis pemisah
        g.setColor(Tema.GARIS);
        g.setStroke(new BasicStroke((float) (2 * s)));
        double gy = y + ch * 0.74;
        g.draw(new java.awt.geom.Line2D.Double(x + 40 * s, gy, x + cw - 40 * s, gy));

        // kapsul loket
        String teksLoket = "LOKET  " + loket;
        g.setFont(Tema.font(Font.BOLD, 52 * s));
        fm = g.getFontMetrics();
        double pw = Math.max(fm.stringWidth(teksLoket) + 90 * s, cw * 0.5), ph = ch * 0.14;
        double px = x + (cw - pw) / 2, py = y + ch * 0.80;
        if (aktif) {
            g.setPaint(new GradientPaint((float) px, (float) py, aksen,
                    (float) (px + pw), (float) py, aksen.darker()));
            g.fill(new RoundRectangle2D.Double(px, py, pw, ph, ph, ph));
            g.setColor(Color.WHITE);
        } else {
            g.setColor(new Color(0xEEF1F5));
            g.fill(new RoundRectangle2D.Double(px, py, pw, ph, ph, ph));
            g.setColor(Tema.TEKS_REDUP);
        }
        g.drawString(teksLoket, (float) (px + (pw - fm.stringWidth(teksLoket)) / 2),
                (float) (py + ph / 2 + fm.getAscent() / 2 - fm.getDescent() / 2));

        // sorot saat dipanggil
        if (berkedip) {
            g.setStroke(new BasicStroke((float) (fase ? 9 * s : 4 * s)));
            g.setColor(Tema.alpha(aksen, fase ? 255 : 120));
            g.draw(new RoundRectangle2D.Double(x, y, cw, ch, r, r));
        }
        g.dispose();
    }

    private static String renggang(String t) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            sb.append(t.charAt(i));
            if (i < t.length() - 1) sb.append(' ').append(' ');
        }
        return sb.toString();
    }
}
