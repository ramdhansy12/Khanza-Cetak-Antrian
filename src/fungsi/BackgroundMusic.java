package fungsi;

/**
 * Pemutar MP3 sederhana (JLayer).
 * Versi ini aman dipakai berurutan: setiap objek punya player sendiri
 * (sebelumnya player bersifat static sehingga suara bisa saling menimpa),
 * dan tersedia {@link #playAndWait()} agar rangkaian suara dapat diputar
 * tersambung tanpa jeda tetap (Thread.sleep).
 *
 * @author khanzasoft
 */
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import javazoom.jl.player.Player;

public class BackgroundMusic {

    private final String filename;
    private Player player;
    private Thread playMusic;

    public BackgroundMusic(String filename) {
        this.filename = filename;
    }

    /** Menyiapkan player. @return true bila file berhasil dibuka. */
    public boolean play() {
        try {
            File f = new File(filename);
            if (!f.isFile()) {
                System.out.println("File suara tidak ditemukan: " + f.getAbsolutePath());
                return false;
            }
            player = new Player(new BufferedInputStream(new FileInputStream(f)));
            return true;
        } catch (Exception e) {
            System.out.println("Problem playing file " + filename);
            System.out.println(e);
            return false;
        }
    }

    /** Putar di thread lain (perilaku lama, tidak menunggu selesai). */
    public void start() {
        if (!play()) return;
        playMusic = new Thread(new PlayMusic(), "suara-" + filename);
        playMusic.setDaemon(true);
        playMusic.start();
    }

    /** Putar dan tunggu sampai file selesai diputar (blocking). */
    public void playAndWait() {
        if (!play()) return;
        try {
            player.play();
        } catch (Exception e) {
            System.out.println(e);
        } finally {
            close();
        }
    }

    public void stop() {
        close();
        playMusic = null;
    }

    public void close() {
        if (player != null) {
            player.close();
        }
    }

    class PlayMusic implements Runnable {

        @Override
        public void run() {
            try {
                player.play();
            } catch (Exception e) {
                System.out.println(e);
            }
        }
    }
}
