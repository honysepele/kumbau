<!-- KUMBAU README -->

<div align="center">

  <img src="play_store_icon_512.png" alt="Logo Kumbau" width="164" />

  <h1>KUMBAU</h1>
  <p><strong>Android DNS Protection</strong></p>
  <p>Internet lebih bersih. Privasi lebih terjaga.</p>

  <p>
    <a href="https://github.com/honysepele/kumbau/actions/workflows/build.yml">
      <img src="https://github.com/honysepele/kumbau/actions/workflows/build.yml/badge.svg" alt="Android Build" />
    </a>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Platform Android" />
    <img src="https://img.shields.io/badge/Root-Not%20Required-7C5CFC" alt="No root required" />
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  </p>

  <p>
    <a href="#fitur-utama">Fitur</a> ·
    <a href="#cara-kerja">Cara kerja</a> ·
    <a href="#wireguard-vpn">WireGuard VPN</a> ·
    <a href="#download-apk">Download APK</a> ·
    <a href="#build-dari-source">Build</a>
  </p>

</div>

---

## Tentang Kumbau

**Kumbau** adalah aplikasi Android pemblokir iklan, pelacak, dan domain berbahaya
yang menggunakan pendekatan **DNS-only VPN**. Aplikasi bekerja tanpa akses root
dan tidak mengubah file sistem `/etc/hosts`.

Hanya permintaan DNS yang diarahkan ke tunnel lokal Kumbau. Trafik aplikasi lainnya
tetap menggunakan jalur jaringan normal perangkat.

> **by hoynsepele — Hybrid Yaksa Network**

## Ruang Clone & eksperimen virtual

Tab **Clone aplikasi** menggunakan integrasi BlackBox untuk membuat ruang aplikasi terpisah (user virtual internal). Pengguna dapat memilih aplikasi yang sudah terpasang di perangkat, mengimpor satu file APK, melihat aplikasi hasil clone, dan mencoba menjalankannya di ruang tersebut.

**Status: eksperimental.** Build CI hanya membuktikan kompilasi APK, bukan kompatibilitas runtime pada semua perangkat. Pengujian instalasi, peluncuran, persistensi, jaringan, dan kompatibilitas aplikasi masih perlu dilakukan pada perangkat nyata. Paket split seperti `.apks` belum dijanjikan didukung.

Root guest `su`, Magisk/SuperSU, dan GameGuardian **belum tersedia atau terverifikasi**. Kumbau tidak meminta root pada Android host. Jangan menganggap indikator UI atau virtual user sebagai bukti akses root. Lihat [rencana dan batasan mesin virtual](docs/VIRTUAL_ENGINE_PLAN.md).

Kode pemeriksaan runtime QEMU juga ada sebagai eksperimen terpisah; itu belum berarti Android guest QEMU sudah dapat boot.

## Fitur utama

| Fitur | Keterangan |
|:--|:--|
| 🛡️ Proteksi DNS | Memblokir resolusi domain yang masuk daftar blokir. |
| 🚫 Blokir iklan & tracker | Menggunakan daftar hosts yang dapat diperbarui dan ditambah dari UI. |
| ⚠️ Daftar malware | Sumber URLhaus dipisahkan dari daftar iklan dan pelacak. |
| 📊 Statistik | Menampilkan status proteksi dan statistik pemblokiran. |
| 🧾 Log aktivitas | Mencatat aktivitas TRACKER dan MALWARE, hingga 1.000 baris terbaru. |
| 🌙 Dark glass UI | Antarmuka Jetpack Compose dengan panel translucent dan garis tipis. |
| 🔓 Tanpa root | Memanfaatkan Android `VpnService`, tanpa modifikasi sistem. |
| 🌐 WireGuard VPN | Engine resmi WireGuard Android, impor konfigurasi `.conf`, dan log uji koneksi. |
| 🔀 Mode VPN terpisah | DNS Defense dan WireGuard bisa dipilih bergantian; tidak berjalan bersamaan. |

## Tampilan & navigasi

Antarmuka menggunakan tema gelap bergaya glass dengan empat bagian utama:

- **Beranda** — status proteksi dan statistik.
- **Blokir** — sumber daftar iklan, pelacak, dan malware.
- **Log** — riwayat aktivitas jaringan dan ancaman.
- **Atur** — ukuran teks, reset statistik, dan informasi aplikasi.

## Cara kerja

```text
Aplikasi Android
      │
      ▼
Permintaan DNS
      │
      ▼
Kumbau VPN Service
      │
      ├── Domain terblokir ──► Jawaban lokal 0.0.0.0
      │
      └── Domain diizinkan ─► DNS upstream (1.1.1.1:53)
```

Kumbau membuat interface VPN lokal dengan alamat DNS virtual `10.111.222.1`.
Paket IPv4/UDP/DNS diproses oleh parser internal. Koneksi ke resolver upstream
menggunakan socket yang dilindungi melalui `VpnService.protect()`.

### Komponen utama

| Komponen | Tanggung jawab |
|:--|:--|
| `vpn/AdBlockVpnService.kt` | Tunnel DNS lokal dan penerusan query. |
| `vpn/DnsPacketParser.kt` | Parsing paket IPv4/UDP/DNS dan pembuatan respons blokir. |
| `data/HostsListManager.kt` | Mengunduh, mem-parsing, dan mengelola daftar hosts. |
| `data/PrefsRepository.kt` | Menyimpan preferensi melalui DataStore. |
| `data/EventLogManager.kt` | Menyimpan log TRACKER dan MALWARE. |
| `ui/` | Antarmuka Android berbasis Jetpack Compose. |

