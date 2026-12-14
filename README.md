<!-- KUMBAU README -->

<div align="center">

  <img src="play_store_icon_512.png" alt="Logo Kumbau" width="164" />

  <h1>KUMBAU</h1>
  <p><strong>Pemblokir iklan, pelacak, dan domain berbahaya lewat DNS-only VPN</strong></p>
  <p>Tanpa root. Hanya lalu lintas DNS yang melewati Kumbau; trafik lain tetap lewat jalur normal.</p>

  <p>
    <a href="https://github.com/honysepele/kumbau/actions/workflows/build.yml">
      <img src="https://github.com/honysepele/kumbau/actions/workflows/build.yml/badge.svg" alt="Android Build" />
    </a>
    <img src="https://img.shields.io/badge/Platform-Android%208%2B-3DDC84?logo=android&logoColor=white" alt="Android 8+" />
    <img src="https://img.shields.io/badge/Root-Not%20Required-7C5CFC" alt="No root required" />
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  </p>

  <p>
    <a href="#fitur">Fitur</a> ·
    <a href="#yang-kumbau-tidak-lakukan">Batasan</a> ·
    <a href="#cara-kerja">Cara kerja</a> ·
    <a href="#kecepatan">Kecepatan</a> ·
    <a href="#download-apk">Download APK</a> ·
    <a href="#build-dari-source">Build</a>
  </p>

</div>

---

## Tentang Kumbau

**Kumbau** memblokir iklan, pelacak, dan domain malware/phishing dengan menjawab permintaan DNS
secara lokal. Aplikasi ini memakai Android `VpnService` dengan rute sempit: hanya paket yang
ditujukan ke alamat DNS virtual Kumbau yang ditangkap. Tidak ada root, tidak ada perubahan file
sistem, dan tidak ada proxy untuk trafik aplikasi.

Kumbau berfokus pada **VPN DNS yang cepat dan ringan**, ditambah pemantauan langsung dan
pemindai risiko aplikasi.

> **by hoynsepele — Hybrid Yaksa Network**

## Fitur

| Fitur | Keterangan |
|:--|:--|
| 🛡️ Proteksi DNS | Domain di daftar blokir dijawab `0.0.0.0` secara lokal. |
| 🚫 Iklan & pelacak | Daftar hosts (bawaan: StevenBlack) yang bisa diperbarui dan ditambah dari aplikasi. |
| ⚠️ Malware & phishing | Sumber terpisah (bawaan: HaGeZi Threat Intelligence Feeds mini). |
| 🔴 Log Live | Tab **Live**: setiap query DNS secara real-time, dengan filter, jeda, hitungan sesi, dan query/detik. |
| 🪟 Jendela melayang | Overlay kecil yang bisa digeser dan tetap tampil di atas aplikasi lain, bahkan setelah Kumbau ditutup, menampilkan hitungan dan domain terbaru. Aktif selama proteksi menyala; butuh izin "tampil di atas aplikasi lain". |
| 🔍 Pindai aplikasi | Tab **Pindai**: pemindai heuristik aplikasi terpasang (sumber pemasangan dan izin berbahaya). Lihat batasan di bawah. |
| 🔒 Peringatan DNS pribadi | Memberi tahu jika "DNS pribadi" Android memakai nama host dan dapat melewati Kumbau. |
| ➕ Blokir manual | Tombol **+** di halaman "Diizinkan" menambahkan domain ke daftar blokir pribadi. |
| 🔗 Tambah link bebas | Link daftar yang diketik selalu ditambahkan (tanpa pemeriksaan di muka); link rusak dilewati saat pembaruan. |
| 🧾 Log | Hanya domain yang **diblokir** (TRACKER/MALWARE), maksimal 1.000 baris. Query yang diizinkan tidak ditulis ke disk. |
| 🌙 Tampilan iOS glass | Jetpack Compose, edge-to-edge, tab bar mengambang. |

