# LATCHI HUB · 0.2.0

Native Android ARM64 local Windows-game launcher. Original console-style UI over the same **Winlator 11.2** integration used in the owner's working Alpha1. Not affiliated with GameSir's GameHub; no proprietary GameHub APK, engine library, tracker or frame-generation model is merged or redistributed.

Application ID **`dz.latchi.gh`**; Java/JNI namespace `com.winlator`; version code **33002**. The owner's original release signing identity is retained so this can update Alpha1 without uninstalling it. Keys and passwords are never part of the source distribution.

## Changes

- Clean dark/mint native library, paginated poster grid, game detail with **PLAY**, per-game settings and three one-tap 720p collections. No personal photograph/banner or Alpha/tutorial slogan on the home screen.
- Separately composed sunglasses portrait artwork is used **only in the splash**, in portrait and landscape. New original controller/LATCHI HUB icon.
- One-tap Arabic/English and an auto/landscape/portrait button in the library. Game sessions use **sensorLandscape**; no rotation button is added to gameplay.
- Full-surface **Fill** output by default without cropping; optional **Fit** preserves aspect. Internal resolution is separate from physical output. Independent X/Y touch mapping fixes stretched-screen pointer geometry. Optional auto-aspect 720p resolves dimensions before Wine starts.
- Native in-game edge drawer for image scaling/zoom, window brightness, media volume, controls, keyboard, tasks, optional spatial sharpening and explicitly **SDR** colour looks. The drawer does not pause the guest.
- HUD with selected guest-surface update FPS, whole-system RAM and explicitly labelled **battery temperature**. Horizontal/vertical/compact layout, size, opacity, drag position, lock and metric selection. Low-rate polling; no fabricated GPU load or temperature.
- Mandatory thermal guard: default **43°C battery**, choices 40/42/43; Android critical thermal status also stops the session. It cannot measure a hidden SoC sensor or guarantee an exact physical trip time. Unsaved progress may be lost. Android's own thermal/security protections remain enabled.
- **Offline first-run setup:** the exact SHA-256-pinned 65.3 MB rootfs plus all component archives shipped by this integration are now inside the APK. The larger APK is an intentional offline-bundle trade-off, not extra background services. Games and any game-specific licensed prerequisites/online DRM are not included.
- Resources page removes optional downloaded/imported packages and rebuildable expanded driver/setup-cache copies. Assets inside an installed APK are immutable and cannot individually reclaim APK space; required copies restore from the APK at next launch.
- Local poster-file discovery, optional title-only Wikipedia lookup/cache and EXE-icon fallback; manual cover selection. Network failures do not block games. Online artwork is not bundled or redistributed by this project. Game files/paths are never uploaded.
- Optional in-app updates from **`latchidz/LATCHI-RELEASES`**. Later/Download/Install remain explicit choices. Android/ABI compatibility, SHA256, size, package, monotonically newer version and installed signing certificate are checked before invoking Android's installer. No token or silent installer.
- Strict settings/controls ZIP validation and rollback preserved, including new HUD/language/thermal preferences. Games, saves, prefixes, advanced per-container settings, covers, optional component binaries and Android storage permissions are **not** included.

## Engine policy

The owner reports roughly 30–40 FPS on Alpha1; the game, exact resolution/device and scene were not independently measured. This is evidence to **preserve**, not to replace, the working engine. Wine 10.10, Box64 0.4.4 and the bundled Turnip/Vortek/Gladio/DXVK/VKD3D versions remain pinned. Three collections choose coherent supported routes, not arbitrary mixes of unrelated native libraries. Existing game settings keep their old resolution; a fresh library defaults to 1280×720. No FPS increase is promised for 720p.

Frame generation and true HDR output are **not implemented in this GLES/X11 build**. A commercial engine's toggle cannot be transplanted without its implementation/licence. LSFG requires the user's own purchased shaders, and adding an external screen-capture overlay can add latency. SDR contrast/gamma and sharpening are never marketed as HDR, AI, FSR or generated frames. See [research and upgrade decisions](docs/UPGRADE-0.2.0.md).

## Build and verify

1. JDK **17**, Gradle **8.7**, AGP **8.6.1**, SDK/build-tools **35**, NDK **28.2.13676358**, CMake **3.22.1**. Configure your SDK path and review its licence. Never add personal credentials to Gradle files.
2. `python -m pip install zstandard`, then `python scripts/prepare_assets.py`. It downloads and verifies upstream archive `3981d86efa4f333b2a34a7da8b6521476cd8c8b9`, recreates seven equal-length data-path-relocated asset archives and includes the unmodified pinned rootfs under `.cache/assets/runtime/`. It does not overwrite customized Java/native source. The runtime's 165 relocations happen during installation.
3. `./gradlew :app:testReleaseUnitTest :app:lintRelease :app:assembleDebug --no-daemon --max-workers=1`. Tests use bounded heaps, one fresh JVM per class and disk-backed fixtures. API 28 host/POSIX tests and API 35 native-graphics simulation do not execute Android ARM JNI, Wine, a game or the user's phone sensors.
4. For a release, use your own keystore alias `latchi-gamehub`; set `LATCHI_GAME_KEYSTORE`, `LATCHI_GAME_STOREPASS`, `LATCHI_GAME_KEYPASS`, then `./gradlew :app:assembleRelease --no-daemon --max-workers=1`. A different key cannot update the owner's delivered build.
5. `ANDROID_HOME=... python scripts/verify_release.py path/to/app.apk verification.json` after release tests and lint. Static native dependency/symbol closure is not execution validation. `python scripts/export_source.py source.zip` exports an allowlisted tree, never caches, original portrait photos, keys, tokens or user games.
6. Dependency-free Java checks: `python scripts/check_core.py` with JDK 17 / `JAVA_HOME`. It compiles UTF-8 source and stops on a compile failure rather than accidentally running old classes.

Legacy target SDK **28** is retained for the upstream executable model; do not disable Android protection to hide its warnings. Some upstream prebuilt audio libraries remain 4 KB LOAD-aligned; **full 16 KB-page support is not certified**. Hardware installation, this update's game performance, OnePlus/ColorOS behaviour, SD permission behaviour, HDR/VRR and physical thermal shutdown timing need real-device validation.

On a memory-limited build host, package the large test APK separately with a 512 MB Gradle heap before running tests with a smaller Gradle heap. Robolectric tests use a 384 MB host heap per fresh class because its Java asset shim materializes large APK mappings in heap memory. This is a host-testing constraint, not the Android runtime-memory footprint. Do not infer phone memory or performance from it.

## Licences and delivery

Original app/native source: Winlator by brunodev85, **LGPL-2.1**, preserved in [LICENSE](LICENSE). Modified source, tests, build/asset scripts and notices accompany the binary. Other components retain their own licences; see [notices](THIRD_PARTY_NOTICES.md). Attribution remains in Settings > Licences even though upstream branding is removed from normal navigation.

Personal generated portrait artwork is licensed only for this owner's requested application, not unrelated reuse of the person's likeness. Source exports include the generated in-app art, not the original reference photographs. No user game, save, private cloud folder, old public APK or signing key is deleted or uploaded by the update process. The separately labelled public release supplies the app-specific source archive; GitHub's automatic catalog Source code ZIP is not the app source.
