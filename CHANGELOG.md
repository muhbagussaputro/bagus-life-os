# Riwayat pembaruan Bagus Life OS

[Panduan agent](AGENTS.md) • [Semua rilis dan berkas](https://github.com/muhbagussaputro/bagus-life-os/releases) • [Versi yang tersedia untuk pengguna](https://github.com/muhbagussaputro/bagus-life-os/releases/latest) • [Seluruh commit](https://github.com/muhbagussaputro/bagus-life-os/commits/main/)

Baca entri pertama untuk melanjutkan pekerjaan. Baris dokumentasi tidak mengubah APK. Tanggal mengikuti WIB. Tambahkan entri baru di atas entri lama dengan `python3 tools/catat.py tambah --judul "…"`.

<!-- catatan-terbaru -->

## 2027-01-02 · v1.10.2 · kode 18 · Beranda, anggaran harian dan transaksi lebih ringkas

- **Permintaan** — Perjelas anggaran harian dan tindakan utama, sekaligus sertakan perbaikan deteksi pembayaran dari v1.10.1 dalam satu rilis stabil.
- **Hasil dan cara pakai** — Beranda menampilkan sisa belanja atau kelebihan hari ini, proyeksi besok dan pintasan Belanja, Jurnal, Tidur, Tren. Sebelum anggaran diatur, kartu menampilkan saldo. Ikon mata menyamarkan nominal. Tab Uang menonjolkan usulan, status deteksi, pintasan Masuk, Keluar, Transfer, Tempel dan akses ke riwayat. Jika layanan putus, pilih Sambungkan & periksa. Tinjau dan simpan usulan untuk memperbarui saldo.
- **Berkas** — `README.md`, `app/build.gradle`, `app/src/androidTest/java/id/alexander/lifeos/AssetDeviceTest.java`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/id/alexander/lifeos/AssetScreen.java`, `app/src/main/java/id/alexander/lifeos/BudgetScreen.java`, `app/src/main/java/id/alexander/lifeos/LifeVisuals.java`, `app/src/main/java/id/alexander/lifeos/MainActivity.java`, `build-apk.sh`
- **Data dan izin** — Tidak menambah izin atau migrasi data. Akses notifikasi tetap opsional. Tidak menyertakan cadangan Google Drive.
- **Pengujian** — 942 tes JVM lulus. Pada emulator Android 9, pembaruan APK rilis dari v1.10.1 tanpa uninstall mempertahankan berkas data uji identik. System UI emulator sempat macet. Varian uji terpisah lulus 8 pemeriksaan dashboard dan 10 pemeriksaan payments, termasuk pengiriman notifikasi sintetis lewat Android. Sambung ulang dan pemindaian menggunakan simulasi. Jalankan seperti v1.10.1, tambahkan langkah -e step dashboard.
- **Distribusi** — [Rilis stabil v1.10.2](https://github.com/muhbagussaputro/bagus-life-os/releases/tag/v1.10.2) terbit 2 Januari 2027 pukul 23.03 WIB dari [83a0293](https://github.com/muhbagussaputro/bagus-life-os/commit/83a02930ef8752d1015425509c4c5243729d2fe6). Bagus-Life-OS-v1.10.2.apk (209531 byte), SHA-256 fe7b7b0da61e7572faafed2c1438d6c53812920239994e5d4e30f07f2a9c32bb. Sertifikat rilis sama dengan v1.10.0. GitHub Releases latest mengembalikan satu APK dengan ukuran dan SHA-256 yang sama. UpdateLogic.parse dengan metadata publik menawarkan v1.10.2 untuk 1.9.1, 1.10.0 dan 1.10.1, serta tidak menawarkan pembaruan untuk 1.10.2.
- **Sisa pekerjaan** — Validasi pada HP fisik dengan notifikasi pembayaran asli. Gabungkan perbaikan ini ke cabang Drive sebelum rilis berikut dan gunakan versionCode lebih besar dari 18.

## 2027-01-02 · v1.10.1 · kode 17 · Sambungkan ulang layanan dan lanjutkan pemeriksaan pembayaran

- **Permintaan** — Pemindaian tidak menghasilkan usulan meski izin ada dan notifikasi pembayaran masih tampil. Uji koneksi juga belum diterima.
- **Hasil dan cara pakai** — Sebelumnya pemindaian berhenti saat koneksi belum tersedia. Android kini diminta menyambung ulang saat aplikasi dibuka atau koneksi putus jika deteksi dan akses aktif. Ketuk Uang → Sambungkan & periksa atau Atur → Deteksi notifikasi transaksi → Uji deteksi. Jika tersambung dalam 12 detik, tindakan yang diminta dilanjutkan sekali. Jika gagal, panduan Akses Android ditampilkan.
- **Berkas** — `README.md`, `app/build.gradle`, `app/src/androidTest/java/id/alexander/lifeos/AssetDeviceTest.java`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/id/alexander/lifeos/MainActivity.java`, `app/src/main/java/id/alexander/lifeos/PaymentNotificationListener.java`, `build-apk.sh`, `tests/FinanceTest.java`
- **Data dan izin** — Tidak menambah izin. Pemindaian tetap harus diminta, hanya untuk sumber terpilih dan notifikasi aktif berusia kurang dari 24 jam. Deteksi mati membatalkan permintaan. Usulan tetap menunggu konfirmasi. Pembayaran belanja tidak otomatis menandai makan siang.
- **Pengujian** — 942 pemeriksaan JVM lulus. APK bertanda tangan lama diperbarui dari v1.10.0 di emulator Android 9 tanpa uninstall, berkas data sintetis sebelum dan sesudah identik. System UI emulator sempat macet dan peluncuran sempat timeout, peluncuran ulang berhasil. Sepuluh pemeriksaan instrumentasi pada profil uji terpisah lulus, termasuk sambungan Android dan notifikasi uji sungguhan. Sambung ulang, pemindaian, deduplikasi dan pembatalan memakai simulasi. Ulangi di emulator kosong dengan gradle -PinstrumentBuild=uji :app:assembleUji :app:assembleUjiAndroidTest, pasang kedua APK uji, izinkan akses notifikasi untuk aplikasi uji, jalankan adb shell am instrument -w -e step payments id.alexander.lifeos.uji.test/id.alexander.lifeos.AssetDeviceTest lalu cabut izin uji.
- **Distribusi** — APK kandidat langsung Bagus-Life-OS-v1.10.1.apk, SHA-256 4c2ed5eccb9af404fe63ea50fa13bb379804a03e1b3c59a960651127b660c363. Sertifikat SHA-256 sama dengan v1.10.0. Belum di GitHub Releases. Dibuat terpisah dari fitur Drive.
- **Sisa pekerjaan** — Periksa kembali di HP fisik beserta notifikasi dompet asli. Sebelum merilis v1.11.0, gabungkan perbaikan ini dan naikkan versionCode di atas 17. Pengujian OAuth tetap diperlukan.

## 2027-01-01 · Nonrilis · Aturan cadangan Google Drive pribadi

- **Permintaan** — Temukan kembali data pribadi dari akun Google yang sama setelah ganti HP.
- **Hasil dan cara pakai** — [Aturan cadangan Drive](docs/aturan-cadangan-drive.md) untuk implementasi berikutnya. Mencakup izin sekali saat dibutuhkan, kode pemulihan, antrean offline, konflik, pemulihan dan pengujian. Menu yang dijelaskan masih rancangan.
- **Berkas** — `docs/aturan-cadangan-drive.md`, `CHANGELOG.md`.
- **Data dan izin** — Belum ada perubahan aplikasi, izin atau unggahan data.
- **Pengujian** — Tinjauan format v1.10.0, alur impor lokal dan dokumentasi Google. Tidak ada build baru.
- **Distribusi** — Dokumentasi saja. [Rilis v1.10.0](https://github.com/muhbagussaputro/bagus-life-os/releases/tag/v1.10.0) berasal dari [ba63cad](https://github.com/muhbagussaputro/bagus-life-os/commit/ba63cad56e279b22b06447bc46d4b02a73448e87). SHA-256 APK unduhan cocok dengan hasil build yang tercantum di bawah.
- **Sisa pekerjaan** — Implementasi, konfigurasi OAuth, pengujian dua akun dan dua perangkat.

## 2027-01-01 · v1.10.0 · kode 15 · Anggaran harian adaptif dan ringkasan portofolio

- **Permintaan** — Jadikan anggaran harian fitur utama dan ringkas hasil portofolio tanpa indikator teknikal.
- **Hasil dan cara pakai** — Beranda → Atur anggaran. Pilih periode, nominal dan pos kategori. Uang → Aset menampilkan selisih rupiah dan persen dari modal tersisa.
- **Berkas** — `AGENTS.md`, `README.md`, `RENCANA-1.10.md`, `app/build.gradle`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/id/alexander/lifeos/AssetLogic.java`, `app/src/main/java/id/alexander/lifeos/AssetScreen.java`, `app/src/main/java/id/alexander/lifeos/BackupLogic.java`, `app/src/main/java/id/alexander/lifeos/BudgetScreen.java`, `app/src/main/java/id/alexander/lifeos/FinanceLogic.java`, `app/src/main/java/id/alexander/lifeos/Logic.java`, `app/src/main/java/id/alexander/lifeos/MainActivity.java`, `build-apk.sh`, `tests/BackupTest.java`, `tests/LogicTest.java`
- **Data dan izin** — Pengaturan lokal dailyBudget opsional. Ekspor versi 4 saat aktif. Tidak ada izin baru.
- **Pengujian** — 938 pemeriksaan JVM lulus. Build SDK 35 dan tanda tangan APK v2/v3 terverifikasi.
- **Distribusi** — Kandidat publikasi Bagus-Life-OS-v1.10.0.apk · SHA-256 e9ad9c6f14301df57f138ce490028671996db55f04d0b74b260fc6c477ad01f5.
- **Sisa pekerjaan** — Uji upgrade dan UI di HP atau emulator belum dilakukan. Peringatan di kartu, seluruh dompet bersama, koreksi nominal lewat pengaturan.

## 2027-01-01 · v1.9.1 · kode 14 · Acuan harian Bitcoin dalam rupiah

- **Permintaan** — Ganti sumber harga Bitcoin agar harga online tersedia kembali tanpa INDODAX.
- **Hasil dan cara pakai** — Pilih **Uang → Aset → Pantauan → Aktifkan harga online**. Currency API menyediakan BTC/IDR harian, bukan harga real-time. Aplikasi mencoba mirror resmi bila sumber utama gagal. Harga manual tetap tersedia; emas dan kurs tidak berubah.
- **Berkas** — `AGENTS.md`, `README.md`, `app/build.gradle`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/id/alexander/lifeos/AssetLogic.java`, `app/src/main/java/id/alexander/lifeos/AssetScreen.java`, `app/src/main/java/id/alexander/lifeos/PriceClient.java`, `app/src/main/java/id/alexander/lifeos/PriceLogic.java`, `app/src/androidTest/java/id/alexander/lifeos/AssetDeviceTest.java`, `build-apk.sh`, `tests/PriceTest.java`.
- **Data dan izin** — Tetap tanpa izin Android baru atau API key. Tidak mengirim saldo, jumlah aset, atau catatan. Pertahankan harga manual serta tanggal acuan; jangan tampilkan kutipan lama INDODAX dengan nama penyedia baru.
- **Pengujian** — Cek respons asli kedua URL, tes JVM termasuk fallback, validasi tanggal dan penolakan harga lama, tanda tangan rilis, serta upgrade dari APK publik sebelumnya.
- **Distribusi** — Kandidat v1.9.1 menggunakan nama paket lama dan kode versi 14.
- **Sisa pekerjaan** — Uji di HP fisik dan catat verifikasi APK publik.

## 2027-01-01 · v1.9.0 · kode 13 · Rilis publik: harga BTC manual

- **Permintaan** — Terbitkan v1.9.0 setelah verifikasi tanda tangan dan upgrade dari v1.8.0.
- **Hasil dan cara pakai** — Catat harga Bitcoin secara manual di **Uang → Aset → Pantauan** atau detail aset. Unduhan harga BTC dari INDODAX dinonaktifkan; emas dan kurs online tetap opsional. Fitur pencatatan dan penilaian aset tetap tersedia.
- **Berkas** — `README.md`, `app/src/main/java/id/alexander/lifeos/AssetLogic.java`, `app/src/main/java/id/alexander/lifeos/AssetScreen.java`, `app/src/main/java/id/alexander/lifeos/PriceClient.java`, `app/src/main/java/id/alexander/lifeos/PriceLogic.java`, `app/src/androidTest/java/id/alexander/lifeos/AssetDeviceTest.java`, `tests/PriceTest.java`.
- **Data dan izin** — Tidak ada izin atau perubahan skema baru. Harga manual dan buku kas tetap lokal. Aplikasi tidak menarik atau menampilkan kutipan otomatis dari INDODAX, karena izin penayangan belum terverifikasi.
- **Pengujian** — 916 tes JVM lulus, termasuk pemblokiran kedua endpoint INDODAX, harga manual BTC, sumber emas dan kurs, serta pergantian hari WIB. Build release dan verifikasi v2/v3 lulus dengan sertifikat yang sama seperti APK resmi v1.8.0. Upgrade di emulator Android 9 tanpa uninstall mempertahankan semua 14 bidang data uji setelah dua pembukaan. Belum diuji di HP fisik.
- **Distribusi** — [Rilis stabil v1.9.0](https://github.com/muhbagussaputro/bagus-life-os/releases/tag/v1.9.0) ditandai Latest. Sumber APK: [6508116](https://github.com/muhbagussaputro/bagus-life-os/commit/65081166fe19e97a11d44892f1b5669663cbd047). `Bagus-Life-OS-v1.9.0.apk` diunduh tanpa autentikasi dan cocok byte per byte dengan APK yang diuji. SHA-256 `fcf9e5bf63e6d699d0781d74876653119842adc38a62b568a09a671eafa9b711`.
- **Sisa pekerjaan** — PR #1 masih terbuka; rilis ditautkan ke commit yang diuji. CI GitHub tidak diklaim lulus. Uji pembaruan dari layar Atur pada HP fisik belum dilakukan.

## 2026-12-30 · v1.9.0 · kode 13 · Tabungan dan aset · M0 sampai M3 (rilis tertunda)

- **Permintaan** — Kerjakan M0 sampai M3 dari spesifikasi Tabungan & Aset: buku aset lokal, harga BTC dan emas harian, aset manual, alokasi tujuan, pantauan dan pengingat privat. Data lama harus tetap aman. Analisis teknikal, perdagangan, server dan M4 ditunda.
- **Hasil dan cara pakai** — Uang punya pilihan **Catatan uang** dan **Aset**. Aset berisi Ringkasan, Tujuan dan Pantauan, dengan **+ Tambah** untuk Sudah punya, Beli, Jual, Pindah dan Tempel bukti. Beranda mendapat satu kartu uang bebas dengan ikon mata. Sebelumnya pembelian aset hanya bisa dicatat sebagai pengeluaran. Sekarang pembelian menjadi jenis tersendiri dan bisa dihubungkan ke pembayaran yang sudah tercatat, sehingga saldo tidak terpotong dua kali. Panduan pengguna ada di README. Galat lint lama pada `windowLightNavigationBar` ikut diperbaiki. Tautan grafik BTC memakai halaman pasar INDODAX karena tautan TradingView untuk pasangan itu membuka data Binance.
- **Berkas** — `.github/workflows/android-ci.yml`, `AGENTS.md`, `README.md`, `app/build.gradle`, `app/src/androidTest/java/id/alexander/lifeos/AssetDeviceTest.java`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/id/alexander/lifeos/AssetChart.java`, `app/src/main/java/id/alexander/lifeos/AssetLogic.java`, `app/src/main/java/id/alexander/lifeos/AssetReminder.java`, `app/src/main/java/id/alexander/lifeos/AssetScreen.java`, `app/src/main/java/id/alexander/lifeos/BackupLogic.java`, `app/src/main/java/id/alexander/lifeos/BackupStore.java`, `app/src/main/java/id/alexander/lifeos/BootReceiver.java`, `app/src/main/java/id/alexander/lifeos/FinanceLogic.java`, `app/src/main/java/id/alexander/lifeos/LifeVisuals.java`, `app/src/main/java/id/alexander/lifeos/Logic.java`, `app/src/main/java/id/alexander/lifeos/MainActivity.java`, `app/src/main/java/id/alexander/lifeos/PriceClient.java`, `app/src/main/java/id/alexander/lifeos/PriceJob.java`, `app/src/main/java/id/alexander/lifeos/PriceLogic.java`, `app/src/main/java/id/alexander/lifeos/PriceStore.java`, `app/src/main/res/values/styles.xml`, `app/src/uji/AndroidManifest.xml`, `build-apk.sh`, `tests/AssetTest.java`, `tests/PriceTest.java`
- **Data dan izin** — Tidak ada izin Android baru. Migrasi bersifat tambahan: bagian `assets` dibuat saat pertama dipakai dan data lama tidak ditulis ulang saat upgrade. Jenis baris dompet baru `asset_buy`, `asset_sell`, `asset_fee`. Harga disimpan terpisah di `prices`. Cadangan menjadi versi 3 hanya bila ada data aset. Cadangan versi lama tetap terbaca, dan pratinjau menyebutkan bahwa data diganti. Harga online mati secara bawaan. Contoh respons diperiksa 30 Desember 2026: INDODAX `/api/pairs` dan `/api/ticker/btcidr` (HTTP 200, rupiah per BTC, `server_time` dalam detik, pasangan salah tetap menjawab HTTP 200 dengan `error`), Gold API `/price/XAU` (HTTP 200, USD per troy ounce, ketentuan mengizinkan aplikasi seluler), Frankfurter `/v2/rate/USD/IDR` (HTTP 200, bertanggal, penyimpanan dan pemakaian komersial diizinkan). Jalur cadangan ketiganya adalah harga valid terakhir lalu harga manual. Dokumentasi INDODAX tidak memuat izin menampilkan data ke publik.
- **Pengujian** — Sebelum perubahan 719 tes JVM lulus. Sesudahnya 912 lulus: 719 lama tanpa perubahan, 133 aset dan 60 harga. Lint 0 galat, 31 peringatan. Build debug, androidTest dan uji berhasil dengan JDK 17 dan Gradle 8.9. Jalur ECJ dan D8 di `build-apk.sh` berhasil sampai langkah tanda tangan. Emulator Android 8.0 (API 26, 320 dp): UI 35, henti paksa 3, harga nyata 9, pergantian hari WIB 3, luring 4, grafik 4, huruf 1,3x dan 2x masing-masing 4. Upgrade v1.8.0 ke v1.9.0 dengan kunci debug yang sama di Android 8.0 dan 9: data utama identik dan pengingat tetap terjadwal. Setelah emulator dinyalakan ulang, pengingat dan pemeriksaan harga tetap terjadwal. 429, 5xx dan lonjakan harga diuji dengan penyedia tiruan di JVM. Belum diuji: HP fisik, Android 10 ke atas, TalkBack secara langsung, jam tangan, notifikasi bank nyata, upgrade dengan kunci rilis. Emulator Android 11 tidak berhasil menyala di mesin uji.
- **Distribusi** — Tertunda. Belum ada rilis 1.9.0 karena kunci tanda tangan lama tidak tersedia di lingkungan ini. Rilis stabil tetap v1.8.0. APK uji memakai tanda tangan debug dan ID terpisah `id.alexander.lifeos.uji`, tidak diunggah ke repo.
- **Sisa pekerjaan** — Tanda tangani 1.9.0 dengan kunci lama lalu uji upgrade di HP. Pastikan izin penayangan data INDODAX sebelum distribusi publik. GitHub Actions tidak mulai karena akun terkunci masalah tagihan, jadi pemilik perlu menyelesaikannya di GitHub. M4 belum dikerjakan.

## 2026-12-27 · v1.8.0 · kode 12 · Serah terima lintas agent (nonrilis)

- **Permintaan** — Satukan instruksi, riwayat, berkas, tes dan langkah rilis agar agent baru dapat bekerja tanpa percakapan lama.
- **Hasil dan cara pakai** — Mulai dari AGENTS.md di main. Catat setiap update dalam file ini. Gunakan generator dan periksa isinya sebelum push. Alur Catatan pembaruan memeriksa struktur saat push atau PR ke main.
- **Berkas** — `AGENTS.md`, `CHANGELOG.md`, `README.md`, `tools/catat.py`, `.github/workflows/catatan.yml`.
- **Data dan izin** — Tidak ada perubahan kode Android, data lokal, izin HP atau signing. Pemeriksaan GitHub hanya memerlukan akses baca.
- **Pengujian** — Tes logika lokal diulang, 70 rutinitas dan tidur, 116 keuangan, 24 updater, 51 backup, 458 evaluasi. Total 719 lulus. [Android CI pada commit v1.8.0](https://github.com/muhbagussaputro/bagus-life-os/actions/runs/52034401146) berstatus gagal. Log tidak tersedia saat pemeriksaan. Penyebab belum terkonfirmasi.
- **Distribusi** — Dokumentasi saja. APK terakhir yang diverifikasi v1.8.0, kode 12, sumber [9da3f4d](https://github.com/muhbagussaputro/bagus-life-os/commit/9da3f4d2c692d30cae3463948e818abeb6246eb2).
- **Sisa pekerjaan** — Periksa hasil Actions terbaru. Uji fisik mode pop-up saat membuka HP, jam tangan, penerimaan notifikasi dompet, berbagi bukti dan pemasangan di atas versi lama. Catat hanya hasil yang benar-benar diamati.

## Indeks awal 12 versi

Rekonstruksi dari riwayat Git, panduan proyek dan hasil rilis yang diketahui. Tanggal merupakan tanggal commit, bukan jaminan tanggal publikasi. Tiga versi pertama mendahului impor sumber ke GitHub. Tautan APK langsung dicantumkan untuk tiga rilis dengan digest yang sudah dikonfirmasi. Untuk versi sebelumnya, periksa [arsip Releases](https://github.com/muhbagussaputro/bagus-life-os/releases). Tidak semua versi pengembangan memiliki aset publik.

| Tanggal WIB | Versi | Kode | Perubahan | Commit GitHub | Berkas |
|---|---|---:|---|---|---|
| 2026-12-27 | v1.8.0 | 12 | Pop-up rutinitas | [9da3f4d](https://github.com/muhbagussaputro/bagus-life-os/commit/9da3f4d2c692d30cae3463948e818abeb6246eb2) | [APK](https://github.com/muhbagussaputro/bagus-life-os/releases/download/v1.8.0/Bagus-Life-OS-v1.8.0.apk) |
| 2026-12-27 | v1.7.0 | 11 | Tidur cepat dan transfer tanpa notifikasi | [5de1c03](https://github.com/muhbagussaputro/bagus-life-os/commit/5de1c035ea6bc95d2ff4e6dd27b368ebeac66734) | [APK](https://github.com/muhbagussaputro/bagus-life-os/releases/download/v1.7.0/Bagus-Life-OS-v1.7.0.apk) |
| 2026-12-27 | v1.6.0 | 10 | Dompet dan kategori pribadi | [3195f87](https://github.com/muhbagussaputro/bagus-life-os/commit/3195f8734da8da2cfed2fdbb42d4ade13c444905) | [APK](https://github.com/muhbagussaputro/bagus-life-os/releases/download/v1.6.0/Bagus-Life-OS-v1.6.0.apk) |
| 2026-12-27 | v1.5.2 | 9 | Transfer ShopeePay | [2beebb1](https://github.com/muhbagussaputro/bagus-life-os/commit/2beebb189bd8f02ed7852518b3a395563a40f88e) | Lihat arsip |
| 2026-12-27 | v1.5.1 | 8 | Tombol ringkas dan diagnostik | [96c670e](https://github.com/muhbagussaputro/bagus-life-os/commit/96c670ece7ec0ce72e5e9a288e48521c963cb618) | Lihat arsip |
| 2026-12-27 | v1.5.0 | 7 | Tampilan responsif dan jam tangan | [7aa2242](https://github.com/muhbagussaputro/bagus-life-os/commit/7aa22427baf78d860d146b76d8c55b22de5030af) | Lihat arsip |
| 2026-12-27 | v1.4.0 | 6 | Inspirasi dan refleksi | [dc62cb9](https://github.com/muhbagussaputro/bagus-life-os/commit/dc62cb930b3482dce4429400249cc02ecc92fa2f) | Lihat arsip |
| 2026-12-26 | v1.3.0 | 5 | Distribusi publik dan pemulihan | [14015e9](https://github.com/muhbagussaputro/bagus-life-os/commit/14015e967740055bad301b8aefcc18ccb78d6d28) | Lihat arsip |
| 2026-12-26 | v1.2.0 | 4 | Pembaruan aplikasi | [696048b](https://github.com/muhbagussaputro/bagus-life-os/commit/696048be5101c61181ee0ab0b7666c9c7a05428f) | Lihat arsip |
| 2026-12-26 | v1.1.0 | 3 | Asisten keuangan | Arsip lokal | Lihat arsip |
| 2026-12-26 | v1.0.1 | 2 | Ganti nama | Arsip lokal | Lihat arsip |
| 2026-12-26 | v1.0.0 | 1 | Fondasi aplikasi | Arsip lokal | Lihat arsip |

Dalam arsip di bawah, `java/` mengacu pada `app/src/main/java/id/alexander/lifeos/` dan `main/` pada `app/src/main/`. Daftar berkas berasal dari selisih antarversi lokal. Commit impor v1.2.0 di GitHub juga mencakup kode awal.

## 2026-12-27 · v1.8.0 · kode 12 · Pop-up rutinitas

Agar pengingat yang terlewat terlihat saat HP dibuka, tampilkan satu tugas aktif yang sudah waktunya. Jeda 10 menit berlaku sampai paling lama tengah malam. Selesai membuka pertanyaan merah. Ya mengembalikan kartu, Tidak mencentang. Respons di bawah 10 detik menambah pesan refleksi.

Atur → Pengingat rutin → Uji pop-up, kemudian Aktifkan pop-up. Izin tampil di atas aplikasi lain dan layanan status bersifat opsional. Belum diuji lintas aplikasi di HP fisik.

**Berkas** — `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/BootReceiver.java`, `java/FocusService.java`, `java/Logic.java`, `java/MainActivity.java`, `java/ReminderCard.java`, `java/Reminders.java`, `build-apk.sh`, `tests/LogicTest.java`.

**Verifikasi** — 719 pemeriksaan logika lokal lulus. [Rilis v1.8.0](https://github.com/muhbagussaputro/bagus-life-os/releases/tag/v1.8.0) • SHA-256 APK `d70f792dadb6817f77c683797bc2a23c06311d8eeaf56b38f2c543cf3c58f673`.

## 2026-12-27 · v1.7.0 · kode 11 · Tidur cepat dan transfer tanpa notifikasi

Ganti isian awal tujuh jam ke belakang dengan Tidur sekarang, 5 menit lagi, atau Pilih jam tidur. Sesi bertahan setelah aplikasi ditutup, ikut cadangan dan diakhiri lewat Bangun sekarang. Bagikan bukti teks atau gambar ke aplikasi untuk meninjau transfer.

Beranda → Tidur atau Uang → Transfer. Pastikan tanggal dan nominal benar. Gambar perlu input nominal manual. Uji pergantian hari dan transaksi ganda.

**Berkas** — `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/BackupLogic.java`, `java/FinanceLogic.java`, `java/Logic.java`, `java/MainActivity.java`, `build-apk.sh`, `tests/BackupTest.java`, `tests/FinanceTest.java`, `tests/LogicTest.java`.

**Verifikasi** — 692 pemeriksaan logika lokal lulus. [Rilis v1.7.0](https://github.com/muhbagussaputro/bagus-life-os/releases/tag/v1.7.0) • SHA-256 APK `6c23af51d61a44379458b5c4c1a882166dbe3eb45f16de9c3679e9d6438beea3`.

## 2026-12-27 · v1.6.0 · kode 10 · Dompet dan kategori pribadi

Ringkas formulir Catat uang dengan nominal rupiah dan tombol Masuk, Keluar, Lainnya. Tambah, edit, hapus pilihan bebas yang belum dipakai atau arsipkan yang sudah digunakan. Sertakan daftar dan saldo dalam cadangan.

Uang → Kelola pilihan. Dompet perlu bersaldo nol sebelum diarsipkan. Periksa pemetaan sumber dan izin notifikasi Android.

**Berkas** — `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/BackupLogic.java`, `java/BackupStore.java`, `java/FinanceLogic.java`, `java/Growth.java`, `java/MainActivity.java`, `java/PaymentNotificationListener.java`, `build-apk.sh`, `tests/BackupTest.java`.

**Verifikasi** — 651 pemeriksaan logika lokal lulus. [Rilis v1.6.0](https://github.com/muhbagussaputro/bagus-life-os/releases/tag/v1.6.0) • SHA-256 APK `e630ca22bc3bd741c9fc0f33db8c3c584a785ac633045a02932375b7d4a9f2f4`.

## 2026-12-27 · v1.5.2 · kode 9 · Transfer ShopeePay

Tangani variasi pesan transfer dan periksa notifikasi aktif terpilih dari 24 jam terakhir. Minta peninjauan bila arah uang belum jelas.

Uang → Periksa notif aktif → Tinjau. Pastikan usulan tidak masuk dua kali dan saldo tetap sampai dikonfirmasi.

**Berkas** — `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/FinanceInbox.java`, `java/FinanceLogic.java`, `java/MainActivity.java`, `java/PaymentNotificationListener.java`, `build-apk.sh`, `tests/FinanceTest.java`.

## 2026-12-27 · v1.5.1 · kode 8 · Tombol ringkas dan diagnostik

Kelompokkan tombol sesuai lebar layar, perbaiki parsing rupiah dan diagnosis notifikasi transaksi.

Atur → Deteksi notifikasi transaksi → Uji deteksi. Simulasi memeriksa koneksi layanan tanpa melakukan pembayaran.

**Berkas** — `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/ActionStrip.java`, `java/FinanceInbox.java`, `java/FinanceLogic.java`, `java/LifeVisuals.java`, `java/MainActivity.java`, `java/PaymentNotificationListener.java`, `build-apk.sh`, `tests/FinanceTest.java`.

## 2026-12-27 · v1.5.0 · kode 7 · Tampilan responsif dan jam tangan

Sesuaikan beranda dan navigasi untuk berbagai ukuran layar. Tambahkan aksi Selesai dan Tunda 10 menit pada pengingat rutin yang bisa diteruskan ke jam.

Atur → Smartwatch. Dukungan bergantung pada penerusan notifikasi dari HP. Uji perubahan ukuran font dan jeda.

**Berkas** — `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/FinanceInbox.java`, `java/LifeVisuals.java`, `java/Logic.java`, `java/MainActivity.java`, `java/MealReceiver.java`, `java/MealReminders.java`, `java/ReminderReceiver.java`, `java/Reminders.java`, `main/res/values/styles.xml`, `build-apk.sh`, `tests/LogicTest.java`.

## 2026-12-27 · v1.4.0 · kode 6 · Inspirasi dan refleksi

Tampilkan inspirasi sesuai minat, jurnal dengan pencarian dan evaluasi 7, 30, 90 atau 365 hari. Perbarui katalog bersama melalui GitHub dengan cadangan lokal.

Beranda → Tren dan Catatan. Pastikan mode offline berfungsi, data pribadi tetap lokal dan transfer internal tidak dihitung sebagai pengeluaran.

**Berkas** — `.github/workflows/android-ci.yml`, `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `main/assets/inspirasi.txt`, `java/BackupLogic.java`, `java/Growth.java`, `java/Inspiration.java`, `java/MainActivity.java`, `build-apk.sh`, `tests/GrowthTest.java`.

## 2026-12-26 · v1.3.0 · kode 5 · Distribusi publik dan pemulihan

Buka akses pembaruan tanpa token untuk repositori publik. Tambahkan cadangan lengkap JSON versi 2, pratinjau dan titik pemulihan sebelum impor.

Atur → Data & privasi. Cadangan tidak terenkripsi. Uji impor versi lama dan file rusak dengan data sintetis.

**Berkas** — `.github/workflows/android-ci.yml`, `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/BackupLogic.java`, `java/BackupStore.java`, `java/MainActivity.java`, `java/Store.java`, `java/UpdateClient.java`, `build-apk.sh`, `tests/BackupTest.java`.

## 2026-12-26 · v1.2.0 · kode 4 · Pembaruan aplikasi

Ambil versi GitHub Release, validasi paket dan tanda tangan, lalu serahkan instalasi ke Android. Dukungan token dari masa repo privat tetap historis.

Atur → Pembaruan aplikasi. Gunakan rilis stabil. Jangan meminta token untuk pembaruan publik.

**Berkas** — `.github/workflows/android-ci.yml`, `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/MainActivity.java`, `java/UpdateApkProvider.java`, `java/UpdateClient.java`, `java/UpdateJob.java`, `java/UpdateLogic.java`, `build-apk.sh`, `tests/UpdateTest.java`.

## 2026-12-26 · v1.1.0 · kode 3 · Asisten keuangan

Tambahkan usulan transaksi dari notifikasi, ledger dompet, impor teks, QRIS dan pengingat makan siang atau malam ketika belum ada catatan.

Uang → Tempel catatan. Deteksi bersifat opsional. Periksa transfer antardompet, izin ditolak dan penanda makan tanpa biaya.

**Berkas** — `.github/workflows/android-ci.yml`, `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/BootReceiver.java`, `java/FinanceInbox.java`, `java/FinanceLogic.java`, `java/MainActivity.java`, `java/MealReceiver.java`, `java/MealReminders.java`, `java/PaymentNotificationListener.java`, `java/Store.java`, `build-apk.sh`, `tests/FinanceTest.java`.

## 2026-12-26 · v1.0.1 · kode 2 · Ganti nama

Ubah nama tampilan Alexander Life OS menjadi Bagus Life OS, pertahankan identitas instalasi.

Pastikan paket tetap id.alexander.lifeos dan pembaruan tidak memerlukan uninstall.

**Berkas** — `.github/workflows/android-ci.yml`, `.gitignore`, `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/MainActivity.java`, `java/Store.java`, `main/res/drawable/ic_launcher.xml`, `main/res/drawable/ic_notice.xml`, `build-apk.sh`, `settings.gradle`.

## 2026-12-26 · v1.0.0 · kode 1 · Fondasi aplikasi

Rutinitas, pengingat, catatan uang, target tabungan, tidur dan jurnal dalam satu aplikasi Android lokal.

Gunakan sebagai acuan migrasi data lama. Periksa kompatibilitas saat struktur data berubah.

**Berkas** — `.github/workflows/android-ci.yml`, `.gitignore`, `README.md`, `app/build.gradle`, `main/AndroidManifest.xml`, `java/BootReceiver.java`, `java/Logic.java`, `java/MainActivity.java`, `java/ReminderReceiver.java`, `java/Reminders.java`, `java/Store.java`, `main/res/drawable/ic_launcher.xml`, `main/res/drawable/ic_notice.xml`, `main/res/values/styles.xml`, `build-apk.sh`, `build.gradle`, `settings.gradle`, `tests/LogicTest.java`.
