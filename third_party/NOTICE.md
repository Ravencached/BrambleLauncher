# Included applications

BrambleLauncher remains an MIT-licensed launcher. These independent applications are aggregated as their original signed APKs, not merged into Bramble's program code. Installation does not modify their authorship, licenses or signing identities.

| Application | Version | License | Corresponding source |
| --- | --- | --- | --- |
| KidOrb — Wian Broes | v509 | GPL-3.0-or-later | `sources/com.wian.kidorb_509_src.tar.gz` |
| GCompris — KDE / GCompris contributors | 26.2 | AGPL-3.0-only; assets/dependencies have their own compatible notices | `sources/net.gcompris.full_260201_src.tar.gz` |
| Jellyfin for Android — Jellyfin contributors | 2.7.3 | GPL-2.0-or-later | `sources/org.jellyfin.mobile_2070399_src.tar.gz` |

Exact APK hashes, signing certificate fingerprints, upstream URLs and source archive hashes are in [apps.json](apps.json). The corresponding source archives were obtained from F-Droid alongside the pinned APK versions. They include their original build metadata, copyright notices and dependency licensing. Do not remove those notices or distribute an APK bundle without its accompanying source material and notices.

`python tools/Prepare-IncludedApps.py --sources` reproduces the pinned local files. This is a development/build action; Bramble itself does not download applications or have a network permission. The APK includes a parent-only credits page with the upstream and corresponding-source locations. Source archives remain alongside the distributable in the local review bundle.

GCompris's bundled APK is ARM64-only. It is retained for the Tungsten target and is not represented as x86-compatible. KidOrb is architecture-independent; Jellyfin includes x86-64 and ARM builds. Jellyfin requires a separately configured server and a suitably restricted non-administrator user account.
