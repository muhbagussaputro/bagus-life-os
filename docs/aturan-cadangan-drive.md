# Cadangan pribadi di Google Drive

**Usulan produk per 1 Januari 2027 · Dasar v1.10.0 · Belum aktif di APK.**

Tujuan pengguna adalah cukup memilih akun yang sama saat berganti HP agar aplikasi menemukan data lama tanpa mencari file. Pencatatan di HP selalu tersedia meskipun pengguna tidak punya akun Google, menolak izin, atau sedang offline.

## Pengalaman pengguna

Pada pemasangan pertama, tampilkan dua pilihan ringkas, **Hubungkan Google Drive** dan **Gunakan tanpa akun**. Pengguna lama melihat ajakan sekali di Atur → Data & privasi. Jangan menghalangi Beranda atau meminta akses saat upgrade.

> Simpan salinan terenkripsi di Google Drive milikmu. Saat ganti HP, pilih akun yang sama dan gunakan kode pemulihan. Kamu tetap bisa mencatat tanpa internet.

1. Setelah pengguna mengetuk Hubungkan, tampilkan pemilih akun bila diperlukan. Tampilkan akun tujuan sebelum mengunggah apa pun. Minta izin penyimpanan khusus aplikasi ketika dibutuhkan. Bila pengguna membatalkan, kembali ke mode lokal.
2. Periksa cadangan akun itu sampai semua halaman selesai dibaca. Selama pemeriksaan, blokir hanya unggahan. Kegagalan koneksi, izin, atau pembacaan tidak boleh dianggap sebagai Drive kosong.
3. Bila belum ada cadangan, jelaskan data yang akan ikut, minta pengguna menyimpan kode pemulihan sekali di tempat terpisah dan memverifikasinya. Mulai setelah pengguna memilih **Aktifkan cadangan**. Jika belum ada catatan, tunggu perubahan pertama.
4. Bila ada cadangan, tawarkan **Pulihkan** atau **Nanti** dengan tanggal terakhir dan akun tujuan. Setelah kode pemulihan valid, tampilkan pratinjau lokal berisi jumlah transaksi, jurnal, rutinitas, dan periode anggaran. Jangan tampilkan saldo di notifikasi. Setelah konfirmasi, pulihkan dan tawarkan menjadikan HP ini perangkat utama.
5. Untuk penggunaan selanjutnya, gunakan kembali akun dan otorisasi yang masih sah. Tidak perlu masuk setiap hari. Jika Google perlu interaksi, tampilkan **Sambungkan kembali** di dalam aplikasi. Jangan munculkan pemilih akun dari tugas latar belakang.

## Aturan saat data berbeda

| Isi HP | Isi Drive | Tindakan |
|---|---|---|
| Baru atau kosong | Ada | Dahulukan pemulihan. Jangan unggah keadaan kosong, termasuk bila memilih Nanti. |
| Ada | Kosong terverifikasi pada koneksi pertama | Buat salinan pertama setelah persetujuan. |
| Ada | Ada, asal berbeda | Tahan unggahan. Tampilkan waktu serta ringkasan kedua versi setelah dibuka. Pilihan aman adalah tetap lokal. Untuk mengganti, simpan salinan data yang akan tergantikan dan minta konfirmasi eksplisit. Jangan gabungkan transaksi otomatis. |
| Ada | Versi sama dengan induk lokal | Cadangkan hanya bila ada perubahan baru. |
| Apa pun | Tidak bisa dibaca, hilang setelah pernah ada, format lebih baru, atau rusak | Tahan unggahan. Tawarkan coba lagi, versi sebelumnya, pembaruan aplikasi atau mulai ulang cadangan dengan persetujuan baru. |

**Pergantian akun.** Satu profil lokal terikat ke satu identitas Google yang stabil. Ketika keluar, hentikan pekerjaan untuk akun itu dan pertahankan data lokal. Jangan otomatis menautkan data A ke akun B. Untuk versi pertama, ganti akun hanya dari profil kosong atau kembali ke akun asli. Pertahankan penanda asal data saat memutus koneksi. Jangan menghapus data HP atau Drive saat keluar. Opsi hapus salinan Drive harus terpisah, menyebut akun, menjelaskan konsekuensi, menghentikan unggahan, dan meminta konfirmasi.

