# Panduan SaKura

## Penyimpanan dan izin

Koleksi memakai tiga sumber:

- File di `Download/SaKura/<judul anime>/` lewat MediaStore. Folder lama
  `Download/SamehadakuDL` tetap ikut dibaca dan bisa dihapus, jadi unduhan
  sebelum penggantian nama tidak hilang dari Koleksi. Pada Android 13+ aplikasi
  meminta `READ_MEDIA_VIDEO`; Android 10–12 memakai `READ_EXTERNAL_STORAGE`
  (dibatasi sampai SDK 32). Izin ini membuat file dari instalasi sebelumnya ikut
  terbaca tanpa SAF.
- File milik instalasi yang sedang berjalan. Android selalu mengizinkan
  aplikasi membaca file yang ia tulis sendiri, bahkan tanpa izin media.
- Folder yang dipilih pengguna lewat SAF di Pengaturan › Penyimpanan. Akses SAF
  bersifat rekursif, jadi semua subfolder anime ikut terbaca.

Izin media hanya dipakai untuk memindai folder `SaKura` dan folder lama
`SamehadakuDL`; aplikasi tidak menampilkan galeri atau file di luar folder
tersebut. Jika izin ditolak, unduhan baru tetap muncul, sedangkan file dari
instalasi lama dan arsip non-video perlu dibuka lewat SAF.

## Latar belakang dan autostart

Cek otomatis dijalankan WorkManager, sehingga Android dapat menundanya saat
perangkat masuk Doze atau OEM membatasi aktivitas latar belakang. Setelah
perangkat menyala ulang atau aplikasi diperbarui, penerima boot mendaftarkan
ulang semua pekerjaan latar dan menjalankan cek yang sudah lewat jadwalnya.
Unduhan yang terputus karena proses dimatikan sistem juga dikembalikan ke
antrean. Panel “Latar belakang & autostart” di Pengaturan dibuat ringkas: setiap
baris bisa diketuk dan langsung membuka layar pengaturan yang sesuai.

- Ringkasan “Status izin sistem” menghitung tiga hal yang menentukan pekerjaan
  latar: baterai, notifikasi, dan autostart. Dua di antaranya bisa dibaca Android;
  autostart dan sakelar aktivitas latar ColorOS lama dilengkapi konfirmasi manual.
  Status dibaca ulang saat kembali dari pengaturan sistem, dan tombol “Periksa
  ulang” memperbaruinya tanpa meninggalkan layar.
