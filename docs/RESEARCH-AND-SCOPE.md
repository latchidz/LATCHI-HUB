> Historical Alpha1 research/build scope. For the current offline UI update and its limitations, see [UPGRADE-0.2.0.md](UPGRADE-0.2.0.md).

# LATCHI GameHub — research, choices and evidence

Research reference date: **2026-10-09, Africa/Algiers**. The external release data also contains later-dated entries, notably Winlator 11.3 dated 2026-12-10; those entries were not treated as already available at the reference date. This is a reproducible pinned integration, not an unqualified claim to contain the latest release of every project. Local build/test machines may have a different clock; raw log timestamps are retained as evidence rather than used to change the reference date.

## Why this foundation

**brunodev85/winlator-app, Winlator 11.2**, app commit `3981d86efa4f333b2a34a7da8b6521476cd8c8b9` (2026-09-25):
https://github.com/brunodev85/winlator-app/tree/3981d86efa4f333b2a34a7da8b6521476cd8c8b9

The parent Winlator repository delegates the Android application to a git submodule. Inspecting only the parent tree would incorrectly imply that source is absent. The selected app source exposes real Java/JNI rendering, local Wine containers, a Windows launch path and bundled component assets. It requires neither store login nor paid-feature unlocking and can be rebuilt and modified. These properties fit the user's explicit local phone/SD/guest requirement. They do **not** prove that it is faster than every competing stack on the owner's phone.

- Upstream source ZIP: 154,730,348 bytes; SHA-256 `9b0a026546d87e13a5622d05c65b513d651226a53f4add822f26909411703ba4`.
- Original rootfs: 65,254,618 bytes; SHA-256 `aeea2938cc63b0708cb2da999b5a0e3915229b6ab4eac13de061c87f34ffc1dc`.
- Source: https://github.com/brunodev85/winlator-app ; parent: https://github.com/brunodev85/winlator .

## Compared candidates

- **GameHub Lite 5.1.8** — https://github.com/Producdevity/gamehub-lite . Its README describes a patcher for proprietary GameHub 5.1.0, not complete engine source. Patching a closed APK would not give full inspectable control over the runtime. Package-name variants were not treated as distinct engines; no benchmark-app impersonation was adopted.
- **DeskHub 1.1.2** — https://github.com/hero942008/Desk-hub_windows-emulator-on-Android- . The inspected tree contains TypeScript/Vite interfaces and GameHub patch/extension projects; its marketing descriptions were not evidence of a complete buildable Rust emulator or measured native performance. Top-level licence identification was also unclear.
- **GameNative** — https://github.com/utkarshdalal/GameNative . GPL-3.0; release metadata before the reference date includes stable 1.2.1 and a 1.3.0 prerelease. Its store-integrated client was not necessary for a local-only guest workflow. No membership or paid feature was bypassed.
- **Winlator Ludashi 4.1** — https://github.com/StevenMXZ/Winlator-Ludashi . Source/build requirements were examined, including Bionic/Arm64EC/FEX options and larger runtime downloads. Package-spoofing variants and a more experimental stack were not adopted merely on the assumption of higher FPS. Later-dated 5.0 metadata was not treated as current at the reference date.
- **Cmod 13.1 / 13.1.1 APK line** — https://github.com/coffincolors/winlator . Source/release metadata was reviewed; additional fork-specific runtime complexity was not required for this first auditable build.

The decision is about fit, available source and a tractable native integration—not a benchmark ranking. Driver/compiler/runtime upgrades should be evaluated individually against actual games on a physical device.

## Implemented changes

- Independent application ID `dz.latchi.gh`, display version 0.1.0-alpha1 and internal code 33001 (above the upstream legacy-migration thresholds); Java/JNI namespace `com.winlator` is preserved for native symbols. No upstream or WiFi Mirror signing key was reused.
- Native guest dashboard, search, library, personal portrait/landscape splash, portrait/landscape layouts and sensor rotation across launcher, engine and advanced control screens.
- Automatic pinned download/verification, staging and activation; dedicated tagged LATCHI container; incomplete or corrupt unrelated containers are skipped without deleting their data. New container initialization is staged before activation.
- Phone/SD whole-directory selection. Direct readable storage can be used without copying, or the user can approve a complete copy including empty directories. Mapping preserves the selected game root, including sibling data for EXEs in subdirectories. Removing a library item never deletes a game.
- Profiles expose resolution, CPU translation preset, DXVK/WineD3D and supported graphics combinations. Default Adreno path is **Turnip + Gladio**, following the inspected upstream default; **Zink** and **Vortek** remain selectable alternatives. Identifier/config parsing and DOS-path mapping were checked against engine APIs. This is not a driver execution test.
- All CPU cores remain available to Android's scheduler. Balanced mode requests the public sustained-performance hint where supported. Public thermal-status warnings do not bypass throttling, governors or protection.
- Optional, off-by-default five-tap spatial sharpening. Existing scaling preserves the game's image proportions by default. No claim of AI, FSR, frame generation, a new temporal upscaler or a guaranteed quality/FPS increase.
- Effects-off rendering avoids unused offscreen buffers. Effect targets resize and release their framebuffer/texture allocation. Touch-control coordinates rescale on view size changes, and active touch bindings are cancelled. Physical input/rotation correctness remains unverified.
- Settings ZIP includes library/defaults/per-game profiles, supported engine-wide preferences, and validated touch/controller profiles. Single JSON entry, bounded compressed/decompressed reads, no arbitrary ZIP extraction. Staging and a private recovery journal protect interrupted multi-file restore. Legacy dashboard-only backups remain readable. Games, saves, Wine prefixes, advanced per-container configurations, custom soundfont files and downloaded drivers/components are outside this backup.
- Optional Steam start-menu installer removed. No account or store was added to the dashboard.

