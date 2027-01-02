# Bagus Life OS — v1.10.2

## Beranda dan Uang

- Beranda menampilkan saldo saat anggaran belum diatur. Setelah diatur, kartu atas menunjukkan sisa yang bisa dibelanjakan hari ini, pemakaian, dan perkiraan jatah besok. Saat melebihi batas, label menjelaskan selisihnya. Ketuk mata untuk menyamarkan angka atau **Rincian** untuk melihat sisa periode dan batas kas.
- Empat pintasan Beranda membuka Belanja, Jurnal, Tidur dan Tren. Usulan yang belum dikonfirmasi tampil sebelum rutinitas dan inspirasi.
- **Uang → Catatan uang** menampilkan Masuk, Keluar, Transfer dan Tempel. Status layanan notifikasi dan jumlah usulan sekarang ada tepat di bawah pintasan. Ketuk **Riwayat transaksi ↓** untuk melompat ke daftar dan ketuk transaksi untuk mengeditnya.
- Perbaikan sambungan notifikasi v1.10.1 sudah termasuk. Jika Android belum tersambung, gunakan **Sambungkan & periksa**. Usulan harus dikonfirmasi agar masuk ke saldo.
- Pengujian antarmuka memakai emulator khusus dengan data fiktif. Bangun dengan `gradle -PinstrumentBuild=uji :app:assembleUji :app:assembleUjiAndroidTest`, instal kedua APK di profil uji kosong lalu jalankan `adb shell am instrument -w -e step dashboard id.alexander.lifeos.uji.test/id.alexander.lifeos.AssetDeviceTest`. Pengujian ini mengganti data aplikasi uji.

## Anggaran harian

Buka Beranda → Atur anggaran. Masukkan dana satu periode sebelum belanja, pilih tanggal gajian atau rentang, lalu tambahkan pos khusus lewat kategori. Misalnya dari Rp2.800.000 sisihkan Rp800.000 untuk kategori Kos. Pembayaran kos menghabiskan posnya lebih dulu. Pengeluaran di atas pos mengurangi anggaran harian. Jangan mencadangkan tagihan yang sama di dua tempat. Atur kategori dari Uang → Kelola pilihan.

Batas dihitung ulang dari sisa dana setiap hari. Coba beli hanya simulasi. Gunakan Atur untuk menyesuaikan plafon saat ada tambahan pendapatan. Mode bulanan mengulang nominal pada tanggal yang sama. Seluruh dompet dihitung bersama. Jika kas belum lengkap, gunakan mode rencana. Pengingat batas tampil di kartu. Cadangan berisi anggaran perlu versi 1.10.0 atau lebih baru untuk dipulihkan.

