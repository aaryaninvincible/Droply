# Droply

Share files, links and installed apps from Android without creating an account. Droply collects what you want to send and hands it to the Android share sheet.

<p align="center"><img src="screenshots/01-main.png" width="260" alt="Droply file selection screen"></p>

## Try it

1. Select a photo in your gallery and choose **Share → Droply**, or select files from the Send screen.
2. Review the selection, then choose a destination app from the system share sheet.
3. To explore device discovery, set a name and emoji in Profile and open Nearby on two devices with the required permissions.

**Nearby currently supports discovery only.** Direct device-to-device transfer is still pending.

## Build from source

Use Android Studio with SDK 36 and JDK 17. The app targets devices running Android 8.0 (API 26) or later.

| Platform | Debug build |
| --- | --- |
| Windows | `.\gradlew.bat assembleDebug` |
| macOS or Linux | `./gradlew assembleDebug` |

The debug APK is written to `app/build/outputs/apk/debug/`.

## Implementation

- Kotlin, Jetpack Compose and Navigation 3 power the Send, Nearby and Profile screens.
- Android share intents accept single and multiple items. FileProvider handles file access.
- Google Nearby Connections handles discovery. App sharing supports split APK bundles.

## License

No license has been specified. Contact the author before reusing or redistributing the code.