- Baris “Baterai tanpa batas” menunjukkan apakah aplikasi sudah dikecualikan dari
  optimasi baterai. Mengetuknya membuka Info aplikasi → Baterai/Penggunaan baterai,
  karena dialog pengecualian langsung membutuhkan izin
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` yang dibatasi Google Play dan memicu
  peringatan Play Protect pada APK sideload. Aplikasi tidak pernah meminta
  pengecualian secara otomatis.
- Baris “Autostart” diberi label “Tidak terbaca” karena Android tidak menyediakan
  cara membacanya otomatis, lalu membuka Info aplikasi yang menjadi titik awal
  menu pabrik; panduan OEM menjelaskan nama submenu yang harus dicari. Setelah
  kembali, aplikasi menampilkan konfirmasi satu ketuk “Sudah mengaktifkan Mulai
  Otomatis?”. Status hanya berubah hijau setelah dikonfirmasi.
- Pada Realme/Oppo dengan ColorOS lama (Android 10 ke bawah), baris baterai juga
  meminta konfirmasi manual setelah pengguna kembali dari Info aplikasi. ColorOS
  menyimpan sakelar “Izinkan aktivitas latar belakang” terpisah dari status
  optimasi baterai Android, sehingga tanpa konfirmasi hitungan 3/3 bisa terus
  berwarna kuning meskipun izinnya sudah aktif.
- Baris pembatasan latar belakang dan hemat data hanya muncul saat sistem
  benar-benar membatasi aplikasi, sehingga panel tidak penuh status yang sudah
  aman.
- Baris “Notifikasi” hanya muncul saat notifikasi diblokir dan mengetuknya membuka
  pengaturan notifikasi aplikasi. Pada Android 13+ aplikasi tetap meminta izin
  `POST_NOTIFICATIONS` setelah splash; panel tidak meminta izin sendiri.
  Pengguna yang menolak bisa mengaktifkannya lagi lewat pengaturan tersebut.
- Panduan langkah per OEM tersembunyi di balik baris “Panduan …” dan hanya
  ditampilkan saat dibuka.

Semua tindakan berasal dari pengguna; aplikasi tidak meminta pengecualian baterai
atau autostart secara otomatis. Doze tetap dapat menunda WorkManager, tetapi
aplikasi menjalankan pemeriksaan susulan saat dibuka.

## Smart Storage

Smart Storage nonaktif secara default dan baru bekerja setelah diaktifkan di
Pengaturan. Fitur ini hanya mengelola video yang diunduh aplikasi ke folder
`SaKura/<judul anime>/` atau folder pilihan; arsip `.rar`/`.zip`, file
pengguna lain, dan video di luar folder unduhan tidak pernah disentuh.

- Episode ditandai tonton secara manual dari Koleksi, atau otomatis oleh pemutar
  internal setelah 90% video benar-benar diputar dengan durasi dan identitas file
  yang valid. Pemutar eksternal hanya mencatat perkiraan waktu (durasi dibaca
  dengan `MediaMetadataRetriever`) dan tidak pernah menandai tonton otomatis.
- Video bisa diputar di dalam aplikasi dengan pemutar Media3: posisi tonton
  disimpan dan ditawarkan lagi saat episode dibuka berikutnya, sehingga sinyal
  selesai berasal dari posisi nyata, bukan perkiraan waktu. Posisi resume yang
  berada di dekat/melewati akhir ditolak agar file tidak langsung dianggap
  selesai saat baru dibuka. Menu folder di Koleksi tetap menyediakan “Putar
  dengan aplikasi lain”.
- Untuk pemutar eksternal, waktu tonton dihitung per sesi dan diakumulasi
  sebagai perkiraan saja di layar “Kelola episode”; hanya episode terakhir yang
  dilacak dan sesi yang jauh lebih lama dari durasi video (lebih dari 3x)
  diabaikan. Karena jeda atau layar yang ditinggal tidak bisa dibedakan dari
  menonton sungguhan, perkiraan ini baru menjadi tanda tonton setelah pengguna
  menekan “Tandai sudah ditonton” atau menandai file secara manual dari Koleksi.
- Mengunduh ulang file dengan nama yang sama membersihkan tanda tonton, riwayat
  resume, dan masalah pembersihan lama sehingga file baru tidak ikut terhapus.
- File baru dihapus setelah masa tenggang 1, 3, 7, atau 14 hari (default 3 hari),
  bukan langsung setelah ditonton. Pemeriksaan berjalan harian lewat WorkManager
  dan bisa dipicu manual dengan “Bersihkan sekarang”.
- Sebelum menghapus, aplikasi memastikan foldernya masih ada di lokasi unduhan
  dan ukuran file sama persis dengan ukuran saat ditandai. Jika penyimpanan
  meminta konfirmasi sistem atau menolak, file dan tanda tontonnya dipertahankan
  agar bisa dihapus manual dari Koleksi.
- Unduhan lama yang dibuat sebelum pencatatan Smart Storage tetap dikenali dari
  file yang tampil di Koleksi. Aplikasi memeriksa lokasi unduhan
  (`Download/SaKura`, folder lama `Download/SamehadakuDL`, folder privat
  aplikasi, atau folder pilihan), pola nama file yang dibuat downloader
  (`<Judul> Episode <n>.<ext>`, atau pola lama
  `<episode>_<FORMAT>_<resolusi>.<ext>`), dan ukuran file yang sama persis. File yang lolos dicatat ulang agar pengelolaan
  berikutnya tidak bergantung pada riwayat unduhan.
- File yang tidak lolos verifikasi (misalnya video yang disalin sendiri ke
  folder pilihan) tidak akan ditandai otomatis dan tidak dikelola Smart Storage.
- Setiap keputusan Smart Storage—diterima sebagai unduhan lama atau ditolak
  beserta alasannya—ditulis ke Log aplikasi di Pengaturan, sehingga masalah file
  yang tidak bisa ditandai tonton bisa diperiksa tanpa komputer.
- Batas penyimpanan opsional (tanpa batas, 5, 10, atau 20 GB) bisa diaktifkan.
  Jika total episode tonton melebihi batas, episode tertua dihapus lebih awal
  tanpa menunggu masa tenggang; default tetap tanpa batas.
- Layar “Kelola episode” di Pengaturan menampilkan semua tanda tonton beserta
  tanggal jatuh tempo, sisa masa tenggang, playback yang sedang dilacak, dan file
  yang tertahan. File yang menunggu konfirmasi sistem, ukurannya berubah, atau
  ditolak penyimpanan ditandai dengan alasannya dan bisa dihapus atau dibatalkan
  satu per satu.
- Menghapus file atau folder secara manual juga membersihkan tanda tontonnya,
  sehingga Smart Storage tidak mencoba menghapusnya lagi.

## Verifikasi APK

Setiap rilis menyertakan file `SHA256SUMS`. Cocokkan hash APK yang diunduh dengan:

```bash
sha256sum -c SHA256SUMS
```

Signature APK juga dapat diperiksa dengan `apksigner verify --print-certs`.

## Build

Prasyarat: JDK 17 dan Android SDK 35.

```bash
./gradlew assembleDebug
```

Jika shell Android/shared storage menolak menjalankan wrapper secara langsung, gunakan
`bash ./gradlew assembleDebug` (dan pola yang sama untuk perintah Gradle lainnya).

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Release signed memakai `keystore.properties` di root (tidak di-commit):

```properties
storeFile=keystore/samehadaku-release.jks
storePassword=...
keyAlias=samehadaku
keyPassword=...
```

```bash
./gradlew assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk`.

Install:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Test

```bash
./gradlew testDebugUnitTest
```

