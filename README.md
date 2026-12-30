<p align="center">
  <img src="screenshots/01-main.png" width="280" alt="Droply file sharing app">
</p>

# Droply

A fast, no-login Android sharing app with an AMOLED-first interface.

## Highlights

- Share files, photos, videos, text, and links through Android's share sheet
- Receive incoming `SEND` and `SEND_MULTIPLE` shares
- Share installed apps and split APK bundles
- Discover nearby Droply users using Google Nearby Connections
- Custom display name and emoji avatar
- Send, Nearby, and Profile workflows in a dark Compose UI

## Tech Stack

- Kotlin
- Jetpack Compose
- Android Navigation 3
- Google Nearby Connections
- Android Storage and FileProvider APIs
- Coroutines

## Requirements

- Android 8.0+ (API 26)
- Android Studio with Android SDK 36
- JDK 17
- Nearby permission support on Android 12+

## Build

```bash
./gradlew assembleDebug
```

Windows:

```powershell
.\gradlew.bat assembleDebug
```

## Current Scope

Nearby mode discovers nearby devices but does not yet provide direct peer-to-peer file transfer. File transfer is currently handled through Android's system share sheet and compatible apps.

## License

License not yet specified. Contributions and reuse should be discussed before commercial use.

## Author

**Aaryan**
