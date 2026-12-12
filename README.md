# MorphImage

Offline Android image converter. Images are processed locally on the device; no upload or server connection is used.

## Supported formats

- Input: formats supported by the Android device image decoder (commonly JPEG, PNG, WebP, GIF first frame, and HEIF/HEIC on supported Android versions).
- Output: JPEG, PNG, WebP, BMP, and AVIF on Android 12+.

Some formats depend on Android version and device codecs. Animated images are converted as a still image (first frame).

## Build

Open the project in Android Studio, or run `gradle assembleDebug` with JDK 17 and Gradle 8.9+.
