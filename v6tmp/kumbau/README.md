# Kumbau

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
  tanpa emoji, ikon murni `drawable/*.xml` (vector/SVG-style), tanpa shadow tebal.
  4 tab: **Beranda** (status + statistik), **Blokir** (sumber daftar iklan/pelacak
  + daftar ancaman malware terpisah), **Log** (log jaringan yang dicoba melacak,
  dan log ancaman malware, keduanya dengan timestamp), **Atur** (ukuran teks,
  reset statistik, info aplikasi + nama pembuat).
- `data/EventLogManager.kt` — pencatat aktivitas blokir (append-only, dibatasi
  1000 baris terbaru) yang dipisah kategori TRACKER vs MALWARE.
- Sumber ancaman malware default: abuse.ch URLhaus (daftar domain penyebar
  malware/phishing aktif, format hosts, terpisah dari daftar iklan/pelacak).
- Logo aplikasi (foto kumbang asli) dipakai sebagai ikon status di kartu utama
  dan sebagai large-icon pada notifikasi proteksi aktif.

## Ikon aplikasi

Dibuat dari gambar kumbang yang diupload: `app/src/main/res/mipmap-*/ic_launcher*.png`
(legacy) + `mipmap-anydpi-v26/ic_launcher.xml` (adaptive icon, background `#0A0B0E`).
`play_store_icon_512.png` di root proyek untuk listing Play Store / F-Droid.

## Build otomatis via GitHub Actions (tanpa build lokal di Termux)

Termux cuma dipakai untuk push kode — build APK jalan di server GitHub lewat
`.github/workflows/build.yml` (sudah termasuk di proyek ini).

```bash
pkg update && pkg upgrade -y
pkg install -y git gh

cd ~/kumbau          # hasil unzip kumbau-project.zip
gh auth login        # GitHub.com → HTTPS → Login with a web browser

git init
git add .
git commit -m "Kumbau: initial build"
git branch -M main
gh repo create kumbau --public --source=. --remote=origin --push
```

Setelah `git push`, buka repo di GitHub → tab **Actions** → job **"Build Kumbau APK"**
akan jalan otomatis (sekitar 2–4 menit). Kalau `gradlew` belum ada di repo,
workflow otomatis generate dulu (`gradle wrapper`, runner GitHub sudah ada
Gradle bawaan) baru build — jadi tidak perlu setup Android SDK atau gradle
apa pun di HP.

Ambil hasil APK:
- Buka tab **Actions** → klik run yang sukses (ikon hijau) → scroll ke bawah
  ke bagian **Artifacts** → unduh **`kumbau-debug-apk`** (file `.zip` berisi APK).
- Atau lewat `gh` di Termux:
  ```bash
  gh run list --limit 1
  gh run download <run-id>
  ```

Trigger build manual tanpa push kode baru: tab **Actions** → pilih workflow
**Build Kumbau APK** → **Run workflow**.

### Build lokal via Termux (opsional, kalau tidak mau pakai Actions)

```bash
# 1. paket dasar
pkg update && pkg upgrade -y
pkg install -y git wget unzip openjdk-17 gradle

# 2. Android SDK command-line tools (sekali saja)
mkdir -p ~/android-sdk/cmdline-tools
cd ~/android-sdk/cmdline-tools
wget https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O cmdtools.zip
unzip cmdtools.zip && mv cmdline-tools latest && rm cmdtools.zip

export ANDROID_HOME=~/android-sdk
export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools
echo 'export ANDROID_HOME=~/android-sdk' >> ~/.bashrc
echo 'export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools' >> ~/.bashrc

yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"

# 3. clone proyek
cd ~
git clone https://github.com/<akun-kamu>/kumbau.git
cd kumbau

# 4. generate gradle wrapper sekali (pakai gradle dari pkg di atas)
gradle wrapper --gradle-version 8.7

# 5. build
./gradlew assembleDebug
# APK hasil: app/build/outputs/apk/debug/app-debug.apk

termux-open app/build/outputs/apk/debug/app-debug.apk   # butuh termux-api untuk instal langsung
```

Build release (ditandatangani) — sesuaikan `keystore.properties` lalu:

```bash
./gradlew assembleRelease
```

## Push ke GitHub via Termux

```bash
cd ~/kumbau
git init
git add .
git commit -m "Kumbau: initial build — DNS-based ad blocker, glass dark UI"
git branch -M main
git remote add origin https://github.com/<akun-kamu>/kumbau.git
git push -u origin main
```

Pakai Personal Access Token (classic atau fine-grained, scope `repo`) sebagai password
saat Termux minta kredensial, atau setup `gh auth login` kalau GitHub CLI tersedia.

## Loose ends

- Forwarding upstream pakai 1 percobaan ke `1.1.1.1:53` saja (fallback `8.8.8.8` belum
  dipakai otomatis) — tambahkan retry-loop kalau butuh ketahanan lebih.
- Belum ada UI untuk hapus/lihat log per-domain (hanya counter agregat) — tabel riwayat
  butuh tambahan Room DB kalau diperlukan.
- Checksum UDP response diset 0 (valid untuk IPv4 per RFC 768), bukan dihitung penuh —
  cukup untuk hampir semua stack resolver Android, tapi beri tahu kalau butuh checksum
  lengkap.
- IPv6 tidak ditangani oleh engine ini (query IPv6 DNS akan diteruskan tanpa filter
  lewat jalur normal, bukan lewat tun) — tambahkan parser IPv6 kalau target device-mu
  sering pakai resolver AAAA-only.
