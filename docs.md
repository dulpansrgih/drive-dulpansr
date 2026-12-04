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
2. Pilih volume atau folder tujuan dan berikan izin penyimpanan.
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

## Upload dan kapasitas

Upload web dikirim dalam potongan 32 MiB. Ini membantu menghadapi batas ukuran
request pada sebagian proxy, tetapi tidak menjamin ukuran atau kecepatan tanpa
batas. Kapasitas nyata dipengaruhi ruang penyimpanan, koneksi, perangkat,
media penyimpanan, dan aturan proxy/tunnel.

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
Build `0.1.1` yang diterbitkan saat ini merupakan APK debug untuk pengujian,
bukan paket produksi atau Play Store.
