# SaKura (Samehadaku DL)

Aplikasi Android untuk menemukan, mengunduh, dan memutar episode anime
Samehadaku/Kuramanime dengan antarmuka **SaKura Neon Glassmorphism**: tema gelap,
aksen magenta/ungu, Plus Jakarta Sans, dan ilustrasi samurai-rubah api yang dipakai
bersama di seluruh layar (splash, beranda, dan halaman episode).

## Fitur

- Hubungkan akun AniList dari Pengaturan untuk mengirim progres episode yang
  selesai diputar di SaKura. Sinkron berjalan saat ada jaringan, untuk nomor
  episode bulat dan season yang cocok.
- Backup mingguan opsional menyimpan pengaturan, riwayat tonton, dan langganan
  sebagai file JSON baru di folder pilihan. Gunakan **Pulihkan** untuk membacanya.

- Beranda bergaya katalog dengan aksi cepat, **Anime Terbaru**, **Anime Populer**
  dari Samehadaku dan Kuramanime, kartu **Lanjut Nonton** per judul anime dari
  riwayat tontonan terakhir, jadwal **Rilis hari ini**, poster anime, dan progres
  unduhan yang sedang berjalan.
- Deteksi episode dari URL daftar anime maupun episode tunggal, untuk Samehadaku
  dan Kuramanime.
- Pencarian anime menampilkan hasil dari Samehadaku dan Kuramanime sekaligus, dengan
  label sumber di setiap kartu dan poster langsung dari kartu pencarian.
- Layar **Download Manager** khusus untuk menempel URL, melihat URL terakhir, dan
  membaca tips. Link yang dibagikan dari browser/aplikasi lain langsung membuka
  layar ini dengan URL terisi.
- Pemilihan episode cepat lewat daftar, pilih semua, atau rentang (`1-12, 15`).
- Pemilihan format (MKV/MP4/X265), resolusi, dan server
  (Pixeldrain/Mediafire/Gofile/Acefile/Filedon, plus kDrive/kTurbo/MEGA dari
  Kuramanime) dengan fallback.
- Satu layar Unduhan untuk antrean berjalan sekaligus riwayat (Semua/Selesai/Gagal),
  dengan konkurensi 1–3, jeda/lanjut per episode maupun massal.
- Progres, kecepatan, ukuran, server aktif, dan alasan kegagalan per task.
- Satu notifikasi unduhan yang berubah dari progres ke jeda lalu selesai, lengkap
  dengan judul anime, episode, kualitas, server, ukuran, kecepatan, dan alasan gagal.
- **Tonton Streaming** langsung dari daftar episode tanpa mengunduh lebih dulu,
  memakai player situs di dalam aplikasi.
- Koleksi per judul anime: tampilan folder ringkas, ketuk untuk memutar file terakhir,
  tekan lama untuk aksi berbagi atau menghapus folder.
- Pemberitahuan saat file episode yang sama sudah ada sehingga tidak diunduh ulang.
- Aksi terpisah untuk membersihkan riwayat (file tetap ada) dan menghapus file permanen,
  masing-masing dengan konfirmasi.
- Riwayat unduhan bisa dibersihkan otomatis setelah 7/14/30 hari; hanya catatan riwayat
  yang hilang, file episode tetap tersimpan.
- Penyimpanan fleksibel: folder pilihan (SAF), MediaStore, atau penyimpanan aplikasi.
- File `video/*` dari file manager atau aplikasi lain bisa dibuka langsung di pemutar
  internal lewat dialog “Buka dengan”, lengkap dengan resume dan kontrolnya.
- Pemutar internal Media3/ExoPlayer dengan resume posisi tonton, tanda tonton otomatis
  setelah 90% video, playlist episode otomatis, kecepatan 0.5x–2x, mode layar
  FIT/ZOOM/FILL, siklus decoder Auto/HW/SW, Picture-in-Picture, pemutar langsung
  terbuka singkat dalam landscape lalu rotasi mengikuti arah HP (portrait maupun
  landscape) walau auto-rotate HP dimatikan, gesture
  kecerahan/volume/scrub, smart screen lock,
  sleep timer, equalizer (preset dan lima band kustom) + loudness boost, serta mode
  “Jangan ganggu” selama menonton.
  Background play memakai MediaSessionService foreground dengan kontrol di
  notifikasi dan jendela PiP, lalu berhenti saat aplikasi digeser keluar dari Recents.
  Subtitle bawaan dan file eksternal SRT/VTT/SSA-ASS
  digabung dalam satu daftar dengan pemilihan track presisi dan sinkronisasi
  ±0.1s; pemutar eksternal tetap tersedia dari menu folder.
- Screenshot frame video langsung dari kontrol pemutar. Hasilnya disimpan ke
  `Pictures/SaKura` dan muncul di galeri tanpa menjeda tontonan.
- Smart Storage opsional: menandai episode yang sudah ditonton dan menghapus videonya
  otomatis setelah masa tenggang 1/3/7/14 hari, atau langsung lewat tombol manual
  dengan konfirmasi. Batas penyimpanan 5/10/20 GB dapat diaktifkan, dan layar
  “Kelola episode” menampilkan alasan file yang tertahan agar bisa ditindaklanjuti.
- Panel latar belakang & autostart yang ringkas: ringkasan “x/y siap” dan status
  per baris, baris izin bisa diketuk langsung ke pengaturan sistem, dan panduan OEM
  dibuka hanya saat dibutuhkan.
- Sesi Cloudflare dengan WebView verifikasi, reset sesi, dan verifikasi ulang otomatis.
- Pengaturan unduhan paralel dan fallback kualitas terdekat.
- Unduhan turbo: file besar dipecah menjadi beberapa rentang byte dan diunduh lewat
  4 koneksi sekaligus, dengan fallback otomatis ke satu koneksi pada server yang
  tidak mendukung `Range`.
- Splash screen atmosferik, bottom navigation, dan transisi antar layar.

## Rilis 2.6.0

- Menyamakan bahasa visual semua menu dengan Beranda: brand anchor, hierarki judul,
  aksen neon, kartu glass, dan action bar yang konsisten.
- Bottom navigation menyesuaikan ukuran layar kecil agar tombol Beranda tidak meluber.
- Menambahkan state loading yang jelas pada Pusat Notifikasi.
- Mencegah hasil pencarian lama menimpa hasil dari query terbaru saat jaringan lambat.

## Rilis 2.6.1

- Memperbaiki pembacaan daftar episode dari struktur baru Samehadaku pada aksi Unduh
  dan Langganan.
- Menambahkan fallback nomor episode dari judul episode dan mirror ketika halaman utama
  gagal diparse.

## Rilis 2.6.2

- Memperbaiki unduh movie dari hasil pencarian yang memakai permalink bersih tanpa teks
  `episode-1`, termasuk pembacaan format, resolusi, dan host link.
- Menyesuaikan parser dengan layout link download baru yang tidak selalu memakai elemen `li`
  dan memastikan URL relatif dibaca sebagai URL absolut.
- Menambahkan tombol salin link pada setiap hasil pencarian untuk pengecekan mandiri.
- Merapikan aksi kartu pencarian, antrean, dan langganan menjadi ikon compact serta menghapus
  aksi yang berulang.

## Rilis 2.6.3

- Menampilkan thumbnail frame video pada setiap folder di Koleksi, dengan fallback ikon folder
  bila penyimpanan atau provider tidak menyediakan thumbnail.
- Membuat judul file anime yang panjang berjalan otomatis agar seluruh nama dapat terbaca.
- Menambahkan halaman Tentang dengan versi aplikasi dan changelog yang dibaca dinamis dari
  catatan rilis README saat proses build.

## Rilis 2.6.4

- Mengganti preview frame video di Koleksi dengan cover poster anime dari halaman detailnya.
- Menambahkan cache cover di memory, fallback lintas mirror, dan fallback ikon folder bila cover
  tidak tersedia atau provider penyimpanan menolak akses gambar.
- Menambahkan test parser cover untuk metadata sosial dan gambar lazy-load.

## Rilis 2.6.5

- Menerapkan cover anime yang sama pada daftar Langganan dan Unduhan agar seluruh daftar
  utama konsisten.
- Memoles navigasi bawah dengan state aktif glass-gradient, glow neon, indikator pilihan,
  dan animasi tekan yang lebih premium.

## Rilis 2.6.6

- Menambahkan cover anime pada setiap kartu hasil pencarian dengan cache yang sama seperti
  Koleksi, Langganan, dan Unduhan.
- Menjaga cover hasil pencarian tetap mengikuti query terbaru agar hasil lama tidak muncul
  pada pencarian baru.

## Rilis 2.6.7

- Menambahkan halaman detail dari setiap hasil pencarian dengan ringkasan anime, jumlah episode,
  cover, serta aksi Unduh dan Langganan dalam satu alur.
- Meminta episode terakhir secara langsung saat menambah langganan, termasuk dari halaman detail
  pencarian, sehingga pengguna tidak perlu bolak-balik mengatur progres.
- Menggunakan kualitas, resolusi, dan host dari Pengaturan secara otomatis pada alur unduhan
  berikutnya, termasuk unduhan dari Beranda dan Pencarian.
- Membuat kartu Unduhan lebih compact; file selesai dapat diputar dengan mengetuk kartunya tanpa
  tombol Play tambahan.
- Merapikan aksi massal Unduhan menjadi satu baris dan menghilangkan latar kotak pada item navigasi
  yang tidak aktif.
- Menambahkan ekspor backup langganan dalam format JSON yang kompatibel dengan fitur impor.

## Rilis 2.6.8

- Merapikan kartu Unduhan agar lebih compact dan memindahkan aksi utama ke sisi kanan judul,
  mengikuti pola kartu Koleksi; file selesai tetap bisa dibuka dengan mengetuk kartu.
- Menyamakan teks berjalan untuk judul/caption panjang di Koleksi, Pencarian, Langganan,
  Unduhan, dan ticker pengumuman.
- Memperjelas hasil verifikasi Cloudflare dengan spinner polos, dialog sukses, serta pesan gagal.
- Menampilkan changelog versi terbaru sekali setelah aplikasi diperbarui, tanpa harus membuka
  Pengaturan terlebih dahulu.
- Mengubah nama launcher menjadi Samehadaku Downloader.
- Menambahkan ringkasan detail anime dari pencarian berupa deskripsi, rating, genre, dan jumlah
  episode yang terbaca.
- Menambahkan ikon kalender di Beranda untuk membuka jadwal rilis anime mingguan.
- Menambahkan ticker pengumuman di Beranda untuk informasi delay/libur yang tersedia di situs.

## Rilis 2.6.9

- Menyesuaikan parser jadwal dengan halaman `/jadwal/` terbaru Samehadaku: jadwal per hari,
  cover, jam, dan rating kini dipetakan ke kalender bulanan sesuai tanggalnya.
- Membuat kalender rilis menampilkan penanda tanggal, detail anime terpilih, cover, jam, dan
  navigasi bulan.
- Ketuk folder anime di Koleksi kini langsung memutar file terbaru; tombol expand dipisahkan
  khusus untuk melihat daftar episode.
- Memprioritaskan sinopsis panjang dari halaman detail anime dan menampilkan metadata seperti
  status, tipe, sumber, durasi, studio, produser, dan tanggal rilis jika tersedia.
- Meningkatkan akurasi pencarian melalui selector kartu tema terbaru dan pemeringkatan hasil
  berdasarkan kecocokan judul.
- Menampilkan status eksplisit di halaman Cloudflare ketika tantangan ditemukan, belum ditemukan,
  berhasil disimpan, atau belum dapat diverifikasi.

## Rilis 2.6.10

- Mengembalikan fungsi klik kartu folder Koleksi sebagai expand; klik item file di dalam folder
  kini langsung memutar episode.
- Menyeragamkan aksi file selesai di Unduhan menjadi Play, Bagikan, dan Hapus.
- Memfilter hasil pencarian yang tidak relevan dan menempatkan judul yang paling cocok di urutan pertama.
- Mengubah aksi halaman Cloudflare menjadi Selesai saat verifikasi terdeteksi dan Batal saat tidak ada.
- Menambahkan teks berjalan pada judul jadwal panjang agar jam dan rating tetap terbaca.
- Menyamakan caption aplikasi menjadi Samehadaku Downloader di Tentang, logo, dan notifikasi.

## Rilis 2.6.12

- Koleksi tidak lagi meminta izin baca seluruh video/galeri.
- Koleksi hanya membaca file yang ditulis aplikasi ke `Download/SamehadakuDL`
  atau folder yang dipilih lewat SAF di Pengaturan.
- Subfolder per judul anime tetap terbaca, termasuk arsip `.rar`/`.zip`.
- Setelah install ulang, file lama bisa dibuka dengan memilih folder
  `Download/SamehadakuDL` di Pengaturan › Penyimpanan.

## Rilis 2.6.13

- Memperbaiki Koleksi yang kosong setelah izin media dihapus: file di
  `Download/SamehadakuDL` sekarang dikenali lewat path folder, bukan hanya
  metadata pemilik file.
- Izin media tetap tidak diminta; file lama yang tidak lagi dikaitkan dengan
  aplikasi tetap bisa dibuka dengan memilih folder lewat SAF.

## Rilis 2.6.14

- Koleksi kembali meminta izin baca video/penyimpanan agar episode lama di
  `Download/SamehadakuDL` otomatis terbaca, termasuk setelah uninstall lalu
  install ulang.
- Izin hanya dipakai untuk memindai folder unduhan aplikasi, bukan seluruh
  galeri. File baru milik instalasi ini tetap terbaca walau izin ditolak.
- Folder pilihan lewat SAF tetap tersedia sebagai cadangan, terutama untuk
  arsip `.rar`/`.zip` lama yang bukan file media.
- Konsekuensi: APK kembali memuat `READ_MEDIA_VIDEO` dan
  `READ_EXTERNAL_STORAGE`, sehingga peringatan izin di Play Protect/VirusTotal
  bisa muncul lagi. Verifikasi hash dan appeal Play Protect tetap dilakukan.

## Rilis 2.6.15

- Menghapus folder atau file di Koleksi tidak lagi dilaporkan "sudah tidak ada" ketika
  penyimpanan sebenarnya menolak menghapus. Hasil MediaStore diverifikasi ulang per baris
  dan sisa yang gagal dihapus dicoba satu per satu.
