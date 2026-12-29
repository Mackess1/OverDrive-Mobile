# Using the app

The bottom bar is a floating pill with five round buttons: **Home**, **Controls**, **Trips**, **Sentry** and **More**. The open page's button is
filled in your theme's colour. Hold a button to see its name.

<p align="center"><img src="images/bottom-bar.webp" width="900" alt="The Trips tab, the Sentry tab and the More pop-up"></p>
<p align="center"><sub>The pictures use a made-up car. Map © OpenStreetMap contributors.</sub></p>

## Swipe between tabs

Swipe left or right on Home, Controls, Trips or Sentry to move to the next or previous tab. Sliders, maps and
sideways lists keep their own swipes, and inside a page you opened (like Charging) swiping does nothing.

## Home

<img src="images/home.jpg" width="240" align="right" alt="Home screen">

Your car at a glance.

- **Top bar**: your car's name, and a status chip on the right: **Parked** or **Car on**, with a live dot.
  - Green dot: fresh data.
  - Grey dot: data is a few minutes old.
  - Amber dot and **Offline**: the car can't be reached right now.
  - **Tap the chip to refresh.**
- **Range | Battery**: these count up whenever they change.
- **Your car**: hovers over a soft glow. The glow turns **amber and pulses while charging**, and the charging power
  shows underneath.
- **Vehicle status** with **Lock**, **Unlock**, **Find** and **Lights**. The current lock state is highlighted.
- **Quick actions**: Climate, Sentry, Live view, Trunk, Close windows, Vent, Start car / Turn car off, Charging and Find my car.
  Trunk, Vent and Unlock ask before they act. **Start car** works only while parked and asks for your fingerprint or PIN.
  The **Atto 3 EVO** can't be started from the phone, so there **Start car** turns the climate on, without a fingerprint.
- **Status**: cabin temperature, climate, windows, sentry and whether the car is on.
- **Battery health**, and **Hold to talk**: hold the button to speak through the car, let go to stop.

Other styles show Live view, Battery health and Charging as small tiles side by side. **Hold a climate button** to open
the full Climate page. Talking needs an HTTPS tunnel address, not plain home Wi-Fi.

Every Home style has a **Start car / Turn car off** button and a **Vent** button.
- **Location**: the car's last GPS position and an **Open in Maps** button.

<p align="center"><img src="images/home-links.webp" width="900" alt="Home in the Hero style, its buttons and small tiles further down, and the Climate page"></p>

### Fuel (plug-in hybrids)

On a plug-in hybrid (DM-i), Home shows a **Fuel** bar with the percentage and the range on fuel alone. The battery
and its range stay separate. Electric cars don't show the bar.

Home refreshes itself every 30 seconds while it's open.

While a command is running, its button dims and pulses. A message then tells you whether it worked.

<br clear="right">

## Controls

<img src="images/controls.jpg" width="240" align="right" alt="Controls screen">

Everything you can operate on the car: lock and unlock, windows (each one or all), trunk, lights and signals, power
and battery (including battery preheat), driver presets and parking. Controls your car doesn't support are
marked *Not supported on this car*.

**Vent** sets all four windows to 10% open, to let heat out. A window that is open further moves back to 10%.

<br clear="right">

## Climate

Set the target cabin temperature, start or stop the climate, change the fan speed, and set driver and passenger seat
heating or ventilation. If the car has a heated steering wheel, you can turn it on here too. You'll also find battery preheat and daytime
running lights.

**Cool**, **Comfort** and **Warm** set the temperature in one tap. **Hold one** to give it your own name and temperature,
from 17° to 33°. **Reset** in the same box puts it back.

<p align="center"><img src="images/climate-buttons.webp" width="600" alt="The three climate buttons, and the box to change one"></p>

## Sentry

Open it from the **Sentry** tab. **The switch at the top** turns Sentry on or off. Sentry starts when you park and switch the car
off, so with the car on it says "Sentry is on", not "watching". Turning it off may ask for approval on the car's screen.
**Sentry settings** has what it looks for and what it does then.

**Around the car** shows your car from above with rings around it. Each dot is something a sentry or proximity camera
saw in the last hour: amber for people, blue for animals, your accent colour for vehicles. The side comes from the
camera and the distance from OverDrive's near / far reading, so it's **roughly** where they were. The same events are
listed below. **Open clip** opens the newest, and **Watch live** opens the cameras.

