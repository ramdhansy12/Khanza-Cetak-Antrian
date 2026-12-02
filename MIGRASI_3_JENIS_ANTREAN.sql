-- ================================================================
-- MIGRASI ANTREAN ADMISI SIMRS KHANZA
-- Jalankan satu kali pada database yang digunakan kedua aplikasi.
-- Backup database terlebih dahulu dan hentikan kedua aplikasi saat migrasi.
-- ================================================================

-- 1. Riwayat tiket cetak: nomor harus dapat menyimpan B-001 / U-001 / A-001.
ALTER TABLE antriloketcetak
    MODIFY COLUMN nomor VARCHAR(10) NOT NULL,
    ADD COLUMN jenis CHAR(1) NOT NULL DEFAULT 'U' AFTER nomor;

-- 2. Status antrean yang sedang dipanggil: simpan satu status per jenis.
ALTER TABLE antriloket
    MODIFY COLUMN antrian VARCHAR(10) NOT NULL,
    ADD COLUMN jenis CHAR(1) NOT NULL DEFAULT 'B';

-- 3. Counter atomik per tanggal dan jenis pembayaran.
-- Tabel ini mencegah dua mesin pencetak memperoleh nomor yang sama.
CREATE TABLE antriloket_counter (
    tanggal DATE NOT NULL,
    jenis CHAR(1) NOT NULL,
    nomor BIGINT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (tanggal, jenis),
    CONSTRAINT chk_antriloket_counter_jenis CHECK (jenis IN ('B','U','A'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- OPSIONAL: jalankan jika ingin mengosongkan status panggilan lama saat go-live.
-- Perintah ini hanya menghapus status yang sedang tampil, bukan riwayat tiket.
-- DELETE FROM antriloket;

-- Kode jenis:
-- B = BPJS
-- U = UMUM / CASH
-- A = ASURANSI
