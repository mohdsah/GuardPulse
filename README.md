# GuardPulse

Aplikasi Android untuk pengurusan ronda / patrol keselamatan (security guard patrol management).

**Version:** 1.9 (versionCode 15)  
**Package:** `com.guardpulse.app`  
**Min SDK:** 24 | **Target/Compile SDK:** 35

## Ciri-ciri utama

- Login & profil pengguna
- Shift Pagi / Malam
- Penjadualan ronda (Ronda) automatik dengan alarm & popup
- Tracking GPS lokasi
- Laporan dengan foto (photo stamp)
- Bunyi alarm tersuai
- Integrasi WhatsApp untuk kongsi laporan
- Notifikasi, foreground service, boot receiver
- **Auto-update** dari GitHub Releases (butang CHECK UPDATE di menu)

## Build APK automatik (GitHub Actions)

Setiap push ke branch `main` akan:

1. Build **Debug APK**
2. Upload sebagai **Artifact** (boleh download dari tab Actions)

### Cara dapatkan APK

1. Pergi ke tab **Actions** di repo ini
2. Klik workflow run yang berjaya
3. Download artifact **GuardPulse-debug**

Atau buat **Release** (tag contoh: `v1.10`):

1. GitHub → Releases → Draft a new release
2. Tag: `v1.10` (ikut versionName)
3. Publish → workflow akan attach APK ke release tersebut
4. App boleh detect & muat turun update secara automatik

### Trigger manual

Actions → Build APK → Run workflow

## Auto-update dalam app

- Buka menu drawer → **CHECK UPDATE**
- App akan query `https://api.github.com/repos/mohdsah/GuardPulse/releases/latest`
- Jika ada versionName lebih tinggi + ada fail `.apk`, dialog akan muncul
- User tekan **Muat turun & Pasang**

> Pastikan benarkan "Install unknown apps" untuk GuardPulse.

## Struktur projek

```
GuardPulse/
├── .github/workflows/build-apk.yml   ← CI build APK
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/guardpulse/app/
│       │   ├── SplashActivity.java
│       │   ├── LoginActivity.java
│       │   ├── MainActivity.java
│       │   ├── Ronda.java
│       │   ├── UpdateChecker.java    ← auto-update
│       │   └── ...
│       └── res/
├── build.gradle
├── settings.gradle
└── gradle/
```

## Build lokal

Buka di **Android Studio** atau:

```bash
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Nota

- Java 17 + AndroidX
- Permission lokasi, notifikasi, alarm, battery optimization diperlukan
- Fail media (logo, icon, bunyi) perlu ada dalam `res/`

---

Repo: https://github.com/mohdsah/GuardPulse
