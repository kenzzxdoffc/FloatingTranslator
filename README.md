<div align="center">

<img src="assets/banner.svg" alt="Floating Translator" width="100%">

### 🇮🇩 Tombol melayang untuk menerjemahkan teks di game & aplikasi apa pun
### 🇬🇧 A floating button that translates on-screen text in any game or app

<br>

<img src="assets/demo.svg" alt="Demo" width="260">

<br><br>

![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![API](https://img.shields.io/badge/API-24%2B-brightgreen)
![Target](https://img.shields.io/badge/Target-Android%2014-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9-7F52FF?logo=kotlin&logoColor=white)
![ML Kit](https://img.shields.io/badge/Google-ML%20Kit-4285F4?logo=google&logoColor=white)
![Offline](https://img.shields.io/badge/Translate-On--device-success)
[![Build APK](https://github.com/kenzzxdoffc/FloatingTranslator/actions/workflows/build.yml/badge.svg)](https://github.com/kenzzxdoffc/FloatingTranslator/actions)

</div>

---

## 📑 Table of Contents / Daftar Isi

| No. | Section / Bagian | Description / Keterangan |
|-----|------------------|--------------------------|
| 01 | [Overview / Ringkasan](#overview) | Apa itu aplikasi ini / What is this app |
| 02 | [Features / Fitur](#features) | Fitur utama / Main features |
| 03 | [Android Support / Dukungan Android](#android-support) | Versi Android / Android versions |
| 04 | [How It Works / Cara Kerja](#how-it-works) | Arsitektur / Architecture |
| 05 | [Requirements / Persyaratan](#requirements) | Kebutuhan / What you need |
| 06 | [Installation / Instalasi](#installation) | Memasang APK / Installing the APK |
| 07 | [Usage / Cara Pakai](#usage) | Penggunaan / How to use |
| 08 | [Build with GitHub Actions](#build) | Membuat APK online / Build online |
| 09 | [Project Structure / Struktur Proyek](#structure) | Struktur direktori / Directory layout |
| 10 | [Supported Languages / Bahasa](#languages) | OCR & terjemahan / OCR & translation |
| 11 | [Troubleshooting / Masalah Umum](#troubleshooting) | Pemecahan masalah / Fixes |
| 12 | [Limitations / Batasan](#limitations) | Batasan sistem / Known limits |
| 13 | [Privacy / Privasi](#privacy) | Data Anda / Your data |
| 14 | [FAQ](#faq) | Pertanyaan umum / Common questions |
| 15 | [Contributing / Kontribusi](#contributing) | Cara membantu / How to help |
| 16 | [Contact / Kontak](#contact) | Hubungi saya / Get in touch |
| 17 | [License / Lisensi](#license) | Ketentuan / Terms |

---

<a name="overview"></a>
## 🖥️ Overview / Ringkasan

**🇮🇩** **Floating Translator** adalah aplikasi Android yang menampilkan tombol kecil **文** yang bisa digeser dan selalu berada di atas aplikasi lain. Ketuk tombolnya, aplikasi membaca teks di layar (OCR) lalu menampilkan terjemahannya langsung di atas teks aslinya.

Cocok untuk game dan aplikasi yang tidak punya terjemahan bawaan, tanpa salin-tempel dan tanpa pindah aplikasi.

**🇬🇧** **Floating Translator** is an Android app that shows a small draggable **文** button on top of every other app. Tap it, and the app reads the text on your screen (OCR) and draws the translation right over the original text.

Great for games and apps without built-in translation: no copy-paste, no app switching.

**Kenapa Floating Translator? / Why Floating Translator?**

- ✅ Jalan di atas **semua** game & aplikasi / Works over **any** game or app
- ✅ Terjemahan **on-device**, offline setelah model diunduh sekali / **On-device** translation, offline after a one-time model download
- ✅ Tanpa akun, tanpa API key, tanpa iklan / No account, no API key, no ads
- ✅ Ringan & mudah dipakai / Lightweight and simple

---

<a name="features"></a>
## ✨ Features / Fitur

| 🇮🇩 Indonesia | 🇬🇧 English |
|---|---|
| 🔵 **Tombol melayang** yang bisa digeser, selalu di atas | 🔵 **Floating button**, draggable, always on top |
| 📷 **Tangkap layar + OCR** (Google ML Kit) | 📷 **Screen capture + OCR** (Google ML Kit) |
| 🌐 **Terjemahan on-device** (ML Kit Translate) | 🌐 **On-device translation** (ML Kit Translate) |
| 🧩 **Overlay di tempat**: terjemahan menimpa posisi teks asli | 🧩 **In-place overlay**: translation replaces the original text position |
| 👆 **Tembus sentuhan**: tetap bisa main saat terjemahan tampil | 👆 **Touch-through**: keep playing while the translation is shown |
| 🔔 **Foreground service** + tombol Stop di notifikasi | 🔔 **Foreground service** + Stop button in notification |
| 🗣️ Pilih bahasa asal & tujuan | 🗣️ Choose source & target language |

---

<a name="android-support"></a>
## 📱 Android Support / Dukungan Android

| | 🇮🇩 Indonesia | 🇬🇧 English |
|---|---|---|
| **Minimum** | Android **7.0** (API 24) | Android **7.0** (API 24) |
| **Target** | Android **14** (API 34) | Android **14** (API 34) |
| **Disarankan / Recommended** | Android 10 atau lebih baru | Android 10 or newer |
| **Arsitektur / Architecture** | ARM / ARM64 / x86 | ARM / ARM64 / x86 |

> ⚠️ Belum diuji di semua perangkat. Hasil bisa berbeda antar merek HP (Xiaomi, Oppo, Vivo, Samsung, dll.).
> Not tested on every device. Behavior may vary between phone brands.

---

<a name="how-it-works"></a>
## ⚙️ How It Works / Cara Kerja

```
Tap 文  ─►  MediaProjection   (screen capture / tangkap layar)
        ─►  ImageReader       (latest frame / frame terbaru)
        ─►  ML Kit OCR        (read text / baca teks)
        ─►  ML Kit Translate  (on-device)
        ─►  Overlay window    (drawn over original text / digambar di atas teks asli)
```

| File | 🇮🇩 Peran | 🇬🇧 Role |
|------|-----------|----------|
| `MainActivity.kt` | UI, pilih bahasa, alur izin | UI, language picker, permission flow |
| `FloatingService.kt` | Tombol, tangkap layar, OCR, terjemah, overlay | Bubble, capture, OCR, translate, overlay |
| `Langs.kt` | Daftar bahasa & jenis aksara OCR | Language list & OCR script type |

---

<a name="requirements"></a>
## 📋 Requirements / Persyaratan

| Item | 🇮🇩 Kebutuhan | 🇬🇧 Requirement |
|------|---------------|-----------------|
| Android | 7.0 (API 24) atau lebih baru | 7.0 (API 24) or newer |
| Izin / Permissions | Tampil di atas aplikasi lain, rekam layar, notifikasi (Android 13+) | Display over other apps, screen recording, notifications (Android 13+) |
| Internet | Hanya untuk unduhan **pertama** tiap model bahasa | Only for the **first** download of each language model |
| Penyimpanan / Storage | ± 30–50 MB per pasangan bahasa | ~30–50 MB per language pair |

---

<a name="installation"></a>
## 📦 Installation / Instalasi

**🇮🇩**
1. Buka halaman [Releases](../../releases/latest).
2. Di bagian **Assets**, unduh `FloatingTranslator-vX.Y.Z.apk`.
3. Buka file APK di HP, izinkan *Install dari sumber tidak dikenal* jika diminta.
4. Buka **Floating Translator** dan ikuti langkah di bagian [Usage](#usage).

**🇬🇧**
1. Go to the [Releases](../../releases/latest) page.
2. Under **Assets**, download `FloatingTranslator-vX.Y.Z.apk`.
3. Open the APK on your phone and allow *Install from unknown sources* if asked.
4. Open **Floating Translator** and follow the steps in [Usage](#usage).

---

<a name="usage"></a>
## 🚀 Usage / Cara Pakai

**🇮🇩**
1. Pilih **bahasa asal** (bahasa di layar) dan **bahasa tujuan**.
2. Tekan **Mulai**, lalu izinkan *tampil di atas aplikasi lain*, *rekam layar*, dan *notifikasi*.
3. Buka game atau aplikasi Anda.
4. Ketuk tombol **文** → terjemahan muncul di atas teks.
5. Ketuk **文** lagi untuk menutup terjemahan.
6. Seret tombol untuk memindahkannya. Hentikan lewat notifikasi atau tombol **Hentikan** di aplikasi.

> Terjemahan pertama untuk sepasang bahasa akan mengunduh modelnya, jadi nyalakan internet sekali.

**🇬🇧**
1. Pick the **source language** (language on screen) and the **target language**.
2. Tap **Start**, then grant *display over other apps*, *screen recording*, and *notifications*.
3. Open your game or app.
4. Tap the **文** button → the translation appears over the text.
5. Tap **文** again to dismiss it.
6. Drag the button to move it. Stop via the notification or the **Stop** button in the app.

> The first translation for a language pair downloads its model, so keep internet on once.

---

<a name="build"></a>
## 🏗️ Build with GitHub Actions

**🇮🇩** Tidak perlu Android Studio.
1. Buat repository dan upload **isi** folder proyek (termasuk `.github/workflows/build.yml`).
2. Buka tab **Actions** → pilih **Build APK** → **Run workflow**.
3. Tunggu ± 5–10 menit sampai run bercentang hijau ✅.
4. Scroll ke bagian **Artifacts** di bawah halaman run, unduh `FloatingTranslator-debug-apk`.
5. Ekstrak ZIP-nya untuk mendapatkan `app-debug.apk`.

**🇬🇧** No Android Studio needed.
1. Create a repository and upload **the contents** of the project folder (including `.github/workflows/build.yml`).
2. Open the **Actions** tab → select **Build APK** → **Run workflow**.
3. Wait ~5–10 minutes until the run shows a green check ✅.
4. Scroll to **Artifacts** at the bottom of the run page and download `FloatingTranslator-debug-apk`.
5. Extract the ZIP to get `app-debug.apk`.

---

<a name="structure"></a>
## 🗂️ Project Structure / Struktur Proyek

```
FloatingTranslator/
├── .github/workflows/build.yml      # CI: build APK
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/floatingtranslator/
│       │   ├── MainActivity.kt
│       │   ├── FloatingService.kt
│       │   └── Langs.kt
│       └── res/drawable/ic_launcher.xml
├── assets/                          # README images / gambar README
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── README.md
```

---

<a name="languages"></a>
## 🌍 Supported Languages / Bahasa yang Didukung

**OCR (teks di layar / text on screen):**
Latin (English, Spanyol/Spanish, Prancis/French, Jerman/German, Portugis/Portuguese, Italia/Italian, Turki/Turkish, Vietnam, Indonesia), Mandarin, Jepang/Japanese, Korea/Korean.

**Target / Bahasa tujuan:**
Indonesia, English, Mandarin, Japanese, Korean, Spanish, French, German, Portuguese, Italian, Turkish, Vietnamese.

---

<a name="troubleshooting"></a>
## 🛠️ Troubleshooting / Masalah Umum

| 🇮🇩 Masalah | 🇮🇩 Solusi | 🇬🇧 Problem | 🇬🇧 Fix |
|---|---|---|---|
| Tombol tidak muncul | Aktifkan izin *Tampil di atas aplikasi lain* | Button doesn't appear | Enable *Display over other apps* |
| "Tidak ada teks terdeteksi" | Samakan **bahasa asal** dengan teks di layar | "No text detected" | Match **source language** to the on-screen text |
| Terjemahan gagal pertama kali | Nyalakan internet untuk unduh model | First translation fails | Turn on internet to download the model |
| Tangkapan hitam/kosong | Aplikasi memblokir screenshot | Black/empty capture | The app blocks screenshots |
| Service berhenti sendiri | Matikan optimasi baterai untuk aplikasi ini | Service stops by itself | Disable battery optimization for this app |
| Overlay meleset | Putar layar / mulai ulang service | Overlay misaligned | Rotate screen / restart the service |

---

<a name="limitations"></a>
## ⚠️ Limitations / Batasan

**🇮🇩**
- Aplikasi yang memblokir screenshot (aplikasi bank, sebagian game, video DRM) menghasilkan tangkapan hitam.
- OCR bisa kesulitan dengan font artistik, teks sangat kecil, atau kontras rendah.
- Terjemahan berjalan tiap ketukan, bukan real-time.
- Terjemahan mesin bisa kurang tepat, terutama slang dan istilah game.

**🇬🇧**
- Apps that block screenshots (banking apps, some games, DRM video) give a black capture.
- OCR may struggle with stylized fonts, tiny text, or low contrast.
- Translation runs per tap, not in real time.
- Machine translation can be imperfect, especially for slang and game terms.

---

<a name="privacy"></a>
## 🔒 Privacy / Privasi

**🇮🇩**
- Tangkap layar hanya terjadi **saat Anda mengetuk** tombol.
- OCR dan terjemahan berjalan **di perangkat Anda**.
- Internet hanya dipakai untuk mengunduh model bahasa.
- Aplikasi tidak mengumpulkan, menyimpan, atau mengirim isi layar Anda.

**🇬🇧**
- Screen capture happens **only when you tap** the button.
- OCR and translation run **on your device**.
- Internet is only used to download language models.
- The app does not collect, store, or send your screen content.

---

<a name="faq"></a>
## ❓ FAQ / Pertanyaan Umum

**Q : Is it free? / Apakah gratis?**

**A:** Yes. / Ya.

**Q : Does it work offline? / Apakah bisa dipakai offline?**

**A:** Yes, after the language model for your language pair has been downloaded once. / Bisa, setelah model bahasa untuk pasangan bahasa Anda diunduh sekali.

**Q : Why does it need the "screen recording" permission? / Kenapa butuh izin "rekam layar"?**

**A:** Android requires it to read what's on the screen. It's only used for the captures you trigger. / Android mewajibkannya untuk membaca isi layar. Izin ini hanya dipakai untuk tangkapan yang Anda picu.

**Q : Can it translate automatically while I play? / Bisa menerjemahkan otomatis saat bermain?**

**A:** Not yet. Translation currently runs on each tap. / Belum. Saat ini terjemahan berjalan setiap kali tombol diketuk.

---

<a name="contributing"></a>
## 🤝 Contributing / Kontribusi

**🇮🇩** Pull request dan issue sangat diterima: fork repo → buat branch (`git checkout -b fitur/fitur-saya`) → commit → buka Pull Request.

**🇬🇧** Pull requests and issues are welcome: fork the repo → create a branch (`git checkout -b feature/my-feature`) → commit → open a Pull Request.

---

<a name="contact"></a>
## 📬 Contact / Kontak

**🇮🇩** Menemukan bug, punya ide, atau sekadar ingin menyapa? Silakan hubungi saya. Setiap pesan akan saya baca dan balas secepatnya.

**🇬🇧** Found a bug, have an idea, or just want to say hi? Feel free to reach out. I read every message and reply as soon as I can.

📧 **Email:** [kenzzxd@knzz.biz.id](mailto:kenzzxd@knzz.biz.id)

> 💡 Tip: for bug reports, please include your phone model, Android version, and what you were doing when the problem happened. / Untuk laporan bug, sertakan tipe HP, versi Android, dan apa yang sedang Anda lakukan saat masalah terjadi.

---

<a name="license"></a>
## 📄 License / Lisensi

**🇮🇩** Proyek ini dilisensikan di bawah **Lisensi MIT**. Lihat file [LICENSE](LICENSE) untuk detailnya.

**🇬🇧** This project is licensed under the **MIT License**. See the [LICENSE](LICENSE) file for details.

---

<div align="center">

Made with ❤️ by **KenzzXD** · Dibuat dengan ❤️ oleh **KenzzXD**

</div>