- Menampilkan konfirmasi sistem saat Android mengizinkan penghapusan lewat dialog izin,
  dan menandai penghapusan yang ditolak penyimpanan sebagai gagal, bukan sebagai berhasil.
- Android 10 tidak menyediakan dialog konfirmasi untuk file milik instalasi sebelumnya,
  jadi Koleksi kini menawarkan pemilihan folder `Download/SamehadakuDL` sekali, lalu
  melanjutkan penghapusan secara otomatis.
- Tab Unduhan memakai alur hapus yang sama: konfirmasi, status hasil yang jujur, dan
  percobaan ulang setelah izin diberikan.

## Rilis 2.6.16

- Menambahkan Filedon sebagai server unduhan: halaman `filedon.co/view/...` dibaca
  otomatis, termasuk sesi dan token berbaginya, lalu link unduhan langsung dipakai.
- Menampilkan daftar server yang didukung di Pengaturan agar pilihan host lebih jelas;
  server pilihan tetap dipakai lebih dulu dengan fallback otomatis ke server lain.

## Rilis 2.6.17

- Pilihan server di Pengaturan memakai chip yang membungkus sehingga semua host,
  termasuk Filedon, tetap terlihat dan bisa dipilih di layar sempit.
- Parser menyatukan link server di dalam dan di luar daftar `<li>`, jadi tidak ada
  host yang terlewat saat halaman memakai dua bentuk markup.
- Unduhan yang gagal di semua server kini punya tombol "Buka halaman episode di
  browser" sebagai jalan terakhir, termasuk untuk host yang meminta captcha.

## Rilis 2.6.18

- Server yang dicoret situs (mis. `Filedon` pada episode lama) kini tetap muncul di
  daftar server sebagai chip nonaktif "tidak tersedia", jadi jelas kenapa tidak bisa
  dipilih alih-alih menghilang dari daftar.

## Rilis 2.6.19

- Resolver Filedon memakai cookie jar sehingga cookie sesi dan XSRF dari respons
  redirect tetap terkirim ke halaman unduhan.
- Link Filedon yang kedaluwarsa atau sudah mencapai batas unduhan dikenali sebagai
  kegagalan permanen, bukan dicoba ulang tanpa akhir.
- Parsing link Filedon diperketat ke domain resmi, dan pembacaan props halaman
  dipisahkan dari alur jaringan agar lebih mudah dirawat.

## Rilis 2.6.20

- Resolusi Filedon disimpan sebentar, jadi preflight dan unduhan tidak mengulang
  GET halaman plus POST download untuk link yang sama.

## Rilis 2.6.21

- Menyamakan integrasi server di semua menu dan notifikasi: riwayat Unduhan kini
  menyimpan server yang benar-benar dipakai, sedangkan notifikasi progres, ringkasan,
  dan episode baru menampilkan format, resolusi, serta server termasuk Filedon.
- Membersihkan daftar mirror dari domain mati/placeholder dan menerjemahkan permalink
  episode `.li` (`-subtitle-indonesia`) ke bentuk kanonik, sehingga link lama tetap bisa
  diunduh.
- Mencari anime lewat pencarian mirror ketika slug berbeda (`ao-ashi-s2` vs
  `ao-ashi-season-2`) dan memakai halaman kanonik yang lebih lengkap saat URL berasal
  dari `.li`.
- Fallback mirror tidak lagi berhenti di halaman pertama yang bisa diparse: semua set
  link dikumpulkan dan dicoba sampai ada server yang benar-benar hidup. Pencarian juga
  tidak lagi berhenti di mirror yang mengembalikan halaman kosong.

## Rilis 2.6.22

- Menambahkan panel collapsible “Link diambil dari mirror” pada kartu unduhan. Panel
  menjelaskan bahwa link di domain utama mati, menyebut situs mirror yang dipakai, host
  penyedia (mis. Gofile), serta tipe dan kualitas/resolusi yang tetap sama.
- Menyimpan asal mirror bersama task unduhan, sehingga keterangan tetap tampil setelah
  aplikasi ditutup dan antrean dibuka kembali.

## Rilis 2.6.23

- Memperbaiki pemilihan episode dari mirror yang bisa mengambil episode anime lain.
  Hasil pencarian sekarang harus cocok dengan judul/slug anime yang diminta sebelum
  dipakai, termasuk saat slug berbeda antar mirror.
- Mengurutkan percobaan unduhan: format dan resolusi dari Pengaturan di domain utama,
  lalu kualitas yang sama di semua mirror. Format lain baru dicoba setelah itu, tetap
  pada resolusi yang sama (X265 → MKV → MP4 untuk pilihan X265 480p). Resolusi tidak
  lagi berubah diam-diam ke 720p/HD.
- Host pilihan di Pengaturan tetap dicek lebih dulu; host lain hanya dipakai bila link
  mati. Antrean mencatat host dan situs mirror yang benar-benar dipakai.
- Menambahkan menu “Log aplikasi” di Pengaturan untuk memantau proses pencarian,
  mirror, pemilihan kualitas/host, dan unduhan. Log bisa disalin, dibagikan, atau
  dihapus langsung dari aplikasi.

## Rilis 2.6.24

- Pembatalan cek otomatis (misalnya saat batas waktu WorkManager habis) tidak lagi
  dilaporkan sebagai “Auto check failed”; proses berhenti bersih tanpa melanjutkan sisa
  langganan yang hasilnya sudah tidak bisa dipakai.
- Kegagalan DNS kini berhenti cepat dengan pesan koneksi yang jelas, tanpa mengulang
  permintaan tiga kali sampai menghabiskan waktu cek otomatis.
- Deteksi episode mencoba mirror yang dikenal ketika host utama tidak dapat dihubungi,
  bukan hanya ketika halaman utama berhasil dibuka tetapi gagal diparse.
- Cek otomatis berhenti lebih awal jika semua host tidak dapat dihubungi, dan waktu cek
  terakhir tidak diperbarui agar percobaan berikutnya tidak menunggu jadwal penuh.

## Rilis 2.6.25

- Menambahkan Smart Storage opsional untuk menandai episode yang sudah ditonton dan
  menghapus videonya otomatis setelah masa tenggang 1/3/7/14 hari (default 3 hari).
- Deteksi tonton memakai durasi `MediaMetadataRetriever` saat video dibuka lewat pemutar
  eksternal dan aplikasi kembali aktif. Tanda tonton juga bisa diatur manual dari Koleksi.
- Pembersihan berjalan harian lewat WorkManager dengan catch-up saat aplikasi dibuka,
  serta tombol “Bersihkan sekarang” di Pengaturan.
- Hanya file hasil unduhan aplikasi yang dikelola, dan ukuran file diverifikasi ulang
  sebelum dihapus. Konfirmasi atau penolakan penyimpanan tidak memaksa penghapusan.

## Rilis 2.6.25-fix

- File unduhan lama atau sebelum pembaruan Smart Storage kini tetap dikenali dari
  Koleksi, termasuk setelah riwayat unduhan dibersihkan.
- Pengenalan memakai lokasi unduhan aplikasi, pola nama file downloader, dan ukuran
  byte yang sama; file yang lolos dicatat ulang agar pengelolaan berikutnya tidak
  bergantung pada riwayat.
- Alasan file diterima atau ditolak sekarang ditulis ke Log aplikasi, sehingga file
  yang tidak bisa ditandai tonton bisa diperiksa langsung dari ponsel.
- Penghapusan dari folder SAF pilihan kini juga menangani file di dalam subfolder
  `SamehadakuDL`, bukan hanya folder anime di level teratas.

## Rilis 2.6.26

- Menambahkan panel “Latar belakang & autostart” di Pengaturan agar cek episode
  otomatis tidak mudah ditunda oleh Doze atau pengelola daya OEM.
- Menampilkan status dan tombol perbaikan untuk optimasi baterai (Android 6+),
  pembatasan latar belakang (Android 9+), dan hemat data (Android 7+).
- Menambahkan status notifikasi dan permintaan izin `POST_NOTIFICATIONS` pada
  Android 13+, dengan pengaturan notifikasi aplikasi sebagai fallback.
- Tombol Autostart membuka pengelola OEM yang terdeteksi—MIUI/HyperOS,
  ColorOS/Realme/OPPO, OxygenOS, iManager, Device Care, Mobile Manager,
  Phone Master, dan lainnya—lalu fallback ke optimasi baterai dan Info aplikasi.
- Semua izin bersifat opsional dan hanya dibuka lewat tindakan pengguna; cek
  susulan saat aplikasi dibuka tetap menjadi jaring pengaman.

## Rilis 2.6.26-fix

- Menghapus izin `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` yang dapat membuat
  Google Play Protect menandai APK sebagai aplikasi tidak aman saat dipasang
  dari luar Play Store.
- Tombol optimasi baterai tetap membuka daftar optimasi sistem; pengguna memilih
  Samehadaku DL lalu “Jangan optimalkan/Tanpa batasan” secara manual.
- Status pengecualian baterai, pembatasan latar belakang, hemat data, notifikasi,
  dan autostart OEM tidak berubah.

## Rilis 2.6.27

- Tombol “Bersihkan sekarang” kini benar-benar menghapus episode yang ditandai
  tonton tanpa menunggu masa tenggang, setelah dialog konfirmasi. Masa tenggang
  1/3/7/14 hari hanya berlaku untuk pembersihan otomatis di latar belakang.
- Pesan hasil pembersihan sekarang membedakan tidak ada episode tonton, file yang
  dilewati karena ukuran atau bentuknya berubah, dan file yang menunggu izin
  penyimpanan.
- Pembatalan normal saat memuat pengumuman situs, misalnya ketika layar
  ditinggalkan, tidak lagi dicatat sebagai error di Log aplikasi.
- Verifikasi ukuran byte dan kepemilikan file hasil unduhan tetap dilakukan
  sebelum penghapusan, baik untuk aksi manual maupun otomatis.

## Rilis 2.7.0

- Menambahkan pemutar internal berbasis Media3/ExoPlayer sebagai cara default membuka
  episode dari Koleksi. Posisi tonton disimpan dan dilanjutkan otomatis, dan episode
  ditandai tonton setelah 90% video benar-benar diputar. Menu folder tetap menyediakan
  “Putar dengan aplikasi lain”.
- Menghitung waktu tonton pemutar eksternal per sesi dan mengakumulasikannya, sehingga
  jeda panjang atau menonton dalam dua kesempatan tidak menghapus progres. Hanya episode
  terakhir yang dilacak, dan sesi yang jauh melebihi durasi video diabaikan.
- Menambahkan layar “Kelola episode” untuk melihat tanda tonton, jatuh tempo, playback
  yang sedang dilacak, serta file yang tertahan karena ukuran berubah, menunggu
  konfirmasi penyimpanan, atau ditolak. Setiap file bisa dihapus atau dibatalkan
  satu per satu.
- Menampilkan notifikasi hasil pembersihan latar belakang dengan ringkasan jumlah file,
  ruang yang kembali, dan file yang tertahan. Menyentuh notifikasi membuka layar Smart
  Storage; mengaktifkan fitur juga langsung memicu pemeriksaan susulan.
- Menambahkan batas penyimpanan opsional (tanpa batas, 5, 10, atau 20 GB). Jika total
  episode tonton melebihi batas, episode tertua dihapus lebih awal; default tetap
  tanpa batas.

## Rilis 2.7.1

- Menghentikan pencarian mirror tambahan ketika semua mirror utama gagal DNS, sehingga
  cek otomatis tidak tertahan beberapa menit saat koneksi internet bermasalah.
- Meringkas kegagalan DNS di Log aplikasi menjadi satu baris penyebab; stack trace
  berulang tidak lagi memenuhi riwayat log.
- Memperjelas catatan Smart Storage saat sesi pemutar eksternal diabaikan: durasi
  ditampilkan dalam jam/menit dan file video ditegaskan tetap ada.
- Mencatat jadwal pembersihan Smart Storage hanya ketika WorkManager benar-benar
  memasang ulang jadwalnya.

## Rilis 2.7.2

- Menyatukan notifikasi unduhan menjadi satu alur dengan satu ID: progres, dijeda,
  lalu selesai. Ringkasan selesai tidak lagi muncul sebagai notifikasi kedua, dan
  notifikasi akhir tetap tersedia sampai diketuk atau ditutup pengguna.
- Melengkapi isi notifikasi: judul anime, episode, format dan resolusi, server yang
  dipakai, ukuran file, persen, kecepatan, status, serta alasan kegagalan. Data ini
  dipakai sama pada progres, jeda, dan ringkasan selesai.
- Membatasi hitungan notifikasi ke sesi unduhan yang sedang berjalan agar riwayat
  episode lama tidak ikut terhitung.
- Menambahkan aksi “Lanjut semua” pada notifikasi yang dijeda, berdampingan dengan
  “Batalkan semua”.
- Menyederhanakan panel “Latar belakang & autostart”: status baterai dan autostart
  menjadi baris ringkas yang bisa diketuk, baris notifikasi hanya muncul saat
  diblokir, dan panduan OEM bisa dibuka-tutup. Panel tidak lagi meminta izin
  notifikasi sendiri; permintaan awal tetap dilakukan setelah splash dan
  pengguna yang menolak diarahkan ke pengaturan sistem.
- Menyesuaikan alur izin dengan perangkat: Realme/Oppo dengan ColorOS lama
  (Android 10 ke bawah, termasuk Realme 3) diarahkan ke Info aplikasi karena izin
  latar belakang dan autostart berada di sana. Perangkat lain tetap memakai layar
  baterai atau pengelola autostart OEM yang sesuai.

## Rilis 2.7.3

- Memastikan notifikasi hasil unduhan benar-benar menggantikan notifikasi progres:
  kartu progres dihapus lebih dulu, lalu kartu selesai dipasang, sehingga keduanya
  tidak pernah tampil bersamaan.
- Menghapus laporan selesai dari sesi sebelumnya saat sesi unduhan baru dimulai.
- Panel “Latar belakang & autostart” kini menampilkan ringkasan “x/y siap” dan status
  per baris (“Sudah”/“Belum”) yang dibaca ulang setiap kembali ke layar ini, ditambah
  tombol “Periksa ulang”, sehingga jelas apakah pengecualian baterai sudah disetel.
