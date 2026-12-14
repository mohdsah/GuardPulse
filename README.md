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
- Drawer menu & UI moden

## Struktur projek

```
GuardPulse/
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/guardpulse/app/
│       │   ├── SplashActivity.java
│       │   ├── LoginActivity.java
│       │   ├── MainActivity.java
│       │   ├── Ronda.java
│       │   ├── RondaPopupActivity.java
│       │   ├── AlarmReceiver.java
│       │   ├── AlarmSoundService.java
│       │   ├── ReportActivity.java
│       │   ├── ProfileActivity.java
│       │   └── PhotoStamp.java
│       └── res/
│           ├── layout/
│           ├── drawable/
│           ├── values/
│           └── ...
├── build.gradle
├── settings.gradle
└── gradle/
```

## Build

Buka projek ini di **Android Studio** (disyorkan Hedgehog / Iguana / lebih baharu) dan biarkan Gradle sync.

Atau dari terminal:

```bash
./gradlew assembleDebug
```

APK akan dihasilkan di `app/build/outputs/apk/debug/`.

## Nota

- Projek ini menggunakan Java 17 dan AndroidX.
- Pastikan permission lokasi, notifikasi, alarm dan battery optimization dibenarkan di peranti.
- Fail media (logo, icon, bunyi alarm) disertakan dalam `res/`.

---

Dicipta / dikemaskini untuk GitHub repository.
