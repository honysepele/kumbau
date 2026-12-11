# Panduan Pengujian Kumbau

Panduan ini membantu kontributor melaporkan hasil pengujian yang dapat direproduksi. Hasil build CI tidak sama dengan hasil pengujian pada perangkat Android nyata.

## Informasi yang harus dicatat

- Model perangkat dan produsen.
- Versi Android dan patch keamanan bila diketahui.
- ABI perangkat (arm64-v8a, armeabi-v7a, atau x86_64).
- Versi Kumbau atau commit SHA.
- Jenis jaringan (Wi-Fi atau seluler); jangan mencatat SSID atau alamat IP pribadi.
- Langkah reproduksi, hasil yang diharapkan, hasil aktual, dan log yang sudah disanitasi.

## DNS Defense

1. Pastikan internet berfungsi sebelum mengaktifkan Kumbau.
2. Aktifkan DNS Defense dan setujui izin VPN Android.
3. Uji domain yang diketahui masuk daftar blokir dan domain normal.
4. Uji pencarian, aplikasi yang membutuhkan login, dan aplikasi yang memakai DNS.
5. Matikan lalu aktifkan kembali proteksi.
6. Beralih dari Wi-Fi ke data seluler, lalu ulangi pengujian.
7. Catat apakah DNS pulih ketika resolver upstream tidak tersedia.

DNS filtering tidak dapat memblokir semua iklan, khususnya iklan yang disajikan dari domain yang sama dengan konten.

## WireGuard

Gunakan server dan konfigurasi peer yang memang kamu miliki atau diizinkan untuk diuji.

1. Pastikan koneksi internet biasa berfungsi.
2. Impor konfigurasi .conf dan hubungkan.
3. Periksa status tunnel dan uji akses internet.
4. Uji DNS, IPv4, dan IPv6 sesuai kemampuan server.
5. Putuskan koneksi dan pastikan internet kembali ke jalur normal.
6. Ulangi setelah berpindah jaringan.

**Privasi:** jangan lampirkan konfigurasi WireGuard, PrivateKey, preshared key, token, alamat IP publik, atau log yang mengandung data sensitif.

## Ruang Clone (eksperimental)

1. Pastikan aplikasi host dapat dibuka normal.
2. Coba clone satu aplikasi yang tidak kritis.
3. Coba impor satu file APK yang legal dan tepercaya.
4. Buka aplikasi hasil clone, tutup, lalu buka kembali.
5. Uji penyimpanan data dan akses jaringan secara terpisah.
6. Hapus clone dan pastikan aplikasi host tetap utuh.
7. Catat crash atau pesan kesalahan.

Jangan gunakan aplikasi perbankan, aplikasi dengan data penting, atau aplikasi yang membutuhkan integritas perangkat sebagai satu-satunya dasar uji kompatibilitas. Dukungan split APK/APKS, Google services, DRM, anti-cheat, root guest, dan GameGuardian belum dijanjikan.

## Format laporan

Salin format berikut ke issue:

```text
Device:
Android version:
ABI:
Kumbau version / commit:
Feature tested:
Network:
Steps:
Expected:
Actual:
Result: PASS / FAIL / NOT TESTED
Logs (sanitized):
```

Gunakan NOT TESTED jika belum diuji. Jangan mengubahnya menjadi PASS hanya karena APK berhasil dikompilasi.