## Embedded native paths

A package rename alone would break several upstream Wine/glibc/graphics assets and a container link. `com.winlator` and `dz.latchi.gh` deliberately have the same byte length.

- Native app code is compiled for the independent package paths.
- Asset preparation verifies the original source ZIP and changes only matching equal-length absolute Android data-path strings/links in **seven** derived archives. It records original/derived hashes.
- First-run rootfs relocation validates exactly **165** listed files against original and derived SHA-256 values before activation. ELF offsets are not shifted; this is not an optimization or a DRM change.
- Archive payload/links/effective permissions were compared. Python tar repacking normalizes redundant file-type bits in 447 container archive mode headers; entry types and effective permission bits remain unchanged.
- Embedded `/data/data` paths are an upstream portability constraint. Secondary Android users, cloned-app spaces and unusual OEM storage layouts are not certified.

## Build and checks

- JDK 17 / Gradle 8.7 / AGP 8.6.1 / compile SDK and build-tools 35 / target 28 / min 26 / NDK 28.2.13676358 / CMake 3.22.1 / ARM64.
- Compression dependencies updated: Commons Compress 1.28.0, XZ 1.12, Zstandard JNI 1.5.7-12. Newer reviewed Android Zstandard AARs require compile SDK 37; metadata was respected rather than suppressed. AndroidX UI dependencies remain pinned to the compatible upstream stack.
- Source-level build fixes include missing standard C headers and the explicit CMake project declaration. The local NDK ZIP's symlinks were restored from the official archive; this was a tooling-extraction problem, not an emulator performance feature.
- **19 dependency-free Java checks** cover profiles, paths and bounded settings ZIP behavior.
- **11 Robolectric tests** cover guest dashboard/splash/settings, Arabic API-35 UI, portrait/landscape transitions, touch-coordinate resizing, game-root/DOS mapping, library persistence, rejection of invalid imports, controls/preferences ZIP round trips, interrupted restore recovery, symlink-safe local scan and real pinned tar/zstd extraction/relocation/container creation on the host filesystem.
- The filesystem tests explicitly replace Robolectric's nonfunctional symlink stub with host POSIX I/O. They do **not** execute Android ARM JNI, Box64, Wine or a Windows game. UI images are framework simulations, not phone screenshots.
- Full release Android Lint: **0 errors; 491 warnings** at the final source check, mostly inherited accessibility/RTL/maintenance issues. Warnings were not blanket-disabled; this is not a clean accessibility certification.
- Final APK size/hash/signature, ZIP CRC, manifest, native dependencies and page-size findings are recorded separately in the release verification receipt.

## Explicit limitations and next physical-device tests

There is no attached OnePlus phone, physical Adreno GPU or hardware-accelerated Android emulator in this workspace. No installation, real first-run download, Wine execution, sound, touch/controller gameplay, DRM, DX12 game, sustained thermal session or FPS has been measured on the user's phone. API-35 framework tests are not ColorOS testing.

The native ELF audit distinguishes newly compiled 16 KB-aligned libraries from older **4 KB-aligned prebuilt audio libraries**. Full 16 KB compatibility is not claimed; guest runtime and Android compatibility modes also matter. The legacy target SDK is retained openly for the upstream executable model and may trigger an Android warning.

A physical test should install the APK without deleting existing apps, complete bootstrap, launch a small legally owned offline game first, test sound/input/rotation, then evaluate demanding games separately with resolution, driver, runtime version, temperature and session length recorded. Try stability mode and alternate graphics paths on failures. Preserve saves independently.

No all-games or minimum-30-FPS guarantee, entitlement/DRM/anti-cheat bypass, cracks, bundled commercial games, forced clocks, root requirement, thermal bypass or security disabling was added. ZIP settings are not an image of the entire Wine environment, and Windows software run inside an emulator should still be trusted software.
