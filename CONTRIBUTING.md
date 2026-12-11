# Berkontribusi ke Kumbau

Terima kasih sudah ingin membantu Kumbau. Kontribusi berupa laporan bug, dokumentasi, pengujian perangkat, desain, dan kode sama-sama dihargai.

## Mulai dari sini

1. Baca [README](README.md) untuk memahami fitur dan batasan yang benar-benar tersedia.
2. Periksa [Issues](https://github.com/honysepele/kumbau/issues) sebelum mulai mengerjakan perubahan.
3. Untuk perubahan besar atau perubahan arsitektur, buat issue atau diskusikan rencana terlebih dahulu agar pekerjaan tidak tumpang tindih.
4. Pilih issue yang belum ditugaskan. Jika ragu, tanyakan di issue sebelum mulai.

## Lingkungan pengembangan

- JDK 17
- Android SDK Platform 35 (sesuai `compileSdk` proyek)
- Android SDK Build Tools yang kompatibel dengan Android Gradle Plugin proyek
- Git dan koneksi internet untuk mengambil submodule serta dependensi Gradle

Clone repository beserta submodule:

```bash
git clone --recurse-submodules https://github.com/honysepele/kumbau.git
cd kumbau
```

Jika repository sudah terlanjur di-clone tanpa submodule:

```bash
git submodule update --init --recursive
```

Build debug:

```bash
./gradlew assembleDebug
```

APK debug dihasilkan di:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Alur Pull Request

1. Fork repository dan buat branch dari `main`, misalnya `fix/dns-timeout` atau `docs/setup-guide`.
2. Buat perubahan sekecil dan sefokus mungkin.
3. Jalankan `./gradlew assembleDebug` dan tes yang relevan.
4. Untuk perubahan UI atau perilaku Android, jelaskan perangkat dan versi Android yang digunakan. Bedakan hasil CI dari hasil pengujian perangkat nyata.
5. Perbarui dokumentasi jika perilaku, persyaratan, atau batasan berubah.
6. Buka Pull Request ke branch `main`, isi template PR, dan tautkan issue terkait.

## Standar kontribusi

- Ikuti gaya Kotlin dan struktur file yang sudah ada.
- Jangan menambahkan klaim fitur yang belum diuji.
- Jangan menyimpan credential, private key, token, file konfigurasi VPN, atau data pribadi di repository maupun log.
- Jangan mengubah perilaku DNS/VPN tanpa menjelaskan dampak privasi, keamanan, dan konektivitas.
- Jangan pernah meminta atau menggunakan root pada Android host sebagai jalan pintas untuk fitur guest.
- Perubahan pada `third_party/blackbox` harus mempertimbangkan lisensi upstream dan dicatat dengan jelas.
- Hindari commit hasil build, cache, dan file lokal.

## Area kontribusi yang dibutuhkan

- Pengujian DNS Defense dan WireGuard pada perangkat Android nyata.
- Pengujian clone BlackBox: instalasi APK, peluncuran, penyimpanan, jaringan, dan stabilitas.
- Dokumentasi kompatibilitas perangkat dan troubleshooting.
- Unit test untuk parser DNS dan pengelolaan daftar hosts.
- Perbaikan aksesibilitas, terjemahan, dan UI.
- Audit keamanan serta peninjauan lisensi dependency.

## Laporan bug yang baik

Sertakan:
- Model perangkat dan versi Android.
- Versi/commit Kumbau.
- Langkah untuk mengulang masalah.
- Hasil yang diharapkan dan hasil aktual.
- Log yang relevan setelah menghapus token, alamat pribadi, private key, dan data sensitif.

Terima kasih telah membantu menjadikan Kumbau lebih baik!
