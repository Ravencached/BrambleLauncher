# Bramble base alpha: user guide

The base edition is the launcher and offline reader. It is an Android app; it does not install an OS, Google services, stores or companion APKs.

## First setup

Install the APK as an ordinary application, open **Parent**, create a 6–12 digit PIN, and save its offline recovery code off-device. Parent chooses which already-installed apps appear, and can reorder them with the arrows. Review each app's content, ads, purchases and app-discovery links before approving it. New unrelated installs are not automatically approved.

Set Bramble as Android's default Home app if you want Home and startup-after-unlock to open it. The exact setting depends on Android. This does not turn ordinary launcher mode into a locked child environment. Do not provision the public alpha as a physical device owner.

## Child home

![Child home example with separately installed apps](screenshots/01-child-home.png)

Tap an approved app card to launch the original installed app. Missing or suspended packages and changed signing identities are hidden. The base build has no starter app approvals; the example screenshot comes from a separately configured demonstration environment.

The wide landscape layout puts the heading, Parent and reading controls at the side, with compact app cards beside them. Turn on Android Auto-rotate if the tablet is locked to one orientation. System bars are normally hidden while Bramble has focus; swipe from an edge to reveal navigation temporarily. Companion apps control their own display behavior.

## Parent access and adult exit

![Empty parent PIN dialog](screenshots/02-parent-pin.png)

Open **Parent**, enter the PIN, then choose **Adult exit** near the top. **Android settings** opens the tablet settings. **Choose Home app** lets an adult select another default launcher. **Stay in Bramble** cancels. Returning from another app closes parent access; unlock again to make changes. Managed-owner mode requires its separate administrator recovery procedure.

Sessions expire after two minutes. Five wrong attempts start a 30-second wait, with repeated failures increasing it up to 15 minutes. **Forgot PIN** accepts the saved offline recovery code and lets the parent set a new PIN. PIN changes rotate the code. There is no cloud/email reset. Normal parent screens block screenshots; the empty-input screenshot above was captured using an explicitly invoked documentation-only test harness in a disposable VM.

## Installed app choices

![Parent approval controls](screenshots/04-parent-apps.png)

Check or uncheck installed apps under **Your child's apps**. Hiding does not uninstall or erase an app. Arrows change card order. Browsers, known stores, Settings and Aurora are excluded from the catalog. Approved apps may still contain embedded online content, advertisements or store suggestions: Bramble cannot rewrite another app's interface. The base release does not show the optional bundled-app installation section pictured in some older demonstration captures.

## Books and reading

![Bookshelf](screenshots/07-bookshelf.png)

The original starter story, **The Fox and the Little Lantern**, has three chapters. Use **Read a story** (or **Read a little story** on an otherwise empty home), then tap its cover. **Books** returns to the shelf and **Home** returns to the garden.

![Day reader](screenshots/08-reader-day.png)

Use **Previous/Next** and **Chapters** to navigate, **A−/A+** to adjust text size, and **Night/Day** to change the reading background. Chapter and scroll position are saved. Reflow after changing the font can shift the restored position.

![Night reader](screenshots/09-reader-night.png)

![Chapters](screenshots/10-chapters.png)

In Parent's **Story corner**, show/hide the bookshelf, import an EPUB or TXT file, or remove an imported book. After Android's document picker returns, unlock Parent again and choose **Finish adding selected book**. The selected file is copied privately; the original remains unchanged. Finish before restarting the app. Imports are available during ordinary setup; managed mode does not open the external picker.

![Parent book controls](screenshots/05-parent-books.png)

Limits: EPUB up to 64 MiB, UTF-8 TXT up to 8 MiB, 100 imported books, 200 EPUB spine items, 2,048 ZIP entries and 128 MiB expanded archive data, with additional per-entry/chapter/image bounds. No PDF, DRM/encrypted EPUBs (including currently rejected font obfuscation), full CSS/fixed-layout fidelity, interactive books, remote images or text-to-speech. JavaScript and active links are not rendered. Some large/unsupported illustrations may be omitted.

Deleting an imported book removes Bramble's copy, not the original. The starter story cannot be deleted, but the shelf can be hidden. There is no cloud sync/backup; clearing app storage or uninstalling loses books, progress and settings. Keep originals elsewhere.

## Jellyfin and other companions

Install companions separately. Jellyfin requires a trusted server and a restricted non-administrator child account; Bramble does not filter its library. Other apps may require sign-in, Google services, subscriptions or additional downloads. Parent handles those outside child use. Only synthetic Jellyfin video playback was verified in the managed VM; audio, casting, DRM and physical-device codec behavior remain separate checks.

## Troubleshooting and limitations

| Symptom | Check |
|---|---|
| App absent | Installed, enabled, approved, correct CPU architecture and signing identity? |
| PIN page closes | Foreground changes and the two-minute limit close parent access. |
| Can't leave Bramble as Home | Unlock Parent → Adult exit → Choose Home app. |
| App won't install | Check Android minimum version and CPU ABI; the emulator and tablet may differ. |
| Book rejected | Check its format, size, encryption and archive structure. Keep the original. |
| App opens external content | Review that app's own settings; approval does not sanitize its content. |

Screen-time and bedtime schedules, signed production updates, remote management and independent production owner recovery are unfinished. See [security](../SECURITY.md), [validation](VALIDATION.md) and [roadmap](../ROADMAP.md). No firmware or tablet flashing instructions are included.
