# Overdrive Mobile

**A native Android app for controlling and monitoring your BYD through [OverDrive](https://github.com/yash-srivastava/Overdrive-release).**

OverDrive is an open-source app that runs on the BYD head unit. It adds sentry mode, dashcam recording, live
cameras, remote control and more, and serves its own web page. **Overdrive Mobile** is a phone app for the same
car. It's faster than the web page and adds home-screen widgets, a live dashboard and colour themes.

It talks to the OverDrive app already running on your car, so nothing changes on the car itself.

<p align="center">
  <img src="docs/images/home.jpg" width="300" alt="Overdrive Mobile home screen: car photo, range and battery, lock, unlock, find and lights">
</p>

## Download

**[⬇ Overdrive Mobile 2.1.0 (APK)](release/OverdriveMobile-2.1.0.apk)** · Android 8.0 or newer · [What's new](CHANGELOG.md)

New here? Follow the **[install guide](docs/install.md)**, then **[connect to your car](docs/connecting.md)**.

## What you need

- A BYD with **OverDrive** installed and running on the head unit
- A way for your phone to reach the car: a tunnel such as **zrok**, **Cloudflare Tunnel**, **ngrok** or **Tailscale**,
  or the same Wi-Fi network as the car
- Your OverDrive **access code**, the one you type into the OverDrive web login

## Features

| | |
|---|---|
| **Home dashboard** | Your car's photo hovering over a soft glow (amber while charging), range and battery that count up, a live status chip, lock / unlock / find / lights, quick actions, status and location |
| **Controls** | Locks, windows, trunk, lights and signals, power and battery, driver presets, parking |
| **Climate** | Temperature, start and stop, fan, seat heating and cooling, battery preheat |
| **Live cameras** | The car's cameras streamed live: all four, or front, right, rear or left on their own |
| **Clips** | Sentry, proximity and dashcam recordings with thumbnails, played in the app |
| **Charging & trips** | Charging sessions and costs, drives, efficiency and driving scores, battery health |
| **More** | Sentry and recording settings, automations, the in-car assistant, notifications, MQTT / Home Assistant, remote access, network, storage and system pages |
| **Widgets** | Three home-screen widgets: *compact* (battery & range), *control strip* and *control grid* (your car's picture plus buttons you choose), each with its own colour and opacity. [Widget guide](docs/widgets.md) |
| **Themes** | Coxy Teal, Midnight Blue, Ember, Violet and Graphite |
| **Any connection** | zrok, Cloudflare Tunnel, ngrok, Tailscale, localtunnel, pinggy, your own domain or the car's IP |

## Guides

1. [Install the app](docs/install.md)
2. [Connect to your car](docs/connecting.md) (tunnels, Wi-Fi, the access code)
3. [Using the app](docs/using-the-app.md) (a tour of every tab)
4. [Home-screen widgets](docs/widgets.md)
5. [Colour themes](docs/themes.md)
6. [Troubleshooting](docs/troubleshooting.md)
7. [FAQ](docs/faq.md)

For developers: [how the app is built](docs/building.md).

## Safety and privacy

- The app only talks to **your** car, at the address you enter. It has no accounts, analytics or ads, and no
  server of its own.
- Your access code is exchanged for a session on the car; the app doesn't store the code itself.
- Unlocking asks for confirmation by default, including from widgets. You can change this in Settings.
- Signing out in Settings removes the session from your phone. Settings > Signed-in devices lets you revoke
  sessions on the car.

## Status

This is a personal, community project and is provided as is. Each release is checked so that every part of the app
links up correctly, but please [report problems](docs/troubleshooting.md#reporting-a-problem) with a screenshot.

Not affiliated with BYD or the OverDrive project. Icons: Material Icons (Apache 2.0).