Tap an event for its page: a timeline of what was seen and when, then **Play**, **Download**, **Share clip**, **Keep**,
**Make a video to share** and **Delete**. Make a video to share asks which cameras: all of them in one video, or just one
(one camera needs OverDrive 73.1). The car builds it, only while parked. Download saves the video to *Downloads/OverDrive* on your phone, with the front
camera's video too if there is one. Keep stops the car deleting a clip when it makes space; it needs SafeKeep to be on. The
car doesn't store where in the picture something was, so the video has no boxes.

**Live surroundings** (the button under the rings) shows the car from above with what is around it. With the car on, the
shapes are the radar objects OverDrive reports — cars, trucks, two-wheelers and pedestrians at their distance
ahead or behind and to the side, on rings marked 5, 10 and 20 metres. Parked, the shapes are the neighbours
Parking Intelligence found with the cameras, on the side they were seen, with whether they are still there and
when they were last seen. The parking sensors and radar are off while parked, so the parked picture comes from
the cameras, not a live sensor view, and a neighbour's ring is rough, not metres. Parked neighbours need
Parking Intelligence on in OverDrive and Sentry armed. **Watch live** opens the cameras, including the aerial view.

**Recordings** opens the full list of clips.

<p align="center"><img src="images/sentry-page.webp" width="900" alt="Sentry with its switch and rings, the last hour, and the recordings"></p>

## Clips

Sentry, proximity and dashcam recordings from the car, with thumbnails and what was detected (people, vehicles,
bikes, animals). Tap a clip to play it. The arrow at the top of the player downloads it to your phone.

**Watch one camera.** OverDrive records all four cameras into one video. Under the video, pick **All**, **Front**,
**Right**, **Rear** or **Left** to fill the screen with that camera. You can also double-tap a camera in the picture,
and double-tap again to go back to all four. Switching doesn't restart the clip, and the next clip opens on the same
camera.

<p align="center"><img src="images/clip-cameras.png" width="640" alt="Illustration of the clip player showing all four cameras, then only the rear camera"></p>

**Only the marked moments** appears under the controls when the car marked something in the clip: a person, a vehicle, a bike,
an animal or movement. Turn it on and the player skips the rest and stops after the last moment. It stays on for the next clip.

<p align="center"><img src="images/new-5-1-clips.png" width="900" alt="Drawing of the clip player on marked moments only, the choice of cameras for a video, and the spreadsheet export"></p>

<p align="center"><sub>A drawing, not a photo of a phone.</sub></p>

Drag the bar to move through the clip, or skip 10 seconds back or forward. Turn the phone sideways for a bigger
picture. Clips from the car's own DVR have a single camera, so they don't show the camera buttons.

## Battery report

**More → Battery**, or the link under Home. Battery health, cell voltage and the gap between the
highest and lowest cell, cell temperature, the 12 V battery, average use over 30 days, how much it loses a day while
parked, and your last five charges. A dash means the car gave no reading. **Share as PDF** makes a one-page report,
and **Export charges as a spreadsheet** saves your charges as a CSV file (OverDrive 74.0).

<p align="center"><img src="images/battery-report.webp" width="600" alt="Battery report with health, cells, 12 V battery and last charges"></p>

## Charging

While the car charges, **Charging** opens on a gauge with the battery, the power and your limit. Below it are the power
since the cable went in, the time to your limit and a slider to change the limit. The time assumes the power stays as it
is, so a fast charger takes longer than shown once it slows down. **Charge history** has every session.

Above the list are the energy, the number of charges, the total cost and the average price for the period you pick. Tap a charge
for its page. **Edit cost** changes what it cost; leave it empty to remove the cost. Costs come from the rates and tariffs you set
in OverDrive. A **~** means the car estimated the energy. **Export charges as a spreadsheet** is under the list (OverDrive 74.0).

<p align="center"><img src="images/charge-costs.png" width="620" alt="Drawing of the charge history with its total cost, and one charge with its price and Edit cost"></p>

<p align="center"><sub>A drawing, not a photo of a phone.</sub></p>

OverDrive has no command to stop a charge.

<p align="center"><img src="images/charging-page.webp" width="900" alt="Home while charging, the charging gauge, and the charge history"></p>

## Trips

A trip opens on its map, coloured by speed. Drag along the speed, pedal, brake and battery charts and the marker on the
map follows. **Driving score and savings** shows that trip's score with a tip, 0–100 and 40–80 km/h times, hard starts
and stops, and what your driving cost next to a petrol car. Set the petrol price and use there. Times come from the
recorded trip, so they're approximate. **Export trips as a spreadsheet** saves your trips as a CSV file for a period you pick
(OverDrive 74.0). It goes to *Downloads/OverDrive* and the share sheet opens. The file has places and times in it, so think
before you share it.

<p align="center"><img src="images/trip-page.webp" width="900" alt="A trip on the map with its charts, and the driving score with savings"></p>

