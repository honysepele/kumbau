# Kumbau

<p align="center">
  <img src="play_store_icon_512.png" alt="Kumbau app logo — metallic teal beetle" width="180" />
</p>

<p align="center">
  <strong>Perlindungan DNS yang ringan untuk Android</strong><br />
  Pemblokir iklan, pelacak, dan domain berbahaya tanpa root.
</p>

Ad/tracker blocker untuk Android — arsitektur non-root, DNS-only VPN: hanya query
DNS yang dialihkan lewat `VpnService`, trafik lain tetap lewat jalur normal perangkat.
Tidak ada modifikasi `/etc/hosts`, tidak perlu root.

**by hoynsepele — Hybrid Yaksa Network**

## Arsitektur

- `vpn/AdBlockVpnService.kt` — TUN interface sempit (hanya menangkap paket ke alamat
  DNS virtual `10.111.222.1`), parsing IPv4/UDP/DNS manual (`vpn/DnsPacketParser.kt`),
  balas lokal `0.0.0.0` untuk domain yang diblokir, forward ke resolver upstream
  (Cloudflare/Google) via socket yang di-`protect()` untuk domain yang diizinkan.
- `data/HostsListManager.kt` — unduh & parse daftar format hosts (`0.0.0.0 domain.tld`),
  default: agregasi StevenBlack, bisa tambah sumber lain dari UI.
- `data/PrefsRepository.kt` — state via DataStore (status proteksi, statistik, sumber daftar).
- `ui/` — Jetpack Compose, tema gelap "glass": panel translucent + hairline stroke,
  tanpa emoji, ikon murni `drawable/*.xml`, 4 tab: **Beranda**, **Blokir**, **Log**, **Atur**.
- `data/EventLogManager.kt` — pencatat aktivitas blokir (append-only, dibatasi
  1000 baris terbaru) yang dipisah kategori TRACKER vs MALWARE.
- Sumber ancaman malware default: abuse.ch URLhaus, terpisah dari daftar iklan/pelacak.
- Logo kumbang dipakai sebagai ikon aplikasi, ikon status, dan large-icon notifikasi.

## Ikon aplikasi

Logo yang ditampilkan di atas menggunakan aset `play_store_icon_512.png` dari root
repository. Ikon launcher Android tersedia pada `app/src/main/res/mipmap-*/`.

## Build otomatis via GitHub Actions

Build APK berjalan di GitHub Actions melalui `.github/workflows/build.yml`.

1. Buka tab **Actions** di repository.
2. Pilih workflow **Build Kumbau APK** dan jalankan, atau push perubahan kode.
3. Setelah sukses, buka run terbaru dan unduh artifact **kumbau-debug-apk**.

Build lokal (opsional):

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Push ke GitHub via Termux

```bash
pkg update && pkg upgrade -y
pkg install -y git gh
cd ~/kumbau
gh auth login
git add .
git commit -m "Kumbau: update"
git push
```

## Catatan teknis

- Forwarding upstream saat ini menggunakan resolver `1.1.1.1:53`.
- Checksum UDP response IPv4 diset 0 (diizinkan oleh RFC 768).
- IPv6 belum ditangani oleh engine DNS tunnel ini.
