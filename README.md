# Mapdroid

Aplikasi Android peta vektor berbasis [MapLibre Native](https://maplibre.org) yang terhubung dengan layanan vector tile MVT dari [mvt_peta](https://github.com/zahranur4/mvt_peta).

## Fitur Utama

1. **GitHub Workflow Auto Tag & Release APK**
   - Konfigurasi workflow berada di [`.github/workflows/release.yml`](.github/workflows/release.yml).
   - Berjalan otomatis setiap kali ada `push` ke branch `main` atau secara manual lewat `workflow_dispatch`.
   - Membuat tag versi otomatis (`v1.0.<run_number>`), membangun release APK (`assembleRelease`), dan mengunggah `mapdroid.apk` serta `mapdroid-<tag>.apk` ke halaman GitHub Releases.
   - Link unduh langsung rilis terbaru:
     ```
     https://github.com/zahranur4/mapdroid/releases/latest/download/mapdroid.apk
     ```

2. **Landing Page (`index.html`) Berbasis `croot.js`**
   - Menggunakan [`index.html`](index.html), [`croot.js`](croot.js), dan [`js/main.js`](js/main.js).
   - Mengambil informasi rilis terbaru dari GitHub API menggunakan `getJSON` dari `croot.js`, lengkap dengan tautan unduh langsung APK dan panduan penggunaan.

3. **Aplikasi Android Peta MapLibre + Integrasi MVT (`mvt_peta`)**
   - Menggunakan **MapLibre Native Android SDK** (`org.maplibre.gl:android-sdk:11.5.2`).
   - Memuat vector tile MVT (`.pbf`) dari `https://zahranur4.github.io/mvt_peta/tiles/{z}/{x}/{y}.pbf` (`source-layer: lokasi`) untuk menampilkan layer area, rute, serta titik jemput dan tujuan di atas basemap.
   - Mendukung pergantian gaya peta (OpenFreeMap Liberty, Positron, Bright, dan MapLibre Demotiles), pelacakan lokasi GPS, kontrol zoom dan kompas, serta penandaan pin dengan tekan lama pada peta.

## Struktur Proyek

```
mapdroid/
├── .github/workflows/release.yml
├── app/
│   ├── build.gradle
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/zahranur/mapdroid/
│       │   ├── MapdroidApplication.kt
│       │   └── MainActivity.kt
│       └── res/
├── croot.js
├── js/
│   ├── croot.js
│   └── main.js
├── index.html
├── build.gradle
├── settings.gradle
└── README.md
```

## Build Lokal

Prasyarat: JDK 17+ dan Android SDK (API 34).

```bash
# Linux / macOS
./gradlew assembleRelease

# Windows PowerShell / CMD
.\gradlew.bat assembleRelease
```

Hasil APK berada di `app/build/outputs/apk/release/app-release.apk`.
