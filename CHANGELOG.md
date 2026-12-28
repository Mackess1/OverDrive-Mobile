# Changelog

Every release of Overdrive Mobile and what changed. The newest is at the top.
Download the latest from the [release folder](release).

---

## 5.1.3 — 28 Dec 2026 · Alpha

### Added
- **Português**: the whole app in Brazilian Portuguese. System default follows a phone set to Portuguese.
  [Languages](docs/languages.md)
  Made by [centavodev](https://github.com/centavodev) in [#6](https://github.com/Mackess1/OverDrive-Mobile/pull/6).
- **What's new** on the About page opens this list of every version and what changed.
  ([#4](https://github.com/Mackess1/OverDrive-Mobile/issues/4))

### Fixed
- The update pop-up shows what's new again. The notes were missing from it, on Stable too.

## 5.1.2 — 27 Dec 2026 · Alpha

### Added
- **A switch for each notification**: Charging progress, Charging finished, Low tyre pressure, Tyre losing pressure, Left
  unlocked, Window left open and Scheduled climate. Your current choices stay as they are.
  [Choose your alerts](docs/notifications.md)
  Made by [centavodev](https://github.com/centavodev) in [#3](https://github.com/Mackess1/OverDrive-Mobile/pull/3).
- **Thanks to** on the About page, for people who helped make the app.

### Changed
- With **Low tyre pressure** off, **Tyre losing pressure** also tells you about a quick drop to below your limit.

## 5.1.1 — 26 Dec 2026 · Alpha

### Added
- **What charging cost**: the charge history shows the total cost and the average price of the period, and each charge
  shows its cost with your currency. [Charging](docs/using-the-app.md#charging)
  ([#2](https://github.com/Mackess1/OverDrive-Mobile/issues/2))
- **A page for each charge**, with **Edit cost**. It used to open a list of raw values.
- **Export charges as a spreadsheet** is now under the charge history too.

### Fixed
- The charge history never showed the period's energy, number of charges or cost.
- Every charge said "AC charge" and none showed its place. Fast charges now say so, and the place is shown.

## 5.1.0 — 25 Dec 2026 · Alpha

Catches up with OverDrive 74.0. Older versions of OverDrive don't have all of this; the number says which one each needs.

### Added
- **Run history** for automations: the last 20 runs, what started each, how every step went, and why one failed (73.1).
  [Automations](docs/using-the-app.md#automations)
- **Only the marked moments** in the clip player: skips the parts of a recording where nothing was seen.
  [Clips](docs/using-the-app.md#clips)
- **A video of one camera**: **Make a video to share** can now save only the front, right, rear or left camera (73.1).
- **Trips and charges as a spreadsheet** (CSV) for the last 30 or 90 days, a year, or everything (74.0).
- **Muse**: let the Muse AI agent read or control the car, with its own tokens and a list of what it did (73.0).
  [On the car](docs/using-the-app.md#on-the-car)
- **Rear view in reverse**: switch it on and choose its size and corner, on cars that can show it (73.5).
- **Screenshot privacy** for the car's screen and web pages (needs the version after 74.0).
- **SafeKeep**: send only the videos, and choose how folders are laid out (73.5).
- **Telegram**: send clips over 50 MB in parts (73.5). **Assistant**: Google Search in Gemini text chat (73.4).

## 5.0.1 — 24 Dec 2026 · Alpha

### Added
- **Camera set** in Aerial view and 3D: if the picture doesn't line up on your car, try all 29 of BYD's camera settings from
  the Atto 3's 360 app. Each shows the car it's probably for, and the ones closest to your car's size come first. On the
  Sealion 7 you can also pick the numbers worked out from an owner's pictures.
  [Aerial view](docs/aerial-view.md#try-another-camera-set)

### Fixed
- **A crash when the app opened** in Spanish, French or Arabic. It happened now and then, while the translations were loading.
  The notes for 5.0.0 said this was fixed, but the fix was left out of that build by mistake.
- **Long lists in pop-ups**: rows that appeared while scrolling could have bigger text than the rest, and on light themes the
  empty circles were almost invisible.

## 5.0.0 — 24 Dec 2026 · Alpha

### Added
- **Build your own Home page**: the **Custom** style. Drag blocks where you want them, stretch them, and give each one its own
  colour, look, corners and shape: circles, triangles, diamonds, stars, hearts, L-shapes and more. There are buttons, sliders, live cameras, a map, your car and readings.
  [Custom Home](docs/styles.md#custom-build-your-own)
- **Eight more Home styles**: Callouts, Horizon, Dials, Ignition, Porcelain, Garage, Shortcuts and Spark.
  [Styles](docs/styles.md#new-in-50)
- **Charging card widget**: battery, range, your car, and when charging will be done.
  [Widgets](docs/widgets.md#charging-card)

### Changed
- **The bottom bar** is a dark floating pill with round buttons, and the open page's button is filled in your theme's colour.
  Hold a button to see its name.

## 4.2.17 — 23 Dec 2026 · Alpha

### Added
- **Day and night light** on the 3D car in the Hero style: bright by day, warm in the evening, cooler and darker at night,
  by your phone's clock. [Your car](docs/your-car.md#light-that-follows-the-clock)
- **Reconnect** in Live view, when the picture hasn't come back after 8 seconds. It keeps the view you were on.
  [Live cameras](docs/using-the-app.md#live-cameras)

### Changed
- **Home in the Hero style** shows a still of your car while the 3D car loads, then fades into it. The first time, the app
  has to take that still, so you'll see it from the next start.
- **Charging** in the Hero style has a soft glow at the charging port, and stays still if your phone has animations turned off.
- **The 3D car in the Hero style** starts loading sooner and limits its sharpness on very high-resolution screens, to save work
  for your phone.

### Fixed
- **If the 3D car can't load**, Home goes back to the picture of your car.

## 4.2.16 — 23 Dec 2026 · Alpha

### Added
- **Your own climate buttons**: hold **Cool**, **Comfort** or **Warm** on Climate to change its name and temperature.
  [Climate](docs/using-the-app.md#climate)
- **Live view in full screen**.

### Changed
- **Live view** has new controls: Cameras, Aerial or 3D, and a little car to pick a camera from. Tap a picture to open that
  camera and again to go back. While it connects, or if it can't, the reason is in the middle of the screen.
  [Live cameras](docs/using-the-app.md#live-cameras)
- **Sentry** is in the bottom bar again, in place of Around my car.
- **Aerial view on the Sealion 7** uses BYD camera settings by itself, with nothing to tap. They're for a car of almost the
  same size and fit one owner's pictures, but haven't been tried live in a car.
  [Aerial view](docs/aerial-view.md#sealion-7-set-up-for-you)

### Fixed
- **The status card** showed old readings as if they were new, and "Locked" when the car hadn't said so. It now shows how old
  the reading is, says when the car couldn't be reached, and shows when a door is open.
  [Notifications](docs/notifications.md#car-status-card)

### Removed
- **Around my car**: it missed most of the cars around yours. Whether OverDrive remembers parked cars is now in its
  Parking settings.

## 4.2.15 — 22 Dec 2026 · Alpha

### Added
- **Proximity unlock** in **More**: set up unlocking and locking by Bluetooth as you arrive and leave. It is off until you
  turn it on. [How](docs/using-the-app.md#proximity-unlock)
- **Hold to talk** on Home.
- **Pictures in the guides** for this version and for features since 3.8 that had none.

### Changed
- **Bottom bar**: **Trips** and **Around my car** replace Climate and Sentry. Hold a climate button to open Climate;
  Sentry is in **More**.
- **Home**: Live view, Battery health and Charging are small tiles side by side.
- **Around my car** draws the other cars as real car models, and says why when it isn't live.
- **Atto 3 EVO**: **Start** turns the climate on, as this car can't be started from the phone.
- **Each setting is in one place**: alerts under Notifications, updates under About, theme and Home style under Theme & style.

### Fixed
- **Sentry** showed as off after you turned it on, because the app read whether it was watching at that moment. It now shows
  the setting, with its own switch on the Sentry page.
- **Telegram, Assistant, BYD cloud and hotspot settings** didn't show their switches; now they do.
- **App settings**: since 4.2.5 some headings were separated from their settings. Each is back under its own.
- **Recording** settings go to the cameras straight away.
- Sentry, ABRP, trip and charging settings no longer offer values the car answers "saved" to without saving.

## 4.2.14 — 22 Dec 2026 · Alpha

### Added
- **Aerial view on the Sealion 7**: a **BYD Sealion 7 Performance, 2025** button in **Adjust** sets all four cameras in
  one tap. The values come from one car's pictures, so yours may need a small nudge.
  [Aerial view](docs/aerial-view.md#sealion-7-set-up-for-you)

## 4.2.13 — 22 Dec 2026 · Alpha

### Added
- **Aerial view → Adjust**: tap a slider's number to type an exact value. [Aerial view](docs/aerial-view.md#other-models-line-it-up-once)

## 4.2.12 — 22 Dec 2026 · Alpha

### Added
- **Car Wi-Fi on / off** as a button for all widgets that have buttons. It asks on or off first, because turning the
  car's Wi-Fi off can cut the app's own connection. [Widgets](docs/widgets.md#customise-any-widget)
- **Download** for Sentry videos and other clips: on the clip's page and at the top of the video player. Android downloads it to
  *Downloads/OverDrive*, even with the app closed.

## 4.2.11 — 22 Dec 2026 · Alpha

### Added
- **Around my car, live**: while the car is on, the page shows the cars, trucks, two-wheelers and people the car's radar
  reports, updated about once a second. It needs an OverDrive release with
  [pull request 2580](https://github.com/yash-srivastava/Overdrive-release/pull/2580), which isn't merged yet. Without it, the page
  shows the parked cars as before. Not tested in a car yet.

### Changed
- **Aerial view** uses the car type number OverDrive sends, so owners of other models don't have to type it in. It needs
  an OverDrive release with [pull request 2579](https://github.com/yash-srivastava/Overdrive-release/pull/2579), merged on
  22 December 2026. With older ones, the app still asks.

### Fixed
- **Around my car** said OverDrive saw no cars when Sentry was off and it had never looked. It now says so.

## 4.2.10 — 22 Dec 2026 · Alpha

### Added
- **Around my car**, under *More → On the car*: the cars OverDrive saw parked beside yours, in 3D, for this parking or an
  earlier one. It isn't live, and places are approximate. (Removed in 4.2.16.)
- **BYD's own camera settings for more models** in Aerial view: *Adjust → Use BYD's settings*. It needs an OverDrive
  release newer than 73.1. [Aerial view](docs/aerial-view.md#use-byds-settings)

### Fixed
- **Phone signal**: *Link to the car* would have been refused on about half of phones once OverDrive supports the signal.
  When the car refuses, the app now shows the car's own reason.

## 4.2.9 — 21 Dec 2026 · Alpha

### Changed
- **Aerial view and 3D look more like the car's own 360° view.** The cameras' brightness and colour are matched where
  they meet, so the joins are much harder to see, and the picture is a little brighter. The plate and dark patch under
  the car are gone, with a soft shadow instead.
- **On the Atto 3**, the joins and the starting zoom follow BYD's own settings. A zoom you've set yourself is kept.
  [Aerial view](docs/aerial-view.md)

## 4.2.8 — 21 Dec 2026 · Stable and Alpha

The first Stable version since 3.6.2, with everything from 3.7.0 on.

### Added
- **Fast alerts** (off by default), under *More → Notifications*: looks for new Sentry clips every 30 seconds and reads
  the rest of the car's state every 2 minutes, instead of every 15. It keeps a notification in the shade and uses more
  battery and mobile data. [Fast alerts](docs/notifications.md#fast-alerts)

## 4.2.7 — 21 Dec 2026 · Alpha

### Added
- **Sentry events and low battery alerts.** Your phone makes them itself from what it reads from the car, like the
  charging, tyre and unlocked alerts. Both are on by default. [Notifications](docs/notifications.md)

### Fixed
- **The Notifications page** showed *Unavailable, HTTP 404*, and its test went to web browsers, not this app. The new
  page has a test that works on your phone, shows whether Android blocks or delays alerts, and has every alert switch.
- **Charging alerts now pop up.** They only went quietly into the notification shade.
- **The 5-minute checks** while charging, or while the car is left unlocked, stopped after the first one.

## 4.2.6 — 21 Dec 2026 · Alpha

### Fixed
- **Notification permission** (Android 13 and newer): the app asks once more when it opens, also after updating, and
  no longer skips it when charging and tyre alerts are off.

## 4.2.5 — 21 Dec 2026 · Alpha

### Added
- **Custom paint colour**: under the paint swatches, tap **Custom colour** and type your car's colour code, for
  example `#2C5D8A`. The 3D car and the widgets use it. [Your car](docs/your-car.md#your-own-colour)
- **Shortcuts in the More pop-up**: Recordings, Charging, Trips, Battery and Notifications are one tap away, above
  the usual buttons. [More](docs/using-the-app.md#more)
- **About** in the More pop-up, with Check for updates for the app and the car.

### Changed
- **App settings** is grouped under headings: Look, Car, Phone & widgets, and Connection & account. The two Widgets
  sections are now one.

## 4.2.4 — 21 Dec 2026 · Alpha

### Added
- **Phone signal** (test): under *More → On the car*, your phone can send a Bluetooth signal so the car notices you
  sooner for proximity lock and unlock. OverDrive on the car doesn't use it yet; its BLE probe can already see it. It
  never unlocks the car by itself. [How it works](docs/proximity-beacon.md)

## 4.2.3 — 20 Dec 2026 · Alpha

### Added
- **Predicted range**: show the range OverDrive has learned from your own trips instead of the car's reading, on Home,
  widgets and notifications. Turn it on in *App settings → Units → Range*. [How](docs/units.md#predicted-range)

## 4.2.2 — 20 Dec 2026 · Alpha

### Changed
- **Widget colours**: the ten colours from 4.2.1 are now on the three original widgets too, and every colour shows in
  a grid instead of a row you had to swipe. [Widgets](docs/widgets.md#customise-any-widget)

## 4.2.1 — 20 Dec 2026 · Alpha

### Added
- **Ten more background colours** for the five newer widgets: Deep teal, Emerald, Forest, Ocean, Cyan night, Indigo,
  Plum, Wine, Crimson and Copper. [Widgets](docs/widgets.md#customise-any-widget)

### Changed
- **Cabin** shows your actual 3D car from above with the roof off, interior included, instead of a drawing. It is in
  your paint and shows open doors and windows. [Styles](docs/styles.md#new-in-42)

### Fixed
- **Remote access**: Settings showed *Unknown remote-access route*. The settings load now, and the main ones are
  switches you can change.

### Removed
- The **widget editor** from 4.2.0. The simpler widget settings from 4.1.0 are back. Colour, opacity and buttons are
  kept; photos, clock, custom text, borders and layouts are gone. A light or custom colour from 4.2.0 goes back to
  *Original*.

## 4.2.0 — 20 Dec 2026 · Alpha

### Added
- **Five Home styles**: Studio, Cabin, Pulse, Glow and Dock, 26 in all. [Styles](docs/styles.md#new-in-42)
- **Three themes** to go with them: Ice Cyan, Emerald Night and Deep Lagoon, under **Showroom**.
- **Widget editor** for the five newer widgets: ten styles, your own background photo, car size and reflection, a custom title and
  second line, clock and date, 16 more background colours plus your own gradient, accent colours, borders, corner
  radius, and a choice of what is shown. Removed in 4.2.1.

### Changed
- The widget editor has a preview for small, medium, large and compact sizes, and asks before it throws away changes.
- The five newer widgets can be made one row high.

## 4.1.0 — 19 Dec 2026 · Alpha

### Added
- **Start car / Turn car off** and **Vent** buttons in every Home style. Starting or turning off asks for your
  fingerprint, face, PIN or pattern, and works only while parked.
- **Start car** and **Turn car off** as separate widget buttons, next to the combined Start / stop car.
- The three original widgets can now use the power, vent, close windows, live view and map buttons too.
  [All buttons](docs/widgets.md#customising-a-widget)

### Changed
- **New widget settings screen**: the preview stays in view, buttons are picked from a grid of icons, and all eight
  widgets share it. [Widgets](docs/widgets.md#customise-any-widget)

### Fixed
- **Vent opens all four windows to 10%** everywhere. On Controls and in the five newest Home styles, Vent sent the car's
  command to open the windows all the way.

### Removed
- The **command wheel** button on Home.

## 4.0.0 — 19 Dec 2026 · Alpha

### Added
- **Sentry tab** (was Clips): rings around the car with the people, animals and vehicles of the last hour, roughly
  where they were, and the same events as a list. **Recordings** holds the clips. [How](docs/using-the-app.md#sentry)
- **A page for each recording**: a timeline of what was seen and when, play, share, **Keep** so it isn't deleted
  automatically, save the cameras as one video, or delete.
- **Battery report**: health, cell voltage and temperature, 12 V, average use, drain while parked and the last
  charges. Share it as a PDF. [How](docs/using-the-app.md#battery-report)
- **Charging** opens on a big gauge while the car charges: power, the power so far, time to your limit and a limit
  slider. [How](docs/using-the-app.md#charging)
- **Trips**: the map coloured by speed, with speed, pedal, brake and battery charts. Drag along them and the map
  follows. [How](docs/using-the-app.md#trips)
- **Driving score and savings**: a score with a tip, 0–100 and 40–80 km/h times, hard starts and stops, and the cost
  next to a petrol car.
- **Command wheel** on Home: hold the round button, slide to a command, let go to send. A tap opens a list. Turn it off
  in **Settings → Home style**.
- **Automations**: what's on, off or run by hand, a switch on each, and four ready-made ones.
  [How](docs/using-the-app.md#automations)
- **Five Home styles**: Watch, Command centre, One hand, Daylight and Map. [Styles](docs/styles.md#new-in-40)
- **Phone screens instead of the last web pages**: Event recordings, a Widget builder, and SafeKeep's custom upload
  rules and encrypted backups.

### Fixed
- The fuel bar no longer flashes when Home opens on a car that isn't a DM-i.

### Removed
- **Dashboard builder** from **More → On the car**. It could only open the car's web page. Showing a saved instrument
  layout is still in **Apps & displays**.

### Good to know
- The car doesn't store where in the picture something was, so clips have a timeline but no boxes on the video.
- OverDrive has no command to stop charging. Use the limit instead.

## 3.8.0 — 19 Dec 2026 · Alpha

### Added
- **Phone screens for eight car features** under **More → On the car**. These were the car's web pages in 3.7.0; now
  they're part of the app, in your theme and language. [What they do](docs/using-the-app.md#on-the-car)
  - **Communicate**: hold to talk, listen to the cabin, or show a message on the car's screen
  - **SafeKeep**: connect storage, choose what to back up and when, limits, the upload list, restore and webhooks
  - **Factory dashcam**: play the original BYD recordings or save them to your phone
  - **Module faults**, **Service mode** and **Background services**
  - **Car screen widgets**: choose, order, place and style the widgets on the car's screen
  - **Apps & displays** (new): open an app on the car, or show a saved layout on the instrument display
- **Steering wheel heater** on the Climate page, when the car has one.
- The **Story** Home style says how fast the car is charging, in kW.

### Changed
- **Fuel** shows only on cars that identify themselves as a plug-in hybrid (DM-i).
- When the car refuses something, the app shows the car's reason instead of only "HTTP 400".

Event recordings, Widget builder and Dashboard builder still open as the car's own pages.

## 3.7.0 — 19 Dec 2026 · Alpha

### Added
- **Climate − and + in every Home style**, with the temperature you've set between them. Both buttons are the same
  size. [Home styles](docs/styles.md#climate-in-every-style)
- **Hold a button to open its page**: hold a climate button for Climate, Sentry for Sentry & surveillance, and locks,
  windows, trunk, horn or lights for Controls. Letting go does nothing else.
- **Fuel level for plug-in hybrids** on Home: a bar, the percentage and the fuel-only range, apart from the battery.
  Electric cars don't show it. [Fuel](docs/using-the-app.md#fuel-plug-in-hybrids)
- **More → On the car** opens ten car pages the app couldn't reach: Communicate, Event recordings, Factory dashcam,
  SafeKeep, Module faults, Service mode, Background services, Car screen widgets, Widget builder and Dashboard
  builder. [What they do](docs/using-the-app.md#on-the-car)

### Fixed
- The app could crash the first time it opened after a fresh install.
- Style previews were blank in Arabic, and mostly empty before the car had sent any data.
- The + button was much smaller than − in some Home styles.
- Home now shows the target temperature you set on the Climate page.

### Permissions
- **Microphone**, only for talking through the car in **Communicate**. Android asks the first time you use it.

---

## 3.6.2 — 18 Dec 2026 · Stable and Alpha

### Added
- **3D (beta) in Live view**: the four cameras on a bowl around your 3D car. Drag to go around the car, pinch to
  zoom. Experimental. [See it](docs/aerial-view.md#3d-beta)
- **Update channel**: **Settings → Updates** lets you pick **Stable** or **Alpha**. New versions go to Alpha
  first. [Updates](docs/updates.md#stable-or-alpha)

---

## 3.6.1 — 18 Dec 2026

### Changed
- **Aerial view on the Atto 3 uses BYD's factory camera calibration**: the exact lens, angle and position of
  each camera, from the car's own 360 view app, and the cameras' real 1920 × 1300 shape. It should line up
  without adjusting; **Adjust** now makes small corrections on top. Other models work as before.
  [Aerial view](docs/aerial-view.md)

---

## 3.6.0 — 18 Dec 2026

### Added
- **Aerial view in Live view**: a bird's-eye view of the car, like the 360° view on the car's screen. Your phone
  joins the four cameras into one picture of the ground around the car, with your 3D car in the middle. Pinch to
  zoom. [See it](docs/aerial-view.md)
- **Adjust**: line up each camera once (tilt, height, position, lens) so the lines meet where the cameras join.
  Settings are saved on your phone.

### Changed
- The 3D car also saves a top-down picture of itself, used in the middle of the aerial view.

### Permissions
- None added.

---

## 3.5.1 — 17 Dec 2026

### Changed
- **Update now installs from inside the app again**: tap it, the app downloads the new version, checks it and opens
  Android's installer, as it did up to 3.4.3. 3.4.4 and 3.5.0 opened the download in your browser instead.
  The *Update automatically* option stays removed: nothing installs until you tap Update now.
  [How updates work](docs/updates.md)

### Permissions
- *Install unknown apps* is back, needed for the in-app install. Android asks for it the first time you update.

---

## 3.5.0 — 17 Dec 2026

### Added
- **Choose a camera when playing a clip**: All, Front, Right, Rear or Left, with the same buttons as Live view.
  Double-tap a camera in the picture to zoom into it. The clip keeps playing while you switch, and the next clip opens
  on the camera you last chose. Works with both of OverDrive's recording layouts.
  [See it](docs/using-the-app.md#clips)

### Changed
- **New clip player controls**: skip 10 seconds back or forward, a close button, and controls that fade when the phone
  is sideways.

---

## 3.4.4 — 16 Dec 2026

### Changed
- **The app no longer installs updates by itself.** *Check for updates* and the daily check stay; a new version is
  offered with a **Download** button that opens the APK in your browser, and Android's own installer installs it.
  *Update automatically* and the *install unknown apps* permission are gone, which Play Protect flagged and Google
  Play doesn't allow. [Updates](docs/updates.md)

---

## 3.4.3 — 16 Dec 2026

### Fixed
- **Widgets kept the stock photo while the car was charging.** The 3D still was skipped whenever the car was charging
  or driving; it now only waits for the doors, windows and boot to be closed (the charge cable is left out of the still
  anyway), and keeps trying for longer.

### Changed
- **The charging notification** is titled **Car charging · 46% · 1 h 20 min to full** and shows a live countdown to
  full, instead of how long it has been charging. Until there's enough to estimate, it says *Working out time to full…*.
  [See it](docs/notifications.md#charging)

---

## 3.4.2 — 16 Dec 2026

### Changed
- **Widgets show your 3D car** with its paint (including Coxnificent Black and its decals) instead of the stock photo.
  The app saves a still of the 3D car when it loads on Home, whole car in frame, closed and without the glow effects,
  once per model and paint and then weekly. A photo you picked yourself still wins.
  [See it](docs/widgets.md#your-cars-picture)

---

## 3.4.1 — 16 Dec 2026

### Changed
- **Lock and Unlock are one widget button** (*Lock / unlock*). The padlock shows the car's state, closed when locked
  and open and amber when unlocked, and a tap does the opposite. Widgets that had both are merged automatically and
  the freed slot gets another button (Climate, Find car, Trunk or Vent, whichever isn't there yet). Applies to the
  original widgets too. New default buttons: Lock / unlock, Climate, Find car, Trunk.

---

## 3.4.0 — 16 Dec 2026

### Added
- **Start / stop car**: a widget button, a *Car power* Quick Settings tile and a *Start car / Turn car off* row in
  Home → Explore. Uses OverDrive's power-on / power-off (parked only) and always asks for your fingerprint, face, PIN
  or pattern (a Yes / Cancel question on phones with no screen lock).
- **Widget buttons**: *Vent windows* (opens all windows a crack), *Close windows*, *Live view*, *Car on map* and
  *Refresh*. [All buttons](docs/widgets.md)

### Changed
- **New icons for every widget button**, in one consistent style, including the original widgets: a clearer trunk
  (car with the tailgate raised) and side-window icons for venting and closing. The trunk icon changed in the app
  too.

---

## 3.3.0 — 16 Dec 2026

### Added
- **Update OverDrive on the car** from the app: *Check car for updates* in Settings → Updates shows the car's
  OverDrive version, the new version and its release notes, and installs it with live progress (download, check,
  install, then waiting for the car to come back). Warns when the tunnel link may change, when OverDrive suggests
  updating from the car screen, and how long the car will be offline. Uses OverDrive's own update API, the same as
  its web page. [Guide](docs/updates.md#updating-overdrive-on-the-car)
- The app checks the car for OverDrive updates twice a day when opened, and offers each version once.

---

## 3.2.0 — 16 Dec 2026

### Changed
- **Unlocking now asks for your fingerprint, face, PIN, pattern or password** (the phone's own check) instead of a
  Yes/No pop-up. This applies to the Unlock buttons in the app, widgets, Quick Settings tiles and the car status
  notification. Phones with no screen lock keep the pop-up. [See it](docs/using-the-app.md#confirmations)
- The setting is now called *Confirm unlocking with fingerprint or PIN*.

---

## 3.1.0 — 16 Dec 2026

### Added
- **Send feedback** in the More menu: pick *Bug*, *Feature idea* or *Other*, write a title and details, and it opens a
  ready-filled issue on GitHub where you can attach pictures. App version, Android version, phone and car model are
  added automatically; the car's address and access code never are. [Guide](docs/feedback.md)
- Issue forms on GitHub for bug reports, feature ideas and other feedback.

---

## 3.0.1 — 16 Dec 2026

### Changed
- **Donate** now opens a short page first, explaining that donations only go toward maintaining and upgrading the
  app, that a small amount goes a long way, and that it's never required. PayPal opens only if you tap
  *Donate with PayPal*. [See it](docs/using-the-app.md#donate)

---

## 3.0.0 — 16 Dec 2026

**Your units, your schedule.**

<p align="center"><img src="docs/images/whats-new-3.png" width="760" alt="Units, scheduled climate, car status card and What's new"></p>

### Added
- **Units** in App settings: tyre pressure (Automatic, bar, psi, kPa), temperature (°C, °F) and distance
  (Automatic, km, mi). Applies to every Home style, the 3D tyre labels, widgets, Quick Settings tiles,
  notifications, Find my car and the low-pressure limit. [Guide](docs/units.md)
- **Scheduled climate**: choose days and a time; the app turns the climate on at your A/C temperature if it's off.
  Survives restarts and updates. [Guide](docs/scheduled-climate.md)
- **Car in notifications**: an optional, silent card with lock state, battery, range, parked/charging and cabin
  temperature, with Lock/Unlock and Climate buttons. [Guide](docs/notifications.md#car-status-card)
- **What's new** screen, shown once after updating.
- Spanish, French and Arabic for all of the above.

### Changed
- Tyre pressures in Settings show in your chosen unit only (before: bar and psi together).

---

## 2.12.0 — 15 Dec 2026

**Quick access and reminders.**

<p align="center"><img src="docs/images/quick-access.png" width="760" alt="Quick Settings tiles, app shortcuts and reminders"></p>

### Added
- **Tyre pressure by each wheel** on the 3D car: under the near-side wheels, above the roof for the far side; amber
  when low, red when very low. [See it](docs/your-car.md#tyre-pressure-by-each-wheel)
- **Quick Settings tiles**: *Car lock* (shows locked/unlocked; unlocking asks first), *Climate* (on/off and cabin
  temperature) and *Find car*. [Guide](docs/quick-access.md)
- **App icon shortcuts**: long-press the icon for *Lock car*, *Climate on / off*, *Live view* and *Find my car*.
- **Reminders**: when the car is parked and stays unlocked for 5+ minutes (with a **Lock** button in the
  notification), or has a window open. Toggle in *App settings → Alerts*. [Guide](docs/notifications.md#left-unlocked-or-window-open)

## 2.11.6 — 15 Dec 2026

- **Shorter More menu.** It now only holds what isn't on Home already: **Theme & style**, **App settings**,
  **Donate** and **All features** (it had 11 items and ran off the screen). Live view and Find my car are on Home in
  every style; Charging, Trips, Sentry, Battery health and the Assistant are under Home and in All features; Home
  style is at the top of the Theme page.
- **BYD style**: added the address line under the car; tap it for Find my car (it was the one style without it).

## 2.11.5 — 15 Dec 2026

- **Widget buttons**: fixed a bug where a button on one of the five newer widgets could run the command of a button on
  another widget (their buttons could share an internal number). Every widget button is now unique, like the first
  three widgets'.
- **3D car**: removed the white dashed lines around the decals and along the door edges (the graphics card was picking
  a blurred version of the decal image at its edges).
- **3D car**: with 3D on, the app no longer shows the photo first and then swaps to the 3D car. The space stays empty
  for a moment and the car fades in; the photo only appears if 3D is off or can't load.
- **Donate** in the More menu, to support the app through PayPal.

## 2.11.4 — 15 Dec 2026

- **Live view** can be opened from every Home style. It was only on the Classic and Tesla styles; now it's the first
  link under Home in the other styles, and the first item in the **More** pop-up.

## 2.11.3 — 14 Dec 2026

- Enlarged and centred the Atto 3 Evo on the Hero dashboard. The camera adjusts as you rotate the car and leaves room for open doors and the tailgate.

## 2.11.2 — 14 Dec 2026

- Restored the original Atto 3 Evo perspective and viewing angle while keeping the larger Home preview.
- Added [Coxnificent Black](docs/your-car.md#coxnificent-black) as a separate Atto 3 Evo paint option. Plain Black remains available.

## 2.11.1 — 14 Dec 2026

- Enlarged the car and aligned the tyre shadows with the Hero ring.
- Fixed missing low-pressure rings for the app’s Front L, Front R, Rear L and Rear R labels.
- Preserved live door and trunk sensor data and added support for windows that report only open or closed.

<p align="center"><img src="docs/images/hero-tyre.png" width="440" alt="Hero renderer preview with a simulated low-pressure ring"></p>

## 2.11.0 — 14 Dec 2026

[![Home display settings with the colour palette and static option](docs/images/home-mode.png)](docs/your-car.md#3d-or-static)

- Rotate 14 supported BYD models on Home by dragging the car.
- Open **More → App settings → Your car** to switch between a still picture and 3D or choose one of eight paint colours.
- Photos remain available for widgets and as a fallback on devices without 3D support.

## 2.10.0 — 14 Dec 2026

**Customise every widget.**

<p align="center"><img src="docs/images/widgets-custom.png" width="760" alt="Customised widgets"></p>

### Added
- The five newer widgets (Range card, Range & controls, Quick pills, Big battery, Status card) now have the same
  options as the first three, and more: **colour** (Original, App theme, White, Ice blue, Warm yellow, Wisteria purple,
  Graphite, Black, Midnight blue), **background opacity** and **your own buttons** (lock, unlock, climate, horn,
  flash lights, trunk, sentry or none). The 2×2 widgets can now show up to two buttons.
  [Widget guide](docs/widgets.md#customise-any-widget)
- **Settings → Widgets** lists every widget on your home screen; tap one to customise it (works on all Android
  versions). On Android 12+ you can also long-press a widget and choose *Reconfigure*.
- Home style setting now describes all 16 layouts.

---

## 2.9.2 — 14 Dec 2026

**Its own repo, and swiping that responds to a short swipe.**

### Changed
- Overdrive Mobile now lives in its own repository, **[Mackess1/Overdrive-Mobile](https://github.com/Mackess1/Overdrive-Mobile)**
  (it used to be the `android-app` folder of Coxnificent-Overdrive). The app now checks this repo for updates.
  Phones on an older version get this update from the old location, then follow the new repo.
- **Style preview** and the **Glance** cards: a short swipe (about a fifth of a card) or a quick flick now moves to the
  next card. Before, a flick could snap back, so you had to drag all the way across.

---

## 2.9.1 — 14 Dec 2026

**No repeats, and a smoother style preview.**

<p align="center"><img src="docs/images/styles.png" width="760" alt="Home styles"></p>

### Changed
- **Nothing is shown twice on Home.** The car's state (Parked / Charging / Car on) is only in the top bar, so:
  - the **Vehicle status** card is removed from every style, and Classic's *Vehicle status* line too;
  - Hero's big *PARKED* title, its *Vehicle status* chip and the extra lock button are gone (the lock is the first round button);
  - BYD, Tesla, Gauge, Zen, Blueprint, Terminal, Bento, Glance, Key fob, Rings and Story no longer repeat the state,
    the car's name or the lock state; Sport greets you by time of day;
  - where the address already opens Find my car, the second "Find car" button is now **Horn**.
- **Style preview swipes smoothly**: cards are still images while you swipe and the one you stop on comes alive.

---

## 2.9.0 — 14 Dec 2026

**Preview all styles, swipe between tabs, update alerts on open, and livelier styles.**

<p align="center"><img src="docs/images/style-preview.png" width="300" alt="Preview styles"></p>

### Added
- **Preview all styles**: swipe through live previews of all 16 styles with your car and theme, then tap
  *Use this style*. [Guide](docs/styles.md#preview-all-styles)
- **Swipe between tabs**: swipe left or right on Home, Controls, Climate or Clips.
- **Update alert on open**: the app checks for a new version every time you open it and tells you straight away.

### Changed
- Choosing a style now takes you straight to **Home**.
- **Hero**: the lock button moved off the car, next to the PARKED title. **BYD**: the battery % moved just below
  the car. **HUD** and **Blueprint**: the lock moved into the buttons.
- **Every style is more alive**: sections slide in, numbers count up, and each style has its own motion (gauge glow,
  ring fill, HUD scan line, Blueprint radar sweep, Terminal typing, pulsing BYD disc and more).
- FAQ: why Google Play Protect may warn about the app.

---

## 2.8.0 — 14 Dec 2026

**Ten more Home styles, and refinements to BYD and Hero.**

<p align="center"><img src="docs/images/styles-more.png" width="760" alt="Ten more Home styles"></p>

### Added
- **10 new Home styles**: Gauge, Zen (slide to lock), Blueprint (top-down car with tyre pressures), Terminal,
  Bento, Glance (swipe cards), Key fob, Rings, HUD and Story. [Styles guide](docs/styles.md#more-styles-280)

### Changed
- **BYD**: the battery % now sits in a pill in the middle of the car (with ⚡ while charging, red when low); tap it
  for Charging.
- **Hero**: the lock button is pinned to the middle of the car itself, so it stays centred with your own car picture
  and moves with the car's float animation.

---

## 2.7.0 — 14 Dec 2026

**Home styles, Find my car, five new widgets, and your own car name and picture.**

<p align="center"><img src="docs/images/styles.png" width="760" alt="The six Home styles"></p>

### Added
- **Home styles** (separate from themes): **Classic**, **Hero**, **Cards**, **Tesla**, **BYD** and **Sport**.
  Pick one in *Settings → Home style*, the More pop-up or the Theme page. [Guide](docs/styles.md)
- **Find my car**: map with your car and a P sign, your position and a walking line, parked time, distance, walking
  time, battery, **Flash & horn** and **Navigate**. [Guide](docs/find-my-car.md)
- **Five new widgets**: Range card, Range & controls, Quick pills, Big battery and Status card.
  [Guide](docs/widgets.md#more-widgets-270)
- **Your car**: give the car a **nickname** and use **your own picture** (with steps to make a transparent PNG with
  ChatGPT). Both show everywhere, widgets included. [Guide](docs/your-car.md)
- Alerts on Home (Cards, BYD, Hero, Sport): open windows, unlocked while parked, sentry recording, low battery and
  low tyre pressure.

### Changed
- The More pop-up now has **Find my car** and **Home style** (Battery health is under *All features*).
- Classic's *Location* tile opens Find my car.

---

## 2.6.0 — 14 Dec 2026

**Charging and tyre-pressure notifications.**

### Added
- **Live charging notification**: battery %, progress bar, power, % added, time charging and an estimate of when
  it will be full; then **Charging complete** or **Charging stopped** when it ends. [Guide](docs/notifications.md)
- **Tyre pressure alerts**: when a tyre is below your limit, or is losing pressure quickly.
- **Settings → Car notifications**: turn each on or off and set the low-pressure limit.
- Background checks every 15 minutes (every 5 while charging).

---

## 2.5.0 — 14 Dec 2026

**Redesigned pop-ups.**

<p align="center"><img src="docs/images/dialogs.png" width="760" alt="The new confirmation pop-ups"></p>

### Changed
- Every confirmation and pop-up (unlock, trunk, power, sign out, delete, seat positions, list choices, updates,
  and the widget's unlock and trunk confirmations) now uses a new design:
  - a rounded glass card in your theme's colours, over a dimmed and blurred screen (blur on Android 12+);
  - a round icon badge that matches the action;
  - a centred title and message;
  - two large pill buttons side by side; risky actions (unlock all, power off, delete, sign out, clear, revoke)
    get a red button;
  - lists and options, text fields and checkmarks use your theme too (including light themes);
  - a short pop-in animation.

---

## 2.4.1 — 14 Dec 2026

### Fixed
- **Live view**: the camera buttons (All, Front, Right, Rear, Left) sat underneath the phone's back / home /
  recent buttons, and the title sat under the status bar. They now sit above the navigation buttons with a little
  extra space, and the title sits below the status bar.
- The same fix for the clip player, sign-in, the car's web pages, widget settings and confirmations, including room
  for the keyboard on the sign-in screen.
- The Live view status line ("Live · All · medium") is now translated.

---

## 2.4.0 — 14 Dec 2026

**A new icon, a proper theme page with 57 themes, custom themes and a More pop-up.**

### Added
- **New app icon**: the gauge "D". It adapts to round, square and themed (Android 13+) launcher icons.
- **Theme page**: themes now have their own page (*More → Theme*) with category tabs and live previews, instead of
  a long list in Settings.
- **32 new themes** with patterns and animations: Patterns (stripes, dots, checkers, carbon fibre, honeycomb,
  tartan, zigzag, contours, camo, circuits), Elements (lightning, fire, waves, rain, snow, lava, frost, northern
  lights), Space (stars, galaxy, warp speed), Fun (digital rain, bubbles, confetti, candy stripes, retro grid,
  8-bit) and Seasonal (Halloween, festive, Valentine, summer, autumn). [Guide](docs/themes.md)
- **Custom theme**: your own background (colour, gradient or a photo from your phone), accent, second and
  highlight colours, any pattern with adjustable strength, and light or dark text.
- **More pop-up**: tapping *More* opens round shortcuts above the button, like the Mobile Monitor dashboard
  (Charging, Trips, Battery health, Sentry, Assistant, Theme, App settings, All features).

### Changed
- After picking a theme the app brings you back to the Theme page, so you can try another.
- The update notification uses the new icon.

---

## 2.3.0 — 14 Dec 2026

**25 themes, automatic updates and a tidier dashboard in every language.**

### Added
- **20 new themes** in nine groups: Light (Arctic, Paper, Sakura, Sandstone), True black (Pure Black, Stealth),
  Neon (Synthwave, Cyberpunk, Matrix), Nature (Forest, Ocean Deep, Aurora, Desert Dusk), Luxury (Rose Gold, Royal),
  Retro (Terminal Amber, Vaporwave), Sport (Racing Red, Electric Lime) and Accessibility (High Contrast).
  The theme picker now shows a preview card for each. [Guide](docs/themes.md)
- **Update automatically**: new versions download, are checked and install by themselves (silently on Android 12+
  after the first in-app update). [Guide](docs/updates.md)

### Changed
- The app **always checks for updates once a day**, in the background, and notifies you. The *Check automatically*
  switch is gone.
- Light themes switch the phone's status and navigation bar icons to dark.

### Fixed
- **Home dashboard alignment in other languages**: tiles in a row stay the same height and line up when a label
  wraps; longer labels (Spanish, French) wrap onto two lines or shrink slightly instead of being cut off; section
  titles such as *Quick actions* are now translated; spacing mirrors correctly in Arabic, and the battery percentage
  stays together.

---

## 2.2.0 — 14 Dec 2026

**Languages and in-app updates.**

### Added
- **Languages**: English, Español, Français and العربية in *More → App settings → Language*, or follow the phone's
  language. Covers every screen, pop-up and widget. Arabic mirrors the layout right-to-left. [Guide](docs/languages.md)
- **Check for updates**: *More → App settings → Updates* checks this repo, shows what's new, downloads the APK,
  verifies its checksum and opens Android's installer. A quiet daily check runs when you open the app (can be turned
  off). [Guide](docs/updates.md)

### Note
- The app now asks for permission to install updates. Android only allows it after you say yes, and only for updates
  signed with the same key.

---

## 2.1.0 · Overdrive Mobile — 14 Dec 2026

**New name, colour themes and a cleaner top bar.**

### Added
- **Colour themes**: pick one in *More → App settings → Theme*: **Coxy Teal**, **Midnight Blue**, **Ember**,
  **Violet** or **Graphite**. The whole app repaints instantly. [Guide](docs/themes.md)
- **Status chip in the top bar**: *Parked* or *Car on* with a live dot sits beside the car name. Tap it to refresh.

### Changed
- Renamed from *OverDrive Remote* to **Overdrive Mobile**. It updates over earlier 2.x installs and keeps your login.
- Range and battery move up on Home now that the status is in the top bar.

---

## 2.0.3 — 13 Dec 2026

### Changed
- Car name shows **once**, in the top bar.
- Status shows just *Parked* or *Car on*, without the "updated …" text.
- Removed the second battery gauge under the controls.
- Removed the refresh button from the top bar.

### Added
- **Settings → Car data → Refresh car data now**. Home still refreshes itself every 30 seconds.

---

## 2.0.2 — 13 Dec 2026

### Added
- **New Home dashboard** (from 1.2.1): your car hovering over a glow that turns amber and pulses while charging,
  count-up range and battery, live dot, Lock / Unlock / Find / Lights, quick actions (Climate, Sentry, Live view,
  Trunk, Close windows, Vent, Charging, Trips, Location), status, Explore links and location.
- **Floating glass bottom bar**: a rounded glass pill with a slow light sweep. The active tab's icon turns gold and
  pops, with a pulsing amber halo and a gold dot.

---

## 2.0.1 — 13 Dec 2026

### Added
- **New look**: CoxyDash × Mobile Monitor colours (teal-black, teal accent, amber highlights).
- **Living background**: soft glows drift slowly behind every page.
- **Works with any tunnel**: zrok, Cloudflare Tunnel, ngrok, Tailscale, localtunnel, pinggy, your own domain or the
  car's IP. Hostnames use `https`, IPs use `http://…:8080`, and tunnel warning pages are skipped automatically.
  [Guide](docs/connecting.md)
- **New app icon**: a charge-gauge ring with an amber tip around a car.

### Note
- Signed with this project's key. If you had the original 2.0.0, uninstall it first.

---

## 2.0.0 — 13 Dec 2026

**A big expansion of the app (built separately; later 2.x releases build on it).**

### Added
- **New tabs**: Home, **Controls**, Climate, Clips and **More**.
- **Controls**: locks, windows, trunk, lights and signals, power and battery, driver presets, parking.
- **Charging** (sessions, costs, charge limit), **Trips** (drives, efficiency, driving scores), **Parking** and
  **Battery health** (state of health, cells, temperatures).
- **More**: sentry and recording settings, automations, the in-car assistant, seat positions, notifications and
  Telegram, MQTT and Home Assistant, remote access, network and VPN, storage, system info and signed-in devices.
- **Widgets** redesigned: *My car · compact*, *control strip* and *control grid*, with car artwork, background colour
  and opacity, and buttons you choose. [Guide](docs/widgets.md)
- **Scan car QR code** on the setup screen.

---

## 1.2.1 — 13 Dec 2026
### Fixed
- The app closed immediately on launch. Fixed by compiling code in a form every Android version can run.

## 1.2 — 13 Dec 2026
### Added
- CoxyDash and Mobile Monitor styling, the animated charge gauge, hovering car with underglow, glass bottom bar,
  springy buttons, auto-refresh, and support for any tunnel.

## 1.1 — 13 Dec 2026
### Added
- First styling pass: CoxyDash colours, new icon, living background.

## 1.0.1 – 1.0.5 — 13 Dec 2026
### Added
- Sign in with the **access code** (the app reads the car's device ID automatically).
- QR scanning of the car address, your car's name and picture, widget customisation, and the car's own OverDrive
  pages inside the app.

## 1.0 — 13 Dec 2026
**First release.** A native Android app for OverDrive:
- Home with battery, range, charging, lock state and quick actions; Climate; Live cameras; Clips; Settings.
- Home-screen widgets: Battery & range, Quick controls, Car status.
- Unlock confirmation, background widget refresh and a one-year sign-in.
