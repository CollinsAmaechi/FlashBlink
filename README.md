# FlashBlink

A lightweight native Android flashlight app with steady torch mode and adjustable blinking.

## Features
- Turn the rear camera torch on and off.
- Start and stop blinking.
- Adjust blink interval from 100 ms to 2,000 ms.
- Stops blinking when the app leaves the foreground.

## Build
Requires JDK 17 and Android SDK Platform 35.

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions
Push this repository to the `main` branch or run **Build FlashBlink APK** manually from the Actions tab. The workflow builds a debug APK, uploads a 30-day workflow artifact, and attaches the APK to a GitHub Release.

## Permissions
The app requests Android's Camera permission because the system camera torch API requires it. It does not capture photos or video.