**Pergantian HP.** Satu perangkat utama untuk pencadangan otomatis. Versi pertama tidak menyinkronkan dua HP yang menyunting data bersamaan. Gunakan ID instalasi acak, ID salinan, ID induk dan generasi perangkat. Sebelum menulis, periksa lagi pemilik, generasi dan induk terakhir. Setelah pengambilalihan, HP lama harus berhenti mengunggah ketika terhubung lagi. Jika dua perangkat berlomba, simpan kedua versi terpisah, hentikan pembersihan dan minta pengguna memilih. Jangan memilih pemenang hanya dari jam HP.

## Kapan cadangan berjalan

- Simpan lokal dahulu. Setelah perubahan tersimpan, tandai revisi yang belum dicadangkan. Cakup tambah, edit, hapus, impor, perubahan pengaturan dan data yang dikonfirmasi dari notifikasi. Gabungkan perubahan berdekatan menjadi satu pekerjaan unik per profil. Targetkan pengiriman setelah sekitar 5 menit tenang saat online. Jadwal Android dapat tertunda.
- Periksa kembali saat dibuka, saat jaringan tersedia dan lewat tugas harian. Sediakan **Cadangkan sekarang** dan opsi Wi-Fi saja. Jika revisi berubah selama pengiriman, pertahankan status tertunda untuk revisi baru. Hindari unggahan berulang jika data identik.
- Kartu Atur → Data & privasi menampilkan akun tujuan, waktu sukses terakhir, status dan tindakan. Contoh status adalah **Tercadangkan**, **Tersimpan di HP • menunggu internet**, **Drive penuh**, **Perlu izin**, atau **Pilih versi**. Jangan menandai sukses sampai salinan jarak jauh terverifikasi.
- Hentikan pengulangan otomatis saat kuota penuh atau izin dicabut. Untuk kegagalan sementara, ulangi dengan jeda bertambah dan hormati Retry-After. Tawarkan ekspor manual. Selalu jelaskan bahwa perubahan setelah waktu sukses terakhir belum aman jika HP hilang.
- Simpan tujuh salinan berhasil terbaru sebagai nilai awal. Gunakan berkas baru per revisi. Verifikasi unduhan, identitas dan integritas sebelum menandai sukses. Bersihkan hanya versi lama yang sudah tergantikan dari rantai yang sama. Jangan hapus salinan baik terakhir untuk membuka ruang. Jangan pangkas versi konflik sampai diselesaikan.

## Isi dan keamanan

- Data tujuan mencakup transaksi terkonfirmasi, saldo awal, kategori, dompet, anggaran harian, aset, harga manual, tujuan, rutinitas, tidur, jurnal, dan pengaturan yang dapat dipindah. Buat daftar bidang eksplisit berdasarkan BackupLogic.CORE. Uji perubahan pos khusus, pengingat makan dan sesi tidur aktif. Harga publik yang bisa diambil ulang boleh dikecualikan. Tandai pilihan di pratinjau.
- Buat pemetaan khusus cloud. Jangan langsung mengunggah hasil BackupStore.snapshot karena memuat draf keuangan. Kecualikan draf notifikasi, isi notifikasi mentah, OTP, token, kata sandi, kunci, cache, log, izin Android, identitas perangkat dan konfigurasi pembaruan. Tampilkan pemberitahuan jika draf lokal akan terganti. Izin notifikasi dan akses khusus diatur lagi di HP baru.
- Gunakan pustaka enkripsi terautentikasi yang terawat. Enkripsi di perangkat sebelum pengiriman. Lindungi kunci lokal dengan Android Keystore. Sediakan pembungkus kunci yang dapat dipulihkan lintas perangkat dengan kode acak berentropi tinggi milik pengguna. Jangan taruh kode atau kunci terbuka di Drive, repo, log, atau server pengembang. Gunakan metadata minimum dan ikat akun serta versi format dalam data terautentikasi.
- Jelaskan bahwa bila kode dan HP lama sama-sama hilang, salinan terenkripsi tidak dapat dipulihkan. Sediakan penggantian kode dari HP yang masih dapat membuka data, dengan verifikasi salinan baru sebelum memensiunkan salinan lama. Hindari meminta kode saat pemakaian rutin. Tetap sediakan ekspor manual terpisah dengan peringatan bahwa ekspor JSON v1.10.0 tidak terenkripsi.
- Pengguna dapat menghapus data aplikasi dari Drive. Jangan menjanjikan penyimpanan permanen. Bedakan mencopot APK dari HP dengan menghapus data aplikasi melalui Google Drive.

