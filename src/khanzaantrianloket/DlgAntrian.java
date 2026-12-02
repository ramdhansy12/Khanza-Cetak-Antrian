/*
 * Aplikasi Antrian Loket - panel operator + layar monitor 3 jenis antrean
 * (BPJS / UMUM-CASH / ASURANSI).
 *
 * Catatan perubahan:
 *  - Panggilan suara kini LENGKAP: "nomor urut" + huruf jenis + nomor + "loket" + nomor loket
 *    (contoh B-001 loket 1 -> "nomor urut be satu loket satu").
 *  - Suara diputar di thread terpisah dan berurutan (tidak membekukan layar / bertabrakan).
 *  - Tampilan monitor dan panel operator didesain ulang (kode UI ditulis manual,
 *    sehingga file DlgAntrian.form tidak dipakai lagi).
 *  - Monitor: frame khusus untuk nomor yang sedang dipanggil, foto RS di kanan atas,
 *    tiga kartu di bawahnya, nama RS di bagian paling bawah.
 *  - Panel operator: daftar antrean yang belum dan sudah dipanggil.
 */
package khanzaantrianloket;

import fungsi.koneksiDB;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.sql.Blob;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JComponent;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import widget.TombolModern;

public class DlgAntrian extends javax.swing.JFrame {

    private final Connection koneksi = koneksiDB.condb();
    private final AntrianSuara suara = new AntrianSuara();

    /** Kartu monitor per kode jenis (B / U / A). */
    private final Map<String, KartuAntrian> kartu = new LinkedHashMap<String, KartuAntrian>();
    /** Nomor terakhir yang sudah diumumkan per jenis (agar tidak diulang tiap polling). */
    private final Map<String, String> terakhirDipanggil = new LinkedHashMap<String, String>();
    private boolean pembacaanPertama = true;

    // layar monitor
    private javax.swing.JFrame dlgDisplay;
    private TeksBerjalan teksBerjalan;
    private PanelGambar panelGambar;
    private JLabel lblNamaRS, lblJam, lblTanggal;
    private double skala = 1.0;

    private FrameDipanggil frameDipanggil;
    private DaftarAntrian daftar;   // hanya ada di komputer operator

    // panel operator
    private JToggleButton tglBpjs, tglUmum, tglAsuransi;
    private javax.swing.JComboBox<String> cmbLoket;
    private JTextField txtNomor;
    private JLabel lblStatus;
    private String jenisTerpilih = "B";
    private String nomorTerakhir = "", loketTerakhir = "", jenisTerakhir = "";

    /**
     * Mode aplikasi (agar panggilan bisa dari komputer lain):
     *  SEMUA    = panel operator + monitor + suara di satu komputer (perilaku lama)
     *  OPERATOR = hanya panel kontrol (komputer staf admisi), TANPA suara/monitor
     *  DISPLAY  = hanya layar monitor + suara (komputer TV)
     * Diatur lewat argumen "operator" / "display" atau file setting/mode_antrian.txt.
     */
    public static String modeApp = "SEMUA";
    private boolean bunyiDiSini() { return !"OPERATOR".equals(modeApp); }
    private boolean sinyalSiap = false;

    /** Tabel kecil penanda "panggil/ulang" agar komputer display tahu ada panggilan ulang nomor yang sama. */
    private void siapkanTabelSinyal() {
        try (java.sql.Statement st = koneksi.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS antriloket_sinyal (jenis CHAR(1) NOT NULL PRIMARY KEY, seq BIGINT NOT NULL)");
            sinyalSiap = true;
        } catch (Exception e) {
            System.out.println("Tabel antriloket_sinyal tidak dapat dibuat (panggil ulang lintas komputer nonaktif): " + e);
        }
    }

    private boolean tulisSinyal(String jenis) {
        if (!sinyalSiap) return false;
        try (PreparedStatement p = koneksi.prepareStatement(
                "REPLACE INTO antriloket_sinyal (jenis,seq) VALUES (?,?)")) {
            p.setString(1, jenis);
            p.setLong(2, System.currentTimeMillis());
            p.executeUpdate();
            return true;
        } catch (Exception e) {
            System.out.println("Gagal menulis sinyal panggilan: " + e);
            return false;
        }
    }