- Pengecualian baterai disetel manual oleh pengguna: baris “Optimasi baterai”
  membuka daftar optimasi sistem, lalu pengguna memilih Samehadaku DL dan “Jangan
  optimalkan”. Aplikasi tidak memakai izin `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
  yang dibatasi Google Play dan memicu peringatan Play Protect pada APK sideload,
  serta tidak pernah meminta pengecualian otomatis.
- Baris Autostart kini berlabel “Tidak terbaca” karena Android tidak menyediakan API
  untuk membaca status autostart; pengguna tetap diarahkan ke pengelola OEM terkait.
- Menyesuaikan alur Realme/Oppo ColorOS lama agar tetap membuka Info aplikasi,
  dengan baris izin latar belakang dan autostart yang terpisah.
- Pemutar internal menambahkan kontrol kecepatan 0.75x–2x, mode layar Pas/Zoom/Penuh,
  penyembunyian system bar selama pemutaran, serta pesan kegagalan pemutaran yang
  menyediakan tombol “Coba lagi” tanpa harus keluar dari video.

## Rilis 2.7.4

- Pemutar internal mengikuti rotasi perangkat: memutar HP ke landscape langsung
  membuat video memenuhi layar, dengan tombol kunci landscape untuk perangkat yang
  rotasinya dikunci. Perubahan orientasi ditangani tanpa membuat ulang aktivitas,
  jadi video tidak terputus atau kembali ke posisi awal.
- Tombol “Jangan ganggu” di pemutar menonaktifkan notifikasi selama menonton lewat
  akses kebijakan notifikasi (`ACCESS_NOTIFICATION_POLICY`) yang diberikan pengguna
  sendiri di pengaturan sistem; filter yang aktif sebelumnya dipulihkan saat pemutar
  ditutup atau aplikasi ditinggalkan, sehingga HP tidak tertinggal dalam mode senyap.
- Kontrol pemutaran baru: tombol putar/jeda dan slider posisi dengan waktu berjalan,
  ketuk dua kali di sisi kiri/kanan untuk mundur/maju 10 detik, serta cubit dan geser
  pada video untuk zoom hingga 4x. Layar gelap sendiri setelah 3,5 detik berjalan dan
  muncul lagi saat diketuk.
- Subtitle eksternal bisa dimuat dari penyimpanan (SRT, WebVTT, SSA/ASS) tanpa
  meninggalkan video; mode gestur subtitle mengatur ukuran teks lewat cubit dan
  posisi vertikalnya lewat geseran. Pemutar juga mengaktifkan fallback dekoder
  perangkat lunak saat dekoder perangkat keras tidak mendukung video.

## Rilis 2.7.5

- Aturan pemutar tidak lagi kembali ke awal setiap episode. Mode layar
  Pas/Zoom/Penuh, kecepatan putar, serta ukuran dan posisi subtitle disimpan,
  lalu dipakai lagi saat membuka episode berikutnya.
- “Jangan ganggu” memakai filter prioritas, bukan total senyap, sehingga
  notifikasi tetap ditahan tetapi audio video terus berbunyi. Filter yang aktif
  sebelum menonton tetap dipulihkan saat pemutar ditutup.
- Bilah progres digambar ulang: track tipis, bagian yang sudah dimuat lebih
  terang, dan titik geser yang membesar saat ditarik. Waktu berjalan dan durasi
  mengapit bilah, jadi posisi video lebih mudah dibaca.
- Folder episode kini menjadi playlist pemutar: tombol episode sebelumnya dan
  berikutnya, label “Ep x dari y”, panel daftar episode untuk melompat langsung,
  serta overlay akhir episode dengan pilihan putar ulang atau lanjut. Posisi
  tiap episode disimpan saat berpindah.
- Tombol subtitle membuka panel opsi lebih dulu — pilih atau ganti file, lepas
  subtitle, atur ukuran teks dan posisi, atau aktifkan mode gestur — bukan
  langsung membuka pemilih file.

## Rilis 2.7.6

- Pemutar memakai tata letak empat zona: top bar (kembali, judul, decoder,
  playlist, PiP), transport tengah (±10 detik), bottom bar (kunci, waktu, CC,
  audio/EQ, rasio, setelan, layar penuh), dan panel kaca 285dp dengan tab
  Episode, Subtitle, Audio, dan Setelan. Semua tombol pengaturan memakai badge
  status dan banner aksi yang menjelaskan mode aktif.
- Gesture pemutar: geser vertikal kiri untuk kecerahan, kanan untuk volume,
  geser horizontal untuk scrub dengan pratinjau waktu, tap untuk HUD, dan
  double-tap sisi untuk ±10 detik. Smart screen lock membekukan seluruh sentuhan
  sampai kapsul “Buka kunci” ditekan.
- Mesin pemutaran menambahkan siklus decoder Auto/HW/SW, resolusi mengikuti track
  yang tersedia, pemilihan audio track, EQ (Normal, Cinema Bass, Vocal Boost,
  Night Mode), loudness boost sampai +150%, sleep timer Off/15/30/60 menit, dan
  auto-play episode berikutnya dengan hitungan yang bisa dibatalkan.
- Trek subtitle bawaan dibaca dari video dan digabung dengan file eksternal dalam
  satu daftar; pemilihan memakai `TrackSelectionOverride` sehingga dua track
  berbahasa sama tetap bisa dibedakan. Ikon CC disembunyikan bila video tidak
  punya subtitle sama sekali, dan tab Subtitle tetap menyediakan tombol memuat
  file SRT/WebVTT/SSA-ASS.
- Background play dan PiP kini didukung `MediaSessionService` foreground: audio
  tetap berjalan saat aplikasi di latar belakang, dan notifikasi/PiP punya
  kontrol putar, jeda, serta seek. Pemutar, dekoder, dan efek audio tetap memakai
  instance ExoPlayer yang sama.
- Panel Optimasi Sistem memakai status sebelum/sesudah yang jelas (amber “Belum
  disetting” dan hijau “Sudah disetting”), badge `PERLU ATUR (n/3)` atau
  `✓ OPTIMAL (3/3)`, dan tombol “Atur →” menuju Info aplikasi di semua versi
  Android. Panduan menyesuaikan Android 6–11, 12–13, 14–16+, serta menu khas
  Xiaomi/Redmi/POCO, Samsung, OPPO/Realme, dan Vivo/iQOO.
- Autostart bawaan pabrik tidak bisa dibaca Android, jadi kunjungan ke menu OEM
  dicatat dan aplikasi menampilkan konfirmasi satu ketuk “Sudah mengaktifkan
  Mulai Otomatis?” saat kembali. Status izin lain diperbarui otomatis saat
  aplikasi kembali ke depan, dan kartu pengingat hanya muncul kontekstual saat
  Background play diaktifkan.

## Rilis 2.7.7

- Kontrol pemutar kini berupa pill berlabel pendek yang menyatu dengan ikonnya
  (AUTO/HW/SW, NORM/BASS/VOCL/NITE, FIT/ZOOM/FILL, dan ON/OFF/FILE/HARD untuk
  subtitle). Ketuk pill langsung beralih — decoder berganti, preset audio berputar,
  rasio berganti, subtitle hidup/mati — tanpa membuka panel, dan umpan baliknya
  berupa notifikasi satu baris di bawah judul, bukan kartu di tengah video.
  Tekan lama pill membuka panel terkait (Audio atau Subtitle) untuk pilihan
  lengkap.
- Deteksi softsub dan hardsub: trek teks bawaan dibaca lengkap dengan bahasa,
  format (SRT/WebVTT/SSA-ASS/TTML), dan status track default. Tab Subtitle
  menampilkan ringkasan “Softsub • n trek teks terbaca” atau “Hardsub • tidak ada
  trek teks di file” beserta metadata tiap track, dan file tanpa trek teks ditandai
  HARD pada pill CC karena teksnya menyatu di gambar.
- Tombol fullscreen/rotasi dilepas; pemutar memakai orientasi sensor selama
  dibuka sehingga memutar HP langsung memenuhi layar, lalu orientasi sebelumnya
  dipulihkan saat pemutar ditutup. Loudness boost memakai bilah geser bergaya
  seek bar agar seragam dengan kontrol lain.
- Menghapus episode lama dari instalasi sebelumnya kini benar-benar berjalan.
  Android 10 memakai legacy storage (`WRITE_EXTERNAL_STORAGE` +
  `requestLegacyExternalStorage`) sehingga `Download/SamehadakuDL` bisa dibaca dan
  dihapus lewat File API tanpa pemilih folder, sedangkan Android 11+ meminta satu
  dialog sistem untuk seluruh batch baris MediaStore, bukan mencoba baris per baris.
- Koleksi menawarkan izin folder sekali saat dibuka bila masih ada episode milik
  instalasi lama, jadi penghapusan tidak gagal diam-diam lebih dulu. Pemilih folder
  terbuka langsung di `Download/SamehadakuDL` (juga dari Pengaturan) dan pilihan
  folder divalidasi memuat episode yang dituju; folder yang salah tidak lagi
  disimpan sebagai lokasi unduhan.

## Rilis 2.7.8

- Cek episode otomatis tidak lagi berjalan ganda. Pemicu saat aplikasi dibuat
  dihapus (cek saat kembali ke depan sudah cukup), antrean “Cek sekarang”
  memakai `KEEP` sehingga tidak membatalkan cek yang sedang berjalan, dan worker
  periodik serta manual berbagi satu gerbang proses. Pemeriksaan kedua langsung
  selesai tanpa mengulang gelombang “Detect episodes”. Tombol “Periksa” di
  Langganan memakai gerbang yang sama dan mencatat waktu cek, jadi kembali ke
  aplikasi tidak langsung memicu pemeriksaan yang sama lagi.
- Saat perangkat offline atau DNS gagal, waktu percobaan tetap dicatat. Membuka
  aplikasi berulang kali tidak lagi memicu deretan percobaan DNS baru; WorkManager
  periodik tetap mencoba lagi sesuai interval, dan tombol “Cek sekarang” tersedia
  setelah koneksi kembali.
- Pemutar lebih hemat baterai: layar tidak lagi terus menyala saat video dijeda
  atau sudah berakhir (layar hanya ditahan selama putar atau buffering singkat),
  dan UI pemutar berhenti memperbarui posisi tiga kali per detik saat aplikasi
  berada di latar belakang. Posisi tonton disimpan tiap 10 detik, bukan 5 detik.
- Audio latar lebih andal: ExoPlayer memegang wake lock lokal hanya selama
  pemutaran, sehingga layar mati tidak menghentikan dekode file yang sudah
  diunduh. Masuk PiP tidak lagi dijeda oleh `ON_STOP` pada ROM yang memanggilnya,
  dan rasio PiP ekstrem dijepit ke rentang yang didukung Android.
- Layar akhir episode tetap menampilkan bar atas (kembali, playlist, PiP), dan
  notifikasi pemutaran memakai ikon play sendiri, bukan ikon unduhan.

## Rilis 2.7.9

- “Jangan ganggu” sekarang dipulihkan otomatis saat aplikasi dibuka lagi setelah
  proses mati atau force-stop ketika menonton, sehingga filter prioritas tidak
  tertinggal aktif. Filter tetap menyala selama video hanya dijeda di pemutar,
  dan dilepas saat pemutar atau aplikasi benar-benar ditinggalkan. Jika pengguna
  mengubah mode jangan ganggu sendiri, pilihan pengguna tidak ditimpa. Aktivitas
  yang dibuat ulang karena perubahan tema atau bahasa juga tidak melepas filter,
  karena pemutaran masih berjalan.
- Orientasi pemutar mengikuti kunci rotasi sistem. Dengan auto-rotate aktif layar
  mengikuti sensor; dengan auto-rotate mati pemutar tidak memutar sendiri seperti
  versi sebelumnya.
- Arti background play dibuat konsisten dan didokumentasikan: audio tetap berjalan
  saat aplikasi di rumah atau layar mati bila opsi aktif, sedangkan menggeser
  aplikasi keluar dari Recents selalu menghentikan pemutaran dan notifikasi media.
  Teks bantuan di panel Setelan pemutar ikut diperbarui.
- Waktu “Terakhir dicoba” dan “Terakhir berhasil” dipisahkan. Percobaan yang
  offline, gagal, atau berhenti di verifikasi Cloudflare hanya memperbarui waktu
  percobaan, sehingga membuka aplikasi tidak mengulang pemeriksaan yang sama
  terus-menerus, sementara waktu berhasil tetap menunjukkan cek terakhir yang
  benar-benar sampai ke daftar episode.
- Pada Realme/Oppo ColorOS lama (Android 10 ke bawah), baterai kini meminta
  konfirmasi manual setelah pengguna kembali dari Info aplikasi, sama seperti
  autostart. Status 3/3 tidak lagi terus kuning ketika sakelar aktivitas latar
  pabrik sudah aktif tetapi tidak terbaca oleh status baterai Android.
- Pemutar otomatis mencoba dekoder software satu kali ketika dekoder perangkat
  gagal membuka video, lalu melanjutkan dari posisi terakhir, termasuk posisi
  resume yang tersimpan bila kegagalan terjadi sebelum video mulai. Jika tetap
  gagal, pesan kesalahan menjelaskan masalah file, izin, jaringan, atau format
  beserta kode Media3-nya, bukan hanya pesan sistem yang samar. Pilihan audio dan
  subtitle dari pemutar lama ikut direset karena treknya sudah dilepas bersama
  pemutar itu, dan episode berikutnya kembali memakai dekoder pilihan pengguna.
- Target sentuh tombol pemutar, pill, dan chip dinaikkan ke minimal 48dp. Banner
  tips sekali muncul untuk memberi tahu bahwa menekan lama pill CC atau Audio
  membuka opsi lengkap, sehingga kontrol lanjutan lebih mudah ditemukan.
- Tombol Picture-in-Picture disembunyikan bila perangkat tidak mendukungnya, dan
  kegagalan membuka mode kecil sekarang menampilkan banner penjelasan. Rasio
  jendela tetap dijepit ke rentang yang diterima Android, termasuk video vertikal
  dan metadata ukuran yang rusak.
- Pesan log layanan pemutaran tidak lagi menyiratkan bahwa audio terus berbunyi
  setelah aplikasi digeser keluar; pesan berhenti sekarang bersifat informasional.
  Komentar dan dokumentasi pemutar juga diselaraskan dengan perilaku sebenarnya.
- CI memeriksa bahwa tag rilis cocok dengan `versionName` dan README memiliki
  bagian `## Rilis x.y.z` sebelum APK ditandatangani. Unit test baru menjaga
  perhitungan jadwal cek otomatis, gerbang cek tunggal, dan penjepitan rasio PiP.
  Changelog di aplikasi berhenti pada judul bagian berikutnya sehingga catatan
  rilis tidak lagi mencampur daftar dari bagian Penyimpanan atau Smart Storage.