## Yang Kumbau tidak lakukan

Supaya tidak ada salah paham:

- **Tidak membuat HP aman 100%.** Tidak ada aplikasi yang bisa. Kumbau mengurangi risiko dari
  domain berbahaya yang sudah dikenal; ancaman baru, malware tanpa lalu lintas DNS, dan serangan
  sosial (mis. kamu yang memasang aplikasi berbahaya) tetap mungkin terjadi.
- **Tidak menyembunyikan alamat IP.** Trafik non-DNS tidak melewati Kumbau, jadi situs tetap
  melihat IP asli. Menyembunyikan IP butuh VPN penuh ke server (VPN komersial, WireGuard milik
  sendiri, atau Tor), yang bukan bagian dari Kumbau.
- **Tidak memblokir "semua".** Pemblokiran berbasis domain; iklan yang dilayani dari domain yang
  sama dengan konten, atau koneksi langsung ke alamat IP, tidak tertangkap.
- **Pemindai bukan antivirus.** Pemindai aplikasi tidak mengenali tanda tangan malware. Ia hanya
  menandai aplikasi yang dipasang di luar toko resmi atau meminta kemampuan sensitif (aksesibilitas,
  SMS, pembaca notifikasi, admin perangkat, pemasang aplikasi, tampil di atas aplikasi lain).
  Skor rendah bukan jaminan aman, skor tinggi berarti perlu diperiksa.
- **Izin yang lebih luas.** Pemindai memakai `QUERY_ALL_PACKAGES`, overlay memakai
  `SYSTEM_ALERT_WINDOW`. Keduanya hanya dipakai untuk fitur masing-masing, dan overlay baru aktif
  setelah kamu mengizinkannya di pengaturan sistem.

## Cara kerja

```text
Aplikasi Android
      │  permintaan DNS
      ▼
Kumbau VPN Service (10.111.222.1)
      │
      ├── domain terblokir ──► jawaban lokal 0.0.0.0
      │
      └── domain diizinkan ──► cache? ──► ya: jawab langsung
                                   │
                                   └─ tidak: balapan ke beberapa resolver (UDP),
                                              cadangan TCP/53

Setiap query ──► LiveMonitor (memori) ──► tab Live + jendela melayang
```

- Rute VPN hanya `10.111.222.1/32`; trafik selain DNS tidak melewati Kumbau.
- Kumbau mengecualikan dirinya sendiri dari tunnel (`addDisallowedApplication`) agar unduhan
  daftar tidak berputar balik.
- Socket ke resolver upstream dilindungi dengan `VpnService.protect()` dan dapat diikat ke
  jaringan fisik (Wi-Fi/seluler/ethernet).
- Parser internal menangani paket IPv4/UDP/DNS.
- Jendela melayang dibuat oleh `VpnService` yang sama (View biasa, bukan Compose), jadi tetap hidup
  selama proteksi aktif walau UI ditutup.

## Kecepatan

- **Loop tunnel tidak pernah menunggu jaringan.** Setiap query diteruskan ke kumpulan 16 thread.
- **Balapan resolver.** Sampai 3 resolver ditanya bersamaan (DNS bawaan jaringan, `1.1.1.1`,
  `8.8.8.8`; yang terakhir berhasil didahulukan). Jawaban valid pertama yang menang.
- **Cache jawaban.** Sesuai TTL jawaban (10 detik sampai 5 menit); NXDOMAIN 30 detik; maksimal
  4.096 entri.
- **Tanpa I/O per query.** Query yang diizinkan tidak menulis log, statistik ditulis berkelompok.
- **Pencarian domain O(1).** Daftar blokir disimpan sebagai `HashSet`, ditukar secara atomik.
- Timeout UDP pendek (1,8 detik), lalu TCP/53 untuk jaringan yang memfilter UDP.

Kumbau tidak mempercepat unduhan atau streaming, karena trafik non-DNS tidak melewatinya.

