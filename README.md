# BrambleLauncher

A colorful Android home screen for a child's tablet, with PIN-protected parent controls and a native offline ebook reader.

**Early alpha for supervised evaluation. This is an Android app, not an operating system or a production-certified parental-control system.**

[Download the base APK](https://github.com/Ravencached/BrambleLauncher/releases/tag/v0.2.0-alpha.5-base) · [User guide](docs/USER_GUIDE.md) · [Limitations and security](SECURITY.md) · [Roadmap](ROADMAP.md)

![Bramble landscape home](docs/screenshots/landscape.png)

The screenshot shows separately installed companion apps. **The base APK includes no companion APKs, games, app store, Google services, or firmware.**

## What works

- Painted woodland home with colorful app cards, portrait layout and a dedicated landscape layout.
- Parents choose installed apps and their order; approvals bind to the app's signing identity.
- Parent PIN, offline recovery code, escalating failed-attempt delays, and short foreground-only parent sessions.
- **Adult exit** after parent authentication: open Android settings or choose a different default Home app.
- Built-in offline EPUB/TXT reader with a starter story, chapters, saved position, font size, and day/night modes.
- Immersive display with system navigation temporarily revealed by an edge swipe.
- Device-owner/lock-task implementation and guarded disposable-emulator testing for continued development.

The default Home role can make Bramble appear after Android starts and unlocks. Ordinary launcher installation alone does not restrict Android or prevent exits.

## Install the base alpha

Requires Android 11 or newer. Download `Bramble-0.2.0-alpha.5-base.apk` from [Releases](https://github.com/Ravencached/BrambleLauncher/releases/tag/v0.2.0-alpha.5-base). Install it as an ordinary app, open Parent, set a PIN and save the recovery code off-device, then choose which already-installed apps to show. Optionally select Bramble under Android's default Home-app setting.

The alpha is signed with a development key and is not debuggable or test-only. **Do not enroll the public alpha as a physical device owner:** signed production updates, enrollment and independent managed-device recovery remain unvalidated. Rebuilding with another signing key cannot update an existing installation signed with the published key.

## Build

Use JDK 17 and Android SDK platform 35/build tools 35.0.0. Set `ANDROID_HOME` (or `sdk.dir` in an untracked `local.properties`), then:

```sh
./gradlew :app:assembleBase :app:testBaseUnitTest :app:lintBase
```

On Windows, use `gradlew.bat`. Output: `app/build/outputs/apk/base/app-base.apk`. The wrapper pins Gradle 8.11.1 and its distribution checksum. AGP 8.9.2 and Kotlin 2.1.20 are pinned. The base build does not download or require companion APKs.

The optional Windows bootstrap uses project-local tools:

```powershell
.\tools\Bootstrap.ps1 -InstallSdk
.\tools\Build.ps1 -Tasks ':app:assembleBase',':app:testBaseUnitTest',':app:lintBase'
```

The SDK bootstrap also installs the project's test emulator images. Review Android SDK licenses when prompted.

## Companion apps

Install apps separately through a legitimate parent-controlled source and approve them in Parent. The base build does not automatically approve new installs or advertise uninstalled apps. It excludes browsers, known stores, Settings and Aurora Store from the approval catalog. Embedded ads, purchases, links, accounts and content inside approved apps still need parent review.

An optional bundled development variant can be recreated with `python tools/Prepare-IncludedApps.py --sources`, followed by `./gradlew :app:assembleAlpha`. It obtains hash-pinned original KidOrb, ARM64 GCompris and optional Jellyfin APKs with their corresponding sources. Those binary/source downloads are ignored by Git; preserve the accompanying sources and notices if redistributing that variant. The published base release contains none of these APKs.

## Screens and testing

<img src="docs/screenshots/07-bookshelf.png" width="260" alt="Bookshelf"> <img src="docs/screenshots/08-reader-day.png" width="260" alt="Day reader"> <img src="docs/screenshots/09-reader-night.png" width="260" alt="Night reader">

The project has been exercised on AOSP Android 11/15 emulators, a community LineageOS 24.0 x86-64 VM, and an ARM64 Fire HD 10 running LineageOS. Device-specific results do not establish universal compatibility or ROM support. [Validation scope](docs/VALIDATION.md).

## License

Bramble source and its original starter story are MIT licensed; see [LICENSE](LICENSE). The painted background was generated for this project. Android and companion-app names/icons belong to their respective owners. Optional companion binaries retain their upstream licenses and signatures; [notices](third_party/NOTICE.md).
