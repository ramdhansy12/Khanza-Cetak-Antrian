package khanzaantrianloket;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JPanel;

/** Panel gambar informasi (iklan/pengumuman): mengisi area tanpa mengubah rasio. */
final class PanelGambar extends JPanel {

    private ImageIcon gambar;

    PanelGambar() {
        setOpaque(true);
        setBackground(Tema.LATAR);
    }

    void setGambar(ImageIcon ikon) {
        this.gambar = ikon;
        repaint();
    }

    boolean adaGambar() {
        return gambar != null && gambar.getIconWidth() > 0;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (!adaGambar()) return;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double rasio = Math.min((double) getWidth() / gambar.getIconWidth(),
                (double) getHeight() / gambar.getIconHeight());
        int w = (int) (gambar.getIconWidth() * rasio), h = (int) (gambar.getIconHeight() * rasio);
        g.drawImage(gambar.getImage(), (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
        g.dispose();
    }
}
