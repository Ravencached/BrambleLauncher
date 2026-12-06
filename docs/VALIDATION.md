# Validation scope

Base release: `0.2.0-alpha.5-base`, Android 11 minimum, compile/target SDK 35.

The public base build passes nine JVM tests (state rules and bounded EPUB parsing) and Android lint with zero errors (four warnings). Release preparation verifies that the APK contains the starter story, an empty companion catalog, no nested APKs, and no INTERNET or REQUEST_INSTALL_PACKAGES permission. A clean source-only checkout was built before publication. The exact public APK also passed a disposable-emulator smoke check of its home, bookshelf, starter text, night mode, next chapter and return to bookshelf.

Earlier bundled/debug variants have additional Android instrumentation evidence for managed policy, app availability, PIN-clock resistance, parent-session expiry, imports, reader controls, package integrity and real-app launches. A recent focused disposable-emulator run passed both adult-exit/session and single-package catalog-eligibility tests. Those runs are useful development evidence, not tests of every byte or behavior of the public base artifact.

Physical ARM64 review covered the launcher in portrait/landscape, immersive bars and edge-swipe navigation, default Home surviving reboot, a LineageOS taskbar preference, and GCompris reaching its welcome screen. Proprietary games were installed separately on a private test device and are not part of this repository or release.

One real-app community-VM suite passed 37/38 assertions, with a remaining KidOrb cold touch-Home failure. Production enrollment/recovery, full system-surface containment, accessibility, storage failures, codecs/audio, performance and battery remain unvalidated. See [SECURITY.md](../SECURITY.md). No claim of 100% testing or security follows from these results.

Public screenshots use demonstration content. Reader/parent portrait captures come from an earlier VM alpha and show visible navigation bars; the current app uses immersive mode. The landscape image shows separately installed apps and is not a claim that their APKs are bundled.