## Automations

**More → More features → Automations** counts what's on, run by hand and off, and says in words what each one does, with a
switch. **Ready-made** adds one that sends a notification: battery at 20%, charging started, charging stopped, or a window
left open. To build one from scratch, use OverDrive on the car.

**Run history** under each one lists its last 20 runs: what started it, how each step went, and why it failed. It turns amber and
says **Last run failed. See why** when the newest run went wrong. It needs OverDrive 73.1.

<p align="center"><img src="images/automations.webp" width="600" alt="Your automations and the ready-made ones"></p>

## Confirmations

**Unlocking asks for your fingerprint, face, PIN, pattern or password**: the same check that unlocks your
phone. Cancel it and nothing happens. Phones without a screen lock get a Yes/No pop-up instead.

<p align="center"><img src="images/unlock-auth.png" width="320" alt="Unlock your car: fingerprint or PIN check"></p>

Other actions that need a second look (opening the trunk, turning the car on or off, signing out, deleting) ask in a
pop-up card. The icon shows what's about to happen, and risky actions have a red button.

<p align="center"><img src="images/dialogs.png" width="640" alt="Confirmation pop-ups"></p>

## More

Tapping **More** in the bottom bar opens a pop-up of round shortcuts above the button, like the Home Assistant
Mobile Monitor dashboard. Tap outside it (or Back) to close.

- **At the top**, the screens people open most, so you don't have to go through More features:
  **Recordings**, **Charging**, **Sentry**, **Battery** and **Notifications**.
- **Below them**: **Proximity unlock**, **Theme & style**, **App settings**, **About**, **Send feedback**, **Donate** and **More features**.
  **About** checks for app and car updates and links to the car's version details.

**App settings** is grouped under four headings: **Look** (your car, language), **Car** (car
data, units, scheduled climate), **Phone & widgets** and **Connection & account**.

Each setting is in one place: alerts under **Notifications**, updates under **About**, theme and Home style under
**Theme & style**.

<p align="center"><img src="images/about-page.webp" width="300" alt="About: app updates, the update channel and OverDrive on the car"></p>

### Proximity unlock

The car unlocks when your phone comes near and locks when you leave, over Bluetooth. OverDrive on the car does this; the
page sets it up. It needs a recent OverDrive and a phone that is paired with the car.

1. **Add phone**, then switch your phone on under **Approved phones**.
2. Turn on **Proximity on**, and leave **Test mode** on. Nothing locks or unlocks yet: walk up and away, and watch
   the page say Near and Away.
3. When that works, turn on **Unlock when I arrive** and **Lock when I leave**, and turn **Test mode** off.

**Anyone holding your phone can then unlock the car**, so the app asks before it is switched on for real. **Phone signal**
([how it works](proximity-beacon.md)) can help the car notice you sooner. **All settings** has the key fob and the rest.

<p align="center"><img src="images/proximity-unlock.webp" width="600" alt="Proximity unlock in test mode, with one approved phone"></p>

**More features** opens the full More page with everything else OverDrive can do, grouped by topic:

- **My car**: parking sessions, seat positions, vehicle info (model, VIN, software)
- **Security & recording**: recording mode, quality and sound, storage, notification log
- **Smart features**: the in-car assistant and its settings, automations, road sense, key mapping
- **Connectivity**: network and hotspot, MQTT and Home Assistant, ABRP route planner, Telegram, BYD cloud, VPN / WireGuard
- **System**: performance and signed-in devices

What is in the bottom bar or the pop-up isn't repeated here.

<p align="center"><img src="images/more-features.webp" width="900" alt="More features, from top to bottom"></p>

### On the car

At the bottom of **More features**. These need a recent OverDrive on the car.

