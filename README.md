<div align="center">

<img src="./app/src/main/res/drawable-nodpi/alia_logo.png" alt="Alia logo" title="Alia logo" width="96"/>

# Alia

### Liquid Glass & AMOLED Manga Reader for Android

A standalone UI remake of [Mihon](https://github.com/mihonapp/mihon) bringing Liquid Glass surfaces, progressive edge blur, a floating navigation dock with a stacked Continue Reading pill, redesigned grouped-card settings, and high refresh rate support — while preserving Mihon's reader core, extension/source compatibility, trackers, and backups.

[![Latest Release](https://img.shields.io/github/v/release/Yuyumi-lulu/alia-reader?label=Release&labelColor=18181B&color=2563EB)](https://github.com/Yuyumi-lulu/alia-reader/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Yuyumi-lulu/alia-reader/total?label=Downloads&labelColor=18181B&color=0D1117&logo=github&logoColor=FFFFFF)](https://github.com/Yuyumi-lulu/alia-reader/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/Yuyumi-lulu/alia-reader/build-apk.yml?branch=main&label=Build&labelColor=18181B)](https://github.com/Yuyumi-lulu/alia-reader/actions/workflows/build-apk.yml)
[![License: Apache-2.0](https://img.shields.io/github/license/Yuyumi-lulu/alia-reader?labelColor=18181B&color=0877d2)](./LICENSE)

*Requires Android 8.0 (API 26) or higher. Full AGSL Liquid Glass refraction and masked progressive blur require Android 13+ (API 33+); hardware backdrop blur and cross-window blur require Android 12+ (API 31+). Clean translucent fallbacks are used on Android 11 and older or when blur is turned off.*

</div>

## Download

- **Release APKs:** [GitHub Releases](https://github.com/Yuyumi-lulu/alia-reader/releases) — provides the universal `Alia-v<version>.apk` plus `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` ABI splits (current release: `v0.4.2`).
- **Debug APKs:** Download the `alia-debug-apk` artifact from the latest [Build Alia APK](https://github.com/Yuyumi-lulu/alia-reader/actions/workflows/build-apk.yml) workflow run on `main`.

### Co-installability & Signing Notes

- **Application IDs:** `com.alia.reader` (release), `com.alia.reader.dev` (debug), and `com.alia.reader.foss` (FOSS). Alia installs cleanly alongside official Mihon (`app.mihon`).
- **Standalone Build Flags:** Builds pass `-Pinclude-telemetry=false -Penable-updater=false`, disabling telemetry/Crashlytics and upstream Mihon's in-app updater.
- **Signing:** When custom release signing secrets are not configured in GitHub Actions, release APKs fall back to an ephemeral debug keystore. Upgrading across builds signed with different keys requires creating a backup (`.tachibk`), reinstalling, and restoring the backup.

## What's Changed in Alia

### Liquid Glass & Progressive Edge Blur

- Real-time refractive Liquid Glass surfaces (AGSL lens refraction, chromatic dispersion, specular rim highlights, and contact shadows on Android 13+ / API 33+) powered by the vendored Apache-2.0 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) engine (`AliaLiquidGlass.kt`).
- Top and bottom progressive edge blur built on 3 cached native Skia hardware Gaussian blur bands (`0.5x` downscale with a full-resolution entering band) chained with a premultiplied-alpha AGSL `smootherstep` mask on API 33+ and stepped `DstIn` blur bands on API 31–32 (`LiquidGlassBackdrop.kt`):
  - Top-edge progressive blur across scrollable app screens so lists and covers fade softly beneath headers and status bars (opted out on full-screen image/detail screens such as `MangaScreen` and `MangaCoverDialog`).
  - Bottom progressive blur strip strictly below the stacked Continue Reading pill.
- Runtime controls in **Settings → Appearance**: **Liquid Glass / Blur** master toggle (switching cleanly to translucent tinted fallbacks when off or on API < 31) and **Reduce dock animations** toggle for instant indicator transitions.

### Floating Navigation Dock & Continue Reading Pill

- Floating capsule bottom navigation bar (**Library**, **Updates**, **History**, **Browse**, **More**) with safe-area navigation bar insets, horizontal scrub/drag tab switching, haptics, and a persistently mounted lifted refractive selection pill optimized for stutter-free interaction (`FloatingBottomNavBar.kt`).
- Slim **Continue Reading** mini-pill stacked directly above the floating dock displaying cover thumbnail, manga title, and current/last-read chapter label (`ContinueReadingPill.kt`):
  - Tap or swipe up for a smooth upward expansion transition straight into the Reader at the last unread page.
  - Swipe down or tap close to dismiss until another chapter is read.

### Typography, Themes, Glass Bubble Controls & Reader HUD

- Bold, larger top-level screen headers (`AliaTypography.kt`) paired with Light, Dark, and pitch-black **AMOLED** surface tokens (`AliaColorScheme.kt`).
- Floating circular/pill glass bubble action buttons with spring press-scale touch animations (`GlassBubbleButton.kt`).
- Frosted glass **Reader HUD** overlays (top/bottom bars, chapter navigator, dialogs, and bottom sheets with API 31+ cross-window blur where supported) keeping the manga page canvas untouched.

### Redesigned Settings, More & Simplified About

- Clean-room grouped-card UI across **More**, **Settings**, **Settings Search**, and preference sub-screens with large collapsing page headers, search pill bar, custom `AliaSwitch`, and hairline dividers (`SettingsGroupComponents.kt`).
- Simplified **About** screen displaying only the Alia logo, app version (tap to copy debug info), and **Open source licenses** (removed upstream Mihon updater, What's new, Privacy policy, and social links).
- Removed **Support Us** from the **More** screen.

### High Refresh Rate Support

- User-selectable **Refresh rate** preference in **Settings → Appearance** (`System default`, `60 Hz`, `90 Hz`, `120 Hz`, or `Max available` with detected panel peak) applied safely at the current display resolution via `WindowManager.LayoutParams.preferredDisplayModeId` (`DisplayRefreshRateController.kt`).

### Custom Alia Branding & Artwork

- Custom Alia app logo (`alia_logo.png`), adaptive launcher icon (`#F8F3ED` background with black katakana アリア foreground), monochrome/splash icon, and notification icon.

## Preserved Mihon Core

- Local manga and comic reading (`CBZ`, `CBR`, `EPUB`, folders, and `ComicInfo.xml`).
- Full extension/source API compatibility (`source-api`), multiple reader viewers and directions, auto-scroll, dual-page view, experimental high-quality reader renderer, and modern image decoding (AVIF, JPEG XL, HEIF, JPEG 2000).
- Trackers ([MangaBaka](https://mangabaka.org), [MyAnimeList](https://myanimelist.net/), [AniList](https://anilist.co/), [Kitsu](https://kitsu.app/), [MangaUpdates](https://mangaupdates.com), [Shikimori](https://shikimori.one), [Bangumi](https://bgm.tv/), and [Hikka](https://hikka.io/), plus Komga, Kavita, and Suwayomi) with intact OAuth callback schemes.
- Categories, scheduled library updates, offline downloads, and `.tachibk` backup/restore compatibility.

## Building from Source & CI

### Prerequisites

- JDK 21 (see [`.github/.java-version`](./.github/.java-version))
- Android SDK (`minSdk 26`, `targetSdk 36`, `compileSdk 37.2`)

### Gradle Commands

```bash
# Format, unit tests, and database migration checks
./gradlew spotlessCheck testDebugUnitTest verifySqlDelightMigration -Pinclude-telemetry=false -Penable-updater=false

# Full verification suite (including Android Lint)
./gradlew check -Pinclude-telemetry=false -Penable-updater=false

# Build debug APKs (com.alia.reader.dev)
./gradlew :app:assembleDebug -Pinclude-telemetry=false -Penable-updater=false

# Build release APKs (com.alia.reader)
./gradlew :app:assembleRelease -Pinclude-telemetry=false -Penable-updater=false
```

### GitHub Actions (`.github/workflows/build-apk.yml`)

- Pushes and pull requests to `main` run `spotlessCheck`, `testDebugUnitTest`, and `verifySqlDelightMigration`, then build and upload debug APKs (`alia-debug-apk`).
- Pushing a `v*` tag (or manually triggering `workflow_dispatch` with `release` or `both`) builds release APKs and the R8 mapping (`alia-release-apk`, `alia-release-mapping`), verifies signatures, and attaches the APKs to the GitHub Release.
- Optional release signing is supported locally via `keystore.properties` or `RELEASE_KEYSTORE_*` environment variables, and in GitHub Actions via secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, or `DEBUG_KEYSTORE_BASE64`).

## Credits & Attribution

See [`CREDITS-REMAKE.md`](./CREDITS-REMAKE.md) for the full attribution log.

- **Mihon** ([mihonapp/mihon](https://github.com/mihonapp/mihon), Apache-2.0) — upstream base application and contributors.
- **Kyant0/AndroidLiquidGlass** ([Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass), Apache-2.0) — vendored backdrop engine powering AGSL liquid glass refraction, dispersion, and highlights.
- **BitChord / BitChord-local** ([Yuyumi-lulu/BitChord-local](https://github.com/Yuyumi-lulu/BitChord-local), GPL-3.0) — visual and aesthetic inspiration only. All Alia UI components are clean-room Apache-2.0 implementations with no GPL source code or proprietary assets copied.

## Disclaimer

The developer(s) of this application do not have any affiliation with the content providers available, and this application hosts zero content.

## License

Licensed under the Apache License, Version 2.0. See [`LICENSE`](./LICENSE) for the full text.

```text
Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
