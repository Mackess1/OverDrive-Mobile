# Overdrive Mobile (Android)

A native Android companion app for the open-source [OverDrive](https://github.com/yash-srivastava/Overdrive-release)
app on BYD head units. It talks to the same HTTP API as the OverDrive web page; nothing changes on the car.

**Download:** [`release/OverdriveMobile-2.1.0.apk`](release/OverdriveMobile-2.1.0.apk) (Android 8.0+)

2.1.0 is the 2.0.0 app (Charging, Trips, Parking, Automations, Assistant, Sessions and more) with the new look,
motion and any-tunnel support patched in; see [`v2-patch/`](v2-patch/). The Kotlin source in this folder is the older 1.2 line.

## Look and feel
Five colour themes, picked in Settings > Theme: Coxy Teal, Midnight Blue, Ember, Violet and Graphite.

Styled after CoxyDash and the Mobile Monitor dashboard: deep teal glass cards, a living glow background that
drifts slowly, a floating glass nav bar with a light sheen and an amber glowing active tab, the car hovering over
an underglow that pulses amber while charging, numbers that count up, and an animated charge gauge with flowing
current while charging. The home screen refreshes itself every 30 s while open.

## Features
- **Home**: car photo, range and battery, live status dot, lock / unlock / find / lights, climate, sentry,
  trunk, windows, location, status, tyres.
- **Climate**: temperature, start/stop, fan, seat heating/cooling, battery preheat, daytime lights.
- **Live**: hardware-decoded camera stream (All / Front / Right / Rear / Left).
- **Clips**: sentry, proximity and dashcam recordings with thumbnails.
- **Car features & settings**: the car's own OverDrive pages inside the app, using your session.
- **Widgets**: Battery & range, Quick controls (choose the buttons), Car status; colour and opacity per widget.

## Connecting
- **Car address**: any tunnel or LAN address: zrok, Cloudflare Tunnel, ngrok, Tailscale (Funnel or tailnet),
  localtunnel, pinggy, your own domain, or the car's IP. Hostnames default to https, IPs to `http://…:8080`.
- **Access code**: the code you type into the OverDrive web login. The app reads the car's device ID,
  combines them, and keeps a one-year session.
- Tunnels with their own login (e.g. Cloudflare Access) can be given **extra headers** in Settings.

## Building
Gradle (Android Studio, or `gradlew assembleRelease`) works as usual.

Without Gradle, on Ubuntu/Debian: `sudo apt install aapt dalvik-exchange zipalign apksigner`, get the Kotlin
compiler and the android-33 and android-35 `android.jar`, then:

```
AAPT_JAR=path/to/android-33/android.jar ./build.sh path/to/android-35/android.jar path/to/kotlinc OverDriveRemote.apk 4 1.2.1
```

Builds are signed with `keystore/overdrive-remote.jks` or the `KEYSTORE` env var. The signing key isn't in
this repo; use your own.

## Credits
Icons: Material Icons (Apache 2.0). Not affiliated with BYD or the OverDrive project.
