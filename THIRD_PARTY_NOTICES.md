# Third-party software and provenance

LATCHI HUB 0.2.0 is a personal derivative, not an original Windows translation engine and not an official GameSir or Winlator release. Preserve the following notices when using or redistributing source. Personal portrait artwork is not licensed for unrelated public redistribution.

## Application and native source

- **Winlator / brunodev85**: https://github.com/brunodev85/winlator-app , pinned app source commit `3981d86efa4f333b2a34a7da8b6521476cd8c8b9`. Original application licence: **GNU LGPL 2.1**, included as `LICENSE` and inside the APK as `WINLATOR-LICENSE.txt`.
- Parent project/submodule references: https://github.com/brunodev85/winlator .
- Local additions and changes are identified in the README and research/scope document. App/native source, build files and tests accompany the personal APK; downloaded unmodified runtime assets can be reacquired through the pinned hash-checking preparation script.
- `libadrenotools` and `linkernsbypass` retain their notices in the corresponding native source directories. The bundled FluidSynth headers retain their upstream licence file.
- Other embedded native sources (VirGL, renderer helpers, image/texture utilities) retain their original source-file notices. Do not replace their authorship notices with LATCHI branding.

## Runtime components

Versions below are those declared by the inspected pinned app source/assets, not an assertion of the latest upstream release or of independent device compatibility:

| Component | Pinned version/line | Project/source reference |
|---|---|---|
| Wine | 10.10 custom upstream runtime | https://www.winehq.org/ ; https://gitlab.winehq.org/wine/wine |
| Box64 | 0.4.4 upstream-bundled build | https://github.com/ptitSeb/box64 |
| Mesa / Turnip | 26.2.0-labelled asset | https://gitlab.freedesktop.org/mesa/mesa |
| Zink | 22.2.5-labelled fallback asset | https://gitlab.freedesktop.org/mesa/mesa |
| VirGL | 23.1.9-labelled asset | https://gitlab.freedesktop.org/virgl/virglrenderer |
| Vortek | 2.1-labelled upstream component | https://github.com/brunodev85/winlator |
| Gladio | 1.1-labelled upstream component | https://github.com/brunodev85/winlator |
| DXVK | 1.10.3 / 2.4.1 | https://github.com/doitsujin/dxvk |
| VKD3D | 2.14.1-labelled asset | https://gitlab.winehq.org/wine/vkd3d ; https://github.com/HansKristian-Work/vkd3d-proton |

The Wine/glibc rootfs, graphics archives, Windows helper programs, codecs/audio libraries, fonts and other upstream prebuilt files carry their respective licences. This app's licence does not replace those component licences. Upstream binary/component names and licences should be checked against the specific source archive before wider redistribution.

The preparation script verifies the original archive, records the seven derived asset archives and the 165-file rootfs relocation manifest. These package-data-path substitutions preserve byte lengths; they do not make the included prebuilt components independently reproducible from their original source. The provided source bundle rebuilds the Android application and bundled native sources, while reacquiring prebuilt runtime components from the pinned upstream archive. A complete source-level rebuild/licence audit of every guest binary is **not** claimed; public app releases provide the corresponding named source archive and these notices.

## Android / Java dependencies

- AndroidX AppCompat, Preference, Lifecycle and DocumentFile — Android Open Source Project, Apache-2.0: https://android.googlesource.com/platform/frameworks/support/ .
- Material Components for Android — Apache-2.0: https://github.com/material-components/material-components-android .
- Zstandard JNI **1.5.7-12** — https://github.com/luben/zstd-jni . Preserve its BSD-2-Clause notices and the underlying Zstandard notices.
- Apache Commons Compress **1.28.0**, Commons IO **2.20.0**, Commons Codec **1.19.0**, Commons Lang **3.18.0** — Apache-2.0: https://commons.apache.org/ .
- XZ for Java **1.12** — https://tukaani.org/xz/java.html . Preserve its upstream public-domain/0BSD notices as applicable.
- Robolectric **4.17** and JUnit **4.13.2** are **test-only** dependencies, not Android runtime features. Their dependencies are not evidence of game execution or benchmark performance.

The personal signing keystore, passwords, API tokens, private original photographs and unrelated project credentials are not part of either the APK or the source export.

## Original 0.2.0 integrations and artwork

The console-style Java launcher, HUD, game drawer, thermal/update policy and new controller icon are original LATCHI integrations. No proprietary GameHub engine, logos, trackers or Lossless Scaling shaders are bundled. SDR colour looks and spatial sharpening are not HDR or frame generation.

Generated sunglasses splash artwork is based on the owner-authorized portrait reference and is used only for the requested application. Original reference photographs are excluded. Optional game covers are discovered locally or fetched by title at the user's request from Wikipedia/Wikimedia, cached privately on the device and never shipped as third-party game artwork in the APK. Those images retain their own rights and provenance.

Offline packaging changes delivery only: the original pinned rootfs is embedded unchanged, then verified and relocated at installation. It does not turn prebuilt upstream runtime components into newly authored software. Settings > Licences preserves access to attribution even though normal navigation uses LATCHI HUB branding.
