# Updates

Overdrive Mobile updates itself from this GitHub repo.

## New update? You'll know when you open the app

Every time you open the app (at most every 10 minutes) it checks this repo. If there is a newer version, it tells
you straight away with what's new and an **Update now** button (or installs it, if *Update automatically* is on).
It also still checks once a day in the background and sends a notification.

## It checks every day

The app checks for a new version **once a day**, in the background, even if you don't open it. This is always on.
When there's a new version you get a notification, and the next time you open the app it shows **what's new** with
an **Update now** button.

You can also check straight away: **More → App settings → Updates → Check for updates**.

## Update automatically (optional)

Turn on **More → App settings → Updates → Update automatically** and new versions download and install by
themselves. The first time you switch it on, Android asks you to:

1. **Allow Overdrive Mobile to install apps** (*Install unknown apps*): the app opens that setting for you.
2. **Allow notifications** (Android 13 and later), so it can tell you about updates.

How quiet it is depends on Android:

- On **Android 12 or newer**, once the app has updated itself one time, later updates install silently with no
  questions asked. The very first in-app update still shows Android's *Update* screen, because the app was first
  installed by your browser or file manager.
- On **older Android**, Android always shows its *Update* screen. If the app is in the background you get a
  notification instead: tap it to finish.

Your car address, login, theme and language are kept.

## Is it safe?

- The app reads [`release/latest.json`](../release/latest.json) from this repo to see the newest version.
- It downloads the APK from the same repo and checks its **SHA-256** against that file. If they don't match, nothing
  is installed.
- Android only installs an update signed with the **same key** as the app you have, so nobody else can push an
  update to you.

## If it doesn't work

- *Couldn't check for updates*: the phone has no internet, or GitHub isn't reachable. It tries again tomorrow, or
  tap **Check for updates**.
- *App not installed* / *Update failed*: you installed a build signed with another key (for example the original
  2.0.0). Uninstall it once and install the latest APK from the [release folder](../release). See
  [Install](install.md).
- You can always update by hand: download the newest APK from the [release folder](../release) and open it.
