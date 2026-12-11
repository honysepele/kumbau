<!-- KUMBAU README -->

<div align="center">

  <img src="play_store_icon_512.png" alt="Logo Kumbau" width="164" />

  <h1>KUMBAU</h1>
  <p><strong>Android DNS Protection & App Cloning</strong></p>
  <p>Proteksi jaringan, ruang aplikasi virtual, dan alat gaming dalam satu aplikasi.</p>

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
    <a href="#clone-aplikasi">Clone aplikasi</a> ·
    <a href="#game-booster">Game Booster</a> ·
    <a href="#cara-kerja">Cara kerja</a> ·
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

## Clone aplikasi & ruang virtual

Tab **Clone aplikasi** memakai integrasi BlackBox untuk mengelola salinan aplikasi di ruang virtual terpisah. Pengguna dapat memilih aplikasi terpasang, mengimpor file APK, melihat dan membuka aplikasi hasil clone, memuat ulang daftar, serta menghapus salinan.

**Status: eksperimental.** Persentase proses clone merupakan indikator tahapan, bukan pengukuran byte/file secara langsung, karena API pemasangan BlackBox belum menyediakan callback progres per file. Impor APK menampilkan progres penyalinan. Kompatibilitas instalasi, peluncuran, persistensi data, isolasi, dan jaringan perlu diuji pada perangkat nyata. Paket split seperti `.apks` belum dijanjikan didukung.

### Virtual Root

Kumbau menyediakan **Virtual Root berbasis emulasi userspace** dengan sakelar global dan izin per aplikasi clone. Mesin ini membuat direktori sandbox dan mensimulasikan sejumlah perintah yang diizinkan, dengan keluaran bertanda `[EMULATED]`. Ini **bukan root Android sungguhan**: tidak memberikan UID 0 host, akses kernel, mount sistem nyata, atau kompatibilitas otomatis dengan aplikasi yang mensyaratkan Magisk/SuperSU. Bridge perintah `su` belum terintegrasi ke jalur eksekusi proses semua aplikasi guest. Kumbau tidak menjalankan `su` pada HP utama.

Baca [audit runtime Virtual Root](docs/VIRTUAL_ROOT_RUNTIME_AUDIT.md) dan [rencana serta batasan mesin virtual](docs/VIRTUAL_ENGINE_PLAN.md).

## Game Booster

Panel **Game Booster** menyediakan pintasan ke pengaturan sistem Android:
- **Game Mode Android** — membuka halaman Game Mode bila disediakan perangkat; jika tidak tersedia, Kumbau mengarahkan ke pengaturan umum.
- **Refresh rate layar** — membuka pengaturan layar dan menampilkan refresh rate maksimum yang terdeteksi.
- **Pengaturan baterai** — membuka pengaturan penghemat baterai dan menampilkan statusnya.

Game Booster saat ini merupakan **pusat pintasan dan informasi perangkat**, bukan pengubah performa tingkat sistem. Kumbau tidak memaksa FPS, meng-overclock CPU/GPU, membersihkan RAM sistem, atau menonaktifkan proses latar belakang secara paksa. Opsi bergantung pada versi Android dan produsen perangkat.

## QEMU

Repository juga memiliki installer/pemeriksaan versi binary QEMU yang terpisah. Fitur tersebut hanya memasang dan memeriksa binary QEMU; belum menjalankan atau mem-boot Android guest.
## Fitur utama

| Fitur | Keterangan |
|:--|:--|
| 🛡️ Proteksi DNS | Memblokir resolusi domain yang masuk daftar blokir. |
| 🚫 Blokir iklan & tracker | Menggunakan daftar hosts yang dapat diperbarui dan ditambah dari UI. |
| ⚠️ Daftar malware | Sumber URLhaus dipisahkan dari daftar iklan dan pelacak. |
| 📊 Statistik | Menampilkan status proteksi dan statistik pemblokiran. |
| 🧾 Log aktivitas | Mencatat aktivitas TRACKER dan MALWARE, hingga 1.000 baris terbaru. |
| 🌙 Dark glass UI | Antarmuka Jetpack Compose bergaya dark glass. |
| 📦 Clone aplikasi | Kelola salinan aplikasi melalui ruang virtual BlackBox dan impor APK. |
| 🧪 Virtual Root | Emulasi perintah userspace; bukan root host atau akses kernel. |
| 🎮 Game Booster | Pintasan Game Mode, refresh rate, dan pengaturan baterai Android. |
| 🔓 DNS tanpa root | Memanfaatkan Android `VpnService`, tanpa modifikasi sistem. |

## Tampilan & navigasi

Navigasi utama aplikasi mencakup:
- **Beranda** — status proteksi DNS dan statistik.
- **Blokir** — sumber daftar domain iklan, pelacak, dan malware.
- **Log** — aktivitas domain yang diblokir dan kategori ancaman.
- **Clone** — aplikasi virtual, impor APK, pengaturan Virtual Root, dan Game Booster.
- **Pengaturan** — preferensi dan informasi aplikasi.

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

## Download APK

APK debug disediakan melalui workflow **GitHub Actions**. Periksa status build terbaru di [workflow Android Build](https://github.com/honysepele/kumbau/actions/workflows/build.yml). Buka run dengan status **success**, lalu unduh artifact APK pada bagian **Artifacts**.

> Artifact CI merupakan build debug, bukan rilis Play Store atau APK release bertanda tangan produksi. Artifact memiliki masa kedaluwarsa. Jangan menganggap build berhasil sebelum status workflow menunjukkan **success**.

[ Lihat semua riwayat build ](https://github.com/honysepele/kumbau/actions).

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
- Jetpack Compose
- DataStore
- Android Gradle Plugin
- GitHub Actions

## Batasan teknis

- Forwarding DNS upstream saat ini menggunakan `1.1.1.1:53`.
- DNS Defense saat ini menangani paket IPv4; IPv6 belum ditangani.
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
