# Roadmap Kumbau

Roadmap ini menunjukkan arah pengembangan, bukan janji tanggal rilis. Status hanya berubah setelah pekerjaan dan pengujiannya dapat dibuktikan.

## Fokus saat ini

### 1. Stabilitas DNS Defense
- [ ] Uji resolusi domain yang diizinkan dan diblokir.
- [ ] Uji fallback ketika resolver upstream tidak merespons.
- [ ] Uji Wi-Fi, data seluler, perpindahan jaringan, dan mode hemat baterai.
- [ ] Dokumentasikan batasan IPv4/IPv6 dan perilaku DNS aplikasi.

### 2. WireGuard
- [ ] Uji tunnel dengan server yang memiliki forwarding, NAT, dan firewall benar.
- [ ] Uji konektivitas setelah reconnect dan perpindahan jaringan.
- [ ] Uji DNS, IPv4, dan IPv6 secara terpisah.
- [ ] Dokumentasikan pesan kesalahan yang membantu pengguna.

### 3. Ruang Clone (eksperimental)
- [ ] Uji inisialisasi BlackBox pada perangkat nyata.
- [ ] Uji impor satu APK, clone aplikasi, peluncuran, penghapusan, dan persistensi.
- [ ] Uji jaringan dan isolasi data aplikasi clone.
- [ ] Catat kompatibilitas per perangkat dan versi Android.
- [ ] Evaluasi dukungan split APK secara terpisah.
- [ ] Root guest tetap tidak tersedia sampai implementasi dan pengujian guest-side benar-benar ada.

### 4. Kualitas proyek
- [ ] Tambahkan unit test parser DNS dan pengelolaan daftar hosts.
- [ ] Tambahkan matriks perangkat yang diuji.
- [ ] Perbaiki aksesibilitas dan terjemahan.
- [ ] Tinjau dependency, lisensi, dan keamanan workflow CI.

## Cara ikut membantu

- Lihat [Issues](https://github.com/honysepele/kumbau/issues) untuk pekerjaan yang dapat diambil.
- Baca [CONTRIBUTING.md](../CONTRIBUTING.md) sebelum membuka Pull Request.
- Untuk masalah keamanan, ikuti [SECURITY.md](../SECURITY.md).

## Mengusulkan perubahan roadmap

Buka issue usulan fitur dan jelaskan masalah pengguna, solusi, risiko, serta cara menguji hasilnya. Prioritas ditentukan berdasarkan kebutuhan pengguna, dampak keamanan, dan bukti pengujian.
