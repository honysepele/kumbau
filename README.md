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

Kumbau berfokus pada satu hal: **VPN DNS yang cepat dan ringan**. Fitur clone aplikasi, ruang
virtual (BlackBox), Virtual Root, Game Booster, dan QEMU sudah dihapus.

> **by hoynsepele — Hybrid Yaksa Network**

## Fitur

| Fitur | Keterangan |
|:--|:--|
| 🛡️ Proteksi DNS | Domain di daftar blokir dijawab `0.0.0.0` secara lokal. |
| 🚫 Iklan & pelacak | Daftar hosts yang bisa diperbarui dan ditambah dari aplikasi. |
| ⚠️ Malware & phishing | Sumber terpisah (bawaan: abuse.ch URLhaus). |
| ➕ Blokir manual | Tombol **+** di halaman "Diizinkan" menambahkan domain ke daftar blokir pribadi. |
| 🔗 Tambah link bebas | Link daftar yang diketik selalu ditambahkan (tanpa pemeriksaan di muka); link rusak dilewati saat pembaruan. |
| 📊 Statistik | Jumlah diblokir, diizinkan, ancaman, dan total domain. |
| 🧾 Log | Hanya domain yang **diblokir** (TRACKER/MALWARE), maksimal 1.000 baris. Query yang diizinkan tidak ditulis ke disk. |
| 🌙 Tampilan iOS glass | Antarmuka Jetpack Compose dengan gaya kaca, edge-to-edge, tab bar mengambang. |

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
```

- Rute VPN hanya `10.111.222.1/32`; trafik selain DNS tidak melewati Kumbau.
- Kumbau mengecualikan dirinya sendiri dari tunnel (`addDisallowedApplication`) agar unduhan
  daftar tidak berputar balik.
- Socket ke resolver upstream dilindungi dengan `VpnService.protect()` dan dapat diikat ke
  jaringan fisik (Wi-Fi/seluler/ethernet).
- Parser internal menangani paket IPv4/UDP/DNS.

## Kecepatan

Beberapa hal yang membuat resolusi DNS lewat Kumbau cepat:

- **Loop tunnel tidak pernah menunggu jaringan.** Setiap query diteruskan ke kumpulan 16 thread,
  jadi satu resolver lambat tidak menahan query lain.
- **Balapan resolver.** Sampai 3 resolver ditanya bersamaan (DNS bawaan jaringan, `1.1.1.1`,
  `8.8.8.8`; resolver yang terakhir berhasil didahulukan). Jawaban valid pertama yang menang.
- **Cache jawaban.** Disimpan sesuai TTL jawaban itu sendiri (10 detik sampai 5 menit);
  NXDOMAIN disimpan 30 detik. Maksimal 4.096 entri, ID transaksi disesuaikan saat dipakai ulang.
- **Tanpa I/O per query.** Query yang diizinkan tidak menulis log, dan penghitung statistik
  digabung lalu ditulis ke DataStore tiap beberapa detik.
- **Pencarian domain O(1).** Daftar blokir disimpan sebagai `HashSet` dan ditukar secara atomik
  saat diperbarui.
- Timeout UDP pendek (1,8 detik), lalu TCP/53 untuk jaringan yang memfilter UDP.

Hasilnya tergantung jaringan dan perangkat. Kumbau tidak mempercepat unduhan atau streaming,
karena trafik non-DNS tidak melewatinya.

## Komponen utama

| Komponen | Tanggung jawab |
|:--|:--|
| `vpn/AdBlockVpnService.kt` | Tunnel DNS, balapan resolver, cache, penghitung. |
| `vpn/DnsPacketParser.kt` | Parsing paket IPv4/UDP/DNS dan pembuatan respons blokir. |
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

### Build debug

```bash
git clone https://github.com/honysepele/kumbau.git
cd kumbau
gradle assembleDebug
```

Hasil APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Batasan teknis

- Hanya paket DNS IPv4/UDP yang ditangani; IPv6 belum.
- Resolver publik bawaan: `1.1.1.1` dan `8.8.8.8`, plus DNS bawaan jaringan. Belum ada pilihan
  resolver di UI maupun DoH/DoT.
- DNS pribadi (Private DNS / DoT) bawaan Android dapat melewati Kumbau; matikan bila domain
  tidak terblokir.
- Checksum UDP respons IPv4 diset 0, yang diizinkan untuk UDP di IPv4.
- Pemblokiran berbasis domain tidak dapat menghentikan iklan yang dilayani dari domain yang sama
  dengan konten.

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