## Instruksi untuk implementasi Android

1. Pertahankan paket id.alexander.lifeos, sertifikat rilis dan android:allowBackup="false". Buat konfigurasi Google Cloud milik proyek, aktifkan Drive API, daftarkan pasangan nama paket dan SHA-1 penandatangan untuk setiap varian. Pisahkan varian .uji dari produksi. Siapkan consent screen, informasi privasi, akun pengujian dan status publikasi OAuth. Jangan memasukkan client secret atau kunci penandatangan ke APK.
2. Gunakan Credential Manager untuk masuk bila identitas dibutuhkan dan AuthorizationClient untuk otorisasi Google Drive. Ikat permintaan ke akun terpilih dan periksa kecocokan identitas sebelum unggah atau pulih. Jangan mengandalkan email sebagai ID tetap. Minta hanya scope Drive https://www.googleapis.com/auth/drive.appdata untuk data aplikasi. Jangan meminta akses Gmail atau seluruh Drive.
3. Pakai Drive REST v3 dan ruang appDataFolder. Pengguna mengelola riwayat dari aplikasi karena folder ini tersembunyi. Transaksi data berlangsung langsung antara perangkat dan Drive pengguna. Tidak perlu akun Drive pengembang bersama. Periksa build Gradle dan jalur build-apk.sh karena dependensi Google dan WorkManager perlu dikemas beserta resource dan manifest-nya.
4. Pisahkan modul akun, penjadwalan, penyimpanan Drive, enkripsi dan pemulihan. Jangan mengubah format ekspor lama secara diam-diam. Gunakan versi wadah cloud terpisah. Pertahankan validasi BackupLogic, batas 8.000.000 byte untuk isi JSON dan dukungan impor lokal v1–v4. Terapkan batas sebelum alokasi memori besar. Laporkan data terlalu besar tanpa memotong riwayat.
5. Pulihkan ke area sementara. Periksa integritas, akun, ukuran, versi, referensi kategori dan saldo. Cegah penulisan bersamaan saat menerapkan hasil. Gunakan mekanisme checkpoint BackupStore.apply serta pemulihan setelah proses mati. Jadwalkan pengingat kembali tanpa duplikasi. Jangan mengunggah data separuh jadi.
6. Perbarui README, AGENTS dan CHANGELOG pada implementasi. Catat status OAuth dan hasil pengujian secara terpisah. Jangan mengklaim fitur aktif hanya karena dokumen ini masuk repo.

## Syarat sebelum rilis

- Uji dua akun Google uji dan dua instalasi dengan data sintetis. Pastikan akun B tidak pernah melihat atau menerima data A, termasuk jika akun berubah saat pengiriman berjalan.
- Uji dari v1.10.0 dengan anggaran aktif, pencatatan offline, hapus dan edit transaksi, lalu sambung kembali. Bandingkan jumlah dan isi catatan setelah pemulihan, termasuk modal aset, saldo dan tanggal.
- Uji instal ulang, HP kosong, HP dengan data lokal, dua HP offline, pencabutan izin, kode salah, Drive penuh, berkas rusak, format baru, unggahan terputus, dan aplikasi mati saat pemulihan. Tidak boleh ada kehilangan salinan baik terakhir atau transaksi ganda.
- Pastikan aplikasi tetap berfungsi tanpa Google Play services. Periksa izin OAuth, log, isi berkas jarak jauh, aksesibilitas, dan riwayat cadangan dengan akun uji sebelum rilis publik.

## Referensi resmi

- [Identitas dan otorisasi Google di Android](https://developer.android.com/identity/authorization)
- [Masuk dengan Credential Manager](https://developer.android.com/identity/sign-in/credential-manager-siwg)
- [Folder data khusus aplikasi di Drive](https://developers.google.com/workspace/drive/api/guides/appdata)
- [Cakupan akses Drive](https://developers.google.com/workspace/drive/api/guides/api-specific-auth)
- [Penjadwalan pekerjaan Android](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)