## Rilis 2.7.10

- Pemutar sekarang langsung terbuka dalam landscape saat episode diputar, jadi
  pengguna tidak perlu memutar HP lebih dulu untuk mendapat gambar penuh. Setelah
  menonton dalam landscape lalu HP diputar tegak, rotasi diserahkan kembali ke
  sensor dan kunci rotasi sistem, sehingga video portrait serta daftar episode
  tetap bisa dibaca tegak. Perilaku ini menggantikan aturan 2.7.9 yang menunggu
  HP diputar lebih dulu sebelum layar berubah orientasi.

## Rilis 2.7.11

- Rotasi pemutar sekarang sepenuhnya mengikuti pengguna. Landscape hanya dipakai
  sebagai pembuka singkat (±1,5 detik) saat episode diputar, lalu orientasi
  diserahkan ke sensor dan kunci rotasi sistem: memutar HP ke tegak langsung
  membuat pemutar portrait, memutar ke samping kembali penuh landscape, berulang
  sebanyak yang diinginkan tanpa menutup pemutar. Sebelumnya pemutar bertahan
  landscape selama HP belum pernah diputar ke samping, sehingga HP yang sejak awal
  dipegang tegak tidak pernah bisa portrait.

## Rilis 2.7.12

- Rotasi pemutar kembali mengikuti arah HP seperti 2.7.7, termasuk pada HP yang
  auto-rotate-nya dimatikan. Landscape tetap jadi pembuka singkat saat episode
  diputar, lalu orientasi memakai sensor murni sehingga HP yang diputar tegak
  langsung portrait dan diputar menyamping kembali landscape. Aturan 2.7.9 yang
  menyerahkan orientasi ke kunci rotasi sistem membuat pemutar diam di satu
  orientasi pada HP dengan auto-rotate mati.

## Rilis 2.7.13

- Menekan tombol putar di tab Unduhan sekarang membuka pemutar internal seperti
  Koleksi, bukan lagi menyerahkan file ke aplikasi lain.
- Daftar unduhan diberi pemisah tanggal bergaris (“Hari ini”, “22 Nov 2026”, …)
  lengkap dengan jumlah episode per hari, dan setiap kartu menampilkan tanggal
  unduhan selesai agar riwayat mudah dibaca.
- Cinema DND kini memakai filter “alarm saja”, sehingga notifikasi WhatsApp,
  pesan, dan panggilan tidak lagi muncul saat menonton; alarm tetap berbunyi dan
  audio video tidak terpengaruh.
- DND bertahan selama pemutaran latar berjalan (sebelumnya dilepas begitu
  aplikasi ke latar), dan pilihan DND diingat: episode berikutnya mengaktifkannya
  kembali otomatis tanpa perlu membuka panel. Mematikan manual menghapus memori
  itu. Ikon DND juga tersedia langsung di bar atas pemutar.
- Equalizer dan loudness boost lebih andal: efek dipasang ulang saat pemutar siap
  dan selama pemutaran, sehingga preset tidak lagi diam-diam tidak aktif, dan
  perangkat tanpa EQ memberi tahu pengguna alih-alih tampak rusak.

## Rilis 2.7.14

- Opsi “Jadikan pemutar default”: aplikasi kini menerima intent `ACTION_VIEW` untuk
  `video/*`, sehingga muncul di dialog “Buka dengan” dan bisa dipilih sebagai
  pemutar video default. Video dari file manager langsung diputar dengan kontrol
  internal, termasuk resume posisi terakhir dan tanpa pernah masuk daftar Smart
  Storage. Pengaturan → “Pemutar video” menyediakan tombol menuju layar default
  aplikasi Android, karena status default hanya bisa diatur oleh sistem.
- UX pemutar: mengetuk teks waktu di bar bawah mengganti tampilan dari
  “posisi / durasi” menjadi “sisa waktu / durasi” (aksen mint) tanpa membuka panel.
- Unduhan turbo: file episode besar sekarang dipecah menjadi beberapa rentang byte
  dan diunduh lewat 4 koneksi sekaligus, lalu disatukan menjadi satu file utuh.
  Koneksi HP yang biasanya menganggur saat unduhan tunggal jadi terpakai, dan
  progres serta kecepatan tetap dilaporkan seperti biasa. Server yang tidak
  mendukung `Range` atau menolak segmen otomatis kembali ke satu koneksi, file
  kecil di bawah 8 MB juga memakai satu koneksi, dan hasil turbo dicek ukurannya
  sebelum disimpan. Pool koneksi klien unduhan ikut diperbesar agar beberapa
  rentang tidak saling menunggu. Bisa dimatikan di Pengaturan → Unduhan.
- Menambahkan auto clear riwayat unduhan di Pengaturan → “Riwayat unduhan” dengan
  pilihan Nonaktif, 7, 14, atau 30 hari. Entri Selesai, Gagal, dan Dibatalkan yang
  lebih tua dari batas itu dihapus dari daftar setiap aplikasi dibuka, jadi layar
  Unduhan tidak lagi menumpuk episode lama.
- Pembersihan hanya menyentuh catatan riwayat: unduhan yang berjalan, dijeda, atau
  menunggu tidak pernah dihapus, dan file episode di Download/SamehadakuDL tetap
  utuh. Tombol “Bersihkan” manual di layar Unduhan masih tersedia kapan saja.
- Aturan batas waktu dipisah ke unit test sendiri sehingga perilaku tepat di batas
  hari, jam mundur, dan timestamp kosong tetap terjaga.

## Rilis 2.7.15

- APK rilis kini diperkecil dengan R8: kode yang tidak dipakai dibuang, resource
  yang tidak dirujuk dihapus, dan terjemahan pustaka yang tidak dipakai tidak ikut
  masuk. Unduhan dan ruang instalasi jadi lebih kecil tanpa mengurangi fitur.
- Aturan ProGuard yang terlalu luas diganti dengan aturan khusus WorkManager dan
  nama enum yang disimpan di riwayat, sehingga jadwal cek otomatis serta data
  unduhan lama tetap terbaca setelah pembaruan.
- Latar aplikasi tidak lagi menjalankan animasi penuh layar 24 detik yang
  menggambar ulang gradient, grid, bintang, dan aurora setiap frame. Tampilan
  tetap sama, tetapi CPU/GPU dan baterai lebih hemat, terutama di HP kelas bawah.
- Metadata dependensi tidak lagi ditulis ke APK, dan file lisensi pihak ketiga
  yang tidak diperlukan tidak ikut dipaketkan.

## Rilis 2.7.16

- Logo baru dipakai di seluruh aplikasi: ikon launcher (termasuk ikon bertema),
  splash screen Android 12+, layar splash, serta lambang kecil di beranda,
  pengaturan, dan Tentang. Gambar disimpan sebagai WebP 432 px, jadi tampil tajam
  di layar rapat namun hanya menambah sekitar 140 KB ke APK.
- Tombol episode sebelumnya dan berikutnya kini selalu tersedia di tengah pemutar,
  tidak lagi hanya muncul saat episode selesai. Perpindahan memakai posisi tonton
  tersimpan, sehingga episode yang pernah ditonton sebagian lanjut dari tempatnya.
- Equalizer dilengkapi: preset Treble Boost dan Rock ditambahkan, plus mode Kustom
  dengan lima band (60 Hz–14 kHz) yang bisa digeser sendiri antara −12 dan +12 dB.
  Pilihan band diingat untuk episode berikutnya.
- Opsi “Jadikan pemutar default” di Pengaturan dihapus. Video dari aplikasi lain
  tetap bisa dibuka lewat dialog “Buka dengan” seperti biasa.

## Rilis 2.7.17

- Peralihan dari splash sistem ke layar splash kini menyatu. Keduanya memakai
  warna latar yang sama persis, dan logo brand muncul di posisi yang sama, jadi
  tidak ada lagi kedipan atau lompatan warna saat aplikasi pertama dibuka.
- Wallpaper kosmik, teks, dan bilah progres tidak lagi muncul mendadak: semuanya
  memudar masuk setelah logo tampil, sehingga pembukaan aplikasi terasa seperti
  satu animasi yang utuh.
- Waktu splash sedikit dilonggarkan agar animasi fade selesai sebelum beranda
  tampil, tanpa menambah beban kerja saat start.

## Rilis 2.7.18

- Cek episode otomatis berhenti lebih cepat saat situs tidak bisa dijangkau.
  Timeout, koneksi terputus, dan kegagalan SSL kini dicoba ulang sekali saja,
  lalu pemeriksaan dihentikan alih-alih mengulang waktu tunggu yang sama untuk
  setiap anime yang diikuti. Log tidak lagi dipenuhi baris percobaan identik.
- Setelah gagal berulang, cek otomatis beristirahat: 30 menit setelah kegagalan
  pertama, lalu 1 jam, 2 jam, 4 jam, dan paling lama 6 jam. Jadwal normal kembali
  otomatis begitu situs berhasil dijangkau, dan tombol “Cek sekarang” tetap
  berjalan seketika tanpa menunggu jeda.
- Smart Storage tidak lagi melaporkan “izin ditolak” untuk file yang sebenarnya
  sudah terhapus. Folder pilihan yang izin tulisnya hilang dicoba ulang setelah
  izin diambil kembali, dan pesan di layar Kelola episode kini menjelaskan cara
  memperbaikinya dari Pengaturan › Penyimpanan.
- Peralihan dari layar splash ke beranda memakai titik potong wallpaper yang sama
  dengan beranda, dengan fade yang lebih panjang, sehingga latar kosmik tidak
  terlihat bergeser saat aplikasi selesai memuat.

## Rilis 2.7.19

- Menambahkan pemeriksaan pembaruan otomatis. Saat ada rilis baru, aplikasi
  menampilkan pengumuman berisi nomor versi, ringkasan perubahan, ukuran
  unduhan, serta tombol “Unduh pembaruan” dan “Ingatkan nanti”.
- APK pembaruan diunduh langsung di dalam aplikasi dengan progres dan persentase,
  lalu dicocokkan dengan SHA-256 dari berkas `SHA256SUMS` rilis resmi sebelum
  boleh dipasang. Unduhan yang terpotong atau berkas yang berubah ditolak.
- Setelah unduhan selesai, tombol “Pasang sekarang” membuka pemasang Android.
  Bila izin “Instal aplikasi tak dikenal” belum diberikan, aplikasi mengarahkan
  ke pengaturan izinnya dan melanjutkan dari layar yang sama, tanpa membuka
  browser atau halaman rilis.
- Pemeriksaan berjalan paling sering sekali sehari. “Ingatkan nanti” menunda
  pengingat versi tersebut selama sehari.

## Rilis 2.7.20

- Menambahkan menu “Pembaruan aplikasi” di Pengaturan, tepat di bawah “Cek
  otomatis”. Menu ini menampilkan versi terpasang dan tombol “Periksa
  pembaruan” yang langsung memberi tahu hasilnya: sudah versi terbaru, ada
  rilis baru, atau server tidak bisa dihubungi.
- Pemeriksaan manual memakai dialog pembaruan yang sama dengan pemeriksaan
  otomatis, jadi tidak ada menu kembar di Tentang maupun Pengaturan.

## Rilis 2.7.21

- Merapikan panel “Pembaruan aplikasi”: status versi dan tombol “Periksa” kini
  berada dalam satu baris ringkas dengan tombol pil kecil, tanpa tombol
  selebar kartu dan paragraf panjang di bawahnya.

## Rilis 2.7.22

- Menyeragamkan seluruh tombol pembaruan ke satu gaya pil yang sama: tombol
  “Periksa” di Pengaturan dan tombol Unduh, Nanti, Pasang, Coba lagi, serta
  Tutup di dialog pembaruan kini satu ukuran, satu sudut, satu tipografi, dan
  berjajar rapi di kanan.

## Rilis 2.7.23

- Merancang ulang tata letak kontrol pemutar agar lebih mudah dijangkau di
  portrait maupun landscape. Bar atas hanya berisi tombol kembali, judul
  episode, dekoder, jangan ganggu, dan Picture-in-Picture, dengan latar gradasi
  tipis sehingga tidak ada kotak gelap yang menutupi gambar.
- Bar bawah kini menaruh jam tonton dan durasi di baris sendiri di atas seek
  bar. Ketuk angka durasi untuk melihat sisa waktu. Deretan tombol di bawahnya
  berisi kunci, subtitle, audio, daftar episode, dan setelan dengan ukuran
  sentuh seragam, jadi tidak lagi berdesakan di layar sempit.
- Rasio layar FIT/ZOOM/FILL dipindah ke panel setelan bersama kecepatan dan
  kualitas, supaya pilihan yang jarang dipakai tidak menempati bar cepat.
- Kontrol muncul dan menghilang dengan fade halus; jarak tombol transport
  menyesuaikan orientasi layar.

## Rilis 2.7.24

- Menambahkan tombol screenshot di bar atas pemutar. Sekali ketuk menyimpan
  frame video yang sedang tampil ke `Pictures/SamehadakuDL` dan langsung
  memunculkannya di galeri tanpa menjeda atau menutup kontrol.
- Android 10 ke atas menyimpan lewat MediaStore tanpa izin tambahan. Android
  8–9 meminta izin penyimpanan saat tombol pertama kali dipakai; jika ditolak,
  pemutar menjelaskan alasannya lewat pemberitahuan singkat.
- Jika frame belum tersedia, pemutar tidak menyimpan gambar kosong dan meminta
  pengguna mencoba lagi setelah video tampil.

## Rilis 2.7.25

