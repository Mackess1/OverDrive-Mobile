# How the app is built

For developers and anyone curious.

## 2.x (current)

Version 2.0.0 was built separately; only its APK was available, not its source. Every 2.x release since is that APK
**patched in place**, so all of its features are kept:

1. Decompile with `apktool d`.
2. Patch the bytecode (smali):
   - **Theme**: every theme colour load (288 of them) reads a field of `Th` at runtime instead of a fixed constant
     (`const` → `sget`).
   - **Hooks**: calls into [`Hooks`](../patch/Hooks.java) for the living background, the glass bottom bar, the
     active-tab halo, the top-bar status chip, the Settings extras (theme picker, Car data) and tunnel support (address
     handling and warning-page headers).
   - **Languages**: toasts, dialogs and widget text go through [`Tr`](../patch/Tr.java). A start-up provider
     ([`TrInit`](../patch/TrInit.java)) translates every screen as it's drawn, using `assets/i18n.json` (built from
     [`translations.tsv`](../patch/translations.tsv)). The manifest gains `supportsRtl` for Arabic and Hebrew.
   - **Updates**: [`Up`](../patch/Up.java) reads `release/latest.json` and offers a newer version with an *Update now*
     button: it downloads the APK, checks its SHA-256 and hands it to `PackageInstaller`
     ([`UpReceiver`](../patch/UpReceiver.java) gets the result). Nothing installs without that tap. A daily job
     ([`UpJob`](../patch/UpJob.java)) does the check in the background. The manifest gains `POST_NOTIFICATIONS`
     and `REQUEST_INSTALL_PACKAGES` (removed in 3.4.4 and 3.5.0, back in 3.5.1).
   - **Home**: `MainActivity` creates [`Dash1`](../patch/Dash1.java), the dashboard, instead of the original home page.
   - **Aerial view**: `LiveActivity` gets a sixth mode, *Aerial*. `onCreate` calls
     [`Aerial`](../patch/Aerial.java)`.attach(activity)`, and `switchMode` and the stream start pass the mode through
     `Aerial.select`/`Aerial.view`, which ask the car for the four-camera picture (view 0). `H264Decoder` calls
     `Aerial.out` before `configure`, `Aerial.tick` at the start of `drain` (to move the output to the aerial
     renderer and back with `setOutputSurface`) and `Aerial.gone` in `release`. The garage page's
     `carTopSnapshot()` saves the top-down car.
   - **Clip player**: `PlayerActivity.onCreate` hands over to [`ClipPlayer`](../patch/ClipPlayer.java)`.open(activity, api,
     path)` once it has the path and `Api`, then returns. `ClipsPage.clipRow` starts by passing its `JSONObject` to
     `ClipPlayer.note(...)`. Camera positions are in [`ClipRegion`](../patch/ClipRegion.java).
   - **3.7.0**: `Api.status()` passes its reply to `Hooks.fuel`. `WebFeaturesActivity` sends its page list through
     `Hooks.carPages` and uses [`CarChrome`](../patch/CarChrome.java) for microphone requests. `MorePage.compose` ends
     with `Hooks.moreExtras`. The manifest gains `RECORD_AUDIO` and `MODIFY_AUDIO_SETTINGS`.
   - **3.8.0**: `ClimatePage.compose` ends with `Hooks.climateExtras`, and `Api.request` passes a refused reply through
     `Hooks.httpError`, so the car's own reason is shown. The screens under *On the car* extend
     [`CarPage`](../patch/CarPage.java).
   - App name and icon.
3. Rebuild with `apktool b`.
4. Compile [`patch/*.java`](../patch) with `javac -source 8` (against stubs of the app's classes) and
   `d8 --min-api 26`, then add the result as `classes3.dex`.
5. `zipalign` and sign with `apksigner`.

The patch code is plain Java 8. Build it with `d8`, which converts lambdas for Android; the older `dalvik-exchange`
doesn't, and the app would crash. Every release is checked so that each method the patch calls exists in the app with the
same signature, and vice versa.

## 1.x (older)

[`legacy-1.x/`](../legacy-1.x) holds the earlier Kotlin source. It's an Android project with no third-party libraries:
build it with Gradle, or without Gradle using `build.sh` (aapt, kotlinc, dx, zipalign, apksigner). It's kept for
reference; new work happens on 2.x.

## Signing

Releases are signed with the project's own key, which is kept out of this repository. If you build your own copy,
sign it with your own key. Android then treats it as a separate app, and you'll need to uninstall the official
build first.
