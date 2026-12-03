# Pocket Notes

A small, offline-first Android notetaker. Notes stay in the app's private SQLite database; no account or network access is needed.

## Features

- Create and edit notes with automatic saving
- Search note titles and text
- Pin important notes
- Delete notes with a confirmation
- Responsive note cards and a distraction-free editor
- Dark appearance by default with matching adaptive and themed app icons
- Android 8.0 (API 26) and later

## Build

Install JDK 17 or later and Android SDK Platform 35, then run:

```sh
./gradlew assembleRelease
```

Without signing variables, the APK is unsigned. Set `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` to sign it. For GitHub Actions releases, add repository secrets named `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`; the workflow attaches the APK to the release.

## GitHub release

Push a version tag such as `v0.3`. The included GitHub Actions workflow builds a signed release APK and attaches it to a GitHub Release.
