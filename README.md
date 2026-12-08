# KasKu — Catatan Keuangan Lokal

Aplikasi Android catatan keuangan pribadi **tanpa login Google**. Seluruh data tersimpan secara lokal di perangkat menggunakan Room SQLite, dengan dukungan cadangan/mutasi **CSV**.

## Fitur Utama
- **Integrasi Bank & Dompet Digital**: Mendukung BCA, Mandiri (Livin'), BRI (BRImo), BNI (wondr/Mobile), BSI, Bank Jago, SeaBank, CIMB Niaga, GoPay, OVO, DANA, ShopeePay, LinkAja, dan Tunai.
- **Auto-Sync Real-Time**: Otomatis membaca notifikasi transaksi masuk, keluar, serta pemindahan dana antar **Kantong Bank Jago** (otomatis dicatat sebagai **Transfer**).
- **Parser Teks Notifikasi / SMS**: Tempel teks notifikasi/mutasi secara manual untuk diekstrak otomatis menjadi transaksi.
- **Analisis Pengeluaran Bulanan**: Grafik donat interaktif per kategori, tren pemasukan vs pengeluaran 6 bulan terakhir, grafik harian, dan ringkasan per sumber dana.
- **Notifikasi Batas Anggaran**: Peringatan otomatis Android saat pengeluaran mendekati ambang batas atau melebihi 100% anggaran bulanan.
- **Impor & Ekspor CSV**: Cadangkan atau impor file mutasi bank secara offline tanpa akun cloud.

## Cara Download APK dari GitHub

Setelah proyek ini di-push ke repositori GitHub Anda, **GitHub Actions** akan otomatis membangun file `KasKu.apk` setiap kali ada *push* ke branch `main`/`master` atau tag versi (`v1.0.0`, dst.).

1. Buka repositori GitHub Anda.
2. Masuk ke menu **Releases** (di sisi kanan halaman repo) dan buka rilis **KasKu Latest Build** (atau versi terbaru).
   - *Alternatif:* Buka tab **Actions** → pilih workflow **Build & Publish KasKu APK** yang sudah selesai (ikon centang hijau) → unduh **KasKu-APK** di bagian *Artifacts*.
3. Unduh file **`KasKu.apk`** ke HP Android Anda.
4. Ketuk file **`KasKu.apk`** untuk memasangnya. Jika muncul peringatan keamanan, aktifkan izin **Instal aplikasi dari sumber tidak dikenal** untuk browser/file manager Anda.

### Membuat Rilis Versi Baru (Opsional)
Anda bisa memicu build manual dari tab **Actions → Build & Publish KasKu APK → Run workflow**, atau membuat tag versi:
```bash
git tag v1.0.0
git push origin v1.0.0
```