Di Uang → Aset, lihat nilai, modal tersisa dan selisih investasi dibanding modal. Masukkan jumlah unit yang benar atau catat pembelian. Harga online bersifat opsional dan mengikuti tanggal acuan. Nilai investasi belum dipotong biaya penjualan.
**Melanjutkan proyek?** Baca [panduan agent](AGENTS.md) lalu [riwayat pembaruan](CHANGELOG.md). Untuk memasang aplikasi, buka [rilis stabil terbaru](https://github.com/muhbagussaputro/bagus-life-os/releases/latest). Bagian versi lama di bawah menjelaskan riwayat. Repo sekarang publik.

Identitas package dan signing tetap dari versi 1.0.0 untuk kompatibilitas pembaruan APK; hanya branding dan default nama profil berubah. Aplikasi Android pengelolaan kehidupan pribadi (offline-first), berbahasa Indonesia. Package: id.alexander.lifeos. Android 8 (API 26) atau lebih baru; compile/target API 35. Implementasi native Java dan Android SDK, tidak membutuhkan akun, layanan cloud, ataupun koneksi Internet untuk rutinitas dan keuangan. Versi 1.2.0 memakai Internet untuk pembaruan GitHub dan katalog inspirasi.

## Tabungan & aset di versi 1.9.0

Unduh APK dari [rilis stabil terbaru](https://github.com/muhbagussaputro/bagus-life-os/releases/latest). Cadangkan data, lalu pasang tanpa uninstall.

1. Buka **Uang → Aset**. **Ringkasan** menampilkan total aset, uang bebas, tunai untuk tujuan dan tiap aset. **Tujuan** menampilkan persentase tunai terpisah dari perkiraan yang ikut menghitung aset. **Pantauan** mengikuti harga tanpa memengaruhi saldo.
2. Ketuk **+ Tambah**. *Sudah punya* mengisi saldo awal tanpa memotong kas. *Beli* dan *Jual* mengubah dompet dan unit dalam satu penyimpanan. *Pindah* memindahkan unit antar tempat penyimpanan dengan modal tetap. *Tempel bukti* mengisi formulir dari teks satu transaksi.
3. Jika pembayaran sudah tercatat dari notifikasi, pilih **Hubungkan** saat menyimpan pembelian. Saldo tidak dipotong lagi, dan catatannya pindah dari pengeluaran menjadi pembelian aset. Membatalkan pembelian mengembalikan catatan semula.
4. Gunakan koma untuk desimal, misalnya 0,001 BTC atau 1,25 g. Angka seperti 1.250 ditanyakan karena bisa berarti dua hal.
5. **Cadangkan** hanya menandai uang atau unit untuk sebuah tujuan. Tidak ada pengeluaran yang dibuat. Menjual atau memakai yang sudah dicadangkan selalu meminta persetujuan. Dana dari *Tabung nikah* yang lama otomatis dihitung di tujuan Nikah.
6. Di v1.9.1, **Uang → Aset → Pantauan → Aktifkan harga online** mengaktifkan BTC/IDR harian dari [Currency API](https://github.com/fawazahmed0/exchange-api), emas (Gold API), dan kurs USD/IDR (Frankfurter). Pemeriksaan harian sekitar pukul 08.00 WIB; tombol **Perbarui** tersedia. Acuan Bitcoin bukan harga real-time; harga manual tetap bisa dipilih. Penyedia melihat alamat IP dan simbol, bukan saldo, jumlah aset, atau tujuan. Tiap sumber punya sakelar sendiri.
7. Emas acuan adalah harga spot emas murni, bukan harga jual kembali batangan, perhiasan atau tabungan emas. Untuk itu catat harga buyback per gram, lalu pilih **Pakai harga manual** di detail aset. Harga manual tidak pernah ditimpa harga online.
8. Ikon mata menyamarkan nominal di Beranda, Uang dan detail aset. Formulir tetap menampilkan angka asli.
9. **Pengingat privat** di bawah Ringkasan bersifat opsional, harian atau mingguan. Teksnya selalu “Ringkasan aset tersedia” di HP, layar kunci dan jam.

Cadangan yang memuat data aset memakai format JSON versi 3 dan hanya bisa dipulihkan di versi 1.9.0 ke atas. Tanpa data aset, berkas tetap versi 2. Cadangan lama tetap bisa dibaca. Pemulihan selalu mengganti data, bukan menggabungkan.

Nilai aset adalah perkiraan dari catatan dan harga terakhir, belum dikurangi utang dan biaya jual. Aplikasi tidak terhubung ke akun bursa dan tidak melakukan perdagangan.

## Pop-up rutinitas di versi 1.8.0

1. Pilih rutinitas yang memakai pengingat di Rutin → Edit. Buka Atur → Pengingat rutin → Uji pop-up untuk mencoba tampilan tanpa mengubah data.
2. Ketuk Aktifkan pop-up, lalu beri izin tampil di atas aplikasi lain untuk Bagus Life OS dan kembali. Mode ini opsional dan awalnya mati. Izin untuk membaca notifikasi pembayaran terpisah.
3. Saat jadwal tiba atau HP dibuka, kartu menampilkan satu rutinitas aktif hari ini yang belum selesai, mulai dari jadwal paling awal. Jeda menunda rutinitas itu 10 menit, maksimal sampai pergantian hari. Mengetuk di luar kartu tidak menutupnya. Tombol Kembali berfungsi sebagai jeda.
4. Tekan Selesai untuk melihat pertanyaan “Apakah kamu membohongi diri sendiri?” Pilih Ya untuk kembali ke kartu, atau Tidak untuk mencentang tugas. Ketukan dalam 10 detik memicu pesan refleksi tambahan. Waktu respons tidak membuktikan kejujuran. Aksi cepat pada notifikasi biasa dan smartwatch tetap seperti semula.
5. Matikan dari notifikasi status atau panel Pengingat rutin. Layanan berjalan selama mode aktif dan mencoba melanjutkan setelah HP menyala ulang. Jika layanan dihentikan oleh sistem, buka aplikasi kembali. Sistem dan aplikasi yang melindungi layar bisa membatasi tampilan. Mode ini tidak mengunci perangkat, membaca isi layar, atau melacak aplikasi lain.

## Tidur dan transfer di versi 1.7.0

- Ketuk **Tidur** di Beranda. Pilih tidur malam atau siang, lalu **Tidur sekarang**, **5 menit lagi**, atau **Pilih jam tidur**. Jika jam pilihan sudah lewat, aplikasi menawarkan besok. Jam mengikuti perangkat hingga menit. Ini pencatatan waktu, tanpa alarm dan tanpa sensor.
- Beranda dan Catatan menampilkan sesi yang terjadwal atau sedang berlangsung, termasuk setelah aplikasi ditutup. Buka sesi untuk mengubah jadwal, membatalkan, atau menekan **Bangun sekarang**. Jika lupa, sesuaikan waktu tidur dan bangun. Durasi 1 menit sampai 24 jam masuk riwayat setelah dikonfirmasi. Sesi yang belum selesai ikut dalam cadangan v1.7.0.
- Saat tidak ada notifikasi, cek riwayat transaksi di aplikasi sumber. Gunakan **Bagikan → Bagus Life OS** untuk satu bukti teks atau gambar. Alternatifnya, pilih **Uang → Transfer**, tempel teks bukti atau biarkan kosong dan tekan Lanjut. Teks dengan satu nominal rupiah yang jelas bisa mengisi jumlah. Periksa kembali tanggal dan nominal. Gambar (hingga 8 MB) hanya untuk dilihat saat mengisi. Aplikasi tidak menyimpan teks bukti asli atau gambar ke riwayat.
- Pilih **Masuk** untuk penerimaan dari orang lain, **Keluar** untuk kiriman ke orang lain, **Pindah** untuk transfer antardompet sendiri. Cek dompet dan simpan. Nominal sejenis di tanggal yang sama memerlukan konfirmasi tambahan. Bukti yang dibagikan tidak memverifikasi pembayaran dan tidak mengakses rekening.
- Di **Atur → Deteksi notifikasi transaksi → Pilih aplikasi**, ketuk roda gigi di baris sumber untuk memeriksa setelan notifikasi Android. Deteksi otomatis memerlukan notifikasi transaksi yang bisa dibaca.

## Catat uang dan daftar pribadi di versi 1.6.0

- Pilih Masuk, Keluar, atau Lainnya untuk transfer dan tabungan. Ketuk baris Dompet, Kategori atau Cara bayar untuk memilih, menambah, dan mengedit pilihan. Nominal memakai pemisah ribuan. Baris makan muncul untuk pengeluaran dan dompet tujuan muncul untuk pindah saldo.
- Di Uang → Kelola pilihan, pilih daftar lalu ketuk ikon pensil. Nama baru berlaku untuk riwayat dan laporan. Identitas pilihan tetap sama. Untuk menambah dompet, isi saldo awal sebelum transaksi yang akan dicatat agar saldo tidak terhitung dua kali.
- Hapus tersedia untuk pilihan tambahan yang belum digunakan. Pilihan bawaan dan yang terhubung ke data bisa diarsipkan lalu dipulihkan. Dompet perlu bersaldo nol untuk diarsipkan. Penanda Belum ditentukan disediakan untuk data lama.
- Cadangan JSON menyertakan daftar, saldo, status arsip dan pemetaan aplikasi. Gunakan versi 1.6.0 atau lebih baru saat memulihkan cadangan ini. Simpan berkas cadangan secara pribadi.
- Di Atur → Deteksi notifikasi transaksi → Pilih aplikasi, ketuk nama dompet di sebelah aplikasi untuk memilih dompet awal usulan berikutnya.

### Jika Android menolak akses notifikasi

Jika muncul “App was denied access”, Android belum memberi akses membaca notifikasi. Izin ini sensitif dan bersifat opsional. Jika memercayai aplikasi, buka Info aplikasi → ⋮ → Izinkan setelan terbatas bila tersedia. Kembali ke akses notifikasi dan aktifkan Bagus Life OS. Lihat [panduan resmi Android](https://support.google.com/android/answer/12623953?hl=id). Jika perangkat tetap membatasi akses, gunakan Catat uang atau Tempel catatan.

## Transfer ShopeePay dan pemeriksaan ulang di versi 1.5.2

1. Biarkan notifikasi transaksi di panel Android. Di Atur → Deteksi notifikasi transaksi, pilih Shopee dan ShopeePay. Periksa akses notifikasi, status layanan dan izin mengirim pemberitahuan.
2. Ketuk **Periksa notif aktif**. Android hanya menyediakan notifikasi yang masih aktif. Life OS membatasi pemeriksaan pada aplikasi yang dipilih dan 24 jam terakhir. Saat terputus, ketuk **Sambungkan & periksa**. Jika Android menyambung dalam 12 detik, permintaan akan berjalan sekali. Bila belum tersambung, buka **Akses Android**, matikan lalu aktifkan kembali akses Bagus Life OS bila kamu setuju. Tunggu **Deteksi aktif** lalu periksa lagi. Membuka aplikasi hanya meminta sambungan, tanpa memindai riwayat.
3. Buka Uang → Tinjau. Cocokkan dengan mutasi asli sebelum menyimpan. Pilih Pindah saldo untuk perpindahan uang antar akun sendiri, lalu atur sumber dan tujuan. Pastikan satu transfer hanya dicatat sekali jika Shopee dan bank mengirim notifikasi terpisah.

Pemeriksaan ulang dapat menghasilkan usulan yang belum terbukti sukses. Tidak ada perubahan saldo otomatis. Notifikasi yang dihapus, disembunyikan sistem, atau tersaring tidak dapat dipulihkan lewat tombol ini. Jika perlu, catat manual dari riwayat resmi. Pemrosesan notifikasi keuangan berjalan di latar belakang. Hasil pemeriksaan berisi jumlah dan status tanpa isi pesan. Pengujian lokal memakai contoh sintetis.

## Tombol ringkas dan deteksi pembayaran di versi 1.5.1

Aksi utama berbentuk pil dengan tinggi visual sekitar 36 dp pada satu baris dan area sentuh minimal 48 dp. Aksi pendamping berupa teks. Kelompok tombol dapat berpindah baris mengikuti lebar layar dan ukuran tulisan. Rujukan desain dapat dilihat di [Android Developers tentang tombol](https://developer.android.com/develop/ui/compose/components/button) dan [aksesibilitas](https://developer.android.com/guide/topics/ui/accessibility/apps).

**Periksa catatan versi lama.** Kata sesudah nominal seperti “ke” atau “kopi” bisa membuat Rp15.000 terbaca Rp15.000.000. Periksa catatan dari notifikasi dan impor di Uang → Riwayat transaksi. Ketuk transaksi untuk mengeditnya. Usulan lama yang belum disimpan meminta pengisian ulang nominal dan jenis. Aplikasi tidak mengoreksi otomatis transaksi tersimpan karena tidak memegang bukti asli.

### Menguji deteksi tanpa membayar

1. Buka Atur → Deteksi notifikasi transaksi. Pilih aplikasi sumber yang dipakai, aktifkan deteksi dan berikan izin akses notifikasi Android hanya bila setuju. Izin untuk membaca notifikasi dan izin untuk mengirim pemberitahuan adalah dua pengaturan berbeda.
2. Tekan Uji deteksi. Aplikasi mengirim notifikasi contoh QRIS Rp12.500 ke layanan Android. Jika diterima dan terbaca, hasil tampil di panel tanpa menambah usulan atau mengubah saldo. Uji ini tidak memeriksa notifikasi bank tertentu.
3. Periksa Uang → Usulan transaksi saat ada pembayaran sungguhan. Pilih Tinjau, cocokkan nominal, jenis dan sumber dengan bukti pembayaran sebelum menyimpan. Jika dua aplikasi melaporkan pembayaran yang sama, simpan satu usulan saja. Usulan lain bisa dihapus.
4. Status memperhitungkan izin, sambungan layanan, sumber aktif dan batas 200 usulan. Notifikasi berkunci sama dengan isi identik setelah normalisasi disaring selama 10 menit. Notifikasi berbeda tetap dapat menghasilkan usulan terpisah. Riwayat dengan nominal, jenis dan tanggal sama memerlukan konfirmasi tambahan.

Deteksi mengandalkan teks notifikasi yang diterima di HP. Format tak dikenal, notifikasi yang disembunyikan, transaksi tanpa nominal dan ringkasan berisi banyak transaksi dapat dilewatkan. Pemindaian QR saja tidak membuktikan pembayaran. Fitur ini tidak mengakses API bank. Penerimaan dari aplikasi bank atau dompet digital dan tata letak perlu diuji di perangkat.

## Tampilan dan pengingat

Pasang Bagus-Life-OS-v1.8.0.apk sebagai pembaruan langsung di Android 8 ke atas. Versi ini memakai versionCode 12, nama paket yang sama, dan format data yang sama. Cadangkan data sebelum memperbarui dan jangan hapus aplikasi lama.

- Beranda menampilkan inspirasi, progres hari ini dan rutinitas paling awal yang belum selesai. Ketuk tanda centang untuk menyelesaikannya. Buka Rutin untuk membatalkan centang atau menyaring tugas yang tersisa.
- Ketuk Belanja, Jurnal, Tidur atau Tren untuk mencatat dan mengevaluasi hari. Ketuk batang grafik mingguan untuk membuka daftar pada tanggal itu.
- Tata letak beranda memakai dua kolom untuk kartu utama pada jendela lebar dengan ukuran teks standar. Navigasi menyesuaikan ukuran layar dan skala huruf. Pengaturan bisa dibuka satu bagian demi satu bagian.
- Pengingat rutin memiliki aksi Selesai dan Tunda 10 menit. Penundaan hanya berlaku pada hari yang sama dan tidak mengubah jadwal rutin. Penghemat baterai atau izin alarm dapat memengaruhi waktu kirim. Menjadwalkan ulang semua alarm atau menyalakan ulang HP dapat membatalkan penundaan sementara.

### Smartwatch opsional

1. Pasangkan jam ke HP melalui aplikasi pendamping merek jam. Izinkan notifikasi Bagus Life OS di Android dan di aplikasi pendamping jam.
2. Buka ikon jam di bagian atas atau Atur → Smartwatch. Periksa izin notifikasi di HP, lalu pilih Uji notifikasi ke jam. Cek sendiri apakah notifikasi muncul di jam. Uji akan hilang dalam dua menit.
3. Untuk pengingat terjadwal, aktifkan rutinitas tertentu atau buka Atur → Pengingat rutin. Pengingat makan punya pengaturan terpisah. Jika jam hanya menerima ketika layar HP terkunci, coba pengingat rutin terjadwal sambil mengunci layar HP.

Pengiriman menggunakan penerusan notifikasi sistem, termasuk pada Wear OS yang telah dipasangkan. Jam tertentu hanya menampilkan teks. Aksi Catat di HP membuka formulir di HP. Aplikasi tidak mendeteksi status sambungan jam, tidak membutuhkan izin Bluetooth khusus, dan tidak berjalan mandiri di jam. Judul rutinitas bisa terlihat di perangkat yang dipasangkan. Usulan transaksi ditandai khusus HP melalui setLocalOnly(true). Aplikasi pendamping pihak ketiga dengan izin membaca notifikasi dapat memiliki perilaku berbeda.

### Pemeriksaan manual perangkat

- Buka kelima tab di layar sempit, lanskap, tablet, dan huruf besar. Periksa navigasi, pengguliran, nominal panjang dan fokus formulir.
- Tandai rutinitas dari HP dan dari jam yang mendukung aksi. Periksa bahwa centang hanya tersimpan sekali, termasuk saat halaman sedang terbuka.
- Tunda satu rutinitas, lalu selesaikan di HP. Pastikan tidak ada pemberitahuan kedua. Periksa jadwal esok hari.
- Matikan izin notifikasi dan periksa petunjuk di Atur → Smartwatch. Uji lagi setelah izin diaktifkan.

## Mulai memakai APK

1. Instal APK yang ditandatangani. Bila Android meminta izin memasang aplikasi dari sumber ini, izinkan sumber yang kamu gunakan untuk membuka APK; matikan lagi izin setelah selesai.
2. Buka pengaturan dalam aplikasi. Isi saldo awal (uang yang benar-benar tersedia sebelum transaksi dicatat); isi target pemasukan dan target pernikahan sesuai kemampuan.
3. Pilih **Aktifkan semua pengingat** atau edit rutinitas satu per satu. Beri izin notifikasi, izinkan alarm presisi bila perangkat mendukung, lalu tekan **Uji notifikasi**.
4. Edit jadwal rutinitas, hari, dan waktu sesuai kehidupan nyata. Jadwal ibadah manual, tidak menghitung lokasi/waktu salat. Jadwal default sementara, bukan jadwal yang harus dipaksakan.
5. Pencatatan uang mendukung entri manual, usulan notifikasi, dan impor teks dengan pratinjau. Menabung memindahkan uang dari saldo tersedia ke dana pernikahan; menarik melakukan kebalikannya. Ini bukan transfer rekening sungguhan.
6. Catat mulai tidur, bangun, dan jenis tidur. Checklist kesiapan rumah tangga membantu refleksi pribadi; bukan penentu otomatis kesiapan.
7. Ekspor cadangan JSON secara berkala di pengaturan. Simpan cadangan di tempat aman. Menghapus aplikasi tanpa cadangan dapat menghapus data. Restore mengganti semua data yang ada.

## Pengembangan dan signature update

- Source native Java berada di app/src/main/java/id/alexander/lifeos.
- Project Gradle dapat dibuka di Android Studio, dengan SDK platform 35 dan AGP 8.7.3. Build Gradle debug/studio menggunakan signature debug berbeda; jangan instal di atas APK rilis tanpa backup.
- Skrip build-apk.sh membangun APK rilis dengan Android SDK build-tools 35.0.0, Android platform 35, JRE, Eclipse ECJ 3.39.0, zip dan keytool. Set ANDROID_HOME dan ECJ_JAR sesuai lokasi pada mesin.
- Folder lokal **private-signing** (tidak masuk Git) memuat private key penandatangan aplikasi personal dan password-nya agar versi berikutnya bisa diperbarui tanpa uninstall. Simpan salinan kunci hanya di penyimpanan privat pemilik; jangan sertakan dalam source bundle publik. Jangan unggah key atau password ke GitHub, baik repository publik maupun privat. APK rilis tidak berisi private key. Jangan mengganti package/signing identity; tingkatkan versionCode untuk update.
- Format data local JSON schema 1. Penyimpanan melalui SharedPreferences privat. Tidak ada sync cloud, lock biometrik/PIN dalam aplikasi, atau enkripsi ekspor. Internet dipakai untuk updater dan katalog GitHub; tidak ada pengiriman data keuangan maupun notifikasi transaksi. Perlindungan bergantung pada sandbox aplikasi dan kunci perangkat.
- Riwayat checklist dihitung berdasarkan definisi rutinitas saat ini; perubahan jadwal atau penghapusan rutinitas dapat mengubah ringkasan historis.
- Pengingat bergantung pada izin notifikasi dan alarm, pembatasan daya produsen, Do Not Disturb dan force-stop; tanpa izin alarm presisi, waktu mungkin bergeser. Jadwal kembali dipasang saat boot dan perubahan waktu/zona waktu.
- Tes logika ada di folder tests. Jalankan ketujuh suite sesuai AGENTS.md.
- Arsip pengujian awal: aapt2 link, ECJ compile, D8 dex, zipalign, APK signature v2/v3 valid, 11 pemeriksaan logika lama + 38 pemeriksaan finansial lulus menggunakan notifikasi sintetis. Belum diuji di emulator/HP nyata; tes penerimaan pertama diperlukan.

## GitHub dan pemeliharaan

- GitHub Actions menjalankan tes Logic dan membuat APK debug pada setiap push ke main / pull request. APK CI memakai debug signing, bukan signature rilis personal. Jangan instal APK debug di atas aplikasi rilis.
- Perbaikan berikutnya: buat branch, jalankan tes, review perubahan, merge, naikkan versionCode dan versionName, lalu buat APK rilis menggunakan private-signing yang disimpan lokal.
- Jangan commit backup data pribadi, kredensial ataupun artefak build.


## Versi 1.1.0 — Asisten keuangan lokal

- **Pengaturan > Deteksi notifikasi transaksi**: Aktifkan akses notifikasi Android dan izin notifikasi Life OS. Pilih BRImo, Shopee, ShopeePay, DANA, GoPay, OVO, LinkAja, Gojek; sumber tambahan dapat dimasukkan menggunakan ID paket resmi aplikasi bank/e-wallet di Google Play. Aplikasi tidak menggunakan API bank, tidak mengakses PIN/OTP/mutasi rekening, dan tidak melakukan pembayaran. Akses notifikasi Android secara teknis luas; pemrosesan dibatasi paket yang dipilih sebelum membaca teks. Pesan keamanan, promo, gagal/pending, dan QRIS tanpa indikasi transaksi berhasil diabaikan. Teks notifikasi asli tidak disimpan; usulan berisi nominal (jika dapat diurai), tanggal, sumber, kategori, kanal, jenis dugaan, dan catatan ringkas. Hash satu arah untuk deduplikasi disimpan lokal dan dibersihkan setelah 24 jam saat transaksi baru masuk; notifikasi ulang dalam 10 menit difilter. Usulan masuk antrian lokal (maksimum 200); usulan baru tidak ditampung bila antrian penuh sampai ditinjau.
- **Konfirmasi**: Ketuk notifikasi atau Keuangan > Tinjau usulan. Periksa jumlah dan jenis, pilih sumber akun serta tujuan untuk transfer sebelum Simpan. Top up ke e-wallet diperlakukan sebagai usulan transfer, bukan belanja. Jika ada nominal sejenis di tanggal yang sama, konfirmasi duplikasi diperlukan. Shopee dan Gojek bisa menggunakan banyak metode bayar sehingga sumber harus dipilih. Format notifikasi berbeda/tersembunyi/ditahan sistem, sehingga deteksi tidak dijamin; hasil parser diuji dengan contoh sintetis, bukan notifikasi dari akun perbankan pengguna. Sideload pada versi Android tertentu mungkin membatasi pemberian izin akses notifikasi; ikuti pengaturan resmi perangkat dan hanya berikan izin jika kamu merasa nyaman.
- **Saldo per sumber**: Cash, BRImo, ShopeePay, DANA, GoPay, OVO, LinkAja, BCA, Mandiri, BNI, Bank lain, E-wallet lain. Saldo awal versi sebelumnya muncul di Belum ditentukan. Isi saldo awal setiap akun pada titik sebelum transaksi pertama dan kurangi Belum ditentukan agar tidak ganda; catatan historis tanpa akun bisa diedit. Saldo adalah rekonstruksi catatan, bukan saldo rekening real-time. Transfer antar akun mengurangi akun asal dan menambah akun tujuan tanpa memengaruhi total pendapatan/pengeluaran.
- **Impor teks**: Uang → Tempel; satu transaksi per baris, nominal IDR utuh (Rp25.000, 25rb, 25000), tanggal YYYY-MM-DD atau DD/MM/YYYY; jika tidak ada tanggal gunakan hari ini, "kemarin" didukung. Contoh: 2026-12-26 makan siang 25rb cash; 2026-12-26 pemasukan Rp100.000 BRI; 2026-12-26 top up dari BRI ke DANA Rp50.000 (masing-masing baris). Pilih hasil dalam pratinjau; transaksi lengkap disimpan setelah tombol Simpan pilihan. Transaksi ambigu/duplikat masuk kotak tinjau. Teks paragraf panjang dan mutasi PDF/gambar belum diimpor langsung. Maksimum 200 baris sekali impor.
- **Pengingat makan**: Default pukul 13:00 dan 19:00 waktu lokal perangkat. Notifikasi hanya muncul apabila transaksi dengan penanda makan yang sesuai belum dicatat dan belum ditandai "Tidak ada biaya". Bisa disesuaikan di Pengaturan. Setelah ketuk Catat, pilih akun/nominal/kategori, tambah jajan atau belanja kecil dari Keuangan. Pengingat dipengaruhi izin notifikasi, alarm presisi, penghemat baterai, dan aplikasi yang di-force-stop. Tidak perlu membuat transaksi Rp0.
- **Backup**: Ekspor JSON mencakup saldo awal, transaksi dan sumbernya, target, rutinitas, jurnal, tidur. Preferensi tambahan notifikasi, kotak usulan, dan penanda makan tanpa biaya bersifat lokal di luar backup. Cadangan tidak terenkripsi; simpan privat. Restore backup dari versi 1.0.x tetap didukung. Jangan downgrade setelah transaksi transfer baru tercatat.
- **Upgrade**: Package id.alexander.lifeos tetap, versionCode 3, signing key sama dengan 1.0.0/1.0.1. Install menimpa aplikasi lama; ekspor cadangan sebelum memperbarui. Jangan membagikan signing key atau berkas backup ke GitHub. Aplikasi masih belum memiliki PIN/biometrik internal.

### Checklist penerimaan perangkat fisik
1. Instal versi 1.1.0 sebagai pembaruan tanpa menghapus app lama; data lama tetap.
2. Aktifkan notifikasi dan listener, pilih sumber, lakukan pengujian dari transaksi yang memang kamu lakukan. Jangan melakukan transaksi hanya demi menguji.
3. Periksa usulan QRIS, lalu pilih metode dan kategori, konfirmasi, pastikan saldo hanya berubah sekali. Abaikan duplikat dari notifikasi aplikasi berbeda.
4. Tempel tiga baris contoh dengan tanggal sesuai hari saat ini; cek pratinjau sebelum simpan.
5. Ubah jam pengingat makan ke beberapa menit ke depan: notifikasi muncul bila belum tercatat; catat atau tandai tidak ada biaya, ulangi pengujian pada slot lain.
6. Pastikan transfer BRI ke DANA mengubah kedua saldo tetapi tidak mengubah total pengeluaran.

## Versi 1.2.0 — Pembaruan aplikasi dari GitHub

- Package tetap `id.alexander.lifeos`, versionCode 4. Instal APK rilis ini di atas v1.1.0, jangan uninstall.
- Di Pengaturan > Pembaruan aplikasi, cek manual atau aktifkan/nonaktifkan cek periodik. Pengecekan otomatis saat membuka aplikasi (maksimal sekitar sekali per hari) dan JobScheduler harian apabila jaringan tersedia. Android dapat menunda job; notifikasi perlu diizinkan. Unduh/pasang hanya jika pengguna mengetuk tombol.
- Sumber tetap: `muhbagussaputro/bagus-life-os`. Repo private memerlukan fine-grained personal access token yang dibatasi ke repo ini, Contents: Read-only, dengan kedaluwarsa. Masukkan di aplikasi, bukan di chat/source code. Token dienkripsi AES-GCM memakai Android Keystore; tidak ikut backup; dapat dihapus. Token tidak diteruskan saat redirect ke CDN. Tidak ada credential tertanam.
- Protokol rilis: stable GitHub Release dengan tag `vMAJOR.MINOR.PATCH`, bukan draft/prerelease, dan satu attachment persis `Bagus-Life-OS-vMAJOR.MINOR.PATCH.apk`. APK harus ditandatangani key rilis yang sama, package sama dan versionCode lebih tinggi. Jangan gunakan debug build. Unduh HTTPS melalui allowlist host GitHub, batas 50 MiB, periksa ukuran, checksum SHA-256 bila API menyediakan, versi, paket dan tanda tangan. Package installer Android memvalidasi lagi.
- Instalasi meminta izin sumber tidak dikenal ONE TIME untuk Bagus Life OS dan persetujuan Android setiap kali. Setelah memberi izin, tekan Pasang APK yang sudah diunduh. Jika izin tidak diberikan, data lama tidak berubah. Tidak ada instalasi diam-diam.
- Pengaturan server: buat repo pribadi `bagus-life-os` pada akun pemilik. Push source dan publish signed APK sebagai release asset. Jangan unggah private signing key, password, token atau backup finansial. Repo kini publik dan release tersedia. Koneksi end-to-end masih perlu diuji pada perangkat.
- Checklist uji perangkat: instal 1.2.0, cek saldo/habit/izin lama; cek repo private tanpa token (gagal informatif), simpan token baca saja, cek release stabil baru, unduh dan verifikasi, izinkan sumber instalasi, konfirmasi update dengan data tetap; uji token kadaluwarsa, versi downgrade, APK salah package/signature, unduhan putus, notifikasi dan opsi matikan cek otomatis.


## Versi 1.3.0 — Distribusi publik dan backup data lengkap

- Repository [bagus-life-os](https://github.com/muhbagussaputro/bagus-life-os) sekarang publik. Unduh [APK terbaru](https://github.com/muhbagussaputro/bagus-life-os/releases/latest) tanpa akun GitHub. Source code, aplikasi, dan release publik; data setiap instalasi tetap lokal. Tidak ada token GitHub untuk mengecek dan mengunduh update; token lama (jika pernah dibuat) dapat dihapus di Pengaturan.
- Pembaruan: APK rilis menggunakan package `id.alexander.lifeos` dan sertifikat yang sama dengan versi sebelumnya, versionCode 5. Instal di atas aplikasi lama; jangan uninstall atau hapus data. Nama profil lama dipertahankan; pengguna baru memakai nama Pengguna dan bisa mengganti melalui Pengaturan.
- **Unduh backup data** membuka pemilih dokumen Android. Ekspor file JSON versi 2 ke folder pilihan pengguna. Aplikasi tidak otomatis mengunggah backup. JSON tidak terenkripsi: simpan privat. Cadangkan terutama sebelum update, sebelum uninstall atau pindah HP.
- Backup mencakup ledger, saldo awal, rutinitas/status, jurnal, tidur, target, readiness, sumber aplikasi, usulan transaksi dan jadwal/riwayat makan tanpa biaya. Tidak mengekspor token, izin sistem, pengaturan akses notifikasi aktif, fingerprint sementara, atau private key. File backup versi sebelumnya tetap dapat diimpor (hanya ledger/setting inti).
- **Impor backup data** memeriksa struktur dan menampilkan jumlah data sebelum mengganti data di HP; bukan merge. Impor lengkap menghentikan deteksi notifikasi sampai pengguna mengaktifkannya lagi. Backup lokal sebelum impor terakhir dapat dipulihkan, tetapi ikut hilang saat data aplikasi dihapus/uninstall. File yang diekspor di luar penyimpanan aplikasi tetap dapat dipakai kembali.
- Tes penerimaan HP: sebelum upgrade ekspor data, instal v1.3.0 tanpa uninstall, pastikan saldo/jurnal/rutinitas sama, ekspor ke Downloads, impor ulang, periksa sumber/draft/makan, uji backup lama dan rusak serta tombol pemulihan sebelum impor. Pengecekan rilis versi terbaru dan APK di perangkat nyata belum diverifikasi.

## 1.4.0 • Inspirasi dan refleksi
Beranda menampilkan satu parafrasa dan pertanyaan refleksi per hari. Pilih minat di Beranda atau Pengaturan. Ketuk nama penulis untuk membuka karya rujukan. Teks Indonesia merupakan interpretasi ringkas, dan pertanyaan ditulis untuk aplikasi. Koleksi awal berisi 24 entri yang dirotasi, enam per topik.

Katalog bersama tersedia di app/src/main/assets/inspirasi.txt pada main. Format UTF-8 per baris adalah topik|tokoh|parafrasa|pertanyaan. Gunakan topik dan tokoh yang terdaftar di Growth.java. Aplikasi meminta seluruh katalog dari raw.githubusercontent.com saat dibuka maksimal sekali per hari secara otomatis, dengan opsi manual dan sakelar di Pengaturan. Permintaan jaringan dapat memperlihatkan IP kepada GitHub. Pilihan topik, catatan, dan analisis tetap lokal. Konten yang diunduh otomatis digunakan saat Beranda dimuat kembali. Katalog bawaan dan cache dapat digunakan offline.

Evaluasi 7, 30, 90 atau 365 hari termasuk hari ini. Aktivitas dihitung dari hari dengan centang, tidur malam berdasarkan tanggal bangun per sesi dan arus uang mengecualikan transfer dan perpindahan tabungan. Saran menggunakan aturan lokal dan bergantung pada kelengkapan pencatatan. Jurnal bisa dicari dari Catatan. Backup mencakup pilihan minat. APK 1.4.0 menggunakan versionCode 6.
