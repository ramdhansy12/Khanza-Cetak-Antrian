package khanzaantrianloket;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data antrean hari ini:
 *   antriloketcetak    = tiket yang diambil pasien (diisi aplikasi cetak antrean)
 *   antriloket_riwayat = panggilan yang dilakukan operator (tabel baru, dibuat otomatis)
 * Menunggu = sudah diambil tetapi belum ada di riwayat.
 */
final class RiwayatAntrian {

    /** menunggu: {nomor, jam ambil}; dipanggil: {nomor, loket, jam panggil}, terbaru di atas. */
    static final class Isi {
        final List<String[]> menunggu = new ArrayList<String[]>();
        final List<String[]> dipanggil = new ArrayList<String[]>();
        int diambil;
    }

    private RiwayatAntrian() { }

    static void siapkanTabel(Connection koneksi) {
        try (java.sql.Statement st = koneksi.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS antriloket_riwayat ("
                    + "id INT NOT NULL AUTO_INCREMENT PRIMARY KEY, tanggal DATE NOT NULL, jam TIME NOT NULL, "
                    + "jenis CHAR(1) NOT NULL, nomor VARCHAR(10) NOT NULL, loket VARCHAR(10) NOT NULL, "
                    + "KEY idx_tanggal_jenis (tanggal,jenis))");
        } catch (Exception e) {
            System.out.println("Tabel antriloket_riwayat tidak dapat dibuat: " + e);
        }
    }

    static void catat(Connection koneksi, String jenis, String nomor, String loket) {
        try (PreparedStatement p = koneksi.prepareStatement(
                "INSERT INTO antriloket_riwayat (tanggal,jam,jenis,nomor,loket) "
                + "VALUES (CURRENT_DATE,CURRENT_TIME,?,?,?)")) {
            p.setString(1, jenis);
            p.setString(2, nomor);
            p.setString(3, loket);
            p.executeUpdate();
        } catch (Exception e) {
            // panggilan tetap berjalan walaupun riwayat gagal disimpan
            System.out.println("Gagal mencatat riwayat panggilan: " + e);
        }
    }

    static Isi baca(Connection koneksi, String jenis) {
        Isi isi = new Isi();
        // satu nomor yang dipanggil berulang cukup tampil sekali, dengan panggilan terakhirnya
        Map<String, String[]> sudah = new LinkedHashMap<String, String[]>();
        try (PreparedStatement p = koneksi.prepareStatement(
                "SELECT nomor,loket,jam FROM antriloket_riwayat "
                + "WHERE tanggal=CURRENT_DATE AND jenis=? ORDER BY id")) {
            p.setString(1, jenis);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    sudah.remove(r.getString(1));
                    sudah.put(r.getString(1), new String[]{r.getString(1), r.getString(2), r.getString(3)});
                }
            }
        } catch (Exception e) {
            System.out.println("Riwayat panggilan tidak terbaca: " + e);
        }
        for (String[] baris : sudah.values()) isi.dipanggil.add(0, baris);

        try (PreparedStatement p = koneksi.prepareStatement(
                "SELECT nomor,jam FROM antriloketcetak "
                + "WHERE tanggal=CURRENT_DATE AND jenis=? ORDER BY LENGTH(nomor),nomor")) {
            p.setString(1, jenis);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    isi.diambil++;
                    if (!sudah.containsKey(r.getString(1))) {
                        isi.menunggu.add(new String[]{r.getString(1), r.getString(2)});
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Antrean yang diambil tidak terbaca: " + e);
        }
        return isi;
    }

    /** Panggilan terakhir hari ini sebagai {jenis, nomor, loket}, atau null. */
    static String[] terakhir(Connection koneksi) {
        try (PreparedStatement p = koneksi.prepareStatement(
                "SELECT jenis,nomor,loket FROM antriloket_riwayat WHERE tanggal=CURRENT_DATE ORDER BY id DESC LIMIT 1");
                ResultSet r = p.executeQuery()) {
            if (r.next()) return new String[]{r.getString(1), r.getString(2), r.getString(3)};
        } catch (Exception e) {
            System.out.println("Panggilan terakhir tidak terbaca: " + e);
        }
        return null;
    }
}
