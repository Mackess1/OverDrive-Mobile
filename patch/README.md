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
- [`Car.java`](Car.java): nickname and custom car picture
- [`Dlg.java`](Dlg.java): the pop-up / confirmation design
- [`Insets.java`](Insets.java): keeps every screen clear of the status bar, navigation buttons and keyboard
- [`Tr.java`](Tr.java) and [`TrInit.java`](TrInit.java): languages; translates screens, pop-ups and widgets
- [`translations.tsv`](translations.tsv): every phrase in English, Spanish, French and Arabic
- [`Up.java`](Up.java), [`UpJob.java`](UpJob.java), [`UpReceiver.java`](UpReceiver.java): daily update check and automatic install
