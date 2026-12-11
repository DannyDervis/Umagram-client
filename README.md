<p align="center">
  <img src="docs/banner.gif" alt="Umagramm" width="640">
</p>

<h1 align="center">Umagramm</h1>

<p align="center">
  An unofficial, customizable Telegram client for Android — fast, 64-bit, with deep
  interface theming. A fork of
  <a href="https://github.com/exteraSquad/exteraGram">exteraGram</a>, which is itself built on the
  <a href="https://github.com/DrKLO/Telegram">official Telegram for Android sources</a>.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-7.0%2B-green.svg" alt="Android 7.0+">
  <img src="https://img.shields.io/badge/ABI-arm64%20%7C%20x86__64-blue.svg" alt="ABIs">
  <img src="https://img.shields.io/badge/License-GPL--3.0--or--later-orange.svg" alt="License">
</p>

## What it is

A full Telegram client — everything the original has (chats, channels, calls, folders, secret
chats) plus a custom layer of theming and conveniences on top. Not a wrapper or a web view: a
native app built from Telegram's own sources.

## Highlights

- **Custom header mascot** — set your own PNG image in the chat-list header (your own upload, not
  from a preset pack), up to three, with size control.
- **Custom fonts** — load your own `.ttf` / `.otf` across the whole interface.
- **Reworked UI** — pill-shaped bottom bar, custom themes and accents.
- **Quiet hours** — scheduled silent mode (e.g. 23:00–08:00).
- **Custom app icons** — 15 original variants to choose from.

## Privacy & security

- **Open source.** Every line that ships is in this repository and can be audited and rebuilt.
- **No ads, no third-party analytics or tracking SDKs** are added by Umagramm.
- **No account, sign-up or personal data is collected by this project.** The app talks to Telegram's
  servers exactly as the official client does; nothing about you is sent to the developer.
- **No passwords or codes are handled outside Telegram's own login.** Umagramm never asks for
  credentials for anything else.
- **Your own keys.** Builds use the developer's personal Telegram `APP_ID` / `APP_HASH`; these are
  kept out of the repository (see `.gitignore`). Build your own copy with your own keys — see below.

## Tech

- **Languages:** Java (Telegram core) + Kotlin 2.3.20 (customization layer).
- **Android:** `minSdk` 24 (Android 7.0 Nougat and up), `targetSdk` 36, `compileSdk` 37.
- **ABIs:** `arm64-v8a` and `x86_64` (64-bit); `armeabi-v7a` (32-bit) builds available.
- **Build:** Gradle, native code via the Android NDK.

## Building

### Requirements

- Android Studio (Android Gradle Plugin 9.1), or JDK 17 and the command line
- Android SDK 36 and NDK 29.0.14206865
- Python 3.11 for the `full` flavor, on `PATH` as `python3.11` or set as `python.build` in
  `local.properties`

### Steps

1. Clone with submodules:
   ```bash
   git clone --recursive --shallow-submodules https://github.com/DannyDervis/Umagramm-client.git
   ```
   If you cloned without `--recursive`:
   ```bash
   git submodule update --init --recursive --depth=1
   ```
2. Create a file named `API_KEYS` in the repository root:
   ```
   APP_ID = 123456
   APP_HASH = "abcdef0123456789abcdef0123456789"
   MAPS_V2_API = your-google-maps-key

   SIGNING_KEY_PASSWORD = key-password
   SIGNING_KEY_ALIAS = key-alias
   SIGNING_KEY_STORE_PASSWORD = keystore-password
   ```
   Get your own `APP_ID` and `APP_HASH` at <https://core.telegram.org/api/obtaining_api_id>. Do not
   ship builds with someone else's keys.
3. [Generate a signing key](https://developer.android.com/studio/publish/app-signing#generate-key)
   and save the keystore as `TMessagesProj/config/exteraGram.jks`.
4. Build:
   ```bash
   ./gradlew :TMessagesProj:assembleFullArm64Debug
   ```
   The APK appears in `TMessagesProj/build/outputs/apk/`.

## Credits

Based on [exteraGram](https://github.com/exteraSquad/exteraGram) by the exteraSquad, which is based
on [Telegram for Android](https://github.com/DrKLO/Telegram). Thanks also to the projects exteraGram
itself credits: Catogram, Nekogram and OwlGram.

## License

[GNU General Public License v3.0 or later](LICENSE). Attribution and the exteraGram name and logo
are covered by the upstream [additional terms](ADDITIONAL_TERMS.md); Umagramm uses its own name and
icons and does not use the exteraGram branding.
