package khanzaantrianloket;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.JComponent;
import javax.swing.Timer;

/** Teks berjalan halus (per piksel) menggantikan pergeseran huruf per huruf. */
final class TeksBerjalan extends JComponent {

    private String teks = "";
    private double offset;
    private final double kecepatan;
    private final Timer timer;

    TeksBerjalan(double skala) {
        this.kecepatan = Math.max(2, 3 * skala);
        setOpaque(true);
        setBackground(Tema.NAVY);
        setForeground(Color.WHITE);
        setFont(Tema.font(java.awt.Font.PLAIN, 38 * skala));
        offset = 0;
        timer = new Timer(30, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (teks.isEmpty() || !isShowing()) return;
                offset -= kecepatan;
                FontMetrics fm = getFontMetrics(getFont());
                if (offset < -(fm.stringWidth(teks) + 120)) offset = getWidth();
                repaint();
            }
        });
        timer.start();
    }

    void setTeks(String t) {
        this.teks = t == null ? "" : t.trim();
        this.offset = getWidth();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Tema.halus(g);
        g.setPaint(new GradientPaint(0, 0, Tema.NAVY, getWidth(), 0, Tema.NAVY_TERANG));
        g.fillRect(0, 0, getWidth(), getHeight());
        if (!teks.isEmpty()) {
            g.setFont(getFont());
            g.setColor(getForeground());
            FontMetrics fm = g.getFontMetrics();
            g.drawString(teks, (float) offset, (getHeight() + fm.getAscent() - fm.getDescent()) / 2f);
        }
        g.dispose();
    }
}
