# Bagus Life OS · panduan mulai untuk agent

[Repositori](https://github.com/muhbagussaputro/bagus-life-os) • [Catatan terbaru](https://github.com/muhbagussaputro/bagus-life-os/blob/main/CHANGELOG.md) • [Panduan fitur](https://github.com/muhbagussaputro/bagus-life-os/blob/main/README.md) • [APK stabil](https://github.com/muhbagussaputro/bagus-life-os/releases/latest) • [Riwayat kode](https://github.com/muhbagussaputro/bagus-life-os/commits/main/) • [Hasil CI](https://github.com/muhbagussaputro/bagus-life-os/actions)

## Mulai dari sini

1. Baca permintaan terbaru pemilik. Gunakan bahasa Indonesia yang ringkas. Bila tugas sudah jelas, lanjutkan implementasi, uji dan dokumentasinya. Hormati batas “analisis saja” atau “jangan publish” jika diminta. Dokumentasi tidak memberikan izin akun.
2. Ambil versi terbaru file ini dan CHANGELOG.md dari cabang `main`. Periksa README.md, kode modul, tes, dan status perubahan lokal. Cek juga halaman Releases. Commit dokumentasi dapat lebih baru daripada APK. Jika berbeda, laporkan versi yang terpasang bila diketahui, versi sumber dan versi rilis secara terpisah.
3. Untuk mesin baru, gunakan perintah di bawah. Di checkout lama, cek `git status -sb`, `git fetch origin` dan `git log -5 --oneline`. Jangan menimpa pekerjaan orang lain. Bila hanya ada konektor GitHub, ambil berkas pada SHA yang sama dan simpan SHA awal untuk mengecek konflik sebelum push.
4. Ringkas sasaran dan kriteria selesai. Kerjakan perubahan kecil yang bisa diverifikasi. Setiap pembaruan perlu catatan pada perubahan yang sama. Perbarui file ini bila arsitektur, cara rilis, atau preferensi jangka panjang berubah.
5. Saat selesai, laporkan apa yang berubah, menu yang perlu dibuka, hasil tes, keterbatasan, tautan commit dan tautan rilis bila tersedia. Jangan mengklaim APK sudah tersedia hanya karena kode berhasil di-push.

```bash
git clone https://github.com/muhbagussaputro/bagus-life-os.git
cd bagus-life-os
git status -sb
git log -5 --oneline
git rev-parse HEAD
```

## Keputusan produk yang perlu dijaga

- Aplikasi pribadi Android berbahasa Indonesia, dapat dipakai orang lain. Data inti berada di HP masing-masing. Hindari biaya berulang, login wajib dan ketergantungan cloud untuk fungsi sehari-hari.
- Beranda, Rutin, Uang, Catatan, Atur. Pertahankan kartu biru gelap, aksen mint, tombol ringkas, area sentuh minimal 48 dp dan keterbacaan pada layar kecil serta ukuran huruf besar. Gunakan kembali komponen yang ada.
- Pengingat dapat diteruskan ke smartwatch melalui notifikasi HP. Tidak ada aplikasi jam khusus. Mode pop-up atas aplikasi lain harus opsional dan dapat dihentikan. Kecepatan ketukan hanya pemicu refleksi. Pada kartu, Ya mengembalikan pengingat dan Tidak menyelesaikannya.
- Saldo dan riwayat harus tetap konsisten. Transfer antardompet sendiri tidak menambah pemasukan atau pengeluaran. ID dompet, kategori dan cara bayar tetap stabil saat berganti nama. Pertahankan arsip, validasi duplikat dan konfirmasi manual usulan transaksi.
- Tanpa notifikasi, arahkan ke Bagikan bukti atau Uang → Transfer. Gambar hanya pratinjau. Jangan mencatat transaksi dari OTP, promo, kegagalan, atau dugaan arah uang. Gunakan data sintetis untuk tes. Jangan memaksa transaksi nyata.
- Sesi tidur mengikuti jam HP, termasuk saat melewati tengah malam. Hanya sesi selesai masuk statistik. Inspirasi harian dan jurnal tetap bisa dipakai tanpa koneksi.

## Peta berkas

Akar Java berada di [app/src/main/java/id/alexander/lifeos](app/src/main/java/id/alexander/lifeos). UI ditulis dengan Android Views dalam Java. Mulai dari nama kelas di bawah, lalu temukan pemanggilnya.

| Area | Berkas utama | Yang perlu dicek |
|---|---|---|
| Navigasi, formulir dan kartu | MainActivity.java, ActionStrip.java, LifeVisuals.java, res/values/styles.xml | render, Sheet, rotasi, keyboard, huruf besar |
| Rutinitas dan tidur | Store.java, Logic.java, MainActivity.java | hari aktif, zona waktu, sesi aktif, tabrakan durasi |
| Notifikasi, jam, pop-up | Reminders.java, ReminderReceiver.java, BootReceiver.java, FocusService.java, ReminderCard.java | izin, kunci layar, jeda, pencatatan ganda, pembatalan |
| Uang dan struk | FinanceLogic.java, MainActivity.java | Catalog, wallets, receipt, transactionForm, transfer dan pembulatan |
| Deteksi dan makan | PaymentNotificationListener.java, FinanceInbox.java, MealReminders.java, MealReceiver.java | aplikasi terpilih, filter, usulan, notifikasi aktif 24 jam, penanda makan |
| Cadangan | BackupLogic.java, BackupStore.java, Store.java | CORE, validasi versi lama, pratinjau, pemulihan sebelum impor |
| Jurnal, kutipan dan tren | Growth.java, Inspiration.java, app/src/main/assets/inspirasi.txt | katalog lokal dan daring, evaluasi 7/30/90/365 hari |
| Pembaruan | UpdateLogic.java, UpdateClient.java, UpdateJob.java, UpdateApkProvider.java | rilis stabil, URL, versi, digest, paket, sertifikat |
| Izin dan build | app/src/main/AndroidManifest.xml, app/build.gradle, build.gradle, build-apk.sh | versi konsisten, komponen yang diekspor dan izin baru |

### Data dan privasi

SharedPreferences `lifeos` menyimpan JSON utama pada kunci `data` (schema 1). `finance_v2` menyimpan usulan, sumber dan pengingat makan. `quotes`, `update_only`, `routine_card` dan `routine_pauses` menyimpan preferensi terpisah. Muat ulang data terkini sebelum penulisan yang bisa bersaing dengan notifikasi. Periksa kegagalan simpan.

Cadangan lengkap berformat JSON versi 2, tanpa enkripsi. Impor mengganti data sesudah pratinjau dan menyimpan titik pemulihan lokal. Impor lengkap mematikan deteksi pembayaran sampai diaktifkan kembali. Untuk kolom baru, sediakan nilai awal bagi pengguna lama, validasi, dukungan ekspor dan uji baca ulang. Izin sistem dan kunci tidak ikut cadangan.

Repo publik. Jangan unggah isi notifikasi, jurnal, transaksi asli, foto pribadi, token, kata sandi, keystore, folder private-signing, data cadangan atau APK debug ke riwayat Git. APK rilis masuk ke aset Releases. Jangan meminta kunci privat dalam percakapan. Jika kunci lama tidak tersedia, lanjutkan kode, tes dan dokumentasi, lalu tandai penandatanganan tertunda sampai tersedia lingkungan aman milik pemilik.

## Cara mencatat setiap update

1. Panggil `git add` hanya untuk berkas yang sesuai tugas, termasuk file baru. Periksa `git diff --cached --stat`. Skrip membaca perubahan terhadap HEAD termasuk edit lokal terlacak. Jalankan di checkout tugas yang bersih dari perubahan lain.
2. Jalankan `python3 tools/catat.py tambah --judul "Ringkasan singkat"` dari akar repo. Skrip mengisi tanggal WIB, versi, kode dan daftar berkas. Lengkapi semua penanda [ISI] pada entri teratas di [CHANGELOG.md](CHANGELOG.md). Sertakan instruksi pemilik yang telah disamarkan, alasan, perilaku sebelum dan sesudah, cara memakai, dampak izin/data, tes, distribusi dan pekerjaan tersisa. Jika memakai konektor, buat entri dengan format yang sama secara manual.
3. Perbarui README.md untuk perubahan yang terlihat pengguna. Jalankan `python3 tools/catat.py cek`, `git add CHANGELOG.md` dan `git diff --cached --check`. Jika ada file tambahan, cantumkan path lengkap dalam tanda backtick. Gunakan Python 3.9+.
4. Pertahankan entri lama. Rilis yang belum tayang harus bertanda tertunda. Setelah publikasi, lengkapi entri dengan tautan commit kode, tag, nama aset, SHA-256 APK dan hasil pemeriksaan. Gunakan commit dokumentasi lanjutan tanpa mengubah versi aplikasi. Untuk koreksi dokumentasi saja, catat sebagai nonrilis.
5. Pemeriksaan otomatis hanya menilai kelengkapan dasar. Agent harus menulis konteks dan memastikan isinya benar. File petunjuk yang dikirim lewat chat bisa kedaluwarsa. Selalu ambil salinan terbaru dari GitHub.

## Build dan pengujian

Android 8+ (min SDK 26), compile/target 35, Java source/target 8. Untuk jalur debug gunakan JDK 17, Gradle 8.9, AGP 8.7.3, Android SDK 35 dan Build Tools 35.0.0. Repo tidak menyertakan Gradle wrapper. Dari akar repo, gunakan Bash berikut atau lihat [Android CI](.github/workflows/android-ci.yml).

```bash
set -euo pipefail
mkdir -p build/check
curl -fsSL https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar -o build/check/json.jar
D=app/src/main/java/id/alexander/lifeos
javac -cp build/check/json.jar -d build/check "$D"/{Logic,FinanceLogic,UpdateLogic,BackupLogic,Growth}.java tests/*Test.java
for t in Logic Finance Update Backup Growth; do
  java -cp build/check:build/check/json.jar "id.alexander.lifeos.${t}Test" | tail -1
done
gradle --no-daemon :app:assembleDebug
```

- Tes JVM mencakup Logic, Finance, Update, Backup dan Growth. Catat jumlah lulus per suite. Jika menambah kelas logika atau suite baru, sesuaikan daftar kompilasi dan CI. APK debug hanya untuk lingkungan uji terpisah.
- Uji perangkat sesuai area yang berubah. Minimal cek upgrade tanpa uninstall, saldo dan jurnal tetap, pemulihan data uji, izin ditolak dan diizinkan, serta tampilan di layar kecil. Untuk pop-up, coba simulasi, pengingat lewat waktu, layar mati lalu dibuka, Jeda, Ya, Tidak, restart dan matikan layanan. Bedakan simulasi di aplikasi dari pengujian overlay di atas aplikasi lain.
- Jika perangkat atau runner tidak tersedia, tulis persis apa yang belum diuji. Jika CI gagal, cek langkah dan log pada commit yang sama. Keberhasilan tes lokal tidak memastikan CI berhasil.

## Rilis yang tetap bisa dipasang di atas versi lama

1. Gunakan akun GitHub pemilik yang terhubung dan repo `muhbagussaputro/bagus-life-os`. Periksa kembali branch dan SHA terbaru. Jika ada perubahan baru, gabungkan dengan hati-hati. Gunakan push normal, tanpa force. Jangan menempel kredensial di URL. Ikuti izin publikasi dalam tugas yang berjalan.
2. Pertahankan `id.alexander.lifeos`. Untuk rilis aplikasi, naikkan versionCode melebihi semua kode sebelumnya dan gunakan versionName X.Y.Z yang lebih tinggi. Selaraskan Gradle, manifest, nama output build-apk.sh, README dan CHANGELOG. Dokumentasi saja tidak memerlukan rilis APK.
3. Build rilis menggunakan SDK lokal, ECJ 3.39.0, Java dan zip. Siapkan ANDROID_HOME, ECJ_JAR dan bahan signing lama secara privat seperti yang diminta build-apk.sh. Jangan menyalakan shell tracing. Jalankan hanya jika kunci asli tersedia.

```bash
set -euo pipefail
bash build-apk.sh
BT="${BUILD_TOOLS_DIR:-$ANDROID_HOME/build-tools/35.0.0}"
V=$(awk '/versionName/{print $2}' app/build.gradle | tr -d "'\"")
APK="${APK_OUT:-build/Bagus-Life-OS-v$V.apk}"
"$BT/zipalign" -c 4 "$APK"
"$BT/apksigner" verify --verbose --print-certs "$APK"
"$BT/aapt" dump badging "$APK" | sed -n '1p'
sha256sum "$APK"
```

4. Periksa tanda tangan v2/v3, nama paket, kode versi dan sertifikat. SHA-256 sertifikat rilis yang sudah diverifikasi pada v1.8.0 adalah `33367be9e4a27af652a4209ed5d67a9235c6fb855a35f7237f08452e29085ee4`. Hash APK berubah tiap build. Jangan memakai kunci baru untuk menggantikan sertifikat lama.
5. Pastikan sumber yang diuji sama dengan commit target. Buat GitHub Release stabil bertag `vX.Y.Z`, tandai Latest dan unggah satu APK bernama persis `Bagus-Life-OS-vX.Y.Z.apk` dengan ukuran maksimal 50 MiB. Letakkan petunjuk penting dalam 1.500 karakter pertama catatan rilis. Pastikan pemilik menyetujui publikasi sesuai konteks tugas.
6. Periksa tautan publik, SHA commit tag, ukuran dan SHA-256 aset. Uji Atur → Pembaruan aplikasi dari versi lama jika ada perangkat. Sarankan cadangan sebelum update dan pertahankan instalasi lama. Jika rusak, pulihkan kode baik dalam versi baru dengan versionCode lebih tinggi dan sertifikat yang sama. Jangan hapus data pengguna atau mengganti berkas rilis lama diam-diam.
