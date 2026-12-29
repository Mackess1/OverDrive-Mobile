# 2.x patch source

Source for the code added to Overdrive Mobile 2.x. See [How the app is built](../docs/building.md) for the full
process.

- [`Hooks.java`](Hooks.java): living background, glass bottom bar, active-tab halo, top-bar status chip, Settings
  extras (theme, language, updates, Car data) and tunnel support
- [`Dash1.java`](Dash1.java): the Home dashboard
- [`Th.java`](Th.java): colour themes, read at runtime by every themed colour in the app
- [`Bg.java`](Bg.java): patterned and animated backgrounds, and the custom photo background
- [`ThemePage.java`](ThemePage.java), [`CustomThemePage.java`](CustomThemePage.java), [`PickActivity.java`](PickActivity.java): the Theme page, the custom theme editor and its photo picker
- [`Pop.java`](Pop.java): the More pop-up
- [`Notif.java`](Notif.java), [`NotifJob.java`](NotifJob.java): charging and tyre-pressure notifications
- [`Sty.java`](Sty.java), [`StyleHome.java`](StyleHome.java), [`StyleX.java`](StyleX.java), [`StylePage.java`](StylePage.java): Home styles
- [`FindCarPage.java`](FindCarPage.java): Find my car
- [`Wid.java`](Wid.java) and `W2*.java`: the second set of widgets
- [`StylePreviewPage.java`](StylePreviewPage.java): swipe-through style preview
- [`Swipe.java`](Swipe.java): swipe between tabs (hooked into `MainActivity.dispatchTouchEvent`)
- [`Aerial.java`](Aerial.java): the bird's-eye and 3D (beta) views in Live view (stitching shader, renderer, orbit and Adjust panel)
- [`OdAroundMe.java`](OdAroundMe.java): Live surroundings, from Sentry — radar objects while the car is on, Parking Intelligence neighbours while parked
- [`ClipPlayer.java`](ClipPlayer.java), [`ClipRegion.java`](ClipRegion.java): the clip player and its camera picker
- [`Car.java`](Car.java): nickname and custom car picture
- [`Dlg.java`](Dlg.java): the pop-up / confirmation design
- [`Insets.java`](Insets.java): keeps every screen clear of the status bar, navigation buttons and keyboard
- [`Tr.java`](Tr.java) and [`TrInit.java`](TrInit.java): languages; translates screens, pop-ups and widgets
- [`translations.tsv`](translations.tsv): every phrase in English, Spanish, French, Arabic and Portuguese
- [`Up.java`](Up.java), [`UpJob.java`](UpJob.java), [`UpReceiver.java`](UpReceiver.java): daily update check, Stable / Alpha channel and Update now (download and install)

## 3D Home artwork

The Home patch uses VehicleStage to host a local WebView in each existing car slot. Keep the original ImageView for custom photos, unsupported model IDs, preview thumbnails and fallback. Widgets are unchanged. No remote URLs, device identifiers, coordinates or control commands are passed to the renderer.

When rebuilding 2.x, copy the entire patch/assets/garage directory to the decoded APK's assets/garage before running apktool b. Keep existing assets and use the normal patch Java compilation step including VehicleStage.java, GarageSettings.java and PanelState.java. Verify that the rebuilt APK contains assets/garage/index.html, models and vendor libraries. In CarRepo.refreshBlocking insert the following call immediately after CarSnapshot.Companion.fromApi returns v1, before v2 (the vehicle state JSONObject) is reused. The register numbers refer to the 2.10.0 base.

    invoke-static {v1, v2}, Lcom/overdrive/remote/alive/PanelState;->capture(Lcom/overdrive/remote/api/CarSnapshot;Lorg/json/JSONObject;)V

The compatibility build wraps existing dashboard images via TestSlot instead of replacing the complete dashboard classes. Use the direct VehicleStage constructors and bind calls in the Java sources when recompiling the whole patch.

The browser needs WebGL 2, ES module import maps, workers and WebAssembly. The renderer loads only the chosen model, uses the saved paint colour, and supports drag to turn. Dashboard snapshots drive the unlocked handle, window openings, climate, sentry, charging and yellow tyre warnings using the existing notification threshold. No independent critical-pressure flag or door/trunk open state is available in the 2.10.0 CarSnapshot interface. Do not infer open panels from lock state. The renderer is illustrative and does not replace the app's native status text.

Before release, verify on a real device that the image switches after first render, that vertical scrolling and tab swipes still work, and that changing the car or setting a custom photo restores the correct artwork. Check all Home layouts and resume from background. Review garage/MODELS.md before distribution. Some models carry noncommercial share-alike terms and others have no explicit redistribution license listed in the catalog.