    private Map<String, String> bacaSinyal() {
        Map<String, String> m = new LinkedHashMap<String, String>();
        if (!sinyalSiap) return m;
        try (PreparedStatement p = koneksi.prepareStatement("SELECT jenis,seq FROM antriloket_sinyal");
                ResultSet r = p.executeQuery()) {
            while (r.next()) m.put(r.getString(1), r.getString(2));
        } catch (Exception e) { }
        return m;
    }

    /** Dipanggil dari main bila mode DISPLAY: hanya tampilkan monitor (tanpa panel operator). */
    public void mulaiDisplaySaja() {
        dlgDisplay.setDefaultCloseOperation(javax.swing.JFrame.EXIT_ON_CLOSE);
        tampilkanDisplay();
    }

    private static final DateTimeFormatter FORMAT_JAM = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter FORMAT_TANGGAL =
            DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale.forLanguageTag("id-ID"));

    public DlgAntrian(java.awt.Frame parent, boolean modal) {
        super(); // JFrame (bukan JDialog) agar ada tombol minimize; parent & modal diabaikan
        try {
            setIconImage(new ImageIcon(getClass().getResource("/picture/addressbook-edit24.png")).getImage());
        } catch (Exception ignored) { }
        setTitle("Panel Operator Antrian Admisi");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setModalExclusionType(java.awt.Dialog.ModalExclusionType.APPLICATION_EXCLUDE);

        siapkanTabelSinyal();
        RiwayatAntrian.siapkanTabel(koneksi);
        bangunPanelOperator();
        bangunDisplay();
        perbaruiDaftar();

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowOpened(java.awt.event.WindowEvent e) { if (!"OPERATOR".equals(modeApp)) tampilkanDisplay(); }
            @Override public void windowClosed(java.awt.event.WindowEvent e) { System.exit(0); }
        });

        // jam di header monitor
        Timer jam = new Timer(1000, new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { perbaruiJam(); }
        });
        jam.setInitialDelay(0);
        jam.start();

        // cek panggilan setiap 1 detik
        Timer polling = new Timer(1000, new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) {
                bacaDanTampilkanSemuaAntrean();
                perbaruiDaftar();
            }
        });
        polling.setInitialDelay(500);
        polling.start();
    }

    // =====================================================================
    //  PANEL OPERATOR
    // =====================================================================
    private void bangunPanelOperator() {
        JPanel akar = new JPanel(new BorderLayout());
        akar.setBackground(Tema.LATAR);

        // header
        JPanel header = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setPaint(new GradientPaint(0, 0, Tema.NAVY, getWidth(), 0, Tema.NAVY_TERANG));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.dispose();
            }
        };
        header.setBorder(BorderFactory.createEmptyBorder(14, 22, 14, 22));
        JLabel judul = new JLabel("Panel Operator Antrian");
        judul.setFont(Tema.font(Font.BOLD, 20));
        judul.setForeground(Color.WHITE);
        JLabel sub = new JLabel("Admisi / Pendaftaran Pasien");
        sub.setFont(Tema.font(Font.PLAIN, 13));
        sub.setForeground(new Color(0xBFD3E8));
        JPanel teks = new JPanel(new GridLayout(2, 1));
        teks.setOpaque(false);
        teks.add(judul);
        teks.add(sub);
        header.add(teks, BorderLayout.CENTER);
        akar.add(header, BorderLayout.NORTH);

        // isi
        JPanel isi = new JPanel(new GridBagLayout());
        isi.setOpaque(false);
        isi.setBorder(BorderFactory.createEmptyBorder(18, 22, 8, 22));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 6, 0);

        // jenis antrean
        c.gridy = 0;
        isi.add(label("JENIS ANTRIAN"), c);
        JPanel baris = new JPanel(new GridLayout(1, 3, 8, 0));
        baris.setOpaque(false);
        ButtonGroup grup = new ButtonGroup();
        tglBpjs = tombolJenis("BPJS", "B", Tema.BPJS, grup, baris);
        tglUmum = tombolJenis("UMUM / CASH", "U", Tema.UMUM, grup, baris);
        tglAsuransi = tombolJenis("ASURANSI", "A", Tema.ASURANSI, grup, baris);
        tglBpjs.setSelected(true);
        c.gridy = 1;
        c.insets = new Insets(0, 0, 16, 0);
        isi.add(baris, c);

        // loket & nomor
        c.gridy = 2;
        c.insets = new Insets(0, 0, 6, 0);
        JPanel judulBaris = new JPanel(new GridLayout(1, 2, 12, 0));
        judulBaris.setOpaque(false);
        judulBaris.add(label("LOKET"));
        judulBaris.add(label("NOMOR ANTRIAN"));
        isi.add(judulBaris, c);

        cmbLoket = new javax.swing.JComboBox<String>(new String[]{"1", "2", "3", "4", "5", "6", "7", "8", "9"});
        cmbLoket.setFont(Tema.font(Font.BOLD, 18));
        txtNomor = new JTextField("1");
        txtNomor.setFont(Tema.font(Font.BOLD, 18));
        txtNomor.setHorizontalAlignment(SwingConstants.CENTER);
        txtNomor.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.GARIS, 1), BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        txtNomor.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { panggilSekarang(); }
        });
        JPanel input = new JPanel(new GridLayout(1, 2, 12, 0));
        input.setOpaque(false);
        input.add(cmbLoket);
        input.add(txtNomor);
        input.setPreferredSize(new Dimension(100, 44));
        c.gridy = 3;
        c.insets = new Insets(0, 0, 18, 0);
        isi.add(input, c);

        // tombol utama
        TombolModern btnPanggil = new TombolModern("PANGGIL", Tema.BPJS, false);
        btnPanggil.setFont(Tema.font(Font.BOLD, 18));
        btnPanggil.setPreferredSize(new Dimension(100, 54));
        btnPanggil.setMnemonic('P');
        btnPanggil.setToolTipText("Alt+P / Enter");
        btnPanggil.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { panggilSekarang(); }
        });
        TombolModern btnBerikut = new TombolModern("PANGGIL BERIKUTNYA", Tema.UMUM, false);
        btnBerikut.setFont(Tema.font(Font.BOLD, 15));
        btnBerikut.setMnemonic('B');
        btnBerikut.setToolTipText("Alt+B: panggil nomor terkecil yang belum dipanggil");
        btnBerikut.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { panggilBerikutnya(); }
        });
        JPanel utama = new JPanel(new GridLayout(2, 1, 0, 8));
        utama.setOpaque(false);
        utama.add(btnPanggil);
        utama.add(btnBerikut);
        utama.setPreferredSize(new Dimension(100, 104));
        c.gridy = 4;
        c.insets = new Insets(0, 0, 10, 0);
        isi.add(utama, c);

        JPanel baris2 = new JPanel(new GridLayout(1, 3, 8, 0));
        baris2.setOpaque(false);
        TombolModern btnUlang = new TombolModern("Ulangi Suara", Tema.NAVY_TERANG, true);
        btnUlang.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { ulangiSuara(); }
        });
        TombolModern btnReset = new TombolModern("Reset Nomor", Tema.TEKS_REDUP, true);
        btnReset.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { txtNomor.setText("1"); }
        });
        TombolModern btnStop = new TombolModern("Stop", new Color(0xC8372D), true);
        btnStop.setToolTipText("Hapus status panggilan untuk jenis yang dipilih");
        btnStop.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { hentikanJenis(); }
        });
        baris2.add(btnUlang);
        baris2.add(btnReset);
        baris2.add(btnStop);
        c.gridy = 5;
        c.insets = new Insets(0, 0, 0, 0);
        isi.add(baris2, c);
        isi.setPreferredSize(new Dimension(440, 360));
        akar.add(isi, BorderLayout.WEST);

        daftar = new DaftarAntrian(new DaftarAntrian.Aksi() {
            @Override public void pilih(String nomor) { txtNomor.setText(nomor); }
            @Override public void panggil(String nomor) {
                txtNomor.setText(nomor);
                panggilSekarang();
            }
        });
        akar.add(daftar, BorderLayout.CENTER);

        // footer
        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.GARIS),
                BorderFactory.createEmptyBorder(10, 22, 12, 22)));
        footer.setBackground(Color.WHITE);
        lblStatus = new JLabel("Siap memanggil.");
        lblStatus.setFont(Tema.font(Font.PLAIN, 13));
        lblStatus.setForeground(Tema.TEKS_REDUP);
        JPanel kanan = new JPanel(new GridLayout(1, 0, 8, 0));
        kanan.setOpaque(false);
        TombolModern btnDisplay = new TombolModern("Tampilkan Monitor", Tema.NAVY_TERANG, true);
        btnDisplay.setMnemonic('D');
        btnDisplay.setToolTipText("Alt+D");
        btnDisplay.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { tampilkanDisplay(); }
        });
        TombolModern btnKeluar = new TombolModern("Keluar", Tema.TEKS_REDUP, true);
        btnKeluar.setMnemonic('K');
        btnKeluar.setToolTipText("Alt+K");
        btnKeluar.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { System.exit(0); }
        });
        TombolModern btnKecil = new TombolModern("Minimize", Tema.NAVY_TERANG, true);
        btnKecil.setMnemonic('M');
        btnKecil.setToolTipText("Alt+M");
        btnKecil.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { setExtendedState(java.awt.Frame.ICONIFIED); }
        });
        if (!"OPERATOR".equals(modeApp)) kanan.add(btnDisplay);
        kanan.add(btnKecil);
        kanan.add(btnKeluar);
        kanan.setPreferredSize(new Dimension("OPERATOR".equals(modeApp) ? 260 : 420, 40));
        footer.add(lblStatus, BorderLayout.CENTER);
        footer.add(kanan, BorderLayout.EAST);
        akar.add(footer, BorderLayout.SOUTH);

        setContentPane(akar);
        setSize(1060, 600);
        setMinimumSize(new Dimension(960, 560));
        setLocationRelativeTo(null);
    }

    private JLabel label(String t) {
        JLabel l = new JLabel(t);
        l.setFont(Tema.font(Font.BOLD, 12));
        l.setForeground(Tema.TEKS_REDUP);
        return l;
    }

    private JToggleButton tombolJenis(String teks, final String kode, final Color warna,
            ButtonGroup grup, JPanel induk) {
        final JToggleButton t = new JToggleButton(teks) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Tema.halus(g);
                int w = getWidth(), h = getHeight();
                boolean pilih = isSelected();
                g.setColor(pilih ? warna : Color.WHITE);
                g.fillRoundRect(0, 0, w - 1, h - 1, 14, 14);
                g.setColor(pilih ? warna : Tema.GARIS);
                g.drawRoundRect(0, 0, w - 1, h - 1, 14, 14);
                g.setFont(getFont());
                g.setColor(pilih ? Color.WHITE : Tema.TEKS);
                java.awt.FontMetrics fm = g.getFontMetrics();
                g.drawString(getText(), (w - fm.stringWidth(getText())) / 2,
                        (h + fm.getAscent() - fm.getDescent()) / 2);
                g.dispose();
            }
        };
        t.setContentAreaFilled(false);
        t.setBorderPainted(false);
        t.setFocusPainted(false);
        t.setFont(Tema.font(Font.BOLD, 14));
        t.setPreferredSize(new Dimension(100, 48));
        t.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        t.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) {
                jenisTerpilih = kode;
                perbaruiDaftar();
            }
        });
        grup.add(t);
        induk.add(t);
        return t;
    }

    // =====================================================================
    //  AKSI OPERATOR
    // =====================================================================
    private void panggilSekarang() {
        String jenis = jenisTerpilih;
        String nomor = formatNomor(jenis, txtNomor.getText());
        String loket = String.valueOf(cmbLoket.getSelectedItem());
        try {
            try (PreparedStatement hapus = koneksi.prepareStatement("DELETE FROM antriloket WHERE jenis=?")) {
                hapus.setString(1, jenis);
                hapus.executeUpdate();
            }
            try (PreparedStatement simpan = koneksi.prepareStatement(
                    "INSERT INTO antriloket (loket,antrian,jenis) VALUES (?,?,?)")) {
                simpan.setString(1, loket);
                simpan.setString(2, nomor);
                simpan.setString(3, jenis);
                simpan.executeUpdate();
            }
            nomorTerakhir = nomor;
            loketTerakhir = loket;
            jenisTerakhir = jenis;
            RiwayatAntrian.catat(koneksi, jenis, nomor, loket);
            tulisSinyal(jenis);
            terakhirDipanggil.put(jenis, ""); // menekan Panggil lagi pada nomor yang sama = panggil ulang
            lblStatus.setText("Memanggil " + nomor + " ke Loket " + loket + " ...");
            System.out.println("Jenis : " + jenis + " Loket : " + loket + " Antrian : " + nomor);
            bacaDanTampilkanSemuaAntrean(); // tampilkan & suarakan tanpa menunggu polling berikutnya
            perbaruiDaftar();
        } catch (Exception e) {
            javax.swing.JOptionPane.showMessageDialog(this,
                    "Gagal mengatur panggilan antrean. Pastikan kolom jenis tersedia.\n" + e.getMessage());
            System.out.println("Notif : " + e);
        }
    }

    private void panggilBerikutnya() {
        perbaruiDaftar(); // baca ulang agar tidak memanggil nomor yang baru dipanggil loket lain
        String nomor = daftar.berikutnya();
        if (nomor == null) {
            lblStatus.setText("Tidak ada antrean jenis " + jenisTerpilih + " yang menunggu.");
            return;
        }
        txtNomor.setText(nomor);
        panggilSekarang();
    }

    private void perbaruiDaftar() {
        if (daftar == null || "DISPLAY".equals(modeApp)) return;
        daftar.tampilkan(RiwayatAntrian.baca(koneksi, jenisTerpilih));
        tglBpjs.setText(judulTombol("BPJS", "B"));
        tglUmum.setText(judulTombol("UMUM / CASH", "U"));
        tglAsuransi.setText(judulTombol("ASURANSI", "A"));
    }

    /** Nama jenis beserta jumlah yang masih menunggu. */
    private String judulTombol(String nama, String jenis) {
        int n = RiwayatAntrian.baca(koneksi, jenis).menunggu.size();
        return n > 0 ? nama + " (" + n + ")" : nama;
    }

    private void ulangiSuara() {
        if (nomorTerakhir.isEmpty()) {
            lblStatus.setText("Belum ada panggilan untuk diulang.");
            return;
        }
        if (tulisSinyal(jenisTerakhir)) {
            terakhirDipanggil.put(jenisTerakhir, ""); // monitor (komputer mana pun) akan menyuarakan ulang
            bacaDanTampilkanSemuaAntrean();
        } else if (bunyiDiSini()) {
            suara.panggil(nomorTerakhir, loketTerakhir);
        }
        lblStatus.setText("Mengulang panggilan " + nomorTerakhir + " ke Loket " + loketTerakhir + ".");
    }

    private void hentikanJenis() {
        String jenis = jenisTerpilih;
        try (PreparedStatement hapus = koneksi.prepareStatement("DELETE FROM antriloket WHERE jenis=?")) {
            hapus.setString(1, jenis);
            hapus.executeUpdate();
            terakhirDipanggil.put(jenis, "");
            KartuAntrian k = kartu.get(jenis);
            if (k != null) k.kosongkan();
            if (frameDipanggil.menampilkan(jenis)) frameDipanggil.kosongkan();
            lblStatus.setText("Panggilan jenis " + jenis + " dihentikan.");
        } catch (Exception e) {
            System.out.println("Gagal menghentikan antrean: " + e);
        }
    }

    private String formatNomor(String jenis, String nilai) {
        String angka = nilai == null ? "1" : nilai.trim();
        if (angka.toUpperCase().startsWith(jenis + "-")) return angka.toUpperCase();
        try {
            angka = String.format(Locale.ROOT, "%03d", Integer.parseInt(angka));
        } catch (NumberFormatException ex) {
            angka = "001";
        }
        return jenis + "-" + angka;
    }

    // =====================================================================
    //  LAYAR MONITOR
    // =====================================================================
    private void bangunDisplay() {
        Rectangle area = areaLayarMonitor();
        skala = Math.max(0.55, area.height / 1080.0);

        // JFrame (bukan JDialog) supaya punya tombol minimize/maximize/close di title bar
        dlgDisplay = new javax.swing.JFrame("Antrian Admisi");
        dlgDisplay.setDefaultCloseOperation(javax.swing.JFrame.HIDE_ON_CLOSE);
        try {
            dlgDisplay.setIconImage(new ImageIcon(getClass().getResource("/picture/addressbook-edit24.png")).getImage());
        } catch (Exception ignored) { }

        JPanel akar = new JPanel(new BorderLayout());
        akar.setBackground(Tema.LATAR);

        // ---- isi, mengikuti sketsa:
        //      [ frame nomor dipanggil (2 kolom) ][ foto RS ]
        //      [ BPJS ][ UMUM ][ ASURANSI ]
        frameDipanggil = new FrameDipanggil();
        panelGambar = new PanelGambar();
        final JPanel foto = new JPanel(new BorderLayout());
        foto.setBackground(Color.WHITE);
        foto.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.GARIS, 1),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        panelGambar.setBackground(Color.WHITE);
        foto.add(panelGambar, BorderLayout.CENTER);
        final JPanel baris = new JPanel(new GridLayout(1, 3));
        baris.setOpaque(false);
        tambahKartu(baris, "BPJS", "B", Tema.BPJS);
        tambahKartu(baris, "UMUM / CASH", "U", Tema.UMUM);
        tambahKartu(baris, "ASURANSI", "A", Tema.ASURANSI);

        JPanel isi = new JPanel(null) {
            @Override public void doLayout() {
                int tepi = (int) (22 * skala), sela = (int) (14 * skala);
                int w = getWidth() - 2 * tepi, h = getHeight() - 2 * tepi;
                int atas = (int) (h * 0.56);
                int kolom = w / 3;
                frameDipanggil.setBounds(tepi + sela, tepi, 2 * kolom - 2 * sela, atas);
                foto.setBounds(tepi + 2 * kolom + sela, tepi, w - 2 * kolom - 2 * sela, atas);
                // kartu punya ruang bayangan sendiri sehingga tepinya sejajar dengan frame atas
                baris.setBounds(tepi, tepi + atas + sela, w, h - atas - sela);
            }
        };
        isi.setOpaque(false);
        isi.add(frameDipanggil);
        isi.add(foto);
        isi.add(baris);
        akar.add(isi, BorderLayout.CENTER);

        // ---- paling bawah: teks berjalan + pita nama RS dan jam
        final int pad = (int) (36 * skala);
        JPanel pita = new JPanel(new BorderLayout(pad, 0)) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setPaint(new GradientPaint(0, 0, Tema.NAVY, getWidth(), 0, Tema.NAVY_TERANG));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.dispose();
            }
        };
        pita.setBorder(BorderFactory.createEmptyBorder((int) (14 * skala), pad, (int) (14 * skala), pad));
        lblNamaRS = new JLabel("Antrian Admisi");
        lblNamaRS.setFont(Tema.font(Font.BOLD, 52 * skala));
        lblNamaRS.setForeground(Color.WHITE);
        JLabel lblSub = new JLabel("Pendaftaran Pasien  •  Mohon menunggu nomor Anda dipanggil");
        lblSub.setFont(Tema.font(Font.PLAIN, 24 * skala));
        lblSub.setForeground(new Color(0xBFD3E8));
        JPanel kiri = new JPanel(new GridLayout(2, 1));
        kiri.setOpaque(false);
        kiri.add(lblNamaRS);
        kiri.add(lblSub);
        lblJam = new JLabel("00:00:00", SwingConstants.RIGHT);
        lblJam.setFont(Tema.font(Font.BOLD, 52 * skala));
        lblJam.setForeground(Color.WHITE);
        lblTanggal = new JLabel(" ", SwingConstants.RIGHT);
        lblTanggal.setFont(Tema.font(Font.PLAIN, 24 * skala));
        lblTanggal.setForeground(new Color(0xBFD3E8));
        JPanel kanan = new JPanel(new GridLayout(2, 1));
        kanan.setOpaque(false);
        kanan.add(lblJam);
        kanan.add(lblTanggal);
        pita.add(kiri, BorderLayout.CENTER);
        pita.add(kanan, BorderLayout.EAST);

        teksBerjalan = new TeksBerjalan(skala);
        teksBerjalan.setPreferredSize(new Dimension(100, (int) (60 * skala)));
        teksBerjalan.setVisible(false);
        JPanel bawah = new JPanel(new BorderLayout());
        bawah.setOpaque(false);
        bawah.add(teksBerjalan, BorderLayout.NORTH);
        bawah.add(pita, BorderLayout.CENTER);
        akar.add(bawah, BorderLayout.SOUTH);

        dlgDisplay.setContentPane(akar);

        // ESC = minimize, F11 = layar penuh / jendela biasa
        JComponent root = dlgDisplay.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "kecil");
        root.getActionMap().put("kecil", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { dlgDisplay.setExtendedState(java.awt.Frame.ICONIFIED); }
        });
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "penuh");
        root.getActionMap().put("penuh", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { aturLayarPenuh(!layarPenuh); }
        });
        dlgDisplay.setBounds(area);
    }

    private void tambahKartu(JPanel induk, String judul, String kode, Color warna) {
        KartuAntrian k = new KartuAntrian(judul, kode, warna);
        kartu.put(kode, k);
        terakhirDipanggil.put(kode, "");
        induk.add(k);
    }

    /** Pakai layar kedua (TV monitor) bila ada, jika tidak layar utama. */
    private Rectangle areaLayarMonitor() {
        try {
            GraphicsDevice[] semua = GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices();
            GraphicsDevice utama = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            for (GraphicsDevice d : semua) {
                if (d != utama) return d.getDefaultConfiguration().getBounds();
            }
            return utama.getDefaultConfiguration().getBounds();
        } catch (Throwable t) {
            Dimension s = Toolkit.getDefaultToolkit().getScreenSize();
            return new Rectangle(0, 0, s.width, s.height);
        }
    }

    private boolean layarPenuh = false;

    /** true = tanpa title bar memenuhi layar; false = jendela biasa (ada minimize/maximize/close). */
    private void aturLayarPenuh(boolean penuh) {
        layarPenuh = penuh;
        dlgDisplay.dispose();
        dlgDisplay.setUndecorated(penuh);
        dlgDisplay.setBounds(areaLayarMonitor());
        if (!penuh) dlgDisplay.setExtendedState(java.awt.Frame.MAXIMIZED_BOTH);
        dlgDisplay.setVisible(true);
    }

    private void tampilkanDisplay() {
        isTampil();
        if (dlgDisplay.isDisplayable() && dlgDisplay.getExtendedState() == java.awt.Frame.ICONIFIED) {
            dlgDisplay.setExtendedState(java.awt.Frame.NORMAL);
        }
        dlgDisplay.setBounds(areaLayarMonitor());
        dlgDisplay.setAlwaysOnTop(false);
        dlgDisplay.setVisible(true);
        dlgDisplay.setExtendedState(java.awt.Frame.MAXIMIZED_BOTH);
        dlgDisplay.toFront();
    }

    private void perbaruiJam() {
        LocalDateTime sekarang = LocalDateTime.now();
        lblJam.setText(sekarang.format(FORMAT_JAM));
        String tgl = sekarang.format(FORMAT_TANGGAL);
        lblTanggal.setText(tgl);
    }

    /** Muat nama RS, teks berjalan dan gambar informasi dari database. */
    private void isTampil() {
        try (PreparedStatement ps = koneksi.prepareStatement("select nama_instansi from setting limit 1");
                ResultSet rs = ps.executeQuery()) {
            if (rs.next() && rs.getString(1) != null && !rs.getString(1).trim().isEmpty()) {
                lblNamaRS.setText(rs.getString(1).trim());
            }
        } catch (Exception e) {
            System.out.println("Nama instansi tidak terbaca: " + e);
        }
        try (PreparedStatement ps = koneksi.prepareStatement("select teks, aktifkan, gambar from runtext");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String teks = rs.getString(1);
                teksBerjalan.setTeks(teks);
                teksBerjalan.setVisible(teks != null && !teks.trim().isEmpty());
                if ("Yes".equals(rs.getString(2))) {
                    Blob blob = rs.getBlob(3);
                    if (blob != null && blob.length() > 0) {
                        panelGambar.setGambar(new ImageIcon(blob.getBytes(1, (int) blob.length())));
                    }
                }
            }
        } catch (Exception e) {
            System.out.println(e + " Error : Silahkan Set Aplikasi");
        }
        // belum ada gambar informasi: pakai logo RS agar kotak kanan atas tidak kosong
        if (!panelGambar.adaGambar()) {
            try (PreparedStatement ps = koneksi.prepareStatement("select logo from setting limit 1");
                    ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    byte[] logo = rs.getBytes(1);
                    if (logo != null && logo.length > 0) panelGambar.setGambar(new ImageIcon(logo));
                }
            } catch (Exception e) {
                System.out.println("Logo RS tidak terbaca: " + e);
            }
        }
        dlgDisplay.revalidate();
    }

    // =====================================================================
    //  POLLING DATABASE & PANGGILAN
    // =====================================================================
    private void bacaDanTampilkanSemuaAntrean() {
        Set<String> adaDiDb = new HashSet<String>();
        Map<String, String> sinyal = bacaSinyal();
        try (PreparedStatement cari = koneksi.prepareStatement(
                "SELECT jenis,antrian,loket FROM antriloket WHERE jenis IN ('B','U','A')");
                ResultSet hasil = cari.executeQuery()) {
            while (hasil.next()) {
                String jenis = hasil.getString("jenis");
                String nomor = hasil.getString("antrian");
                String loket = hasil.getString("loket");
                KartuAntrian k = kartu.get(jenis);
                if (k == null || nomor == null) continue;
                adaDiDb.add(jenis);
                String sandi = nomor + "#" + (sinyal.containsKey(jenis) ? sinyal.get(jenis) : "");
                boolean baru = !sandi.equals(terakhirDipanggil.get(jenis));
                // saat aplikasi baru dibuka cukup tampilkan, jangan menyuarakan panggilan lama
                boolean suarakan = baru && !pembacaanPertama;
                k.tampilkan(nomor, loket, suarakan);
                if (baru) {
                    terakhirDipanggil.put(jenis, sandi);
                    if (suarakan && bunyiDiSini()) suara.panggil(nomor, loket);
                    if (suarakan) frameDipanggil.tampilkan(jenis, nomor, loket, true);
                }
            }
            // jenis yang statusnya sudah dihapus (Stop) dikosongkan di layar
            for (Map.Entry<String, KartuAntrian> e : kartu.entrySet()) {
                if (!adaDiDb.contains(e.getKey()) && !terakhirDipanggil.get(e.getKey()).isEmpty()) {
                    terakhirDipanggil.put(e.getKey(), "");
                    e.getValue().kosongkan();
                    if (frameDipanggil.menampilkan(e.getKey())) frameDipanggil.kosongkan();
                }
            }
            // saat baru dibuka: isi frame besar dengan panggilan terakhir hari ini (tanpa suara)
            if (pembacaanPertama) {
                String[] akhir = RiwayatAntrian.terakhir(koneksi);
                if (akhir != null && adaDiDb.contains(akhir[0])) {
                    frameDipanggil.tampilkan(akhir[0], akhir[1], akhir[2], false);
                }
            }
            pembacaanPertama = false;
        } catch (Exception ex) {
            System.out.println("Gagal membaca antrean: " + ex);
        }
    }

    private static String tentukanMode(String[] args) {
        String m = (args != null && args.length > 0) ? args[0] : "";
        if (m.isEmpty()) {
            try {
                java.io.File f = new java.io.File("setting", "mode_antrian.txt");
                if (f.isFile()) m = new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8");
            } catch (Exception ignored) { }
        }
        m = m.trim().toUpperCase();
        if (m.startsWith("OPER")) return "OPERATOR";
        if (m.startsWith("DISP")) return "DISPLAY";
        return "SEMUA";
    }

    public static void main(final String args[]) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                modeApp = tentukanMode(args);
                DlgAntrian dialog = new DlgAntrian(new javax.swing.JFrame(), true);
                if ("DISPLAY".equals(modeApp)) {
                    dialog.mulaiDisplaySaja();
                    return;
                }
                dialog.addWindowListener(new java.awt.event.WindowAdapter() {
                    @Override
                    public void windowClosing(java.awt.event.WindowEvent e) {
                        System.exit(0);
                    }
                });
                dialog.setVisible(true);
            }
        });
    }
}
