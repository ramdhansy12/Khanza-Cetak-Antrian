package khanzaantrianloket;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/** Daftar di panel operator: antrean yang menunggu dan yang sudah dipanggil. */
final class DaftarAntrian extends JPanel {

    /** Klik sekali = isi kolom nomor, klik dua kali = langsung panggil. */
    interface Aksi {
        void pilih(String nomor);
        void panggil(String nomor);
    }

    private final DefaultTableModel menunggu = model("Nomor", "Diambil");
    private final DefaultTableModel dipanggil = model("Nomor", "Loket", "Jam");
    private final JLabel judulMenunggu = judul(), judulDipanggil = judul(), ringkas = judul();
    private String nomorBerikut;

    DaftarAntrian(Aksi aksi) {
        super(new BorderLayout(0, 8));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(18, 0, 8, 22));
        JPanel dua = new JPanel(new GridLayout(1, 2, 12, 0));
        dua.setOpaque(false);
        dua.add(kolom(judulMenunggu, menunggu, aksi));
        dua.add(kolom(judulDipanggil, dipanggil, aksi));
        add(ringkas, BorderLayout.NORTH);
        add(dua, BorderLayout.CENTER);
        JLabel petunjuk = new JLabel("Klik = pilih nomor, klik dua kali = panggil.");
        petunjuk.setFont(Tema.font(Font.PLAIN, 12));
        petunjuk.setForeground(Tema.TEKS_REDUP);
        add(petunjuk, BorderLayout.SOUTH);
    }

    void tampilkan(RiwayatAntrian.Isi isi) {
        nomorBerikut = isi.menunggu.isEmpty() ? null : isi.menunggu.get(0)[0];
        ringkas.setText("ANTRIAN HARI INI  •  diambil pasien: " + isi.diambil);
        judulMenunggu.setText("BELUM DIPANGGIL (" + isi.menunggu.size() + ")");
        judulDipanggil.setText("SUDAH DIPANGGIL (" + isi.dipanggil.size() + ")");
        ganti(menunggu, isi.menunggu);
        ganti(dipanggil, isi.dipanggil);
    }

    /** Nomor terkecil yang masih menunggu, atau null. */
    String berikutnya() {
        return nomorBerikut;
    }

    /** Hanya memuat ulang bila isinya berubah, agar pilihan dan posisi gulir tidak hilang. */
    private static void ganti(DefaultTableModel m, List<String[]> baris) {
        boolean sama = m.getRowCount() == baris.size();
        for (int i = 0; sama && i < baris.size(); i++) {
            for (int k = 0; k < m.getColumnCount(); k++) {
                sama &= String.valueOf(m.getValueAt(i, k)).equals(String.valueOf(baris.get(i)[k]));
            }
        }
        if (sama) return;
        m.setRowCount(0);
        for (String[] b : baris) m.addRow(b);
    }

    private static JPanel kolom(JLabel judul, DefaultTableModel m, final Aksi aksi) {
        final JTable t = new JTable(m);
        t.setFont(Tema.font(Font.BOLD, 15));
        t.setRowHeight(28);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setShowVerticalLines(false);
        t.setGridColor(Tema.GARIS);
        t.getTableHeader().setReorderingAllowed(false);
        t.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                int baris = t.rowAtPoint(e.getPoint());
                if (baris < 0) return;
                String nomor = String.valueOf(t.getValueAt(baris, 0));
                if (e.getClickCount() == 2) aksi.panggil(nomor);
                else if (e.getClickCount() == 1) aksi.pilih(nomor);
            }
        });
        JScrollPane gulir = new JScrollPane(t);
        gulir.getViewport().setBackground(Color.WHITE);
        gulir.setBorder(BorderFactory.createLineBorder(Tema.GARIS, 1));
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        p.add(judul, BorderLayout.NORTH);
        p.add(gulir, BorderLayout.CENTER);
        return p;
    }

    private static DefaultTableModel model(String... kolom) {
        return new DefaultTableModel(kolom, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    private static JLabel judul() {
        JLabel l = new JLabel(" ");
        l.setFont(Tema.font(Font.BOLD, 12));
        l.setForeground(Tema.TEKS_REDUP);
        return l;
    }
}