- Tata letak kontrol pemutar mengikuti satu dek yang lebih rapi: bar atas berisi
  judul episode, badge resolusi (HD/FHD/4K), pill kecepatan, tombol subtitle,
  setelan, dan menu; baris timeline menampilkan posisi/durasi, seek bar, badge
  dekoder, dan tombol mode tampilan dalam satu baris.
- Tombol play/pause, sebelumnya/berikutnya, dan ±10 detik kini berada di dek
  bawah bersama tombol Kunci, Episode, dan Audio. Di mode landscape ada slider
  volume dan rail aksi berlabel di sisi kiri (Kunci, PiP, Screenshot, DND); di
  portrait aksi tersebut dipindah ke menu tiga titik agar video tetap lega.
- Panel setelan menjadi daftar baris dengan nilai saat ini: kualitas, kecepatan,
  mode tampilan, subtitle, dan track audio bisa dibuka langsung dari barisnya.
- Menambahkan pilihan Tema Player (Neon, Ungu, Pink) yang mengubah warna aksen
  pemutar dan tersimpan untuk episode berikutnya. Seluruh fitur lama tetap ada,
  termasuk screenshot, PiP, DND, sleep timer, background play, dan equalizer.

## Rilis 2.7.26

- Dek bawah pemutar di mode landscape tidak lagi saling menimpa: tombol
  Episode/Audio, transport, dan slider volume sekarang punya kolom sendiri,
  jadi HP yang diputar menyamping (sekitar 640–760 dp) tetap rapi.
- Tombol Kunci di dek landscape dihapus karena aksi yang sama sudah tersedia di
  rail aksi kiri; di portrait tombolnya tetap ada di dek bawah.
- Area sentuh pill kecepatan, Episode, Audio, dan badge dekoder diperluas ke
  44 dp sehingga lebih mudah ditekan, tanpa mengubah ukuran tampilannya.

## Rilis 2.7.27

- Sleep timer dan background play kini punya tombol cepat di rail aksi kiri
  saat landscape (Timer dan Latar, menyala saat aktif); di portrait keduanya
  tersedia di menu tiga titik. Sebelumnya hanya bisa diubah dari panel setelan.
- Badge di samping judul episode tidak lagi memakai singkatan SD/HD/FHD/4K,
  melainkan resolusi sebenarnya (misalnya 480p atau 720p), sama seperti yang
  tampil di menu Kualitas video.
- Membuka Langganan tidak lagi mengunduh belasan halaman anime sekaligus hanya
  untuk poster. Pemuatan poster dibatasi dua permintaan paralel, sehingga
  koneksi lambat tidak memicu gelombang timeout di log dan halaman tetap bisa
  dipakai.

## Rilis 2.7.28

- Tombol Timer di pemutar kini menampilkan hitung mundur sisa waktu (misalnya
  `12:45`), baik di bar atas landscape maupun di menu tiga titik. Nilai yang
  sama terlihat di panel setelan, jadi tidak perlu menebak kapan pemutaran
  akan dijeda.
- Poster anime di Langganan disimpan ke cache disk, bukan hanya memori. Saat
  aplikasi dibuka lagi atau koneksi sedang buruk, poster yang pernah dimuat
  langsung tampil tanpa mengambil ulang halaman anime. Cache dibatasi 300
  poster dan yang paling lama otomatis dibersihkan.

## Rilis 2.7.29

- Durasi sleep timer kini bebas: pilih 15, 30, 45, 60, 90, atau 120 menit di
  panel setelan pemutar, atau atur sendiri 5–180 menit dengan tombol −5/+5.
  Mengganti durasi menghitung ulang sisa waktu dari awal. Pill Timer di bar atas
  tetap berganti cepat, dan menahannya membuka panel pilihan.
- Pengaturan kini punya baris “Cache poster” yang menunjukkan jumlah dan ukuran
  poster yang tersimpan, lengkap dengan tombol bersihkan. Menghapus cache tidak
  menyentuh video unduhan; poster diunduh lagi saat dibutuhkan.

## Rilis 2.7.30

- Subtitle bawaan video (softsub) kini tampil sebagai teks putih dengan bayangan
  tipis, tanpa kotak hitam di belakangnya. Ukuran teksnya tetap mengikuti pilihan
  S/M/L di pemutar, sama seperti subtitle dari file.

## Rilis 2.7.31

- Pemeriksaan pembaruan aplikasi kini berjalan harian di latar lewat WorkManager,
  jadi rilis baru tetap diketahui meski aplikasi jarang dibuka. Saat ada versi
  baru, muncul notifikasi “Pembaruan X tersedia”; ketuk untuk membuka Pengaturan
  dan mengunduh APK-nya. Satu versi hanya diberitahukan sekali, dan pilihan
  “Ingatkan nanti” tetap menundanya sehari.
- Pemeriksaan yang gagal karena koneksi tidak lagi dihitung sebagai pemeriksaan
  hari itu, sehingga percobaan berikutnya tidak tertunda 24 jam. Dialog pembaruan
  juga langsung tampil saat aplikasi dibuka setelah notifikasi versi baru masuk.

## Rilis 2.7.32

- Posisi subtitle kini bisa diatur. Panel subtitle punya penggeser “Posisi
  subtitle” 0–30% yang menaikkan teks dari tepi bawah, berlaku untuk subtitle
  bawaan (softsub) maupun file SRT/VTT/ASS, dan diingat untuk episode berikutnya.
- Subtitle bawaan tidak lagi menempel di dasar layar: ada jarak aman dari gesture
  bar dan teksnya naik saat kontrol pemutar tampil agar tidak tertutup. Pilihan
  ukuran S/M/L sekarang juga berlaku untuk subtitle bawaan.

## Rilis 2.7.33

- Penggeser posisi subtitle sekarang benar-benar bekerja untuk subtitle bawaan.
  Media3 ternyata selalu mengunci posisi lewat `Cue.line`, jadi teks softsub
  dibaca dari pemutar dan digambar oleh lapisan teks aplikasi: ukuran S/M/L,
  posisi 0–30%, dan jarak aman dari tepi bawah kini berlaku sama untuk softsub
  maupun file SRT/VTT/ASS.
- Bilah progres pemutaran dibuat lebih tebal (4dp) dengan kenop 6dp dan halo saat
  digeser, serta bagian yang sudah ter-buffer diberi warna aksen tipis supaya
  tidak menyatu dengan sisa trek.

## Rilis 2.7.34

- Pembaruan aplikasi sekarang muncul sendiri, tanpa harus menekan “Periksa”.
  Pemeriksaan tidak lagi dibatasi sekali sehari: saat aplikasi dibuka atau
  dikembalikan ke depan, rilis baru dicek paling sering tiap tiga jam, dan
  pemeriksaan latar belakang berjalan tiap enam jam (sebelumnya 24 jam) sehingga
  WorkManager tidak lagi menundanya sampai berhari-hari. Satu versi tetap hanya
  diumumkan sekali sampai kamu memilih unduh atau “Ingatkan nanti”.
- Mengetuk notifikasi “Pembaruan X tersedia” langsung membuka dialog unduhan,
  bukan sekadar halaman Pengaturan yang masih harus diperiksa manual.
- Penggeser “Posisi subtitle” kini memakai gaya yang sama dengan bilah progres
  pemutar: trek tipis, kenop kecil, dan halo saat digeser, jadi tidak ada dua
  jenis slider yang berbeda di dalam pemutar.

## Rilis 2.7.35

- Kuramanime bisa dipakai sebagai sumber kedua. Tempel tautan episode
  (`/episode/...`) atau halaman anime (`/anime/...`) Kuramanime di Beranda,
  lalu pilih episode, kualitas, dan server seperti biasa. Samehadaku tetap
  berjalan dengan alur yang sama; sumber dipilih otomatis dari domain tautan
  yang kamu tempel.
- Server Kuramanime yang tersedia: Extra 1 (Pixeldrain), kDrive, kTurbo, dan
  MEGA. MEGA didekripsi saat diunduh sehingga file tersimpan sudah berupa video
  biasa, dan unduhan MEGA selalu dimulai dari awal (tidak melanjutkan file
  terpotong) karena isinya terenkripsi.
- Daftar episode halaman anime Kuramanime dibaca sampai beberapa halaman, jadi
  judul dengan banyak episode tetap lengkap.

## Rilis 2.7.36

- Layar Pencarian sekarang menampilkan hasil dari Samehadaku dan Kuramanime
  sekaligus, bukan hanya Samehadaku. Setiap kartu memberi label sumbernya, dan
  hasil Samehadaku tetap berada di urutan atas.
- Hasil Kuramanime membawa poster dari kartu pencarian, jadi cover muncul tanpa
  harus membuka halaman anime lebih dulu.
- Jika salah satu situs sedang tidak bisa diakses, hasil dari situs lain tetap
  tampil; pesan verifikasi Cloudflare hanya muncul ketika tidak ada hasil sama
  sekali.

## Rilis 2.7.37

- Memperbaiki hasil pencarian yang tetap hanya menampilkan Samehadaku. Aplikasi
  meminta halaman Kuramanime dengan User-Agent ponsel, dan situs membalas dengan
  tata letak kartu versi mobile yang berbeda dari versi desktop; pembaca kartu
  sebelumnya hanya mengenali versi desktop sehingga hasil Kuramanime selalu
  kosong. Sekarang kedua tata letak dibaca.
- Kartu dari dua situs ditampilkan berselang-seling (Samehadaku, Kuramanime,
  Samehadaku, ...) supaya daftar panjang dari satu situs tidak menenggelamkan
  situs lainnya. Urutan asli dari masing-masing situs tidak berubah.

## Rilis 2.7.38

- Halaman ringkasan anime Kuramanime kini menampilkan sinopsis, skor, genre,
  tipe, status, musim, durasi, studio, produser, dan tanggal tayang, sama seperti
  ringkasan Samehadaku.
- Nama anime yang masuk ke Langganan diambil dari judul kartu pencarian, bukan
  dari slug URL, jadi tidak lagi muncul sebagai
  `one-piece-OreGjicNb0Fh`.

## Rilis 2.7.39

- Memperbaiki daftar episode Kuramanime yang menampilkan episode dobel. Halaman
  episode menyimpan tautan `.../episode/<id>/check-episode` (tombol unduhan), dan
  tautan itu ikut terbaca sebagai episode kedua. Endpoint `check-episode` dan
  `check-batch` sekarang diabaikan, dan satu nomor episode hanya muncul sekali.
- Daftar episode tidak lagi membuka halaman episode satu per satu. Sebelumnya
  semua tautan episode di dalam popover dianggap “halaman berikutnya”, sehingga
  aplikasi membaca sampai delapan halaman episode yang tidak perlu; sekarang hanya
  tautan `?page=` yang diikuti.
- Semua mirror Kuramanime terbaca. “Extra 1–3” tidak selalu pixeldrain, jadi host
  kini ditentukan dari tautannya: Dropbox, Google Drive, dan Krakenfiles mendapat
  resolver sendiri, PikPak tetap tampil tetapi ditolak dengan pesan jelas, dan
  pixeldrain folder (`/d/`) diunduh lewat API filesystem.
- Preferensi kualitas menyesuaikan isi sumber. Format yang tidak dipublikasikan
  (misalnya X265 di Kuramanime) otomatis memakai MKV pada resolusi yang sama, dan
  resolusi yang tidak ada (misalnya 1080p saat sumber hanya sampai 720p) memakai
  resolusi terdekat, bukan melewati episode.

## Rilis 2.7.40

- Urutan fallback kualitas sekarang memilih resolusi lebih dulu, baru format.
  Kalau 480p tidak tersedia dalam format apa pun, unduhan naik ke 720p, lalu ke
  1080p, baru turun ke resolusi yang lebih rendah; 360p hanya dipakai bila memang
  tidak ada pilihan lain, karena gambarnya paling kurang tajam.
- Tombol unduh di layar kualitas langsung memakai preferensi tersimpan lagi.
  Sebelumnya tombol itu diam bila pasangan resolusi–format yang tersimpan tidak
  ada di episode, padahal pengunduh sudah bisa menyesuaikannya sendiri.

## Rilis 2.7.41

- Layar kualitas tidak lagi gagal sekali saat pertama dibuka. Tautan unduhan
  Kuramanime dibaca ulang otomatis beberapa kali, jadi tidak perlu menekan
  “Coba lagi” untuk mendapatkan daftar format, resolusi, dan server.
- Setiap baris Langganan, antrean Unduhan, layar episode, dan layar kualitas
  sekarang menyebut sumbernya: **Samehadaku** atau **Kuramanime**, sehingga
  tidak bingung lagi file ini berasal dari situs yang mana.
- Kolom episode pada dialog “Tambah ke Langganan” memakai keyboard angka.
- Smart Storage menambah masa tenggang cepat: 1 jam, 6 jam, 12 jam, 1 hari,
  3 hari, dan 7 hari. Tombol “Kelola episode” dan “Bersihkan” kini sebaris.
- Kualitas unduhan punya sakelar **Otomatis**. Saat mati, format, resolusi, dan
  server dipilih sendiri seperti sebelumnya.
- Server **Transfer.it** dari Kuramanime dikenali dari tautannya. Host yang
  belum bisa diunduh (PikPak dan Transfer.it) tidak lagi bisa dipilih lalu
  gagal; keduanya tampil sebagai “tidak tersedia” dengan penjelasan.
- Pengaturan lebih ringkas: bagian Cloudflare dihapus, pembaruan aplikasi pindah
  ke menu Tentang di samping changelog, dan menu Unduhan mendapat aksi
  **Batalkan semua** untuk menghentikan seluruh unduhan aktif sekaligus.

## Rilis 2.7.42

- Sisa jalur Cloudflare di Pengaturan dibersihkan: state sesi dan aksi reset yang
  sudah tidak punya tampilan dihapus, jadi layar itu tidak lagi membaca sesi
  yang tidak dipakai.
- Uji unit baru mengunci label sumber Samehadaku/Kuramanime dan deteksi host
  unduhan, termasuk PikPak serta Transfer.it yang tetap berstatus belum bisa
  diunduh.

## Rilis 2.7.43

- Layar **Jadwal Anime** sekarang punya dua tab: **Samehadaku** dan
  **Kuramanime**. Jadwal Kuramanime dibaca langsung dari halaman jadwal
  rilisnya, lengkap dengan hari, jam, episode berikutnya, dan poster.
