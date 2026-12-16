# 0.2.0 implementation decisions and research

## Preserve the working core

The owner reports 30–40 FPS in the prior signed Alpha1; this has not been independently measured. The integration pins Winlator app source `3981d86efa4f333b2a34a7da8b6521476cd8c8b9` (11.2). This release does not chase an unrelated FEX/Proton/Bionic engine, change package identity for benchmark whitelisting, root the device, raise clocks or disable thermal control. The new Java/native UI integrations are documented by the modification manifest. Runtime relocations remain the same equal-length private-directory replacements, seven derived archives and 165 rootfs file relocations.

The initial source was recovered from the exact previously delivered source ZIP and compared before modification. Original build assets were reacquired from the SHA256-pinned public archive; no old integration script was replayed over the customized tree. Tool/cache restoration is distinct from the owner's still-deferred workspace archival request.

## Why not combine two APK engines

The inspected [GameHub Lite project](https://github.com/Producdevity/gamehub-lite) describes an apktool/smali patching workflow against GameHub. It is not a complete open-source replacement for the commercial engine. Original UI/interaction work is therefore implemented in Java over the known working engine rather than copying its proprietary libraries, trackers, accounts or branding. Similar user experience does not mean identical code or an affiliation.

The inspected [LSFG-Android project](https://github.com/FrankBarretta/LSFG-Android) requires the user's legitimately purchased Lossless.dll and does not supply its shaders. Its documented non-root screen-capture/overlay route requires extra user permissions and adds latency. Those files are not bundled and the app does not require a Steam/store login.

A true HDR feature needs a supported game, graphics/compositor path, surface format, colour space, swapchain and display. The preserved renderer uses an SDR GLES/X11 path. Changing contrast/gamma does not make it HDR. The release supplies explicitly SDR looks and existing spatial sharpening only; no fake HDR, AI, FSR or frame-generation switch. These larger engine features remain unimplemented rather than risking the owner's working renderer or misrepresenting a filter.

## Graphics collections and full screen

[Upstream Gladio](https://github.com/brunodev85/gladio) describes its GLES-backed OpenGL wrapper and notes limited WineD3D compatibility. The three comparison collections select coherent combinations supported by the pinned source, not randomly mixed binary versions. Turnip/Gladio/DXVK keeps the familiar Adreno route; Vortek/Gladio compares the system-backed Vulkan route; Turnip/Zink/WineD3D is a compatibility alternative. The same versions remain bundled and no collection is benchmark-certified on the owner's phone.

`DisplayGeometry` supplies independent X/Y stretch factors and shared fit offsets; the actual six-element `XForm` matrix is tested as well as the math helper. Fill uses the entire Android surface without cropping, at the cost of aspect stretch when ratios differ. Fit preserves aspect. Optional automatic 720p resolves an even landscape width before configuring Wine. A game can still render its own black bars inside its output.

The game Activity manifest and runtime request use sensorLandscape. Dashboard orientation is scoped to its own Activity and selected independently. The native edge drawer, HUD, overlay controls and brightness adjustments do not invoke an Activity pause merely by opening the drawer.

## Metrics and thermal policy

[Android BatteryManager.EXTRA_TEMPERATURE](https://developer.android.com/reference/android/os/BatteryManager#EXTRA_TEMPERATURE) is the battery sensor reading. It is not renamed CPU/GPU temperature. Invalid or unavailable values remain unknown. `ThermalPolicy` converts the reading, validates the owner-requested choices and tests exact thresholds.

[PowerManager thermal status](https://developer.android.com/reference/android/os/PowerManager#THERMAL_STATUS_CRITICAL) is a separate OS severity signal, not an invented Celsius conversion. Critical-or-higher status exits independently of battery availability. Severe status retains the conservative warning behaviour. The guard never changes Android's thresholds, and cannot promise the phone sensor's update frequency or protection against all overheating. A physical test of this build's shutdown timing has not occurred.

The HUD counts content updates on the selected guest X11 window, using the same source as the upstream FPS counter. It does not report compositor presentation FPS or multiply it. RAM is system used/total. GPU text is shown only when the guest supplies it; no GPU-utilization number is synthesized. Low-frequency polling, bounded image cache, two cover workers and a paginated 24-card library bound launcher work.

## Offline bundle and removable components

The unmodified rootfs is bundled at `assets/runtime/rootfs.tzst`, hash `aeea2938cc63b0708cb2da999b5a0e3915229b6ab4eac13de061c87f34ffc1dc`, 65,254,618 bytes. `HubRuntime` has no network bootstrap path: it copies, hash-verifies, stages, extracts and relocates from the APK. Existing valid installations skip reinstallation. All other baseline archives remain available from APK assets; `offline-bundle.json` records their hashes.

This does not bundle every driver released by every third party or proprietary/game-specific redistributable. APK assets cannot be individually removed after installation. The resources manager can delete optional app-owned packages and rebuildable expanded caches, without traversing symlinks into user game directories. Base copies restore offline. Settings ZIP does not back up game files, saves, whole prefixes, artwork or driver binaries.

## Optional network services

Online covers use cleaned game titles for a Wikipedia query and fetch only HTTPS Wikimedia image hosts; they never upload game files or local paths. Local poster, cached poster, EXE icon and a neutral placeholder are fallbacks. Artwork is cached privately on the device and is not embedded as third-party game covers in a distributed APK. Selection may be imperfect; manual cover choice and an off switch are provided.

Updates use only the public application release catalog. Download size/hash, application ID, increasing version and installed signing certificates are validated before Android's own installer is requested. No GitHub token, silent installer, forced-update gate, telemetry or arbitrary remote command is included. URL and package/version policy has dedicated tests; physical Android installer/update permission flow remains a device-validation item.

## Verification boundaries

`CoreTests` covers deterministic plans, path safety, bounded ZIP parsing, display geometry, exact touch matrices, thermal policy and update URL/manifest validation. Android framework tests cover persisted settings, rollback, optional-component deletion boundaries, offline asset copy/hash, battery broadcasts, manifest orientation, HUD preferences and native UI rendering. Host POSIX shadows implement real filesystem symlinks because Robolectric's default Os shim does not; they do not execute Bionic/ARM libraries or Windows code.

API 35 captures use **fictional artwork fixtures** labelled as such. They are simulated interface evidence, not game screenshots or phone benchmarks. This update still requires physical-phone, GPU, audio, touch/controller, thermal, storage-permission and game validation. Legacy target SDK 28 and incompletely 16KB-aligned upstream prebuilt audio libraries remain explicit boundaries.

## Exactly what was customized in Alpha1

Alpha1 was compiled from the pinned application/native sources, not made solely by changing an APK label. Its original native edits were limited to package-private paths in `gladio.h`, `vortek.h` and `winlator.h`; missing standard C includes in `compressed_texture.c`, `string_utils.h` and `time_utils.h`; and the CMake/toolchain integration needed to build/package the app. Its Java integration included the local launcher/importer, per-game plans, settings ZIP and a small optional spatial-sharpen pass. Seven upstream asset archives received equal-length package-directory substitutions, recorded by input/output hashes; 165 rootfs files receive equivalent substitutions during installation. These are compatibility/packaging changes, not a newly authored Wine, Box64 or GPU driver.

For 0.2.0 every file under `app/src/main/cpp/` and `app/src/main/jniLibs/` was compared with the delivered Alpha1 source archive. Only `CMakeLists.txt` differs, to enforce a one-slot build job pool. The seven derived-archive manifest and the 165-file relocation manifest are byte-identical to Alpha1. The rootfs itself is the same pinned archive, now delivered offline. Java presentation, touch transforms, launcher, runtime delivery, HUD, thermal guard and updater are changed and separately tested; saying the **entire APK** is unchanged would be incorrect.

## Localisation and lint interpretation

The primary launcher/drawer strings are selected directly by the AR/EN preference. Arabic resources also cover human-readable advanced tools. Product/API identifiers remain English. Eighteen technical labels/help strings intentionally override upstream `translatable=false` annotations, which lint reports as `Untranslatable` warnings even though the Android resource selection works. These are not hidden or counted as errors. Other legacy/static warnings remain in the machine-readable lint totals; zero errors is not a claim of zero warnings or complete accessibility certification.

The final signed APK audit compared all **35 packaged native libraries** with the Alpha1 build receipt: every SHA256 is identical. Lint completed with **zero errors and 514 disclosed warnings**, including the 18 intentional legacy translation-marker overrides. The final deterministic and framework totals are **39 and 23** respectively, with no skips/errors/failures. These results do not execute a Windows game or certify physical-phone performance.
