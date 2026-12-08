# Panduan Dulpansr Drive

Dulpansr Drive menggunakan perangkat Android sebagai penyimpanan pribadi.
File tetap berada pada perangkat yang menjalankan server dan dapat dikelola
melalui browser atau klien WebDAV.

## Persyaratan

- Android 8.0 (API 26) atau lebih baru.
- Izin akses penyimpanan sesuai metode yang dipilih: All Files Access atau
  pemilih folder Android (SAF).
- Koneksi jaringan yang stabil. Akses melalui domain memerlukan HTTPS,
  DNS, dan tunnel yang sudah dikonfigurasi.

## Menyiapkan server

1. Pasang APK dan buka aplikasi.
2. Pilih volume atau folder tujuan dan berikan izin penyimpanan. Pada Android
   11+, volume USB/SD yang terpasang terdeteksi otomatis di Pengaturan → Izin &
   Notifikasi; pada Android lebih lama pilih folder media melalui SAF. Media
   yang dilepas akan ditandai tidak terhubung. Server harus dihentikan sebelum
   lokasi penyimpanan diganti.
3. Jika memakai Environment Vault, isi URL dan consumer key di Pengaturan,
   simpan, lalu sinkronkan environment. Jangan membagikan consumer key,
   Password, PIN, atau token tunnel.
4. Mulai server dan pastikan statusnya aktif. Jika Android menghentikan server
   di latar belakang, izinkan notifikasi dan periksa optimasi baterai vendor.

## Mengakses file

- Browser pada perangkat server: `http://127.0.0.1:8080`
- Browser melalui domain: `https://drive.dulpansr.co/`
- Panduan web: `https://drive.dulpansr.co/docs`
- WebDAV melalui domain: `https://drive.dulpansr.co/dav/`
- WebDAV lokal: `http://127.0.0.1:8080/dav/`

Masuk ke web dengan Password dan PIN yang dikonfigurasi. Untuk WebDAV Basic
Auth, username boleh diisi nama apa pun dan password memakai format
`PASSWORD#PIN`.

Di web, menu titik tiga pada file/folder menyediakan aksi item. Pilihan massal
menyediakan unduh file terpisah jika hanya file yang dipilih; jika ada folder,
unduhan dilakukan sebagai ZIP.

## Menu Apps dan APK Extractor

Menu bawah **Apps** berisi Port Akses (dropdown), Google Drive, APK Extractor,
Penggunaan Data, Panduan, Changelog, dan Bagikan Aplikasi. Google Drive ditampilkan nonaktif
sampai konfigurasi OAuth tersedia. Bagikan Aplikasi dapat membagikan tautan
rilis GitHub atau file APK versi yang sedang terpasang.

Saat halaman internal Apps dibuka, navigasi bawah disembunyikan agar konten
memakai ruang layar lebih luas. Navigasi bawah tetap tersedia pada menu utama
Apps yang menampilkan Port Akses. Changelog mengikuti tag GitHub v0.1.0 dan
v0.1.1, lalu menandai v0.1.2 sebagai versi pengembangan; tanggal rilis dan
pembaruan terakhir tampil di halaman.

Port Akses mengelompokkan dua alamat lokal dan dua alamat publik; FTP tetap
ditampilkan di bagian bawah. Website dan WebDAV terbuka di browser internal,
yang mendukung pemilihan file untuk unggah dan unduhan melalui notifikasi.

APK Extractor menampilkan aplikasi pengguna yang terpasang. Menu titik tiga
menyediakan ekspor base APK, info aplikasi Android, simpan ikon sebagai PNG,
dan berbagi APK. Beberapa aplikasi memakai split APK; ekspor base APK saja
mungkin tidak cukup untuk memasang ulang aplikasi tersebut.

Bagian Penyimpanan di atas halaman Apps menampilkan kapasitas media yang dipilih
di Pengaturan. Jika mode Semua memori dipilih, kartu dapat digeser untuk melihat
semua volume yang saat ini terpasang. Tombol kembali perangkat membawa pengguna
ke halaman sebelumnya; saat keluar dari aplikasi, dialog menawarkan penghentian
server agar tidak tertinggal berjalan di latar belakang.

Menu **Penggunaan Data** merangkum data diterima/dikirim melalui Wi-Fi dan
jaringan seluler untuk hari ini, 7 hari terakhir, atau bulan ini. Statistik
berasal dari Android untuk UID aplikasi, termasuk aktivitas latar belakang;
pembaruan dapat tertunda dan hasilnya tidak selalu sama dengan kuota operator.
Jika perangkat menolak query, halaman menyediakan pintasan ke Usage Access.

## Upload dan kapasitas

Upload web dikirim dalam potongan 8 MiB. Ini membantu menghadapi batas ukuran
request pada sebagian proxy, tetapi tidak menjamin ukuran atau kecepatan tanpa
batas. Kapasitas nyata dipengaruhi ruang penyimpanan, koneksi, perangkat,
media penyimpanan, dan aturan proxy/tunnel. Aplikasi tidak menetapkan timer
batas waktu upload; koneksi yang terputus atau batas dari proxy tetap dapat
menghentikan transfer.

Saat menggunakan SAF, upload dapat memerlukan ruang cache sementara tambahan.
Android juga dapat menghapus cache saat ruang perangkat menipis. Penghapusan
file bersifat permanen, jadi pastikan item yang dipilih sebelum mengonfirmasi.

## Keamanan dan pemecahan masalah

- Gunakan HTTPS untuk akses jarak jauh dan jangan teruskan port 8080 langsung
  ke internet.
- Jangan membagikan Password, PIN, consumer key, token tunnel, atau kredensial
  WebDAV. Keluar dari sesi browser bersama setelah selesai.
- Log aktivitas dapat berisi alamat sumber dan nama file; bagikan hanya jika
  diperlukan dan setelah ditinjau.
- Jika domain tidak terbuka, periksa status server, DNS, tunnel, dan koneksi
  internet perangkat.
- Jika upload gagal, periksa ruang kosong pada tujuan dan cache, lalu coba lagi
  dengan koneksi stabil.

## Unduh APK

Unduh versi terbaru melalui
[GitHub Releases](https://github.com/dulpansrgih/drive-dulpansr/releases/latest).
Source saat ini memakai versi `0.1.2`. APK debug `dulpansr.apk` hasil build
ditujukan untuk pengujian, bukan paket produksi atau Play Store.
