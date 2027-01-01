# Cadangan Drive • verifikasi sebelum rilis

Basis pengembangan adalah v1.10.0 dan [aturan cadangan pribadi](aturan-cadangan-drive.md). Implementasi tahap pertama memakai pemilih akun Android dan Google Identity AuthorizationClient. Aplikasi tidak membuat akun sendiri. Drive API mengembalikan permissionId untuk mengikat salinan ke pemilik. Tidak ada backend pengembang, akses kotak masuk Gmail atau akses umum ke Drive.

## Konfigurasi Google

1. Gunakan proyek milik penerbit untuk produksi dan proyek terpisah untuk pengujian agar ruang aplikasi serta data uji terisolasi. Di [Google Cloud](https://console.cloud.google.com/apis/library/drive.googleapis.com), aktifkan Google Drive API. Isi identitas aplikasi, informasi pengembang, kontak dukungan, kebijakan privasi, audiens dan akun uji.
2. Daftarkan klien OAuth Android di [Google Auth Platform](https://console.cloud.google.com/auth/clients). Gunakan paket dan sertifikat sesuai APK yang benar-benar diuji. Produksi memakai paket `id.alexander.lifeos` dengan SHA-1 sertifikat lama `6F:AF:0B:D5:49:6F:E2:3F:72:A9:0C:69:F4:D9:50:DA:72:25:4E:01`. Untuk paket `id.alexander.lifeos.uji`, baca SHA-1 APK uji dari mesin build dengan `apksigner verify --print-certs`. Tanda tangan debug berbeda pada mesin lain.
3. Gunakan hanya `https://www.googleapis.com/auth/drive.appdata`. Aplikasi mengakses ruang tersembunyi `appDataFolder` dengan Drive REST v3. Jangan memasukkan token, kunci, kode pemulihan atau kredensial rahasia ke sumber, percakapan, laporan maupun log.
4. Sebelum produksi, pastikan konfigurasi dan status publikasi OAuth benar-benar mendukung pengguna di luar daftar penguji. Jangan publikasikan APK bila akses masih terbatas pada akun uji.

## Uji lokal

- Jalankan delapan suite sesuai AGENTS.md. DriveTest memakai data sintetis dan koneksi HTTPS tiruan, termasuk saat menguji izin dicabut, kuota, paginasi, integritas, retensi, unggahan terputus dan konflik. Lulus di sini belum membuktikan otorisasi Google.
- Untuk varian terpisah, jalankan perintah berikut dengan Gradle 8.9 dan JDK 17. Gunakan emulator uji kosong. Skenario drive mengganti data profil .uji dan menolak paket produksi.

```bash
gradle -PinstrumentBuild=uji :app:assembleUji :app:assembleUjiAndroidTest
adb install -r -t app/build/outputs/apk/uji/app-uji.apk
adb install -r -t app/build/outputs/apk/androidTest/uji/app-uji-androidTest.apk
adb shell am instrument -w -e step drive id.alexander.lifeos.uji.test/id.alexander.lifeos.AssetDeviceTest
```

## Uji Google yang harus lulus

- Pada dua perangkat atau profil bersih dengan Google Play services, gunakan dua akun uji yang pemiliknya menyetujui pengujian. Pakai data fiktif. Tolak izin lalu pastikan pencatatan lokal tetap berjalan. Pilih akun A, simpan kode, dan pastikan waktu sukses baru muncul setelah unduhan verifikasi.
- Matikan internet, tambah transaksi dan edit jurnal. Pastikan status tertunda. Sambungkan kembali dan amati pengiriman otomatis. Uji Wi-Fi saja dan tombol Cadangkan sekarang. Cabut izin aplikasi, periksa perilaku tanpa popup latar belakang dan lakukan sambung ulang.
- Di HP kedua, pastikan akun B tidak menemukan salinan A. Buka A, pilih Nanti dan pastikan instalasi kosong tidak mengunggah. Uji kode salah. Pulihkan dengan kode benar. Bandingkan semua transaksi, saldo, anggaran, kategori, riwayat aset dan harga manual, jurnal, tidur, rutinitas serta pengaturan makan. Pastikan draf tidak menyebar ke HP kedua.
- Uji HP lama online lagi sesudah pemulihan. Bila ada dua cabang, kedua salinan harus tetap tersedia. Uji retensi tujuh versi, gangguan jaringan selama unggah, Drive penuh, pembatalan dan pemulihan setelah proses Android dimatikan. Jangan hapus data asli untuk mensimulasikan kondisi ini.
- Uji akhir pada profil khusus dengan tanda tangan produksi. Pasang v1.10.0, masukkan data sintetis, lalu instal kandidat tanpa uninstall. Verifikasi kode versi, sertifikat, integritas data, OAuth dan pemulihan ulang. Simpan hanya hasil pemeriksaan tanpa data pribadi.

## Batas tahap ini

Satu akun per profil lokal. Putuskan menjeda unggahan dan menghapus kunci yang dibungkus dari konfigurasi lokal. Izin Google dapat dicabut melalui akun Google. Pencabutan akses dan penghapusan isi Drive merupakan tindakan berbeda. Konflik hanya bisa dipulihkan ke lokal sampai riwayat diselesaikan. Belum tersedia penggabungan antarperangkat, penggantian kode atau penghapusan cloud manual dari aplikasi. Hindari menyimpan satu-satunya salinan penting di fitur yang masih diuji.