## Sumber daftar

- **Iklan/pelacak (bawaan):** [StevenBlack/hosts](https://github.com/StevenBlack/hosts).
- **Malware/phishing (bawaan):** HaGeZi *Threat Intelligence Feeds mini* (satu domain per baris).
  Hostfile abuse.ch URLhaus/ThreatFox yang dulu dipakai sudah tidak bisa diunduh tanpa kunci API,
  jadi diganti. Pengguna yang punya kunci URLhaus bisa menambahkan link ekspor miliknya lewat
  tombol **+** di halaman Domain.
- Daftar lebih besar (mis. HaGeZi Pro) bisa ditambahkan sendiri, tetapi memakai lebih banyak RAM.

## Komponen utama

| Komponen | Tanggung jawab |
|:--|:--|
| `vpn/AdBlockVpnService.kt` | Tunnel DNS, balapan resolver, cache, penghitung, overlay. |
| `vpn/DnsPacketParser.kt` | Parsing paket IPv4/UDP/DNS dan pembuatan respons blokir. |
| `data/LiveMonitor.kt` | Umpan langsung query DNS (hanya memori). |
| `overlay/LiveOverlay.kt` | Jendela melayang di atas aplikasi lain. |
| `scan/AppScanner.kt` | Pemindai heuristik aplikasi terpasang. |
| `data/HostsListManager.kt` | Mengunduh, mem-parsing, dan menyimpan daftar blokir. |
| `data/PrefsRepository.kt` | Preferensi dan statistik (DataStore). |
| `data/EventLogManager.kt` | Log domain yang diblokir; daftar "diizinkan" hanya di memori. |
| `ui/` | Antarmuka Jetpack Compose. |

## Download APK

APK debug dibuat oleh workflow **GitHub Actions**. Buka
[Android Build](https://github.com/honysepele/kumbau/actions/workflows/build.yml), pilih run
berstatus **success**, lalu unduh artifact `kumbau-debug-apk`.

> Artifact CI adalah build debug, bukan rilis bertanda tangan produksi, dan akan kedaluwarsa.

## Build dari source

### Persyaratan

- JDK 17 atau lebih baru (CI memakai JDK 21)
- Android SDK Platform 35
- Gradle 8.7

```bash
git clone https://github.com/honysepele/kumbau.git
cd kumbau
gradle assembleDebug
```

Hasil APK: `app/build/outputs/apk/debug/app-debug.apk`

## Batasan teknis

- Hanya paket DNS IPv4/UDP yang ditangani; IPv6 belum.
- Resolver publik bawaan: `1.1.1.1` dan `8.8.8.8`, plus DNS bawaan jaringan. Belum ada pilihan
  resolver di UI maupun DoH/DoT.
- DNS pribadi (Private DNS) Android mode nama host dapat melewati atau memutus Kumbau; matikan bila
  domain tidak terblokir.
- Checksum UDP respons IPv4 diset 0, yang diizinkan untuk UDP di IPv4.
- Jendela melayang hanya tampil saat proteksi (VPN) menyala dan izin overlay diberikan.

## Teknologi

Kotlin · Android `VpnService` · Jetpack Compose · DataStore · GitHub Actions

## Kontribusi

Bantuan untuk kode, dokumentasi, pengujian perangkat, dan desain diterima. Lihat
[panduan kontribusi](CONTRIBUTING.md), [panduan komunitas](docs/COMMUNITY.md),
[roadmap](docs/ROADMAP.md), [panduan pengujian](docs/TESTING.md), dan
[kebijakan keamanan](SECURITY.md). Sertakan langkah reproduksi dan log yang sudah disanitasi;
jangan unggah private key, token, atau data pribadi.

---

<div align="center">

  **KUMBAU** · Built with care by **hoynsepele**

  <sub>Hybrid Yaksa Network</sub>

</div>
