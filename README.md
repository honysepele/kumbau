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
- Android SDK Platform 34
- Gradle Wrapper dari repository

### Build debug

```bash
git clone https://github.com/honysepele/kumbau.git
cd kumbau
chmod +x gradlew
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
- Engine tunnel saat ini menangani paket IPv4; IPv6 belum ditangani.
- Checksum UDP untuk respons IPv4 diset 0, sesuai ketentuan checksum IPv4 UDP yang mengizinkan nilai tersebut.

## Kontribusi

Ide, laporan bug, dan pull request sangat diterima. Sertakan langkah reproduksi
dan log yang relevan saat melaporkan masalah build atau perilaku aplikasi.

---

<div align="center">

  **KUMBAU** · Built with care by **hoynsepele**

  <sub>Hybrid Yaksa Network</sub>

</div>
