# Dulpansr Drive

Android app berbasis Kotlin/Jetpack Compose yang menyajikan storage Android
yang dipilih sebagai WebDAV dan file manager web, dengan autentikasi
yang memvalidasi `PASSWORD` dan `PIN` dari Dulpansr Environment Vault Gateway.

## Status dan kompatibilitas API

Endpoint gateway aktual adalah `GET /v1/{id-slug}`. Consumer key harus dikirim
sebagai header `x-env-vault-key`; respons sukses berbentuk:

```json
{
  "env": {
    "PASSWORD": "...",
    "PIN": "...",
    "CLOUDFLARE_TUNNEL_TOKEN": "..."
  },
  "domainConfig": { "appOrigin": "https://dulpansr.co" },
  "projectStatus": { "status": "active", "active": true }
}
```

`.env.example` hanya berisi `ENV_VAULT_URL` dan `ENV_VAULT_KEY`.
`ENV_VAULT_KEY` adalah key consumer untuk project, bukan
`GATEWAY_INTERNAL_SECRET`. `CLOUDFLARE_TUNNEL_TOKEN` harus disimpan sebagai
environment value pada proyek dashboard `sdcard-clouds` dan tidak dimasukkan
ke konfigurasi lokal. Settings aplikasi hanya mengedit URL dan consumer key.

## Build

1. Pasang JDK 17 dan Android SDK (platform 35, build-tools 35.0.0).
2. Salin `.env.example` sebagai `.env` lokal bila ingin memasukkan endpoint dan
   consumer key saat build, atau isi keduanya di Settings aplikasi. Jangan
   masukkan `PASSWORD`, `PIN`, atau token tunnel ke source atau file `.env`.
3. Build APK dengan `.\gradlew.bat :app:assembleDebug` dari `android-app`.
   Gradle otomatis menyinkronkan `web-ui/` ke assets APK.
4. APK menyertakan `cloudflared` Android ARM64 dari source resmi Cloudflare
   tag `2026.11.2` pada `app\src\main\jniLibs\arm64-v8a\libcloudflared.so`.
   Binary dibangun dengan Android NDK dan `CGO_ENABLED=1`, lalu dijalankan
   dengan `GODEBUG=netdns=cgo` agar resolusi hostname memakai resolver Android
   (build Go tanpa CGO dapat mencoba DNS stub `::1:53` yang tidak mendengarkan
   di perangkat). Binary dipaketkan sebagai native library agar Android dapat
   mengeksekusinya dari direktori native aplikasi. Lisensi upstream ada di
   `app\src\main\assets\licenses\cloudflared-APACHE-2.0.txt`. Jangan ganti
   dengan binary Linux ARM64 biasa; binary tersebut belum tentu kompatibel
   dengan Android.
5. Install APK, pilih volume dan berikan All Files Access, atau pilih folder
   dengan SAF sebagai fallback. Pada Android 11+, volume USB/SD yang terpasang
   akan terdeteksi otomatis pada Pengaturan → Izin & Notifikasi; pada versi
   lebih lama pilih folder media melalui SAF. Berikan izin notifikasi dan
   mulai server. Aplikasi perlu tetap diizinkan berjalan oleh pengaturan baterai vendor.

`ENV_VAULT_URL` perlu berupa endpoint lengkap, misalnya
`https://api.dulpansr.co/v1/slug-project-anda`. URL perlu HTTPS di luar
localhost. `ENV_VAULT_KEY` diteruskan ke gateway melalui `x-env-vault-key`.
Environment `PASSWORD`, `PIN`, dan `CLOUDFLARE_TUNNEL_TOKEN` dibaca dari
dashboard lewat gateway dan disimpan hanya sebagai ciphertext sementara di RAM
dengan TTL empat menit; tombol sinkronisasi menghapus cache dan mengambil ulang.

## Aplikasi Dulpansr Drive

