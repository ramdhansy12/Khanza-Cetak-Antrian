package widget;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JButton;

/** Tombol datar dengan sudut membulat (isi penuh atau garis tepi). */
public class TombolModern extends JButton {

    private final Color warna;
    private final boolean garis;
    private boolean hover;

    public TombolModern(String teks, Color warna, boolean garis) {
        super(teks);
        this.warna = warna;
        this.garis = garis;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFont(getFont().deriveFont(Font.BOLD, 14f));
        setPreferredSize(new Dimension(120, 42));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
        });
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        int w = getWidth(), h = getHeight(), r = Math.min(14, h / 2);
        Color dasar = !isEnabled() ? new Color(0xC9D1DB)
                : getModel().isPressed() ? warna.darker().darker()
                : hover ? (garis ? new Color(warna.getRed(), warna.getGreen(), warna.getBlue(), 28) : warna.darker())
                : warna;
        Color teks;
        if (garis) {
            g.setColor(hover ? dasar : Color.WHITE);
            g.fillRoundRect(0, 0, w - 1, h - 1, r, r);
            g.setColor(isEnabled() ? warna : dasar);
            g.drawRoundRect(1, 1, w - 3, h - 3, r, r);
            teks = isEnabled() ? warna : Color.GRAY;
        } else {
            g.setColor(dasar);
            g.fillRoundRect(0, 0, w, h, r, r);
            teks = Color.WHITE;
        }
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        g.setColor(teks);
        g.drawString(getText(), (w - fm.stringWidth(getText())) / 2,
                (h + fm.getAscent() - fm.getDescent()) / 2);
        g.dispose();
    }
}
