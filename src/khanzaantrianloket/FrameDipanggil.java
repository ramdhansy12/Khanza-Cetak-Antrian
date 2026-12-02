package khanzaantrianloket;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import javax.swing.Timer;

/** Frame besar di monitor: hanya menampilkan antrean yang paling akhir dipanggil. */
final class FrameDipanggil extends JComponent {

    private String jenis = "", nomor = "", loket = "";
    private boolean fase;
    private int sisaKedip;
    private final Timer timerKedip;

    FrameDipanggil() {
        timerKedip = new Timer(450, new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) {
                fase = !fase;
                if (--sisaKedip <= 0) {
                    fase = false;
                    timerKedip.stop();
                }
                repaint();
            }
        });
    }

    void tampilkan(String jenisBaru, String nomorBaru, String loketBaru, boolean berkedip) {
        jenis = jenisBaru;
        nomor = nomorBaru;
        loket = loketBaru == null || loketBaru.trim().isEmpty() ? "-" : loketBaru.trim();
        timerKedip.stop();
        fase = berkedip;
        sisaKedip = 16;
        if (berkedip) timerKedip.start();
        repaint();
    }

    void kosongkan() {
        timerKedip.stop();
        fase = false;
        jenis = nomor = loket = "";
        repaint();
    }

    boolean menampilkan(String j) {
        return jenis.equals(j);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Tema.halus(g);
        int w = getWidth(), h = getHeight();
        boolean ada = !nomor.isEmpty();
        Color aksen = "B".equals(jenis) ? Tema.BPJS : "U".equals(jenis) ? Tema.UMUM
                : "A".equals(jenis) ? Tema.ASURANSI : Tema.NAVY_TERANG;
        String nama = "B".equals(jenis) ? "BPJS" : "U".equals(jenis) ? "UMUM / CASH"
                : "A".equals(jenis) ? "ASURANSI" : "";
        float tebal = Math.max(4f, h * (fase ? 0.030f : 0.016f));
        double r = h * 0.07;

        // badan + bingkai tebal
        g.setColor(fase ? new Color(0xFFF8E1) : Color.WHITE);
        g.fill(new RoundRectangle2D.Double(0, 0, w, h, r, r));
        g.setStroke(new BasicStroke(tebal));
        g.setColor(aksen);
        g.draw(new RoundRectangle2D.Double(tebal / 2, tebal / 2, w - tebal, h - tebal, r, r));

        String judul = ada ? "SEDANG DIPANGGIL  •  " + nama : "NOMOR ANTRIAN DIPANGGIL";
        tulis(g, judul, h * 0.085, w * 0.9, h * 0.14, ada ? aksen.darker() : Tema.TEKS_REDUP);
        tulis(g, ada ? nomor : "---", h * 0.50, w * 0.88, h * 0.47,
                ada ? aksen.darker() : Tema.alpha(Tema.TEKS_REDUP, 110));

        // pita loket
        double px = w * 0.08, py = h * 0.74, pw = w * 0.84, ph = h * 0.18;
        if (ada) {
            g.setPaint(new GradientPaint((float) px, (float) py, aksen,
                    (float) (px + pw), (float) py, aksen.darker()));
        } else {
            g.setColor(new Color(0xEEF1F5));
        }
        g.fill(new RoundRectangle2D.Double(px, py, pw, ph, ph, ph));
        tulis(g, ada ? "SILAKAN MENUJU LOKET " + loket : "Mohon menunggu", h * 0.095, pw * 0.9,
                py + ph / 2, ada ? Color.WHITE : Tema.TEKS_REDUP);
        g.dispose();
    }

    /** Tulis di tengah (horizontal) pada ketinggian {@code cy}, mengecil bila terlalu lebar. */
    private void tulis(Graphics2D g, String teks, double ukuran, double lebarMaks, double cy, Color warna) {
        g.setFont(Tema.font(Font.BOLD, ukuran));
        while (g.getFontMetrics().stringWidth(teks) > lebarMaks && ukuran > 10) {
            ukuran -= 2;
            g.setFont(Tema.font(Font.BOLD, ukuran));
        }
        FontMetrics fm = g.getFontMetrics();
        g.setColor(warna);
        g.drawString(teks, (float) ((getWidth() - fm.stringWidth(teks)) / 2.0),
                (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0));
    }
}