## WireGuard VPN

Kumbau menyertakan library tunnel resmi WireGuard Android (userspace / `GoBackend`). Fitur ini tidak memerlukan root. Konfigurasi peer tetap diperlukan; Kumbau bukan penyedia server VPN.

### Persiapan server

Sebelum menghubungkan ponsel, siapkan server/gateway WireGuard yang sudah memiliki akses internet. Buat satu peer khusus untuk ponsel dan hasilkan file konfigurasi klien `.conf`. Konfigurasi umumnya berisi:

- `[Interface]`: `PrivateKey`, `Address`, dan opsional `DNS`.
- `[Peer]`: `PublicKey`, `Endpoint`, `AllowedIPs`, dan opsional `PersistentKeepalive`.

Jika ingin seluruh trafik IPv4 melewati VPN, `AllowedIPs` biasanya perlu `0.0.0.0/0`. Tambahkan `::/0` hanya jika gateway dan jaringan IPv6 sudah dikonfigurasi. Server harus mengaktifkan IP forwarding, NAT/masquerade ke interface internet, dan mengizinkan UDP port WireGuard pada firewall. Tanpa gateway aktif dan aturan routing/NAT yang benar, tunnel dapat tersambung tetapi internet tidak berfungsi.

### Cara menghubungkan dari Kumbau

1. Instal APK Kumbau dan pastikan ponsel memiliki koneksi internet biasa.
2. Buka Kumbau, lalu cari panel **WireGuard VPN** di Beranda.
3. Tekan **Impor .conf** dan pilih file konfigurasi klien dari penyimpanan Android.
4. Tekan **Hubungkan**, lalu setujui dialog izin VPN Android.
5. Periksa **Log Koneksi**. Log mencatat aktivasi engine, status rute, dan hasil uji internet HTTP.
6. Untuk berhenti, tekan **Putuskan**.

File konfigurasi dibaca ke memori aplikasi untuk sesi tersebut dan tidak dicetak ke log. Setelah aplikasi dimulai ulang, impor kembali file `.conf`. Jangan bagikan file itu karena memuat private key.

### Memilih mode VPN

- **DNS Defense**: gunakan tombol proteksi DNS pada Beranda untuk memblokir domain iklan/pelacak/malware.
- **WireGuard**: gunakan panel WireGuard untuk mengarahkan rute yang ditentukan `AllowedIPs` ke gateway.
- Kedua mode menggunakan mekanisme VPN Android yang sama, jadi Kumbau menghentikan mode yang sedang aktif sebelum memulai mode lainnya. Keduanya tidak berjalan bersamaan.

Log koneksi saat ini berisi peristiwa tunnel dan satu uji konektivitas internet saat tombol Hubungkan digunakan. Ini bukan packet capture atau riwayat semua situs yang dibuka.

## Download APK

APK debug dibangun otomatis melalui **GitHub Actions**.

1. Buka halaman [Actions](https://github.com/honysepele/kumbau/actions).
2. Pilih workflow **Build Kumbau APK** dengan status berhasil.
3. Buka hasil workflow, lalu cari bagian **Artifacts**.
4. Unduh `kumbau-debug-apk` dan ekstrak file APK di dalamnya.

> Artifact hanya tersedia jika workflow selesai dengan sukses dan belum kedaluwarsa.

## Build dari source

### Persyaratan

- JDK 17
- Android SDK
- Android SDK Platform 35
- Gradle Wrapper dari repository

### Build debug

```bash
git clone --recurse-submodules https://github.com/honysepele/kumbau.git
cd kumbau
./gradlew assembleDebug
```

Hasil APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Build melalui GitHub Actions

Push perubahan ke branch `main`, atau jalankan workflow secara manual dari tab
**Actions** → **Build Kumbau APK** → **Run workflow**.

## Teknologi

- Kotlin
- Android `VpnService`
- WireGuard Android tunnel library (`GoBackend`)
- Jetpack Compose
- DataStore
- Android Gradle Plugin
- GitHub Actions

## Batasan teknis

- Forwarding DNS upstream saat ini menggunakan `1.1.1.1:53`.
- DNS Defense saat ini menangani paket IPv4; IPv6 belum ditangani.
- WireGuard membutuhkan file konfigurasi peer dan gateway dengan akses internet, forwarding, NAT, dan firewall yang benar.
- Checksum UDP untuk respons IPv4 diset 0, sesuai ketentuan checksum IPv4 UDP yang mengizinkan nilai tersebut.

## Kontribusi

Kumbau menerima bantuan untuk kode, dokumentasi, pengujian perangkat, dan desain.
Mulai dengan [panduan kontribusi](CONTRIBUTING.md), [panduan komunitas](docs/COMMUNITY.md),
[roadmap](docs/ROADMAP.md), dan [panduan pengujian](docs/TESTING.md). Ikuti
[GitHub Discussions](https://github.com/honysepele/kumbau/discussions) untuk tanya jawab dan ide.
Lihat [Issues](https://github.com/honysepele/kumbau/issues)
untuk pekerjaan yang dapat diambil, serta [kebijakan keamanan](SECURITY.md) untuk pelaporan kerentanan.
Sertakan langkah reproduksi dan log yang sudah disanitasi. Jangan unggah private key,
token, atau data pribadi.

---

<div align="center">

  **KUMBAU** · Built with care by **hoynsepele**

  <sub>Hybrid Yaksa Network</sub>

</div>