- Anime yang belum punya hari tayang pasti tidak lagi hilang dari kalender.
  Semuanya dikumpulkan di bagian **Belum ada hari pasti** di bawah daftar
  harian.
- Daftar jadwal harian dan hasil pencarian bisa digulir sampai item terakhir,
  jadi anime yang jumlahnya banyak tetap bisa dijangkau.
- Di **Langganan** ada tombol **Hapus semua langganan** dengan konfirmasi.
  File yang sudah diunduh tetap aman di Koleksi.

## Rilis 2.7.44

- Identitas aplikasi berganti menjadi **Sakura** dengan logo, wallpaper, ikon
  launcher, splash, dan palet magenta-ungu baru.
- **Beranda** dibangun ulang mengikuti desain baru: sapaan hero “Nonton &
  Download Anime Favoritmu”, tombol **Mulai Sekarang**, lima aksi cepat, dan
  bottom bar dengan logo Sakura di tengah.
- Bagian **Anime Terbaru** dan **Anime Populer** membaca katalog Kuramanime,
  lengkap dengan poster, kualitas, dan episode terakhir. Semua daftar bisa
  dibuka di layar katalog tiga kolom dengan muat lebih banyak.
- **Lanjut Nonton** menampilkan episode terakhir yang sudah selesai diunduh,
  sedangkan kartu **Proses Download** memantau kecepatan dan persentase unduhan
  yang sedang berjalan. Ketuk kartunya untuk membuka Unduhan.
- Pencarian, jadwal, unduhan, dan koleksi memakai palet baru; alur lama tetap
  sama.

## Rilis 2.7.46

- Layar **Unduhan** kini punya tombol tempel URL di kanan atas yang langsung
  membuka **Unduh Manual**, jadi URL baru bisa diproses tanpa kembali ke
  Beranda lebih dulu.
- Katalog punya **filter sumber**: Semua, Samehadaku, atau Kuramanime. Filter
  tetap tersimpan saat berpindah tab Terbaru/Populer, dan kalau sumber yang
  dipilih sedang kosong, ada tombol untuk kembali menampilkan semua.
- Halaman rilis GitHub sekarang berjudul **Sakura vX.Y.Z**, mengikuti nama
  aplikasi.

## Rilis 2.7.45

- **Daftar Anime** di Beranda dan layar katalog sekarang mengambil dari
  **Samehadaku dan Kuramanime sekaligus**, berselang-seling dengan label sumber
  di setiap poster. Kalau salah satu situs sedang tidak bisa diakses, kartu dari
  situs lain tetap tampil.
- Tempel URL dan tips unduh dipindah dari Beranda ke layar sendiri, **Unduh
  Manual**, yang bisa dibuka lewat tombol **Mulai Sekarang** atau aksi cepat.
  Beranda jadi lebih rapi dan fokus ke katalog, Lanjut Nonton, serta progres
  unduhan.
- Link yang dibagikan dari browser atau aplikasi lain langsung membuka **Unduh
  Manual** dengan URL sudah terisi dan episode langsung dideteksi.
- URL terakhir kini berupa daftar yang bisa digulir, dengan tombol hapus per URL
  dan **Bersihkan** untuk menghapus semuanya setelah konfirmasi.

## Rilis 2.7.48

- **Tonton Streaming**: setiap episode di layar Pilih Episode sekarang punya tombol
  play. Samehadaku memutar embed halamannya langsung (tanpa iklan situs), sedangkan
  Kuramanime memuat halaman episodenya karena player-nya dibangun dengan hls.js.
  Video bisa layar penuh, ada tombol muat ulang dan buka di browser.
- Player streaming memakai WebView yang sama sekali terpisah dari pemutar unduhan,
  jadi PiP, subtitle, dan pengaturan decoder untuk file lokal tidak berubah.

## Rilis 2.7.47

- Nama aplikasi ditulis **SaKura** (S dan K kapital) di launcher, splash,
  notifikasi, Tentang, dialog pembaruan, dan judul rilis GitHub.
- Menu **Unduh Manual** berganti nama menjadi **Download Manager**, dengan ikon
  awan-unduh di Beranda, tombol kanan atas layar Unduhan, dan judul layarnya.
  Alurnya tetap sama: tempel URL, pilih episode, lalu unduh.

## Rilis 2.7.49

- **Streaming langsung dari server unduhan**: menonton episode kini memutar berkas
  videonya dari host yang memang didukung aplikasi (Pixeldrain, kDrive/kTurbo, Google
  Drive, MediaFire, Dropbox, Gofile, Acefile, Filedon, Krakenfiles). Server dipilih
  mengikuti kualitas dan host yang tersimpan di Pengaturan, lalu diputar dengan pemutar
  bawaan aplikasi, bukan halaman situs.
- Kalau belum ada host yang bisa diputar, aplikasi hanya memuat embed player situs.
  Untuk episode tanpa embed (misalnya sebagian episode Kuramanime) muncul tawaran buka
  di browser, bukan lagi halaman penuh dimuat di dalam aplikasi. Server MEGA dilewati
  karena berkasnya terenkripsi dan tidak bisa diputar langsung.
- **Daftar episode di detail anime**: halaman detail langsung menampilkan 24 episode
  terbaru dengan tanda putar di setiap baris. Satu ketukan membuka pemutar streaming,
  tanpa harus lewat tombol Unduh atau layar pilih episode lebih dulu.

## Rilis 2.7.50

- **Streaming memakai pemutar bawaan**: episode dari server unduhan sekarang diputar
  di layar pemutar yang sama dengan file yang sudah diunduh, lengkap dengan kontrol,
  PiP, layar penuh, pilihan dekoder, dan pengingat layar. Pemutar terpisah yang
  sederhana dihapus agar tidak ada dua tampilan pemutaran yang berbeda.
- **Pilihan server**: sebelum memutar, muncul daftar server episode (Pixeldrain,
  kDrive/kTurbo, Google Drive, MediaFire, Dropbox, Gofile, dan lainnya) beserta
  resolusi dan formatnya. Ada tombol putar server terbaik sesuai Pengaturan, setiap
  server bisa dicoba ulang bila gagal, dan player situs tetap tersedia sebagai
  cadangan.
- **Lanjut Nonton mengikuti yang benar-benar ditonton**: kartu di Beranda kini memakai
  posisi terakhir dari pemutar, bukan episode yang terakhir selesai diunduh, jadi
  episode baru tidak lagi menggeser video yang sedang ditonton. Progresnya memakai
  durasi video, dan tombol **Lihat Semua** membuka Koleksi.

## Rilis 2.7.51

- **Pilihan server pindah ke dalam pemutar**: mengetuk episode langsung membuka
  pemutar, dan server dipilih dari panel **Server** di pemutar tanpa keluar dari video.
  Panel itu juga menyediakan **pilihan resolusi**, jadi kualitas bisa diganti tanpa
  kembali ke layar sebelumnya.
- Server terbaik diputar otomatis sesuai kualitas dan host di Pengaturan, sementara
  server lain tetap tersedia di daftar untuk dicoba ulang. Ganti server atau resolusi
  melanjutkan dari posisi yang sedang ditonton. Tombol **Putar player situs** dan
  **Buka di browser** ikut pindah ke panel tersebut sebagai cadangan.
- **Domain aktif Samehadaku**: `v2.samehadaku.how` kini dipakai sebagai domain utama
  dan cadangan default untuk verifikasi Cloudflare, sedangkan domain lain di daftar
  diperlakukan sebagai mirror.

## Rilis 2.7.52

- **Label resolusi pemutar mengikuti server yang diputar**: badge di samping judul
  kini memakai resolusi server yang benar-benar aktif, jadi tidak lagi bisa berbeda
  dengan pilihan di panel Server (misalnya judul 1080p padahal yang dipilih 480p).
  Baris keterangan di bawah judul juga menampilkan host dan resolusinya.
- Saat berpindah server atau episode, informasi resolusi lama dibuang lebih dulu
  sehingga angka dari video sebelumnya tidak tertinggal sampai video baru siap.

## Rilis 2.7.53

- **Daftar anime tidak lagi terikat `samehadaku.li`**: Beranda, pencarian, jadwal,
  dan pengumuman mencoba domain yang terakhir berhasil lebih dulu, lalu mirror lain.
  Kalau situs pindah domain melalui pengalihan, domain baru itu langsung dipakai
  selama sesi tanpa mengharuskan urutan host ditulis ulang.
- **Lanjut Nonton juga mencatat streaming**: menonton episode dari server unduhan kini
  menyimpan posisi di riwayat yang sama dengan file lokal, jadi kartu di Beranda bisa
  melanjutkan episode streaming dari tempat terakhir. Episode streaming yang selesai
  ditonton otomatis hilang dari daftar.
- **Ganti resolusi benar-benar mengganti video**: mengetuk chip resolusi (misalnya
  720p) langsung memutar server terbaik pada kualitas itu dari posisi saat ini, tidak
  sekadar menyaring daftar. Ketukan server baru juga tidak lagi diabaikan saat server
  lain masih menyiapkan tautan, dan pemutaran selalu dimuat ulang walau tautannya sama.

## Rilis 2.7.54

- **Ganti resolusi mencoba semua server**: memilih kualitas kini menjalankan setiap
  server yang menyediakan kualitas itu (server yang sedang dipakai lebih dulu) sampai
  ada yang bisa diputar. Sebelumnya satu server yang gagal membuat video tetap di
  resolusi lama tanpa perubahan apa pun.
- **Server yang gagal tidak lagi dianggap mati**: kegagalan menyiapkan tautan
  sebelumnya diingat selama lima menit, sehingga server yang sempat gagal (termasuk
  yang dicoba otomatis saat episode baru dibuka) langsung gagal lagi setiap diketuk —
  efeknya hanya satu server yang terasa bisa dipakai. Sekarang mengetuk server selalu
  benar-benar mencoba ulang, dan setiap tautan punya batas waktu sendiri supaya server
  yang tidak menjawab tidak menahan proses ganti server.
- **Daftar server diisi ulang saat minim**: bila halaman episode hanya menyertakan
  sedikit server (misalnya hanya Gofile), mirror lain ikut dibaca agar pilihan server
  tidak tinggal satu.
- **Keterbatasan episode ditampilkan**: bila halaman episode memang hanya punya satu
  server atau satu resolusi, panel Server menyebutkannya jelas supaya tidak terlihat
  seperti pemilih yang rusak.

## Rilis 2.7.55

- **Domain situs mengikuti alamat baru**: aplikasi kini memakai `samehadaku.li`
  sebagai domain utama, dengan `v2.samehadaku.how` sebagai mirror cadangan.
- **Server tidak lagi tinggal Gofile**: halaman di domain baru sering hanya memuat
  satu tautan unduhan, jadi aplikasi mencari episode yang sama di mirror dan
  menggabungkan daftar servernya. Nama musim yang ditulis berbeda (`2nd Season`
  dan `Season 2`) kini dikenali sebagai anime yang sama, dan pencarian di mirror
  mencoba kata kunci yang lebih pendek karena judul panjang tidak ditemukan.
- **Cover "Lanjut Nonton" untuk streaming**: kartu riwayat menonton episode
  streaming sekarang menampilkan poster anime, bukan kotak kosong, karena cover
  diambil dari halaman anime di tautan episodenya.
- **Pilihan yang tidak tersedia dimatikan**: chip resolusi hanya bisa diketuk bila
  memang ada resolusi lain dan tidak ada perpindahan server yang sedang berjalan,
  sehingga tidak ada lagi ketukan yang berujung pesan error.

## Rilis 2.7.56

- **Judul "Lanjut Nonton" Kuramanime lengkap**: halaman episode Kuramanime yang
  lebih baru berakhiran `/episode/24`, jadi judul yang tersimpan hanya "24" dan
  kartu riwayat tidak menyebut nama anime. Judul kini dibaca dari slug anime dan
  nomor episode, dan riwayat lama ikut diperbaiki tanpa perlu menonton ulang.
- **Cover "Lanjut Nonton" Kuramanime**: poster diambil dari halaman episode
  Kuramanime yang sedang ditonton, bukan dari halaman Samehadaku yang tidak punya
  anime tersebut.
- **Pixeldrain dipakai lebih dulu**: saat beberapa server menyediakan kualitas yang
  sama, host file langsung (Pixeldrain, Mediafire, Filedon, Acefile) dicoba sebelum
  Gofile, sehingga pemutaran tidak selalu mulai dari Gofile. Urutan gabungan dari
  halaman utama dan mirror juga diurutkan ulang, bukan menaruh Gofile di depan.

## Rilis 2.7.57

- **Streaming Samehadaku tetap bisa diputar walau tanpa server unduhan**: sebagian
  episode di domain `samehadaku.li` tidak lagi memuat tabel host dan hanya
  menyimpan player situs di dalam opsi tersandi. Player itu sekarang dikenali,
  sehingga tombol **Putar player situs** muncul di layar pemutar saat daftar server
  kosong (sebelumnya layar hanya menampilkan pesan error).
- **Daftar episode di halaman detail anime dibagi per halaman**: setiap halaman
  berisi 24 episode dengan tombol "Lebih baru" dan "Lebih lama" serta keterangan
  rentang episode, jadi episode lama tetap bisa dibuka tanpa menggulir daftar
  panjang.
- **Episode yang hilang dari daftar situs dilengkapi**: bila daftar episode dari
  situs meloncat (misalnya 13 langsung ke 16), aplikasi membaca halaman anime di
  mirror dan mengisi nomor yang tidak ada sebelum daftar ditampilkan.

## Rilis 2.7.58

- **Beranda Samehadaku mengikuti domain aktif**: katalog kini membaca
  `v2.samehadaku.how` lebih dulu dan mengenali kartu model barunya, sehingga
  daftar anime tidak kosong atau tertinggal di domain lama. Mirror lama tetap
  dipakai sebagai cadangan.
- **Server Acefile kembali bisa diputar**: Acefile yang hanya memberikan kode
  mirror kini diselesaikan ke berkas Google Drive, sehingga episode tidak lagi
  dianggap hanya bisa diunduh lewat login.
