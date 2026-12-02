package khanzaantrianloket;

import fungsi.BackgroundMusic;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Menyusun dan memutar kalimat panggilan antrean secara LENGKAP, contoh:
 *
 *   B-001 / loket 1  ->  [bel] + "nomor urut" + "be" + "satu" + "loket" + "satu"
 *   U-125 / loket 3  ->  "nomor urut" + "u" + "seratus" + "dua" + "puluh" + "lima" + "loket" + "tiga"
 *
 * Panggilan dimasukkan ke antrean (satu thread), sehingga bila dua jenis
 * dipanggil hampir bersamaan suaranya bergantian dan tidak bertabrakan,
 * serta tidak membekukan tampilan (sebelumnya berjalan di thread tampilan).
 */
public final class AntrianSuara {

    private static final String DIR = "./suara/";
    private static final String[] ANGKA = {"", "satu", "dua", "tiga", "empat", "lima",
        "enam", "tujuh", "delapan", "sembilan", "sepuluh", "sebelas"};

    private final ExecutorService antrean = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "panggilan-antrean");
            t.setDaemon(true);
            return t;
        }
    });

    /** Masukkan panggilan ke antrean suara. Tidak memblokir pemanggil. */
    public void panggil(final String nomor, final String loket) {
        final List<String> urutan = susunUrutan(nomor, loket);
        System.out.println("Panggilan: " + nomor + " loket " + loket + " -> " + urutan);
        antrean.execute(new Runnable() {
            @Override
            public void run() {
                for (String berkas : urutan) {
                    new BackgroundMusic(DIR + berkas + ".mp3").playAndWait();
                }
                try {
                    Thread.sleep(600); // jeda antar panggilan
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        });
    }

    /** Daftar nama berkas (tanpa ekstensi) yang akan diputar berurutan. */
    static List<String> susunUrutan(String nomor, String loket) {
        List<String> hasil = new ArrayList<String>();
        hasil.add("alarm");        // bunyi bel "ding-dong" pembuka (hapus suara/alarm.mp3 untuk menonaktifkan)
        hasil.add("nomor-urut");

        String huruf = "";
        String angka = nomor == null ? "" : nomor.trim();
        int strip = angka.indexOf('-');
        if (strip > 0) {
            huruf = angka.substring(0, strip).trim().toLowerCase();
            angka = angka.substring(strip + 1).trim();
        } else if (!angka.isEmpty() && Character.isLetter(angka.charAt(0))) {
            huruf = angka.substring(0, 1).toLowerCase();
            angka = angka.substring(1).trim();
        }
        for (char c : huruf.toCharArray()) {
            if (c >= 'a' && c <= 'z') hasil.add(String.valueOf(c));
        }
        tambahAngka(hasil, parse(angka));

        hasil.add("loket");
        tambahAngka(hasil, parse(loket));
        return hasil;
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s == null ? "" : s.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    /** Terbilang bahasa Indonesia 1..999 memakai potongan suara yang ada. */
    static void tambahAngka(List<String> out, int n) {
        if (n <= 0) {
            return;
        }
        if (n < 12) {
            out.add(ANGKA[n]);
        } else if (n < 20) {
            out.add(ANGKA[n - 10]);
            out.add("belas");
        } else if (n < 100) {
            out.add(ANGKA[n / 10]);
            out.add("puluh");
            tambahAngka(out, n % 10);
        } else if (n < 200) {
            out.add("seratus");
            tambahAngka(out, n - 100);
        } else if (n < 1000) {
            out.add(ANGKA[n / 100]);
            out.add("ratus");
            tambahAngka(out, n % 100);
        } else {
            // di atas 999: dibaca per digit agar tetap jelas
            for (char c : String.valueOf(n).toCharArray()) {
                int d = c - '0';
                if (d > 0) out.add(ANGKA[d]);
            }
        }
    }
}