Beranda menampilkan status server dan tunnel. Menu bawah membuka Beranda,
Apps, dan Pengaturan. Halaman Apps menata Port Akses (dropdown), Google Drive,
APK Extractor, Penggunaan Data, Panduan, Changelog, lalu Bagikan Aplikasi.
Navigasi bawah disembunyikan pada halaman internal Apps agar ruang konten lebih
luas, dan tetap tersedia di menu Apps yang memuat Port Akses. Google Drive saat
ini ditampilkan nonaktif sampai konfigurasi OAuth Google tersedia. Changelog
didasarkan pada tag rilis GitHub v0.1.0 dan v0.1.1, serta versi pengembangan
v0.1.2 dengan tanggal pembaruan terakhir. Tombol kembali perangkat menavigasi antarhalaman; keluar
dari aplikasi meminta konfirmasi dan menawarkan penghentian server. Port Akses menampilkan alamat lokal
`http://localhost:8080` (hanya untuk perangkat yang menjalankan server) dan
alamat publik. Website/WebDAV dibuka dalam browser aplikasi. Penggunaan Data
merangkum statistik Wi-Fi dan seluler berdasarkan hari ini, 7 hari terakhir,
atau bulan ini, termasuk trafik latar belakang yang tercatat untuk UID aplikasi.
Pengaturan menyediakan ekspor/pemulihan konfigurasi
tanpa menyertakan rahasia, serta pilihan izin penyimpanan dan notifikasi melalui
panel bawah. Tema tetap dapat diubah dari tombol pada header aplikasi.

Bagikan Aplikasi menyediakan tautan rilis GitHub atau membagikan file APK versi
yang sedang terpasang.

APK Extractor menampilkan aplikasi pengguna yang terpasang, lalu menyediakan
aksi ekspor base APK, membuka info aplikasi Android, menyimpan ikon PNG, dan
membagikan APK. Aplikasi split dapat memerlukan APK tambahan untuk dipasang
kembali; fitur Extract saat ini hanya mengekspor base APK. Izin visibilitas
paket digunakan untuk menampilkan daftar aplikasi dan perlu ditinjau kembali
jika aplikasi didistribusikan melalui Google Play.

URL default:

- Website: `https://drive.dulpansr.co/`
- WebDAV: `https://drive.dulpansr.co/dav/`
- Website lokal: `http://127.0.0.1:8080`
- WebDAV lokal: `http://127.0.0.1:8080/dav/`
- Status JSON Vault: `https://api.dulpansr.co/v1/personal-clouds-sdcard-mini`

Jangan generate ulang consumer key yang masih berfungsi. Setelah key dan URL
dimasukkan di Pengaturan, tekan **Simpan** lalu **Sync Env Sekarang**. Status
JSON yang sudah terkonfirmasi berisi `status: "active"`, `active: true`, dan
`confirmed: true`. `CLOUDFLARE_TUNNEL_TOKEN` diambil otomatis dari Vault dan
tidak dimasukkan ke kolom consumer key. Pastikan Vault project berisi
`PASSWORD`, `PIN`, dan `CLOUDFLARE_TUNNEL_TOKEN` dengan nama environment yang
tepat.

### Cadangan dan pemulihan setelah instal ulang

Di Pengaturan, pilih **Ekspor** pada bagian Cadangan & Pemulihan dan simpan
`Dulpansr-Drive-settings.json` ke SD card atau lokasi lain yang tidak ikut
dihapus saat aplikasi di-uninstall. Setelah memasang ulang, pilih **Pulihkan**
dan buka file tersebut. Cadangan memuat tema, URL Vault, dan pilihan volume;
cadangan tidak berisi `ENV_VAULT_KEY`, izin folder SAF, maupun file pribadi.
Masukkan kembali consumer key dan berikan lagi izin penyimpanan/notifikasi.
Pemulihan tidak menyalakan server otomatis.

Potongan upload sementara berada di cache privat aplikasi pada
`cache/dulpansr-drive/uploads`; Android dapat menghapusnya saat uninstall atau
saat ruang penyimpanan dibutuhkan. Cache tersebut bukan mekanisme pemulihan.
File pengguna tetap berada pada volume/folder penyimpanan yang dipilih, terpisah
dari cache aplikasi.

## Mengakses file

- Web UI: buka domain tunnel di browser lalu masukkan Password dan PIN.
  Sesi browser disimpan dalam cookie HttpOnly selama 30 hari atau sampai Anda
  logout; sesi di memori server berakhir bila proses aplikasi dihentikan.