- **Daftar episode detail anime lengkap**: bila daftar dari satu mirror belum
  lengkap, episode dari mirror lain ikut digabung. Daftar yang terlihat
  terpotong—misalnya hanya 100 episode terbaru atau meloncat dari 13 ke
  16—dilengkapi dari sitemap situs. Anime pendek yang daftarnya sudah utuh tidak
  memicu pembacaan sitemap.

## Rilis 2.7.59

- **Daftar episode Kuramanime kini lengkap**: halaman anime Kuramanime menyimpan
  episode terlama di halaman pertama dan episode terbaru di halaman terakhir,
  jadi batas delapan halaman sebelumnya memotong episode baru pada seri panjang.
  Semua halaman daftar sekarang dibaca berurutan sampai habis, dan halaman yang
  gagal dibuka diulang supaya tidak ada nomor episode yang hilang.
- **Pemilihan episode dibagi per halaman**: layar **Pilih Episode** di Samehadaku
  maupun Kuramanime menampilkan 24 episode per halaman dengan tombol "Lebih
  baru" dan "Lebih lama". Pilihan yang sudah dicentang tetap tersimpan saat
  berpindah halaman.
- **Tombol Unduh dan Langganan di atas daftar episode**: kedua tombol di halaman
  detail anime sekarang muncul sebelum daftar episode, jadi tidak perlu
  menggulir melewati puluhan episode untuk mengunduh atau mengikuti anime.

## Rilis 2.7.60

- **Episode Kuramanime tidak lagi meloncat**: halaman daftar episode berikutnya
  (`?page=2`, `?page=3`, ...) sebelumnya dianggap sama dengan halaman pertama,
  sehingga anime seperti *Dongda Gao Wu Xueyuan* hanya menampilkan episode 1–13
  lalu langsung episode 22 yang terbaru. Halaman lanjutan sekarang benar-benar
  dibaca, jadi episode 14–21 ikut tampil dan daftar berlanjut sampai episode
  terbaru.

## Rilis 2.7.61

- **Detail anime lebih cepat terbuka**: layar detail kini hanya membaca 10 episode
  terbaru terlebih dahulu. Episode sebelumnya baru dibaca saat menekan "Lebih
  lama" (10 episode per halaman), jadi anime panjang tidak lagi menunggu seluruh
  daftar episode selesai dimuat.
- **Unduhan tetap lengkap**: saat menekan **Unduh**, daftar episode penuh tetap
  dibaca seperti sebelumnya, termasuk episode lama dan penggabungan daftar dari
  mirror maupun sitemap.
- **Tombol putar di menu pilih episode dihapus**: daftar episode untuk mengunduh
  kini hanya untuk memilih episode. Streaming tetap tersedia dari daftar episode
  di halaman detail anime maupun dari pemutar.

## Rilis 2.7.62

- **Episode lama dimuat sendiri saat menggulir**: layar detail anime tidak lagi
  memakai tombol "Lebih lama"/"Lebih baru". Sepuluh episode terbaru tampil lebih
  dulu, lalu setiap kali daftar digulir sampai ujung, 10 episode sebelumnya dibaca
  dari situs dan langsung ditambahkan di bawah daftar.
- **Navigasi HP tidak lagi menutup isi**: bagian bawah layar detail diberi jarak
  setinggi navigation bar/gesture bar sistem, jadi teks dan tombol terakhir tidak
  tertutup dan tetap bisa disentuh.

## Rilis 2.7.63

- **Tarik ke bawah untuk memuat ulang**: Beranda, Pencarian, Detail anime, Katalog,
  Koleksi, dan Jadwal Anime memakai gerakan tarik-ke-bawah yang sama untuk membaca
  ulang isinya, lengkap dengan indikator yang sama di semua layar. Tombol muat ulang
  di bilah atas tetap ada sebagai jalan pintas.

## Rilis 2.7.64

- **Nama file langganan mengikuti identitas baru**: menu Langganan sekarang memakai
  `SaKura_subs.json` untuk ekspor backup, dan tombol impor menyebut nama file itu.
  File lama bernama `samehadaku_subs.json` tetap bisa diimpor karena isinya sama.

## Rilis 2.7.65

- **Folder penyimpanan mengikuti nama SaKura**: unduhan baru disimpan di
  `Download/SaKura/<judul anime>/` dan screenshot di `Pictures/SaKura`. File yang
  sudah ada di folder lama `Download/SamehadakuDL` tetap muncul di Koleksi, bisa
  diputar, dibagikan, dan dihapus; tidak ada file yang dipindahkan otomatis.
- **Tarik ke bawah di Unduhan dan Langganan**: Unduhan membaca ulang antrean dan
  riwayat dari penyimpanan serta memuat ulang posternya. Langganan membaca ulang
  daftar dan posternya; pemeriksaan episode baru tetap lewat tombol
  “Lanjutkan — cek episode baru” agar satu tarikan tidak membuka semua halaman
  anime yang diikuti.
- **Kualitas otomatis tidak lagi jatuh ke 360p**: urutan pilihan otomatis kini
  X265 480p, lalu MKV 480p, lalu MP4 480p. Bila 480p tidak tersedia sama sekali,
  resolusi di atasnya dipakai (yang terendah lebih dulu), dan 360p hanya jadi
  pilihan terakhir. Kualitas yang sudah tersimpan dari versi sebelumnya tetap
  dipakai sampai diganti sekali di Pengaturan › Kualitas unduhan.

## Rilis 2.7.66

- **Perbaikan tarik-ke-bawah di Unduhan dan Langganan**: indikator muat ulang
  tidak lagi berputar terus. Indikator berhenti begitu antrean/daftar selesai
  dibaca, lalu poster dimuat di latar belakang satu per satu. Area tarik juga
  sekarang memakai padding layar yang sama dengan menu lain, sehingga indikator
  muncul di bawah bilah judul dan bergerak seperti di Beranda atau Koleksi.

## Rilis 2.7.67

- **Progres unduhan di Beranda tampil mengambang**: kartu proses download tidak
  lagi menempel di bawah daftar anime. Kartu tetap terlihat saat daftar digulir,
  dan daftar diberi ruang ekstra agar item terakhir tidak tertutup kartu.
- **Fallback kualitas otomatis lebih lengkap**: bila 480p tidak tersedia atau
  tautannya mati, unduhan dengan penyesuaian kualitas otomatis mencoba resolusi
  lain dari sumber dan mirror. Resolusi lebih tinggi didahulukan, sedangkan 360p
  tetap menjadi pilihan terakhir. Pemeriksaan tautan dan unduhan otomatis
  Langganan memakai urutan yang sama, dan pilihan default kini X265 480p.
- **Tampilan tidak lagi membengkak di perangkat lain**: layar dengan lebar logis
  sempit, misalnya karena “Ukuran tampilan” sistem diperbesar, dipadatkan kembali
  ke proporsi desain 360dp. Skala font dibatasi 1,15x di ponsel dan 1,25x di layar
  besar supaya bilah navigasi, chip, dan kartu tidak terpotong.
- **Pemuatan Jadwal Anime dipercepat**: halaman jadwal Kuramanime dibaca per batch
  paralel, bukan satu per satu. Aplikasi tidak lagi membuka ratusan halaman detail
  anime hanya untuk mengambil rating; rating memakai nilai yang ada di kartu
  jadwal. Poster hanya dimuat untuk kartu yang sedang terlihat.
- **Jadwal terakhir langsung tampil**: jadwal yang berhasil dimuat disimpan per
  situs dan ditampilkan lagi saat layar dibuka, lalu diperbarui di latar belakang.
  Jika pembaruan gagal, jadwal lama tetap tampil dengan pemberitahuan dan tombol
  coba lagi. Cache yang lebih dari tujuh hari tidak dipakai.
- **Progres tonton Smart Storage lebih aman**: satu sesi pemutaran lewat aplikasi
  lain yang dianggap terlalu panjang tidak lagi menghapus seluruh akumulasi tonton
  sebelumnya. Hanya sesi bermasalah itu yang diabaikan.
- **Masa tenggang 14 hari tidak turun sendiri**: data lama yang memakai masa
  tenggang 14 hari tetap 14 hari setelah pembaruan, tidak lagi diam-diam berubah
  menjadi 7 hari.

## Rilis 2.7.68

- **Koleksi tidak lagi meminta folder saat dibuka**: di Android 15, membuka
  Koleksi kini hanya meminta izin media lewat dialog sistem. Pemilih folder baru
  muncul kalau penghapusan benar-benar membutuhkan izin folder. Dialog sistem
  untuk mengizinkan hapus tetap dipakai, jadi episode dari instalasi sebelumnya
  masih bisa dihapus.
- **Beranda lebih ringkas dalam satu layar**: hero, aksi cepat, kartu Lanjut
  Nonton, dan daftar anime dipadatkan supaya semua bagian utama muat tanpa
  menggulir di ponsel tinggi. Kartu progres unduhan tetap mengambang di atas
  navigasi bawah, dan layar kecil tetap bisa menggulir.

## Rilis 2.7.69

- **Koleksi, Unduhan, Langganan, dan Pengaturan ikut dipadatkan**: jarak
  antar-kartu, ukuran kartu ringkasan, header, kolom pencarian, dan baris daftar
  kini mengikuti pola Beranda. Lebih banyak isi terlihat tanpa menggulir, dan
  tombol aksi utama tetap berfungsi seperti sebelumnya.
- **Daftar panjang tetap bisa digulir**: antrean unduhan, folder Koleksi, daftar
  langganan, serta bagian Pengaturan yang panjang tidak dipaksa muat satu layar.
  Layar kecil atau ukuran tampilan sistem yang diperbesar tetap aman.

## Rilis 2.7.70

- **Pengaturan kualitas “Otomatis” sekarang bertahan**: unduhan manual, unduhan
  dari Langganan, dan cek otomatis tidak lagi menyimpan kualitasnya sebagai
  pilihan tetap. Sebelumnya satu unduhan cukup untuk mematikan sakelar Otomatis
  setelah aplikasi ditutup.
- **Nama file unduhan lebih rapi**: episode baru disimpan sebagai
  `<Judul Anime> Episode <n>.<ext>`, misalnya `Shuiro no Kamen Episode 10.mkv`.
  File lama dengan pola `<episode>_<FORMAT>_<resolusi>` tetap terbaca, diputar,
  dan dikenali Smart Storage.
- **Poster konsisten untuk Samehadaku dan Kuramanime**: poster dari kartu
  pencarian, jadwal, dan halaman anime kini disimpan ke cache disk dan dipakai
  ulang saat Langganan, Unduhan, atau Koleksi meminta poster yang sama. Membuka
  layar itu tidak lagi mengunduh poster dari awal, termasuk setelah aplikasi
  ditutup.
- **Jadwal latar dipulihkan setelah reboot atau update aplikasi**: penerima
  boot mendaftarkan ulang cek otomatis, Smart Storage, dan pemeriksaan rilis,
  lalu menjalankan cek yang sudah lewat jadwalnya.
- **Unduhan yang terputus karena aplikasi dimatikan sistem otomatis lanjut**:
  unduhan yang masih berjalan saat proses dibunuh dimasukkan kembali ke antrean
  (bukan dijeda) dan layanan unduhan dinyalakan saat aplikasi dibuka atau
  perangkat menyala kembali. Unduhan yang dijeda sendiri oleh pengguna tetap
  dijeda.

## Rilis 2.7.71

- **Smart Storage menghapus tepat saat masa tenggang habis**: jadwal pembersihan
  kini mengikuti tenggat episode terdekat, bukan menunggu putaran 24 jam.
  Menyalakan ulang sakelar tidak lagi menjadi cara satu-satunya agar file lama
  ikut terhapus, dan jadwal harian tetap dipakai sebagai jaring pengaman.
- **Tarik ke bawah di Unduhan benar-benar memuat ulang**: riwayat dan poster
  dibaca ulang, indikator ditahan sebentar, lalu hasilnya dilaporkan lewat pesan
  singkat. Sebelumnya gestur ini hanya berputar sekejap tanpa perubahan.
- **Tarik ke bawah di Langganan menjalankan cek episode baru**: indikator tetap
  tampil sampai pemeriksaan selesai, dan hasil atau kegagalannya ikut muncul.
- **Cek latar menunggu, bukan menyerah, saat pemeriksaan lain berjalan**: jika
  cek otomatis latar sedang berjalan, tarik ke bawah menunggu hingga 60 detik
  lalu melanjutkan pemeriksaan sendiri, bukan langsung menampilkan pesan
  “Pemeriksaan lain sedang berjalan”.
- **Cek latar tidak lagi menganggap semua kegagalan sebagai sukses**: bila
  seluruh anime gagal diperiksa (misalnya mirror mati), jeda setelah kegagalan
  tetap berlaku sehingga aplikasi tidak meminta ulang ke host yang sama terus
  menerus.

## Rilis 2.7.72

- **Episode yang sudah dihapus tidak kembali muncul di Koleksi**: pemindaian
  Koleksi kini memastikan file benar-benar masih ada sebelum menampilkan
  barisnya. Indeks media Android bisa menyimpan catatan file yang sudah dihapus
  Smart Storage, dan catatan itu membuat nama episode muncul lagi. Baris yang
  hanya bermasalah izin tetap ditampilkan, jadi episode asli tidak hilang dari
  daftar.
- **Koleksi memindai ulang saat penghapusan terjadi di latar**: bila daftar
  sedang terbuka dan Smart Storage menghapus satu episode, daftar langsung
  diperbarui tanpa perlu tarik ke bawah.

## Rilis 2.7.73

- **Langganan berhenti sendiri saat anime tamat**: isi jumlah episode anime di
  menu langganan (⋮ › Atur total episode). Setelah semua episode terunduh dan
  episode yang sudah ditonton dibersihkan Smart Storage, langganan otomatis
  berhenti tanpa perlu dihentikan satu per satu. Bisa dimatikan lewat
  Pengaturan › Smart Storage.
- **Folder anime ikut terhapus setelah episode terakhir dibersihkan**: Smart
  Storage tidak lagi meninggalkan folder kosong di penyimpanan.
- **Riwayat unduhan bisa dibersihkan lebih cepat**: pilihan auto hapus kini 1,
  3, 7, 14, atau 30 hari, dan ada saklar baru yang langsung menghapus baris
  riwayat begitu unduhan selesai. File unduhan tetap tersimpan.