| Page | What it's for |
|---|---|
| **Communicate** | Hold to talk through the car, or show a message on its screen. Talking needs an HTTPS tunnel address, not plain home Wi-Fi. |
| **Driving score and savings** | Your 30-day score with a tip, and what driving cost next to a petrol car. |
| **Event recordings** | The 360° and front recordings of an event together, filtered by kind, and saving them as one video. |
| **Factory dashcam** | The original BYD recordings: play them, or save them to Downloads on your phone. |
| **SafeKeep** | Back up clips, trips and settings to your own storage: where to, when, data limits, the upload list, restore and webhooks. Rules can be your own (Wi-Fi, parked, hours, place, battery level), and backups can be encrypted with a key only you have. Tap a storage to send only the videos or change the folder layout (OverDrive 73.5). |
| **Muse** | Let the Muse AI agent connect to the car. Two switches (connect, and control), a token for each agent that you can limit, change or revoke, and the last things it did. It can never unlock or open the car. Needs OverDrive 73.0 and a permanent HTTPS address. |
| **Module faults** | Warnings, tyre pressure, 12 V and charging readings. |
| **Service mode** | Hide apps and pause features during a workshop visit. |
| **Background services** | Status of the camera, sentry, tunnel and bot services, the car's Wi-Fi switch and your Cloudflare tunnel. |
| **Car screen widgets** | Choose, order, place and style the glass widgets on the car's screen, and the floating shortcuts button. Also **Rear view in reverse** (OverDrive 73.5, on cars that can show it) and **Screenshot privacy**. |
| **Apps & displays** | Open an app on the car, full or split screen. Show or stop a layout saved for the instrument display. |
| **Widget builder** | Make a widget for the car's screen from a gauge and up to four readings, with a live preview, or add a ready-made one. Widgets made on the car can be shown, hidden or deleted here, but not edited. |

<p align="center"><img src="images/car-pages.webp" width="900" alt="Communicate, Factory dashcam and SafeKeep"></p>

<p align="center"><img src="images/car-pages-2.webp" width="900" alt="Module faults, Service mode and Background services"></p>

<p align="center"><img src="images/new-5-1-pages.png" width="900" alt="Drawing of the new pages: an automation's run history, Muse, and the rear view settings under Car screen widgets"></p>

<p align="center"><sub>A drawing, not a photo of a phone.</sub></p>

<p align="center"><img src="images/car-pages-3.webp" width="600" alt="Car screen widgets and Widget builder"></p>

If you turned on the Face ID / fingerprint lock in
OverDrive, the car asks you to make some changes, such as adding storage, from its screen or your secure link.

## Live cameras

Open from the **Live view** link under Home in most styles, or **Quick actions → Live view** in the Classic style. At the bottom, choose:

- **Cameras**: all four at once. Tap a side of the little car, or a camera's picture, to see only that camera. Tap the
  car or the picture again to go back to all four.
- **Aerial**: the car and the ground around it from above ([Aerial view](aerial-view.md)).
- **3D beta**: look around the car from any side ([3D](aerial-view.md#3d-beta)).

<p align="center"><img src="images/live-view.webp" width="900" alt="Live view with all four cameras, the rear camera, Aerial and 3D"></p>
<p align="center"><sub>The camera pictures are drawn by computer, not from a real car.</sub></p>

The button at the top right fills the screen. The cameras turn sideways to use all of it. **Exit full screen** goes back.

<p align="center"><img src="images/live-view-full.webp" width="640" alt="All four cameras in full screen"></p>

If the picture hasn't come back after 8 seconds, **Reconnect** appears in the middle. It starts Live view again on the same
view. The app also keeps trying by itself.

<p align="center"><img src="images/live-reconnect.webp" width="280" alt="Live view with the Reconnect button"></p>
<p align="center"><sub>An illustration, not a photo of a phone.</sub></p>

Video is decoded
by your phone's hardware, so it's smooth and light on battery. Pick **Low** quality in Settings if you're on mobile
data.

## Settings

Open from **More → App settings**.

- **Language**: System default, English, Español, Français, العربية or Português (see [Languages](languages.md))
- **Connection**: car address and backup address
- **Live view quality**: Low, Medium or High
- **Units**: tyre pressure (bar, psi, kPa), temperature (°C, °F) and distance (km, mi); see [Units](units.md)
- **Scheduled climate**: days and a time for the climate to start; see [Scheduled climate](scheduled-climate.md)
- **Widgets**: refresh interval, *Refresh widgets now*, *Confirm unlocking with fingerprint or PIN*. Each widget's look and
  buttons are set on the widget itself (long-press → Settings); see [Widgets](widgets.md).
- **Car data**: *Refresh car data now*
- **Signed-in devices** and **Sign out**

<p align="center"><img src="images/app-settings.webp" width="900" alt="App settings: your car, language, car data, units and scheduled climate"></p>

## Send feedback

**More → Send feedback** reports a bug or suggests a feature on the app's GitHub page, with pictures if you like.
See [Send feedback](feedback.md).

## Donate

<p align="center"><img src="images/donate.png" width="320" alt="Support Overdrive Mobile page with Donate with PayPal and Maybe later"></p>

**More → Donate** first explains what donations are for: the app is free with no ads, and donations only go toward
maintaining it and building upgrades. Donating is never required, and every feature stays free either way.
Tap **Donate with PayPal** to open [PayPal](https://www.paypal.com/paypalme/Coxnificent), or **Maybe later** to close it.
