# 四时小路 · 小路之声 / KomichiPlayer

[![Ko-fi](https://img.shields.io/badge/Ko--fi-Buy%20me%20a%20Cold%20Cola-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white)](https://ko-fi.com/arakiw)

[简体中文](README.md) | [English](README.en.md)

Voice of Komichi (小路之声 / KomichiPlayer) is an unofficial native Android fan
app built around the public 四时小路 (Komichi) content ecosystem. It brings together
music playback, public live-room information, activity updates, offline media
entry points, multilingual UI, widgets, notifications, and a Shimeji-inspired
desktop mascot.

The application is written in Kotlin with Jetpack Compose and Media3. It does
not use a WebView as its main interface.

> This repository is not affiliated with Bilibili or any linked creator or
> website. See [NOTICE.md](NOTICE.md) before redistributing branded assets.

## Features

- Native Media3 playback with playlist, favorites, seek, repeat, shuffle, and
  system media controls.
- Bilibili profile, live-room, activity, and notification entry points.
- Optional in-app Bilibili sign-in; SESSDATA remains in Android private app
  storage and is never committed to this repository.
- Live reminders and periodic content synchronization with offline JSON
  fallbacks.
- Simplified Chinese, Traditional Chinese, English, and Japanese UI.
- Home-screen widgets and a global overlay mascot with walking, climbing,
  hanging, edge snapping, and drag states.
- Local recordings and encrypted easter-egg media support. Media files are not
  included in the public repository.

## Public-source privacy changes

This public tree was prepared from the private development workspace with the
following removed or replaced:

- absolute Windows paths, phone serial numbers, download directories, caches,
  build output, APKs, and local configuration;
- debug/release signing files and all service credentials;
- real SESSDATA and user preferences;
- private video packages and original character/cover artwork.

Buildable procedural placeholder artwork is included instead. Run
`python tools/generate_placeholder_assets.py` to regenerate it.

The private KVE media decryption key is not included. If you own a compatible
media pack, provide it outside the repository through either the
`KVE_KEY_BASE64` environment variable or a private entry with the same name in
your user-level Gradle properties file (`~/.gradle/gradle.properties`). Never
commit that value.

## Requirements

- JDK 17
- Android SDK 35
- Android 7.0 / API 24 or newer for the app

Create `local.properties` in the repository root:

```properties
sdk.dir=/absolute/path/to/your/Android/Sdk
```

On Windows:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

On macOS or Linux:

```bash
chmod +x gradlew
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

The included GitHub Actions workflow also builds a downloadable debug APK
artifact for every push to `main`.

## Repository layout

```text
app/src/main/java/live/komichi/player/   Kotlin application code
app/src/main/res/                        Android resources and placeholders
app/src/main/assets/                     Offline JSON fallback data
app/src/test/                            Unit tests
app/src/androidTest/                     Instrumentation tests
tools/                                   Reproducible public asset generator
.github/workflows/                       CI build
```

## External data sources

The app can read public content or open pages from Bilibili, `komichi.live`,
`komichi.cn`, `komichi-vup.com`, and other destinations listed in the offline
metadata. Availability and terms are controlled by those services.

## Contributing

Bug reports and pull requests are welcome. Do not attach login cookies, private
videos, copyrighted character sheets, or production signing keys. Keep new UI
strings synchronized across all four supported languages.

## License

Source code and procedural placeholder assets are available under the
[MIT License](LICENSE). External names, trademarks, linked content, and assets
noted in [NOTICE.md](NOTICE.md) are not granted under that license.

## Support

This project is 100% free and open source (tips are purely voluntary). If you find it useful, you can buy me a cold cola on Ko-fi:

[![Ko-fi](https://img.shields.io/badge/Ko--fi-Buy%20me%20a%20Cold%20Cola-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white)](https://ko-fi.com/arakiw)
