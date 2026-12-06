# Security and current limitations

Bramble is an early alpha for supervised evaluation. It is not certified child containment, an OS, or a substitute for parental review of applications.

## Ordinary launcher and managed mode

The public base APK installs as an ordinary launcher. Default Home selection and immersive mode improve navigation and presentation; they do not prevent Android settings, notifications, Recents or other system surfaces from being reached. LineageOS's taskbar switch is an OS preference, not an APK security boundary.

Device-owner mode uses lock task, approved package/signing identities, persistent Home and supported user restrictions. This code has disposable-emulator coverage, but production enrollment, signed updates and independent recovery remain unfinished. Do not enroll the public alpha as a physical device owner. Its parent exit intentionally does not silently dismantle managed-owner restrictions.

## Parent authentication

PIN and recovery verifiers use PBKDF2-HMAC-SHA256 (210,000 iterations, random salt), followed by an Android Keystore HMAC. Plaintext credentials are not stored. Recovery codes rotate when changing the PIN. Backup/device transfer are excluded.

Five incorrect attempts start a 30-second delay; repeated failures increase the delay up to 15 minutes. Parent sessions expire after two minutes and close when Bramble leaves the foreground. Session-generation checks invalidate stale authentication/action callbacks. Parent pages and sensitive dialogs use FLAG_SECURE. Documentation captures used an explicitly invoked emulator-only test harness and empty PIN fields, not weakened production windows.

## Reader

Books are parsed with ZIP/XML size and entry limits, path validation and rejection of encrypted EPUB entries and XML document declarations. Rendering uses native text and bounded local images, with no WebView, JavaScript, active web links or network images. This is a basic reflowable reader, not full EPUB conformance. Keep original book files: uninstalling or clearing Bramble loses its private library and progress.

## Known gaps

- A KidOrb cold-start touch-Home return failed one community-VM check; its cause remains unresolved.
- GCompris reached its welcome screen on ARM64, but its full activity library and managed navigation are not validated.
- Jellyfin synthetic video playback was verified in a locked VM. Audible output, casting, DRM, every codec and physical-device playback are not certified.
- Storage-failure, reboot/process-death, hardware/system-surface, accessibility, performance and battery matrices are incomplete.
- Screen-time schedules, remote management, cloud backup and production update infrastructure are not implemented.
- Approved third-party apps retain their own ads, paid content, accounts, web content and permissions. Bramble does not sanitize them.

For a security-sensitive issue, use GitHub's private vulnerability reporting if enabled rather than posting credentials, recovery codes, personal logs or exploit details publicly. Never include real child information in reports.
