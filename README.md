<p align="center"><img src="docs/images/icon.png" width="110" alt="Overdrive Mobile app icon"></p>

<h1 align="center">Overdrive Mobile</h1>

**A native Android app for controlling and monitoring your BYD through [OverDrive](https://github.com/yash-srivastava/Overdrive-release).**

OverDrive is an open-source app that runs on the BYD head unit. It adds sentry mode, dashcam recording, live
cameras, remote control and more, and serves its own web page. **Overdrive Mobile** is a phone app for the same
car. It's faster than the web page and adds home-screen widgets, a live dashboard and colour themes.

It talks to the OverDrive app already running on your car, so nothing changes on the car itself.

<sub>This app used to live in the <code>android-app</code> folder of <a href="https://github.com/Mackess1/Coxnificent-Overdrive">Coxnificent-Overdrive</a>, which is the Home Assistant integration. It has its own repo now.</sub>

<p align="center">
  <img src="docs/images/home.jpg" width="260" alt="Home: car photo, range and battery, status chip, lock, unlock, find and lights">
  &nbsp;
  <img src="docs/images/controls.jpg" width="260" alt="Controls: lock, unlock, trunk and each window">
  &nbsp;
  <img src="docs/images/widget-compact-real.png" width="150" alt="Compact home-screen widget in Ice blue">
</p>
<p align="center"><sub>Home in static mode · Controls · a home-screen widget (Graphite theme)</sub></p>

## Download

**[⬇ Overdrive Mobile 4.2.8 (APK)](release/OverdriveMobile-4.2.8.apk)** · Android 8.0 or newer · [What's new](CHANGELOG.md)

New here? Follow the **[install guide](docs/install.md)**, then **[connect to your car](docs/connecting.md)**.

## What you need

- A BYD with **OverDrive** installed and running on the head unit
- A way for your phone to reach the car: a tunnel such as **zrok**, **Cloudflare Tunnel**, **ngrok** or **Tailscale**,
  or the same Wi-Fi network as the car
- Your OverDrive **access code**, the one you type into the OverDrive web login

## Features

### New in 5.1.3 · Português, and What's new

<p align="center"><img src="docs/images/portuguese-whats-new.png" width="900" alt="Drawing of the language choice, the notifications in Portuguese, and What's new on the About page"></p>

A drawing, not a photo of a phone. The app now speaks Brazilian Portuguese ([Languages](docs/languages.md)), and
**More → About → What's new** opens the [list of every version](CHANGELOG.md). Translated by
[centavodev](https://github.com/centavodev), thank you!

### New in 5.1.2 · A switch for each notification

<p align="center"><img src="docs/images/notification-switches.png" width="620" alt="Drawing of the Notifications page with a switch for each alert, and the thanks on the About page"></p>

A drawing, not a photo of a phone. Choose each alert by itself, for example only when charging has finished.
[Notifications](docs/notifications.md). Made by [centavodev](https://github.com/centavodev), thank you!

### New in 5.1.1 · What charging cost

<p align="center"><img src="docs/images/charge-costs.png" width="620" alt="Drawing of the charge history with its total cost, and one charge with its price and Edit cost"></p>

A drawing, not a photo of a phone. The charge history now shows costs, places and fast charges, and you can correct what a
charge cost. [Charging](docs/using-the-app.md#charging)

### New in 5.1 · Caught up with OverDrive 74

<p align="center"><img src="docs/images/new-5-1-pages.png" width="900" alt="Drawing of the new pages: an automation's run history, Muse, and the rear view settings under Car screen widgets"></p>
<p align="center"><img src="docs/images/new-5-1-clips.png" width="900" alt="Drawing of the clip player on marked moments only, the choice of cameras for a video, and the spreadsheet export"></p>

These pictures are drawings of the new screens, not photos of a phone. All of this is in Alpha.

- **Run history** for automations, with the reason when one failed. [Automations](docs/using-the-app.md#automations)
- **Only the marked moments** when you play a clip, and a video of just one camera. [Clips](docs/using-the-app.md#clips)
- **Trips and charges as a spreadsheet**. [Trips](docs/using-the-app.md#trips)
- **Muse**, **Rear view in reverse** and **Screenshot privacy**. [On the car](docs/using-the-app.md#on-the-car)

### New in 5.0 · Build your own Home page

<p align="center"><img src="docs/images/custom-home.webp" width="900" alt="Custom Home pages: Everyday, Puzzle, Cameras and Big buttons"></p>
<p align="center"><img src="docs/images/custom-shapes.webp" width="640" alt="Circle, hexagon, diamond, heart, octagon, triangle, star and pentagon blocks, and the Shape menu"></p>
<p align="center"><img src="docs/images/custom-edit.webp" width="900" alt="Editing Home: moving a block, changing its shape and picking a colour"></p>
<p align="center"><img src="docs/images/styles-5-0.webp" width="900" alt="The eight new Home styles"></p>

- **Custom** (Alpha): design Home yourself, like a puzzle. Circles, triangles, stars, hearts and
  L-shapes, any size, your own colours, live cameras too.
  [How](docs/styles.md#custom-build-your-own)
- **Callouts, Horizon, Dials, Ignition, Porcelain, Garage, Shortcuts and Spark** (Alpha). [Styles](docs/styles.md#new-in-50)
- **Charging card** widget (Alpha). [Widgets](docs/widgets.md#charging-card)
- **A new bottom bar** (Alpha): a floating pill with round buttons.
- **Camera set** (5.0.1, Alpha): if Aerial view doesn't line up on your car, try BYD's camera settings for other models.
  [How](docs/aerial-view.md#try-another-camera-set)

<p align="center"><img src="docs/images/camera-sets.webp" width="640" alt="Adjust with the Camera set button, and the list of camera sets with the car each is probably for"></p>

<p align="center"><img src="docs/images/bottom-bar.webp" width="820" alt="The new bottom bar on Trips, on Sentry and with More open"></p>

### New in 4.2 · Five more Home styles and widget colours

<p align="center"><img src="docs/images/styles-4-2.webp" width="900" alt="Studio, Cabin, Pulse, Glow and Dock"></p>
<p align="center"><img src="docs/images/hero-light.webp" width="900" alt="The 3D car by day, in the evening and at night (4.2.17)"></p>
<p align="center"><img src="docs/images/live-view.webp" width="900" alt="Live view: all four cameras, the rear camera, Aerial and 3D (computer-drawn pictures)"></p>

- **Studio, Cabin, Pulse, Glow and Dock**, with three themes to match. [Styles](docs/styles.md#new-in-42)
- **Predicted range** (4.2.3): the range learned from your own trips instead of the car's reading. [How](docs/units.md#predicted-range)
- **Ten more widget colours** for all eight widgets. [Widgets](docs/widgets.md#customise-any-widget)
- **Your own paint colour** (4.2.5): type your car's colour code for the 3D car. [How](docs/your-car.md#your-own-colour)
- **Shortcuts in More** (4.2.5): the most-used screens are one tap away. [More](docs/using-the-app.md#more)
- **Alerts for Sentry events and low battery** (4.2.7), made by your phone, with an optional 30-second
  **fast mode** (4.2.8). [Notifications](docs/notifications.md)
- **A cleaner Aerial view** (4.2.9, Alpha): the four cameras' colours are matched, so the joins are much harder to see.
  [Aerial view](docs/aerial-view.md)
- **Live view, easier to use** (4.2.16, Alpha): pick a camera on a little car, tap a picture to open it, and fill the screen.
  [Live cameras](docs/using-the-app.md#live-cameras)
- **Your own climate buttons** (4.2.16, Alpha): hold Cool, Comfort or Warm to change it. [Climate](docs/using-the-app.md#climate)
- **A 3D car lit for the time of day** in the Hero style (4.2.17, Alpha), and a **Reconnect** button in Live view.
  [Your car](docs/your-car.md#light-that-follows-the-clock)
- **Trips and Sentry in the bottom bar**, **hold to talk** on Home, and **Proximity unlock** in More (Alpha).
  [Using the app](docs/using-the-app.md)

### New in 4.1 · Power and vent buttons, new widget settings

- **Start car / Turn car off** and **Vent** buttons in every Home style. [How](docs/using-the-app.md#home)
- **Vent opens the windows 10%** everywhere, not further. [How](docs/using-the-app.md#controls)
- **New widget settings screen**, with power and vent buttons for all widgets that have buttons. [Widgets](docs/widgets.md#customise-any-widget)

### New in 4.0 · Sentry rings, reports and five Home styles

<p align="center"><img src="docs/images/styles-4-0.webp" width="900" alt="Watch, Command centre, One hand, Daylight and Map"></p>
<p align="center"><img src="docs/images/sentry-page.webp" width="820" alt="Sentry rings, the last hour and the recordings"></p>
<p align="center"><img src="docs/images/trip-page.webp" width="820" alt="A trip, its charts and the driving score"></p>

- **Sentry page**: who came near the car in the last hour, on rings around it, and a page for each recording.
  [How](docs/using-the-app.md#sentry)
- **Battery report** you can share as a PDF, a **charging gauge**, **trips** you can drag through, and a **driving score**
  with your savings next to a petrol car. [How](docs/using-the-app.md#battery-report)
- **Automations** with switches and ready-made ones. [How](docs/using-the-app.md#automations)
- **Five Home styles**: Watch, Command centre, One hand, Daylight and Map. [Styles](docs/styles.md#new-in-40)
- **No more web pages** under **More → On the car**. [What's there](docs/using-the-app.md#on-the-car)

### New in 3.8 · Car features as phone screens

<p align="center"><img src="docs/images/car-pages.webp" width="820" alt="Communicate, Factory dashcam and SafeKeep"></p>

- **More → On the car** now has real phone screens for Communicate, SafeKeep, Factory dashcam, Module faults, Service
  mode, Background services, Car screen widgets, and Apps & displays. [How](docs/using-the-app.md#on-the-car)
- **Steering wheel heater** on the Climate page, when the car has one.
- **Story** shows the charging power in kW, and **Fuel** shows only on DM-i cars.

### New in 3.7 · Climate on every Home, fuel and more car pages

- **Climate − and +** in every Home style. [How](docs/styles.md#climate-in-every-style)
- **Hold a button** on Home to open its full page.
- **Fuel level and range** for plug-in hybrids. [How](docs/using-the-app.md#fuel-plug-in-hybrids)
- **More → On the car**: Communicate, SafeKeep, Module faults, Service mode and more. [How](docs/using-the-app.md#on-the-car)

### New in 3.6.2 · 3D view and update channels

- **3D (beta)** in Live view: look around the car from any side, with the cameras on a bowl around your 3D car. [How](docs/aerial-view.md#3d-beta)
- **Stable or Alpha**: pick your update channel in **Settings → Updates**. Alpha gets new versions first. [How](docs/updates.md#stable-or-alpha)

<p align="center"><img src="docs/images/3d-view.jpg" width="640" alt="Illustration of the 3D view from behind and from the front left"></p>
<p align="center"><sub>Illustration with a test pattern instead of real camera pictures.</sub></p>

### New in 3.6 · Aerial view

- **See the car from above** in Live view: tap **Aerial**. Your phone joins the four cameras into a bird's-eye picture
  of the ground around the car, with your 3D car in the middle. Pinch to zoom.
- **Atto 3: lined up from the factory** (3.6.1). It uses BYD's own camera calibration; on other models, line it up once with **Adjust**. [How](docs/aerial-view.md)

<p align="center"><img src="docs/images/aerial-view.jpg" width="640" alt="Illustration of the aerial view and its Adjust panel"></p>
<p align="center"><sub>Illustration made with sample camera pictures from the open-source AVM project, not a BYD.</sub></p>

### New in 3.5 · Pick a camera in clips

- **Choose a camera while a clip plays**: All, Front, Right, Rear or Left, or double-tap a camera in the picture to zoom
  in. The clip keeps playing, and the next one opens on the same camera. [See it](docs/using-the-app.md#clips)
- **New player controls**: seek bar, 10-second skips and a close button; controls fade when the phone is sideways.
- **Update now installs inside the app again** (3.5.1), no browser. Nothing installs until you tap it. [Updates](docs/updates.md)

<p align="center"><img src="docs/images/clip-cameras.png" width="640" alt="Illustration of the clip player showing all four cameras, then only the rear camera"></p>

### New in 3.4 · Start the car, vent the windows, new icons

- **Start / stop car** from a widget button, a Quick Settings tile (*Car power*) or Home. Only while parked,
  and it always asks for your fingerprint, face, PIN or pattern.
- **New widget buttons**: Vent windows, Close windows, Live view, Car on map and Refresh. [All buttons](docs/widgets.md)
- **New icons** for every widget button, including a clearer trunk and window icons.
- **One Lock / unlock button** (3.4.1): the padlock shows the car's state and a tap does the opposite, so it takes one
  space instead of two.
- **Widgets show your 3D car** (3.4.2), paint and decals included, instead of the stock photo. [See it](docs/widgets.md#your-cars-picture)

<p align="center"><img src="docs/images/widget-buttons.png" width="640" alt="Every widget button and its icon"></p>

### New in 3.3 · Update OverDrive on the car

- **Check car for updates** in Settings → Updates installs the newest OverDrive on your car, with progress, just like
  OverDrive's web page. The app also checks the car twice a day and tells you when there's one. [Guide](docs/updates.md#updating-overdrive-on-the-car)

<p align="center"><img src="docs/images/car-update.png" width="640" alt="OverDrive update offer and install progress"></p>

### New in 3.2 · Unlock with your fingerprint

- **Unlocking asks for your fingerprint, face, PIN or pattern** instead of a Yes/No pop-up: in the app, from widgets,
  Quick Settings tiles and notifications. [See it](docs/using-the-app.md#confirmations)

<p align="center"><img src="docs/images/unlock-auth.png" width="280" alt="Unlock your car: fingerprint or PIN check"></p>

### New in 3.1 · Send feedback

- **Send feedback** (More menu): report a bug, suggest a feature or send another idea, with pictures. It opens a
  ready-filled issue here on GitHub. [Guide](docs/feedback.md) · [See all ideas and reports](https://github.com/Mackess1/OverDrive-Mobile/issues)

<p align="center"><img src="docs/images/feedback.png" width="300" alt="Send feedback form"></p>

### New in 3.0 · Your units, your schedule

- **Units**: bar, psi or kPa; °C or °F; km or miles. Used on Home, widgets, tiles, notifications and the 3D tyre labels. [Guide](docs/units.md)
- **Scheduled climate**: pick days and a time, and the car warms or cools itself before you leave. [Guide](docs/scheduled-climate.md)
- **Car in your notifications**: an optional quiet card with lock state, battery and range, plus Lock and Climate buttons. [Guide](docs/notifications.md#car-status-card)
- **What's new** screen after each major update.

<p align="center"><img src="docs/images/whats-new-3.png" width="820" alt="Units, scheduled climate, car status card and the What's new screen"></p>

### New in 2.12.0 · Quick access and reminders

- **Tyre pressure by each wheel** on the 3D car, amber or red when low. [See it](docs/your-car.md#tyre-pressure-by-each-wheel)
- **Quick Settings tiles**: Car lock, Climate and Find car in your phone's pull-down panel. [Guide](docs/quick-access.md)
- **App icon shortcuts**: long-press the icon for Lock car, Climate, Live view and Find my car. [Guide](docs/quick-access.md#app-icon-shortcuts)
- **Reminders** when the car is parked and left unlocked (with a **Lock** button in the notification) or with a window open. [Guide](docs/notifications.md#left-unlocked-or-window-open)

<p align="center"><img src="docs/images/quick-access.png" width="820" alt="Quick Settings tiles, app shortcuts and reminders"></p>

### New in 2.11.6 · Your car in 3D

The larger car sits on the Hero ring. A yellow ring marks each tyre below your configured warning threshold. [See an example](docs/your-car.md#dashboard-indicators).

The **Atto 3 Evo** fills more of the Hero dashboard and stays in frame as you rotate it. You can also choose [Coxnificent Black](docs/your-car.md#coxnificent-black), an optional finish with decals.

Drag the car on Home to see it from another angle. Choose a paint colour in **More → App settings → Your car**, or turn off **3D car on Home** to return to your photo. The app saves your colour for next time.

<p align="center"><img src="docs/images/home-paints.png" width="800" alt="BYD Atto 3 Evo rendered in the eight standard paint colours"></p>

[See the switch and all 14 supported cars →](docs/your-car.md#3d-or-static)


| | |
|---|---|
| **Home dashboard** | A rotatable 3D car or your photo over a soft glow (amber while charging), range and battery that count up, a live status chip, lock / unlock / find / lights, quick actions, status and location |
| **Controls** | Locks, windows, trunk, lights and signals, power and battery, driver presets, parking |
| **Climate** | Temperature, start and stop, fan, seat heating and cooling, battery preheat |
| **Live cameras** | The car's cameras streamed live: all four, or front, right, rear or left on their own |
| **Clips** | Sentry, proximity and dashcam recordings with thumbnails, played in the app: all four cameras, or front, right, rear or left on their own. [See it](docs/using-the-app.md#clips) |
| **Charging & trips** | Charging sessions and costs, drives, efficiency and driving scores, battery health |
| **More** | Tap for a short pop-up (Theme & style, App settings, Donate), or open everything: Sentry and recording settings, automations, the in-car assistant, notifications, MQTT / Home Assistant, remote access, network, storage and system pages |
| **Widgets** | Nine home-screen widgets, each with its own colour, background opacity and buttons. [Widget guide](docs/widgets.md) |
| **Quick access** | Quick Settings tiles (Car lock, Climate, Find car) and app icon shortcuts (Lock car, Climate, Live view, Find my car). [Guide](docs/quick-access.md) |
| **Notifications** | Live charging progress, then complete / stopped; tyre pressure alerts; reminders when parked unlocked (with a Lock button) or with a window open. [Notifications guide](docs/notifications.md) |
| **Home styles** | 35 Home layouts: **Custom** (build your own), Classic, Hero, Cards, Tesla, BYD, Sport, Gauge, Zen, Blueprint, Terminal, Bento, Glance, Key fob, Rings, HUD, Story, Watch, Command centre, One hand, Daylight, Map, Studio, Cabin, Pulse, Glow, Dock, Callouts, Horizon, Dials, Ignition, Porcelain, Garage, Shortcuts and Spark. [Styles guide](docs/styles.md) |
| **Find my car** | Map, distance, walking time, parked time, Flash & horn and Navigate. [Guide](docs/find-my-car.md) |
| **Your car** | Choose 3D or a still photo for Home. Set your nickname and widget picture. [Guide](docs/your-car.md) |
| **Themes** | 60 themes on their own page: classic darks, light, true black, **patterns** (stripes, dots, carbon, camo…), **animated elements** (lightning, fire, water, rain, snow, lava, aurora), space, fun and seasonal. Or make a **custom theme** with your own colours, pattern or photo. [Themes guide](docs/themes.md) |
| **Languages** | English, Español, Français, العربية, Português and עברית (Arabic and Hebrew mirror the layout right-to-left). [Languages guide](docs/languages.md) |
| **Updates** | Checks this repo once a day and tells you about new versions, with a *Download* button. [Updates guide](docs/updates.md) |
| **Any connection** | zrok, Cloudflare Tunnel, ngrok, Tailscale, localtunnel, pinggy, your own domain or the car's IP |

## Home-screen widgets

Three widgets put your car on your home screen. Pick the buttons, colour and opacity for each one.

<p align="center"><img src="docs/images/widgets.png" width="760" alt="The three widgets: compact, control strip and control grid, in different colours"></p>

**[Widget guide →](docs/widgets.md)**

## Home styles

<p align="center"><img src="docs/images/styles.png" width="760" alt="The first six Home styles"></p>

<p align="center"><img src="docs/images/styles-more.png" width="900" alt="Ten more Home styles"></p>

35 styles in all, with a swipe-through **Preview all styles**. Themes change the colours; styles change the layout of Home. **[Styles →](docs/styles.md)**

## Find my car

<p align="center"><img src="docs/images/find-my-car.png" width="300" alt="Find my car"></p>

**[Find my car →](docs/find-my-car.md)**

## More widgets

<p align="center"><img src="docs/images/widgets-2.png" width="760" alt="New widgets"></p>

**[Widget guide →](docs/widgets.md#more-widgets-270)**

## Colour themes

<p align="center"><img src="docs/images/themes.png" width="760" alt="Colour themes"></p>

Open *More → Theme* to browse all 60 by category, or build your own. **[Themes →](docs/themes.md)**

## Guides

1. [Install the app](docs/install.md)
2. [Connect to your car](docs/connecting.md) (tunnels, Wi-Fi, the access code)
3. [Using the app](docs/using-the-app.md) (a tour of every tab)
4. [Home-screen widgets](docs/widgets.md)
5. [Colour themes](docs/themes.md)
6. [Home styles](docs/styles.md)
7. [Find my car](docs/find-my-car.md)
8. [Your car: 3D, paint, nickname and picture](docs/your-car.md)
9. [Quick access: tiles and shortcuts](docs/quick-access.md)
10. [Car notifications](docs/notifications.md)
11. [Units](docs/units.md) (bar, psi, kPa · °C, °F · km, mi)
12. [Scheduled climate](docs/scheduled-climate.md)
13. [Languages](docs/languages.md)
14. [Updates](docs/updates.md)
15. [Troubleshooting](docs/troubleshooting.md)
16. [Send feedback: bugs and ideas](docs/feedback.md)
17. [FAQ](docs/faq.md)

For developers: [how the app is built](docs/building.md).

## Safety and privacy

- The app only talks to **your** car, at the address you enter. It has no accounts, analytics or ads, and no
  server of its own.
- Your access code is exchanged for a session on the car; the app doesn't store the code itself.
- Unlocking asks for your fingerprint, face, PIN or pattern by default, including from widgets, tiles and
  notifications. You can change this in Settings.
- Signing out in Settings removes the session from your phone. Settings > Signed-in devices lets you revoke
  sessions on the car.

## Thanks

- [centavodev](https://github.com/centavodev): made the Portuguese translation
  ([#6](https://github.com/Mackess1/OverDrive-Mobile/pull/6)) and the separate notification switches
  ([#3](https://github.com/Mackess1/OverDrive-Mobile/pull/3)), and suggested charging costs and the spreadsheet export
  ([#2](https://github.com/Mackess1/OverDrive-Mobile/issues/2)).

## Status

This is a personal, community project and is provided as is. Each release is checked so that every part of the app
links up correctly, but please [report problems](docs/troubleshooting.md#reporting-a-problem) with a screenshot.

Not affiliated with BYD or the OverDrive project. Icons: Material Icons (Apache 2.0).