- Pilihan yang hanya berisi file bisa diunduh sebagai file terpisah atau ZIP.
  Jika ada folder terpilih, unduhan hanya tersedia sebagai ZIP. ZIP dialirkan
  langsung ke browser tanpa membuat arsip sementara di perangkat; file yang
  diunduh tetap memakai ruang penyimpanan tujuan browser.
- Aksi file/folder tersedia di menu titik tiga pada item. Breadcrumb berada di
  atas kontrol pencarian, pemilihan, dan mode tampilan; path panjang dapat
  digeser tanpa scrollbar yang terlihat. Header aktivitas menampilkan log
  terbaru server dan hanya dapat diakses setelah login.
- Panduan penggunaan tersedia pada halaman web `/docs` dan di
  [docs.md](./docs.md).
- WebDAV: `https://drive.dulpansr.co/dav/`. Pada WebDAV Basic Auth,
  username boleh berupa nama pengguna apa pun dan password berbentuk
  `PASSWORD#PIN`.
- Semua request file dan DAV divalidasi terhadap key aktif; API mengembalikan
  pesan error eksplisit ketika gateway tidak tersedia atau key salah.

Chunk upload memecah file browser menjadi request 8 MiB, di bawah limit
request Cloudflare Free 100 MB. Aplikasi tidak menetapkan batas waktu upload
di browser atau endpoint Android; durasi tetap dapat dipengaruhi jaringan,
perangkat, dan timeout dari proxy/tunnel. Aplikasi tidak membatasi satu file hingga
100 GB; batas internal saat ini adalah 1.000.000 chunk (sekitar 30,52 TiB
secara teoretis pada batas server 32 MiB per chunk; UI saat ini mengirim
potongan 8 MiB). Ini bukan jaminan kapasitas: ruang penyimpanan, kuota dan
batas waktu tunnel/proxy, koneksi, serta kemampuan perangkat tetap berlaku.
Saat memakai folder SAF, file sementara memakai cache privat aplikasi sehingga
perlu ruang cache tambahan kira-kira sebesar file yang sedang diunggah; akses
volume langsung menghindari penampungan tambahan tersebut. Kecepatan nyata
tetap bergantung pada jalur internet, perangkat, dan media penyimpanan.

## Batasan MVP

- Server berjalan di perangkat Android pada port 8080. Konfigurasi hostname,
  DNS, tunnel dan policy Cloudflare tetap perlu disiapkan terpisah.
- Akses storage memakai volume Android yang terdeteksi saat All Files Access
  aktif, dengan SAF tree URI sebagai fallback. Izin All Files Access dibatasi
  oleh kebijakan Google Play; SAF biasanya lebih sesuai untuk distribusi toko.
- HTTP pada port lokal tidak dienkripsi. Gunakan domain Cloudflare Tunnel
  dengan HTTPS untuk akses jarak jauh dan jangan teruskan port 8080 langsung
  ke Internet.
- WebDAV mencakup operasi file dasar, byte ranges, dan metadata kuota dari
  volume Android yang dipilih. Jika Windows masih menampilkan kapasitas lama,
  putuskan lalu sambungkan kembali network drive agar metadata diperbarui.
- Endpoint `/dav/` memakai WebDAV. Fitur “Connect to Server” bawaan iOS Files
  memakai SMB; gunakan aplikasi atau provider iOS yang mendukung WebDAV.
- Aplikasi memakai foreground service tipe `specialUse` untuk service
  personal cloud always-on. Distribusi melalui Play Store perlu mengikuti
  kebijakan deklarasi foreground service khusus.
- Aplikasi menyediakan receiver boot best-effort. Android/OEM dapat menunda
  atau melarang auto-start; periksa pembatasan baterai dan mulai ulang manual
  jika diperlukan. Jika proses konektor Cloudflare keluar, aplikasi mencoba
  menjalankannya kembali dengan jeda bertahap; hal ini tidak dapat mencegah
  Android atau OEM menghentikan service.
- Jaga tunnel token dan consumer key seperti password. Rotasi keduanya bila
  pernah terekspos.
