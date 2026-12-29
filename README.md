# Droply

A no-login Android sharing app concept with a Nothing-inspired AMOLED interface.

## Included

- Pick one or many files with Android's document picker, then share through the system share sheet (including WhatsApp, Telegram, and other installed targets).
- Pick photos and videos, share text or links, and accept incoming Android `SEND` / `SEND_MULTIPLE` shares.
- Browse launchable user-installed apps and share their APK (or split APK bundle) through the system share sheet.
- Choose a saved display name and emoji avatar; a random anime name and avatar are generated on first launch.
- Black, red-accented Compose UI with Send, Nearby, and You screens.
- Nearby discovery while the Nearby screen is open: Droply advertises the chosen name and avatar and discovers other Droply users using Google Nearby Connections. Discovery stops when the user leaves the screen, pauses in the background, and resumes on return if the radar was left on.

## Build

Open this folder in Android Studio, or run `gradlew.bat assembleDebug` on Windows. The debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Current scope

Nearby discovery is connected, but nearby device-to-device file transfer, distance estimation, and live transfer speed/ETA are not implemented yet. Nearby Connections reports devices in radio range but does not provide a trustworthy distance in meters, so Droply shows presence only. Long-distance Droply-to-Droply transfers would need a hosted relay. For now, far sharing is handled by the Android share sheet and apps already on the phone. App sharing sends the app package file; recipients may need an installer, and split apps are shared as a ZIP bundle.