## Rilis 2.7.75

- **Gaya subtitle bisa diatur**: di panel Subtitle pemutar ada pilihan huruf
  (Jakarta, Atkinson, Fredoka), lima warna teks, garis tepi hitam, dan latar
  gelap. Pilihan disimpan dan dipakai lagi di episode berikutnya, termasuk saat
  video diperkecil (Picture-in-Picture).
- **Kata “SaKura” punya huruf sendiri**: beranda, layar pembuka, dan Tentang
  memakai font Fredoka, terpisah dari huruf teks aplikasi.
- **Menu cast dihapus**: panduan “Cast & mirror layar” di pemutar dihilangkan agar
  menu lebih ringkas. Pemutaran video tidak berubah.

## Rilis 2.7.76

- **Lebih hemat RAM**: cache poster kini dibatasi dan poster dimuat dalam ukuran
  ringkas, sehingga memori tidak terus membesar setelah menjelajah banyak judul.
- **Lebih hemat baterai**: pengecekan pembaruan yang gagal saat offline tidak lagi
  diulang setiap kali aplikasi dibuka, jadwal Smart Storage tidak didaftarkan
  ulang tanpa perubahan, dan tampilan pemutar berhenti memperbarui posisi saat
  video dijeda di latar belakang.
- **Log aplikasi lebih ringan**: jumlah dan ukuran log dibatasi serta penulisan
  file berjalan di latar, sementara catatan crash tetap tersimpan.

## Rilis 2.7.77

- **Tautan unduhan Kuramanime kembali terbaca**: aplikasi mengikuti alur token
  dan cookie situs yang baru, jadi episode seperti Shuiro no Kamen kembali bisa
  diunduh dan diputar.
- **Episode lama di detail Kuramanime bisa dibuka**: episode 1–2 dan episode
  lain yang lebih lama kini termuat saat daftar digulir ke bawah.
- **Lanjut Nonton tidak macet saat file dihapus Smart Storage**: episode yang
  sudah dihapus otomatis dilewati dan pemutar langsung membuka episode
  berikutnya yang masih tersedia.
- **Notifikasi Smart Storage masuk ke lonceng beranda**: hasil pembersihan dan
  file yang perlu perhatian kini juga muncul di pusat notifikasi aplikasi.
- **Streaming punya daftar episode**: pemutar memuat seluruh episode serial,
  sehingga tombol sebelumnya/berikutnya dan panel Episode bisa dipakai tanpa
  kembali ke detail anime.
- **Pengingat Saweria lebih jelas**: kata-kata diperbarui dan tombol aksinya
  kini berlabel “Support”.

## Rilis 2.7.78

- **Panel playlist streaming menampilkan episode**: tombol episode di pemutar
  streaming kini membuka daftar episode, bukan menu server. Bila daftar episode
  belum tersedia, muncul keterangan yang jelas.
- **Token dan domain Kuramanime mengikuti situs**: aplikasi mencari alamat aktif
  situs lalu memakai token serta alamat tersebut untuk unduhan dan streaming,
  sehingga perubahan domain di situs tidak langsung memutus tautan episode.
- **Logo di halaman Tentang tidak berkedip**: lambang brand kini tampil diam.
- **Tombol langganan sejajar**: “Cek episode” dan “Hapus semua” sekarang berada
  dalam satu baris di bagian atas layar Langganan.

## Rilis 2.7.79

- **Lanjut Nonton satu kartu per judul**: beranda kini menampilkan episode
  terbaru dari tiap anime, diurutkan dari yang terakhir ditonton, dan
  menampilkan nama episode dengan jelas.
- **Halaman Lanjut Nonton sendiri**: semua judul yang belum selesai bisa dibuka
  dari beranda, lengkap dengan posisi menit terakhir ditonton.
- **Tombol episode berikutnya**: dari halaman Lanjut Nonton, episode selanjutnya
  bisa langsung diputar atau diunduh tanpa kembali ke detail anime.
- **Backup dan pemulihan data**: di Pengaturan ada pilihan untuk mengekspor
  pengaturan, riwayat tontonan, dan langganan ke satu file, lalu memulihkannya
  di perangkat lain. File video dan izin folder tidak ikut dipindahkan.
- **Notifikasi episode baru langsung memutar streaming**: saat notifikasi
  episode baru diketuk, pemutar streaming episode tersebut langsung terbuka.
- **Rilis hari ini di beranda**: anime yang rilis hari ini ditampilkan sesuai
  jadwal situs, tanpa memuat ulang halaman situs setiap kali beranda dibuka.

## Rilis 2.7.80

- **Kartu Lanjut Nonton lebih ringkas**: ukuran kartu di beranda diperkecil dan
  posisi menit serta persentase tampil dalam satu baris.
- **Judul Lanjut Nonton lebih rapi**: nama dari folder unduhan diubah menjadi
  judul yang enak dibaca, tanpa tanda hubung, dengan huruf besar yang benar.
- **Kartu Rilis hari ini seragam**: semua kartu jadwal kini punya ukuran sama
  sehingga barisnya terlihat rapi.
- **Anime berhenti langganan tidak muncul lagi**: saat langganan dihapus, judul
  tersebut langsung hilang dari Lanjut Nonton. File video tidak ikut dihapus.
- **Rilis hari ini dari dua sumber**: jadwal kini digabung dari Samehadaku dan
  Kuramanime, dan judul yang sama hanya tampil sekali.

## Rilis 2.7.81

- **Build ulang 2.7.80**: isi dan perilaku aplikasi sama dengan 2.7.80. Versi
  ini dibangun ulang agar Google Play Protect memeriksa APK baru.

## Rilis 2.7.82

- **Kembali ke perilaku 2.7.79**: perubahan Beranda rilis 2.7.80 dibatalkan
  sementara untuk memastikan peringatan Google Play Protect bukan berasal dari
  perubahan tersebut.

## Rilis 2.7.83

- **Beranda dan Lanjut Nonton lebih rapi**: kartu lebih ringkas, judul anime
  tampil lebih mudah dibaca, dan Rilis hari ini menggabungkan Samehadaku serta
  Kuramanime tanpa menampilkan judul yang sama dua kali.
- **Navigasi bawah tetap lima menu** dengan tampilan compact. Daftar penuh
  Lanjut Nonton bisa dibuka lewat Lihat Semua di Beranda.
- **Daftar anime dan Langganan lebih jelas**: katalog menunjukkan jumlah anime
  yang tampil, sementara halaman Langganan kosong menyediakan aksi tambah dan
  impor yang lebih ringkas.
- **Rating tampil pada jadwal Kuramanime** bersama info rilis; data diambil saat
  baris jadwal terlihat.
- **Pembaruan aplikasi dibuka dari halaman rilis GitHub** dan pemasangannya
  dilanjutkan oleh Android.

## Rilis 2.7.84

- **Metadata langganan lebih akurat**: jumlah episode, status tamat, dan jumlah
  episode tersedia dibaca dari halaman situs (termasuk tampilan baru Samehadaku)
  atau AniList bila judul season cocok. Kartu Langganan kini menampilkan
  informasi seperti `Ep 11/25 • 11 tersedia`.
- **Auto-berhenti langganan lebih konsisten**: langganan anime tamat berhenti
  otomatis setelah semua episode tercatat diunduh dan file tersisa sudah
  dibersihkan, juga saat Smart Storage dimatikan. Kegagalan memindai penyimpanan
  tidak lagi dianggap sebagai folder kosong.
- **Lanjut Nonton dibatasi 30 hari**: riwayat lama atau episode yang sudah selesai
  disembunyikan otomatis dari daftar, sementara posisi tontonan tetap tersimpan.
  Hapus riwayat tidak menghapus file video.
- **Cek episode tidak mengulang unduhan**: episode yang sudah tercatat diunduh
  dilewati meskipun nomornya tidak berurutan.
- **Tampilan menu lebih ringkas**: jarak dan padding kartu di Langganan, Lanjut
  Nonton, Kalender Rilis, dan layar daftar lain dirapikan.

## Rilis 2.7.85

- **Lanjut Nonton tidak macet saat episode sudah dihapus**: bila file yang
  tersimpan sudah hilang, mengetuk kartu akan memutar episode berikutnya di
  folder yang sama. Jika tidak ada episode lanjutan, entrinya dihapus dari
  Lanjut Nonton; file video tidak disentuh.
- **Riwayat basi bersih otomatis**: saat Beranda atau halaman Lanjut Nonton
  dibuka, entri yang filenya sudah tidak ada dan tidak punya episode lanjutan
  langsung hilang tanpa perlu diketuk. Pembersihan hanya berjalan bila
  pemindaian penyimpanan berhasil lengkap.
- **Smart Storage lebih akurat**: episode tidak lagi ditandai tonton terlalu
  cepat, dan menghapus file atau folder ikut membersihkan posisi serta riwayat
  Lanjut Nontonnya.

## Rilis 2.7.86

- **Unduhan bisa dilanjutkan tanpa mengulang dari nol**: menjeda unduhan atau
  saat koneksi putus menyimpan kemajuan file sementara, sehingga hanya sisa
  bagian yang diunduh ulang. Mode turbo aktif secara bawaan.
- **Unduhan tidak lagi tercatat selesai padahal belum lengkap**: kemajuan
  tiap bagian turbo dicatat terpisah, dan file sementara dari server berbeda
  atau versi lama tidak dipakai lagi.
- **Video lama lebih aman saat mengunduh ulang**: file baru ditulis dan
  diperiksa lebih dulu, video lama baru diganti setelah file baru benar-benar
  tersimpan.
- **Antrean unduhan lebih rapi**: episode yang sama tidak masuk dua kali,
  unduhan paralel tidak saling menimpa, jeda saat koneksi macet lebih cepat
  bereaksi, dan file sementara unduhan yang dibatalkan ikut dibersihkan.
- **Unduhan latar belakang lebih andal**: layanan unduhan menangani batas waktu
  sistem di Android 15+ dan unduhan bisa dilanjutkan setelah perangkat
  dinyalakan ulang melalui notifikasi.
- **Tautan streaming lebih aman**: tautan non-web di pemutar streaming tidak
  lagi membuka aplikasi lain.
- **Episode spesial desimal**: episode seperti `12.5` dikenali terpisah dan
  tidak lagi dianggap episode `12`, sementara riwayat, antrean, dan langganan
  lama tetap terbaca.

## Rilis 2.7.87

- **Unduhan latar lebih tahan putus**: layanan unduhan menahan proses dan Wi-Fi
  tetap hidup selama ada unduhan aktif, lalu melepasnya saat dijeda atau selesai.
- **File sementara aman dari pembersihan cache**: file `.part` disimpan di folder
  aplikasi, bukan folder cache, dan unduhan yang dijeda tidak kehilangan
  kemajuannya. File `.part` lama di folder cache dipindahkan otomatis.
- **Cek ruang sebelum mengunduh**: aplikasi menolak memulai unduhan bila ruang
  kosong kurang dari kebutuhan (sekitar dua kali ukuran video) dan menyimpan
  file sementara agar bisa dilanjutkan nanti.
- **File sementara tidak lagi hilang saat penyimpanan gagal**: percobaan ulang
  cukup menyalin file yang sudah diunduh.
- **Layanan berhenti dengan aman**: perintah berhenti memakai `stopSelf(startId)`
  sehingga perintah unduhan baru tidak ikut terhenti.

## Rilis 2.7.88

- Cookie sesi situs kini dikirim bersama cookie verifikasi Cloudflare agar keduanya tetap tersedia saat membuka halaman.
- Saat koneksi terputus, unduhan menunggu jaringan dan bisa lanjut otomatis setelah koneksi kembali.
- Di Pengaturan, unduhan bisa dibatasi ke jaringan tanpa kuota (biasanya Wi-Fi). Untuk jaringan berkuota, tersedia jadwal malam pukul 00.00–06.00 atau 01.00–06.00.
- Pemutar menampilkan tombol untuk melewati opening dan ending saat penanda waktunya tersedia untuk episode yang ditonton.
- Akun AniList bisa dihubungkan dari Pengaturan. Setelah episode selesai ditonton di pemutar SaKura, progres dikirim saat ada jaringan jika season cocok dan nomor episode bulat. Progres yang lebih tinggi di AniList tetap tersimpan.
- Backup mingguan bisa diaktifkan untuk menyimpan pengaturan, riwayat tonton, dan langganan ke file JSON baru di folder pilihan. File ini bisa dibuka lewat tombol **Pulihkan**.

## Rilis 2.7.89

- Proses login AniList diperbaiki: aplikasi memakai alamat kembali yang terdaftar, dan hanya menerima hasil login sesaat setelah tombol **Hubungkan AniList** ditekan.
- Membuka ulang aplikasi dari daftar aplikasi terbaru tidak lagi memproses tautan login lama.
- Layanan unduhan kini membatasi lamanya perangkat ditahan tetap terjaga (maksimal 24 jam) sebagai pengaman baterai.

## Rilis 2.7.90

- Koleksi di Android 14 ke atas kini menangani pilihan **video tertentu**: ada keterangan dan tombol **Ubah izin video**, serta dialog izin tidak dibuka otomatis selama sebagian video sudah diizinkan.
- Pustaka pendukung diperbarui, antara lain Compose, Navigation, WorkManager, DataStore, dan Jsoup.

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

## Lisensi font

Tiga font disertakan di `app/src/main/res/font/`, semuanya di bawah SIL Open Font
License:

- `plus_jakarta_sans.ttf` — teks aplikasi. Lisensi: `licenses/PlusJakartaSans-OFL.txt`.
- `atkinson_hyperlegible.ttf` dan `atkinson_hyperlegible_bold.ttf` — pilihan huruf
  subtitle yang paling mudah dibaca. Lisensi: `licenses/AtkinsonHyperlegible-OFL.txt`.
- `brand_display.ttf` (Fredoka) — kata “SaKura” di beranda dan layar pembuka, serta
  pilihan huruf subtitle. Lisensi: `licenses/Fredoka-OFL.txt`.

## Catatan

Aplikasi ini hanya untuk penggunaan pribadi. Aplikasi tidak meng-host konten apa pun;
hormati hak cipta pemilik konten.
